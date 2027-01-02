'use strict';
// node --test .github/scripts/build-version.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'build-version.sh');

// The answer of build-version.sh in a repository tagged v0.21.0, then a commit and the given tags.
function buildVersion(env, { subject = 'fix(mobs): stop copies drawn twice', tags = [] } = {}) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'build-version-'));
  const git = (...a) => execFileSync('git', a, { cwd: dir, stdio: 'pipe' });
  try {
    git('init', '-q');
    git('config', 'user.name', 'test');
    git('config', 'user.email', 'test@example.com');
    git('commit', '-q', '--allow-empty', '-m', 'chore: release v0.21.0');
    git('tag', 'v0.21.0');
    git('commit', '-q', '--allow-empty', '-m', subject);
    for (const tag of tags) git('tag', tag);
    const out = execFileSync('bash', [SCRIPT], {
      cwd: dir, stdio: 'pipe',
      env: { ...process.env, NUMBER: '512', ACTION: 'synchronize', TESTING: 'false', TESTING_PR: 'false', OWN: 'true', ...env }
    }).toString();
    return Object.fromEntries(out.trim().split('\n').map(line => line.split('=')));
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

test('into main, the version its merge releases', () => {
  assert.deepStrictEqual(buildVersion({ BASE: 'main' }), { version: '0.21.1', pr: 'false' });
  assert.deepStrictEqual(buildVersion({ BASE: 'main', TESTING: 'true' }), { version: '0.21.1', pr: 'false' });
  assert.deepStrictEqual(buildVersion({ BASE: 'main' }, { subject: 'ci: cache more' }), { version: '', pr: 'false' });
});

test("into main with a testing-pr label, the testers' version and never the release's", () => {
  assert.deepStrictEqual(buildVersion({ BASE: 'main', TESTING_PR: 'true' }), { version: '0.21.1-pr.512.1', pr: 'true' });
  assert.deepStrictEqual(buildVersion({ BASE: 'main', TESTING_PR: 'true' }, { tags: ['v0.21.1-pr.512.1'] }),
    { version: '0.21.1-pr.512.2', pr: 'true' });
});

test("into main, the release's version again once the testers' label is gone", () => {
  assert.deepStrictEqual(buildVersion({ BASE: 'main', ACTION: 'unlabeled' }, { tags: ['v0.21.1-pr.512.1'] }),
    { version: '0.21.1', pr: 'false' });
});

test("a fork's pull request is never sent to the testers", () => {
  assert.deepStrictEqual(buildVersion({ BASE: 'main', TESTING_PR: 'true', OWN: 'false' }), { version: '0.21.1', pr: 'false' });
  assert.deepStrictEqual(buildVersion({ BASE: 'develop', TESTING_PR: 'true', OWN: 'false' }), { version: '', pr: 'false' });
});

test('into develop, a version only with a testing label', () => {
  assert.deepStrictEqual(buildVersion({ BASE: 'develop' }), { version: '', pr: 'false' });
  assert.deepStrictEqual(buildVersion({ BASE: 'develop', TESTING: 'true' }), { version: '0.21.1-dev.2', pr: 'false' });
  assert.deepStrictEqual(buildVersion({ BASE: 'develop', TESTING: 'true', TESTING_PR: 'true' }), { version: '0.21.1-pr.512.1', pr: 'true' });
  assert.deepStrictEqual(buildVersion({ BASE: 'develop', TESTING_PR: 'true', ACTION: 'unlabeled' }), { version: '', pr: 'false' });
});

test('a feature into main raises the minor only from develop', () => {
  const feature = { subject: 'feat(birds): add owls' };
  assert.strictEqual(buildVersion({ BASE: 'main', FROM_DEVELOP: 'true' }, feature).version, '0.22.0');
  assert.strictEqual(buildVersion({ BASE: 'main', FROM_DEVELOP: 'false' }, feature).version, '0.21.1');
  assert.strictEqual(buildVersion({ BASE: 'main', FROM_DEVELOP: 'false', TESTING_PR: 'true' }, feature).version, '0.21.1-pr.512.1');
  assert.strictEqual(buildVersion({ BASE: 'develop', FROM_DEVELOP: 'true', TESTING_PR: 'true' }, feature).version, '0.22.0-pr.512.1');
});
