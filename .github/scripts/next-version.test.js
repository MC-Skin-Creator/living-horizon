'use strict';
// node --test .github/scripts/next-version.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'next-version.sh');

// A repository tagged v0.21.0, then the given commit subjects; prints the next version.
// `tags` are put on the last commit. The commits come from develop unless `env` says otherwise.
function nextVersion(subjects, args = [], tags = [], env = { FROM_DEVELOP: 'true' }) {
  return inRepository(git => {
    for (const subject of subjects) git('commit', '-q', '--allow-empty', '-m', subject);
    for (const tag of tags) git('tag', tag);
  }, args, env);
}

// The next version after a pull request of these commits is merged into main under that subject.
function merged(subjects, subject, env = {}) {
  return inRepository(git => {
    git('checkout', '-q', '-b', 'work');
    for (const s of subjects) git('commit', '-q', '--allow-empty', '-m', s);
    git('checkout', '-q', 'main');
    git('merge', '-q', '--no-ff', '-m', subject, 'work');
  }, [], env);
}

function inRepository(fill, args, env) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'next-version-'));
  const git = (...a) => execFileSync('git', a, { cwd: dir, stdio: 'pipe' }).toString();
  try {
    git('init', '-q', '-b', 'main');
    git('config', 'user.name', 'test');
    git('config', 'user.email', 'test@example.com');
    git('commit', '-q', '--allow-empty', '-m', 'chore: release v0.21.0');
    git('tag', 'v0.21.0');
    fill(git);
    const { FROM_DEVELOP, GITHUB_REPOSITORY_OWNER, ...rest } = process.env;
    return execFileSync('bash', [SCRIPT, ...args], { cwd: dir, env: { ...rest, ...env } }).toString().trim();
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

test('a feature is a minor', () => {
  assert.strictEqual(nextVersion(['feat(birds): add owls']), '0.22.0');
});

test('a fix is a patch', () => {
  assert.strictEqual(nextVersion(['fix(mobs): stop copies drawn twice']), '0.21.1');
});

test('a debug feature counts for nothing, in its scope or its text', () => {
  assert.strictEqual(nextVersion(['feat(debug): list the copies around the player']), '');
  assert.strictEqual(nextVersion(['feat(mobs): show why a copy stays in the Debug panel']), '');
  assert.strictEqual(nextVersion(['feat(debug)!: drop the old panel']), '');
});

test('a debug feature beside a fix leaves a patch', () => {
  assert.strictEqual(nextVersion([
    'fix(mobs): stop copies the memory let go staying drawn',
    'feat(debug): list the copies drawn around the player'
  ]), '0.21.1');
});

test('a debug feature beside a real one leaves a minor', () => {
  assert.strictEqual(nextVersion([
    'feat(debug): list the copies drawn around the player',
    'feat(birds): add owls'
  ]), '0.22.0');
});

test("another mod's support is a minor", () => {
  assert.strictEqual(nextVersion(['feat(compat): support Farfield\'s far terrain']), '0.22.0');
});

test('a new Minecraft version is a minor', () => {
  assert.strictEqual(nextVersion([
    'build(targets): add a 26.4 node on Fabric and NeoForge',
    'fix(render): port impostor baking to 26.4',
    'feat(targets): support Minecraft 26.4'
  ]), '0.22.0');
});

test('nothing release-worthy is a release only for the testers', () => {
  assert.strictEqual(nextVersion(['docs: reword the README']), '');
  assert.strictEqual(nextVersion(['feat(debug): add a page'], ['--min-patch']), '0.21.1');
});

test('a pre-release is never the baseline', () => {
  assert.strictEqual(nextVersion(['fix(mobs): stop copies drawn twice'], [], ['v0.21.1-dev.990', 'v0.22.0-pr.512.1']), '0.21.1');
});

const HOTFIX = 'Merge pull request #600 from MC-Skin-Creator/hotfix/mobs';
const DEVELOP = 'Merge pull request #601 from MC-Skin-Creator/develop';

test('a hotfix is a patch, whatever its commits', () => {
  assert.strictEqual(merged(['fix(mobs): stop copies drawn twice'], HOTFIX), '0.21.1');
  assert.strictEqual(merged(['feat(mobs): add a setting'], HOTFIX), '0.21.1');
  assert.strictEqual(merged(['feat(mobs)!: drop a setting'], HOTFIX), '0.21.1');
  assert.strictEqual(merged(['fix: a\n\nBREAKING CHANGE: b'], HOTFIX), '0.21.1');
  assert.strictEqual(merged(['docs: reword the README'], HOTFIX), '');
});

test('a merge of develop raises the minor', () => {
  assert.strictEqual(merged(['feat(birds): add owls'], DEVELOP), '0.22.0');
  assert.strictEqual(merged(['fix(mobs): stop copies drawn twice'], DEVELOP), '0.21.1');
});

test("only this repository's develop counts, not a fork's nor a branch named after it", () => {
  const feat = ['feat(birds): add owls'];
  const env = { GITHUB_REPOSITORY_OWNER: 'MC-Skin-Creator' };
  assert.strictEqual(merged(feat, DEVELOP, env), '0.22.0');
  assert.strictEqual(merged(feat, 'Merge pull request #602 from someone/develop', env), '0.21.1');
  assert.strictEqual(merged(feat, 'Merge pull request #603 from MC-Skin-Creator/fix/develop', env), '0.21.1');
});

test('a hotfix after a merge of develop that released nothing carries its features', () => {
  assert.strictEqual(inRepository(git => {
    for (const [branch, commit, subject] of [['develop', 'feat(birds): add owls', DEVELOP], ['hotfix', 'fix: a', HOTFIX]]) {
      git('checkout', '-q', '-b', branch);
      git('commit', '-q', '--allow-empty', '-m', commit);
      git('checkout', '-q', 'main');
      git('merge', '-q', '--no-ff', '-m', subject, branch);
    }
  }, [], {}), '0.22.0');
});
