'use strict';
// node --test .github/scripts/announce-testers.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const { baseOf, changelogMessages, readTemplate, announcement, TEMPLATE, LIMIT } = require('./announce-testers');

const template = readTemplate(fs.readFileSync(TEMPLATE, 'utf8'));

const entry = (part, kind, n, size = 60) =>
  ({ part, kind, text: 'Entry ' + n + ' ' + 'x'.repeat(size) + '.' });

test('a dev version previews its X.Y.Z', () => {
  assert.strictEqual(baseOf('0.21.0-dev.990'), '0.21.0');
  assert.strictEqual(baseOf('v1.2.3-dev.4'), '1.2.3');
});

test('a short changelog is one message, with Discord headings', () => {
  const messages = changelogMessages([
    entry('server', 'changed', 1), entry('client', 'added', 2), entry('client', 'fixed', 3),
    entry('client', 'compat', 4)
  ]);
  assert.strictEqual(messages.length, 1);
  const lines = messages[0].split('\n');
  assert.deepStrictEqual(lines.filter(l => !l.startsWith('- ')),
    ['# Server', '**Changed**', '# Client', '**Added**', '**Fixed**', '**Compatibility**']);
});

test('the closing "More bug fixes" line and the summary are left out', () => {
  const messages = changelogMessages([
    { part: 'client', kind: 'summary', text: 'What the release is about.' }, entry('client', 'fixed', 1)
  ]);
  assert.deepStrictEqual(messages[0].split('\n'), ['# Client', '**Fixed**', '- Entry 1 ' + 'x'.repeat(60) + '.']);
});

test('no entry, no message', () => {
  assert.deepStrictEqual(changelogMessages([]), []);
});

test('a long changelog is split between bullets, headings repeated', () => {
  const entries = [];
  for (let i = 0; i < 40; i++) entries.push(entry('client', i < 25 ? 'added' : 'fixed', i, 300));
  const messages = changelogMessages(entries);
  assert.ok(messages.length > 1);
  const bullets = [];
  for (const m of messages) {
    assert.ok(m.length <= LIMIT, 'a message of ' + m.length + ' characters');
    const lines = m.split('\n');
    assert.strictEqual(lines[0], '# Client', 'each message opens with its part');
    assert.match(lines[1], /^\*\*(Added|Fixed)\*\*$/, 'then its kind');
    bullets.push(...lines.filter(l => l.startsWith('- ')));
  }
  assert.strictEqual(bullets.length, 40, 'every bullet, whole, once');
  bullets.forEach((b, i) => assert.ok(b.startsWith('- Entry ' + i + ' ')));
});

test('one bullet longer than a message is cut, not lost', () => {
  const messages = changelogMessages([entry('client', 'added', 1, 5000)]);
  assert.strictEqual(messages.length, 1);
  assert.ok(messages[0].length <= LIMIT);
});

test('the template has every message, within Discord\'s limit', () => {
  for (const section of ['first', 'first-empty', 'next', 'next-empty']) {
    assert.ok(template[section].length > 0, section);
    assert.ok(template[section].length < LIMIT - 200, section + ' leaves room for the values');
  }
  assert.match(template.title, /\{base\}/);
});

test('a template with an unknown placeholder or a missing section is refused', () => {
  const sections = ['title', 'first', 'first-empty', 'next', 'next-empty'];
  const text = sections.map(s => '## ' + s + '\n\nHello {ping}\n').join('\n');
  assert.ok(readTemplate(text));
  assert.throws(() => readTemplate(text.replace('## next-empty', '## other')), /no next-empty section/);
  assert.throws(() => readTemplate(text + '\n{pong}\n'), /\{pong\}/);
});

test('the call pings the role, and says where the changelog is', () => {
  const opening = announcement(template, { version: '0.21.0-dev.990', url: 'https://x/r', role: '123', changes: true, opening: true });
  assert.match(opening, /^Hello <@&123>, a new version is available for testing: \*\*v0\.21\.0-dev\.990\*\*/);
  assert.match(opening, /Download: https:\/\/x\/r/);
  assert.match(opening, /Changelog below/);
  assert.doesNotMatch(opening, /\{|\}/, 'every placeholder filled');
  const reply = announcement(template, { version: '0.21.0-dev.991', url: 'u', role: '', since: 'v0.21.0-dev.990', changes: false, opening: false });
  assert.match(reply, /^Hello Testers,/);
  assert.match(reply, /No new changelog entry since v0\.21\.0-dev\.990\./);
});
