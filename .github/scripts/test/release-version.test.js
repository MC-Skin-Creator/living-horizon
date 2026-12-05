/*
 * next-version.sh and release-version.sh, run in a throwaway git repository: the
 * version a push to main releases, from the commit subjects since the last
 * stable tag.
 *
 *   node --test .github/scripts/test/
 */
'use strict';

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const SCRIPTS = path.resolve(__dirname, '..');

/** A repository holding the two scripts and a stonecutter.properties.toml at `version`. */
function repo(version = '0.5.0') {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lh-version-'));
  const scripts = path.join(dir, '.github', 'scripts');
  fs.mkdirSync(scripts, { recursive: true });
  for (const name of ['next-version.sh', 'release-version.sh']) {
    fs.copyFileSync(path.join(SCRIPTS, name), path.join(scripts, name));
    fs.chmodSync(path.join(scripts, name), 0o755);
  }
  fs.writeFileSync(path.join(dir, 'stonecutter.properties.toml'), 'mod.version = "' + version + '"\n');
  const git = (...args) => execFileSync('git', args, { cwd: dir, encoding: 'utf8' }).trim();
  git('init', '-q', '-b', 'main');
  git('config', 'user.name', 'Test');
  git('config', 'user.email', 'test@example.com');
  git('config', 'commit.gpgsign', 'false');
  git('config', 'tag.gpgsign', 'false');
  const commit = (subject, body = '') =>
    git('commit', '-q', '--allow-empty', '-m', subject, ...(body ? ['-m', body] : []));
  commit('chore: start');
  const run = (script, ...args) =>
    execFileSync(path.join(scripts, script), args, { cwd: dir, encoding: 'utf8' }).trim();
  return { dir, git, commit, next: (...a) => run('next-version.sh', ...a), release: branch => run('release-version.sh', branch) };
}

test('a fix after a tag is a patch', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  r.commit('fix(render): mobs no longer blink');
  assert.strictEqual(r.next(), '0.5.1');
});

test('perf is a patch too', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  r.commit('perf: fewer lookups');
  assert.strictEqual(r.next(), '0.5.1');
});

test('a feat wins over fixes and resets the patch', () => {
  const r = repo();
  r.git('tag', 'v0.5.3');
  r.commit('fix: one');
  r.commit('feat(birds): ducks');
  r.commit('fix: two');
  assert.strictEqual(r.next(), '0.6.0');
});

test('only chores, docs, tests and refactors release nothing', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  for (const s of ['docs: readme', 'chore: bump', 'ci: cache', 'refactor: names', 'test: more', 'build: gradle'])
    r.commit(s);
  assert.strictEqual(r.next(), '');
  assert.strictEqual(r.release('main'), '');
});

test('a breaking change below 1.0.0 is a minor, never 1.0.0', () => {
  const r = repo();
  r.git('tag', 'v0.9.4');
  r.commit('feat(net)!: new message layout');
  assert.strictEqual(r.next(), '0.10.0');
});

test('BREAKING CHANGE in a body counts as breaking', () => {
  const r = repo();
  r.git('tag', 'v1.2.3');
  r.commit('fix: something', 'BREAKING CHANGE: the file moved');
  assert.strictEqual(r.next(), '2.0.0');
});

test('a subject that only mentions feat is not a feat', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  r.commit('docs: explain feat: and fix: prefixes');
  r.commit('Merge pull request #1 from feature/feat-thing');
  assert.strictEqual(r.next(), '');
});

test('dev pre-release tags are never the baseline', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  r.commit('feat: a');
  r.git('tag', 'v0.6.0-dev.12');
  r.commit('fix: b');
  // Both commits since v0.5.0 count: the feat makes it a minor.
  assert.strictEqual(r.next(), '0.6.0');
});

test('the newest stable tag is the baseline, by version order', () => {
  const r = repo();
  r.git('tag', 'v0.9.0');
  r.commit('fix: a');
  r.git('tag', 'v0.10.0');
  r.commit('fix: b');
  assert.strictEqual(r.next(), '0.10.1');
});

test('without any tag the file version is the baseline', () => {
  const r = repo('0.19.0');
  r.commit('fix: first');
  assert.strictEqual(r.next(), '0.19.1');
});

test('a tag that is not a plain version fails', () => {
  const r = repo();
  r.git('tag', 'vnext');
  assert.throws(() => r.next());
});

test('main releases what next-version.sh says', () => {
  const r = repo();
  r.git('tag', 'v0.5.0');
  r.commit('feat: thing');
  assert.strictEqual(r.release('main'), '0.6.0');
});

test('develop and any other branch release nothing', () => {
  const r = repo();
  r.commit('feat: thing');
  assert.throws(() => r.release('develop'));
  assert.throws(() => r.release('feature/x'));
});
