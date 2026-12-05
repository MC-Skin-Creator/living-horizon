/*
 * The changelog scripts, run on a copy of changelog/ in a throwaway git repository:
 * the entry files read and checked, dated into every language's file by the release,
 * and printed as the next version's notes.
 *
 *   node --test .github/scripts/test/*.test.js
 */
'use strict';

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync, spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..', '..', '..');
const LANGS = Object.keys(JSON.parse(fs.readFileSync(path.join(ROOT, 'changelog', 'languages.json'), 'utf8')));

/** A repository with the scripts and a minimal changelog per language, committed. */
function repo() {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'lh-changelog-'));
  fs.cpSync(path.join(ROOT, '.github', 'scripts'), path.join(dir, '.github', 'scripts'), {
    recursive: true, filter: src => !src.includes(path.sep + 'test'),
  });
  fs.mkdirSync(path.join(dir, 'changelog', 'unreleased'), { recursive: true });
  fs.copyFileSync(path.join(ROOT, 'changelog', 'languages.json'), path.join(dir, 'changelog', 'languages.json'));
  fs.copyFileSync(path.join(ROOT, 'changelog', 'unreleased', 'README.md'), path.join(dir, 'changelog', 'unreleased', 'README.md'));
  const languages = JSON.parse(fs.readFileSync(path.join(dir, 'changelog', 'languages.json'), 'utf8'));
  for (const lang of LANGS) {
    const l = languages[lang];
    fs.writeFileSync(path.join(dir, 'changelog', lang + '.md'),
      '# ' + l.title + '\n\n## ' + l.unreleased + '\n\n## 0.1.0 — 2026-01-01\n\n### ' + l.parts[1] + '\n\n#### '
      + l.kinds[0] + '\n- **Old** — Old entry.\n');
  }
  const git = (...args) => execFileSync('git', args, { cwd: dir, encoding: 'utf8' }).trim();
  git('init', '-q', '-b', 'develop');
  git('config', 'user.name', 'Test');
  git('config', 'user.email', 'test@example.com');
  git('config', 'commit.gpgsign', 'false');
  git('config', 'tag.gpgsign', 'false');
  git('add', '-A');
  git('commit', '-q', '-m', 'chore: start');
  git('tag', 'v0.1.0');
  const node = (script, ...args) =>
    spawnSync('node', [path.join(dir, '.github', 'scripts', script), ...args], { cwd: dir, encoding: 'utf8' });
  const read = lang => fs.readFileSync(path.join(dir, 'changelog', lang + '.md'), 'utf8');
  const write = (file, text) => fs.writeFileSync(path.join(dir, file), text);
  return { dir, git, node, read, write, languages };
}

/** An entry file's text, the same bullet in every language with the code in it. */
function entry(part, kind, title, skip = []) {
  return 'part: ' + part + '\nkind: ' + kind + '\n\n'
    + LANGS.filter(l => !skip.includes(l)).map(l => l + ': **' + title + ' ' + l + '** — It works now.').join('\n\n') + '\n';
}

test('a complete entry file passes the check', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'fixed', 'Fixed'));
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 0, out.stdout + out.stderr);
});

test('an entry missing a language fails the check', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'fixed', 'Fixed', ['ko']));
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 1);
  assert.match(out.stdout, /"ko:" is missing/);
});

test('a bad part, kind or bullet shape fails the check', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('both', 'fixed', 'X'));
  r.write('changelog/unreleased/b.md', entry('client', 'changed', 'X'));
  r.write('changelog/unreleased/c.md', entry('client', 'new', 'X').replace('en: **X en** — ', 'en: - X en: '));
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 1);
  assert.match(out.stdout, /a\.md: "part:"/);
  assert.match(out.stdout, /b\.md: "kind:"/);
  assert.match(out.stdout, /c\.md: "en:" must read/);
});

test('a field given twice fails the check', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'new', 'X') + '\nkind: fixed\n');
  const out = r.node('changelog-check.js', 'HEAD');
  assert.match(out.stdout, /"kind:" is given twice/);
});

test('a bullet written into a language file instead of an entry file fails the check', () => {
  const r = repo();
  const text = r.read('en').replace('## Unreleased\n', '## Unreleased\n\n### Client\n\n#### New\n- **New** — Something.\n');
  r.write('changelog/en.md', text);
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 1);
  assert.match(out.stdout, /entries written into it/);
});

test('a released version gaining an entry fails the check', () => {
  const r = repo();
  for (const lang of LANGS) r.write('changelog/' + lang + '.md', r.read(lang) + '- **More** — Added later.\n');
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 1);
  assert.match(out.stdout, /already released and gained an entry/);
});

test('a missing language file fails the check', () => {
  const r = repo();
  fs.unlinkSync(path.join(r.dir, 'changelog', 'pl.md'));
  const out = r.node('changelog-check.js', 'HEAD');
  assert.strictEqual(out.status, 1);
  assert.match(out.stdout, /pl\.md is missing/);
});

