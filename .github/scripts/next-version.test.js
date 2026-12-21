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
// `tags` are put on the last commit.
function nextVersion(subjects, args = [], tags = []) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'next-version-'));
  const git = (...a) => execFileSync('git', a, { cwd: dir, stdio: 'pipe' }).toString();
  try {
    git('init', '-q');
    git('config', 'user.name', 'test');
    git('config', 'user.email', 'test@example.com');
    git('commit', '-q', '--allow-empty', '-m', 'chore: release v0.21.0');
    git('tag', 'v0.21.0');
    for (const subject of subjects) git('commit', '-q', '--allow-empty', '-m', subject);
    for (const tag of tags) git('tag', tag);
    return execFileSync('bash', [SCRIPT, ...args], { cwd: dir }).toString().trim();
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
