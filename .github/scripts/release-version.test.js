'use strict';
// node --test .github/scripts/release-version.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'release-version.sh');

// A repository tagged v0.21.0, then a fix and the given tags; prints release-version.sh's answer.
function releaseVersion(args, tags = [], subject = 'fix(mobs): stop copies drawn twice') {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'release-version-'));
  const git = (...a) => execFileSync('git', a, { cwd: dir, stdio: 'pipe' }).toString();
  try {
    git('init', '-q');
    git('config', 'user.name', 'test');
    git('config', 'user.email', 'test@example.com');
    git('commit', '-q', '--allow-empty', '-m', 'chore: release v0.21.0');
    git('tag', 'v0.21.0');
    git('commit', '-q', '--allow-empty', '-m', subject);
    for (const tag of tags) git('tag', tag);
    return execFileSync('bash', [SCRIPT, ...args], { cwd: dir, stdio: 'pipe' }).toString().trim();
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

test('develop counts its commits', () => {
  assert.strictEqual(releaseVersion(['develop']), '0.21.1-dev.2');
  assert.strictEqual(releaseVersion(['develop'], [], 'feat(birds): add owls'), '0.22.0-dev.2');
});

test("a pull request's first build is its build 1", () => {
  assert.strictEqual(releaseVersion(['pr', '512']), '0.21.1-pr.512.1');
});

test("a pull request's next build follows its highest, whatever its X.Y.Z", () => {
  assert.strictEqual(releaseVersion(['pr', '512'],
    ['v0.21.1-pr.512.1', 'v0.21.1-pr.512.2', 'v0.21.1-pr.512.10', 'v0.21.1-pr.5120.40', 'v0.21.1-pr.51.30']),
    '0.21.1-pr.512.11');
});

test('a pull request without a number is refused', () => {
  assert.throws(() => releaseVersion(['pr']));
  assert.throws(() => releaseVersion(['pr', 'abc']));
});