test('the notes print Server before Client and New, Improved, Fixed in order', () => {
  const r = repo();
  r.write('changelog/unreleased/a-fix.md', entry('client', 'fixed', 'Fix'));
  r.write('changelog/unreleased/b-new.md', entry('client', 'new', 'Feature'));
  r.write('changelog/unreleased/c-server.md', entry('server', 'improved', 'Server'));
  const out = r.node('changelog-notes.js', 'unreleased', 'en');
  assert.strictEqual(out.status, 0, out.stderr);
  assert.strictEqual(out.stdout,
    '### Server\n\n#### Improved\n- **Server en** — It works now.\n\n'
    + '### Client\n\n#### New\n- **Feature en** — It works now.\n\n#### Fixed\n- **Fix en** — It works now.\n');
});

test('the notes are in the language asked for, with its headings', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'new', 'Feature'));
  const out = r.node('changelog-notes.js', 'unreleased', 'fr');
  const fr = r.languages.fr;
  assert.strictEqual(out.stdout, '### ' + fr.parts[1] + '\n\n#### ' + fr.kinds[0] + '\n- **Feature fr** — It works now.\n');
});

test('the notes of a released version are its body', () => {
  const r = repo();
  const out = r.node('changelog-notes.js', '0.1.0', 'en');
  assert.strictEqual(out.stdout, '### Client\n\n#### New\n- **Old** — Old entry.\n');
});

test('a line without a field carries the one above on', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'new', 'Feature').replace('en: **Feature en** — It works now.', 'en: **Feature en** — It works\nnow, on two lines.'));
  const out = r.node('changelog-notes.js', 'unreleased', 'en');
  assert.match(out.stdout, /- \*\*Feature en\*\* — It works now, on two lines\.\n/);
});

test('the release dates every language and deletes the entry files', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'fixed', 'Fix'));
  r.write('changelog/unreleased/b.md', entry('server', 'new', 'Server'));
  const out = r.node('changelog-release.js', '0.2.0', '2026-02-03');
  assert.strictEqual(out.status, 0, out.stdout + out.stderr);
  for (const lang of LANGS) {
    const l = r.languages[lang];
    const text = r.read(lang);
    const unreleased = text.indexOf('## ' + l.unreleased + '\n');
    const dated = text.indexOf('## 0.2.0 — 2026-02-03\n');
    const old = text.indexOf('## 0.1.0 — 2026-01-01\n');
    assert.ok(unreleased >= 0 && unreleased < dated && dated < old, lang + ': ' + text);
    assert.ok(text.includes('#### ' + l.kinds[2] + '\n- **Fix ' + lang + '** — It works now.'), lang);
    assert.ok(text.indexOf('### ' + l.parts[0]) < text.indexOf('### ' + l.parts[1]), lang + ': Server first');
  }
  assert.deepStrictEqual(fs.readdirSync(path.join(r.dir, 'changelog', 'unreleased')), ['README.md']);
  // The dated file is what the check expects once the version is tagged.
  r.git('add', '-A');
  r.git('commit', '-q', '-m', 'chore(release): 0.2.0');
  r.git('tag', 'v0.2.0');
  const check = r.node('changelog-check.js', 'HEAD~1');
  assert.strictEqual(check.status, 0, check.stdout);
});

test('the release never dates the same version twice', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'fixed', 'Fix'));
  r.node('changelog-release.js', '0.2.0', '2026-02-03');
  const once = r.read('en');
  r.write('changelog/unreleased/b.md', entry('client', 'new', 'Late'));
  r.node('changelog-release.js', '0.2.0', '2026-02-04');
  assert.strictEqual(r.read('en'), once);
});

test('a release with no entry leaves the files alone', () => {
  const r = repo();
  const before = r.read('en');
  const out = r.node('changelog-release.js', '0.2.0', '2026-02-03');
  assert.strictEqual(out.status, 0);
  assert.strictEqual(r.read('en'), before);
});

test('the release refuses a broken entry and changes nothing', () => {
  const r = repo();
  r.write('changelog/unreleased/a.md', entry('client', 'fixed', 'Fix', ['ja']));
  const before = r.read('en');
  const out = r.node('changelog-release.js', '0.2.0', '2026-02-03');
  assert.strictEqual(out.status, 1);
  assert.strictEqual(r.read('en'), before);
  assert.ok(fs.existsSync(path.join(r.dir, 'changelog', 'unreleased', 'a.md')));
});

test('the release refuses a version that is not X.Y.Z', () => {
  const r = repo();
  assert.strictEqual(r.node('changelog-release.js', '0.2.0-dev.4').status, 2);
});

test('the repository changelog passes its own check', () => {
  const out = spawnSync('node', [path.join(ROOT, '.github', 'scripts', 'changelog-check.js'), 'HEAD'],
    { cwd: ROOT, encoding: 'utf8' });
  assert.strictEqual(out.status, 0, out.stdout + out.stderr);
});
