/*
 * The changelog entries waiting for the next release: one file per entry in
 * changelog/unreleased/, every language in it, so that two pull requests never edit the
 * same lines of changelog/<lang>.md. The release puts them under the version it dates
 * and deletes them (changelog-release.js); the build puts them under "Unreleased" in the
 * jar's copy (gradle/target.gradle.kts does the same in Kotlin: keep the two alike).
 *
 * A file, named after its change (changelog/unreleased/mac-crash.md):
 *
 *   part: client
 *   kind: fixed
 *   refs: 512
 *
 *   en: Fixed the game crashing about a second after you join a world on a Mac.
 *
 *   fr: Correction du plantage du jeu environ une seconde après avoir rejoint un monde sur Mac.
 *
 *   de: ... and one line for each language of changelog/languages.json
 *
 * part is server or client. kind is added, changed, fixed or compat (Compatibility: a line
 * that opens with the mod's name, "**Cobblemon**: Fixed ..."), or summary: the one sentence
 * under the version's title that says what the release is about. refs (optional) are the
 * numbers of the pull requests or issues, shown as "(#512)". A line that names no field
 * carries the one above on. Entries are listed in the order of their file names.
 *
 * changelog/languages.json lists the languages, each with its file (changelog/<code>.md)
 * and the words of its headings; gradle/target.gradle.kts reads it too.
 */
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const DIR = path.join(ROOT, 'changelog', 'unreleased');
const PARTS = ['server', 'client'];
const KINDS = ['added', 'changed', 'fixed', 'compat'];
const SUMMARY = 'summary';
const LANGUAGES = JSON.parse(fs.readFileSync(path.join(ROOT, 'changelog', 'languages.json'), 'utf8'));
const LANGS = Object.keys(LANGUAGES);
const FIELDS = ['part', 'kind', 'refs'].concat(LANGS);
const AREAS = {}, HEADINGS = {}, UNRELEASED_WORD = {}, MORE = {};
for (const lang of LANGS) {
  AREAS[lang] = LANGUAGES[lang].parts;
  HEADINGS[lang] = LANGUAGES[lang].kinds;
  UNRELEASED_WORD[lang] = LANGUAGES[lang].unreleased;
  MORE[lang] = LANGUAGES[lang].more;
}
const escape = s => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
/** "## Unreleased" in a language's file, in its own word. */
const unreleasedHeading = lang => new RegExp('^## ' + escape(UNRELEASED_WORD[lang]) + '[ \\t]*$', 'm');

/** The fragment files, sorted by name: README.md explains the format and is none. */
function files() {
  if (!fs.existsSync(DIR)) return [];
  return fs.readdirSync(DIR).filter(f => f.endsWith('.md') && f !== 'README.md').sort();
}

/** { fragments: [{ file, part, kind, en, fr, de, ... }], errors: [string] } */
function read() {
  const fragments = [];
  const errors = [];
  for (const file of files()) {
    const name = 'changelog/unreleased/' + file;
    const fields = {};
    let current = null;
    for (const raw of fs.readFileSync(path.join(DIR, file), 'utf8').split(/\r?\n/)) {
      const line = raw.trim();
      if (!line) continue;
      const field = /^([a-z_]+):\s*(.*)$/.exec(line);
      if (field && FIELDS.includes(field[1])) {
        current = field[1];
        if (current in fields) errors.push(name + ': "' + current + ':" is given twice. One file holds one entry.');
        fields[current] = field[2];
      } else if (LANGS.includes(current)) {
        fields[current] += (fields[current] ? ' ' : '') + line;
      } else {
        errors.push(name + ': "' + line + '" is not one of ' + FIELDS.map(f => f + ':').join(', ') + '.');
      }
    }
    if (!PARTS.includes(fields.part)) errors.push(name + ': "part:" must be ' + PARTS.join(' or ') + '.');
    if (!KINDS.includes(fields.kind) && fields.kind !== SUMMARY) errors.push(name + ': "kind:" must be ' + KINDS.concat(SUMMARY).join(', ') + '.');
    if (fields.refs !== undefined && !/^\d+(, ?\d+)*$/.test(fields.refs)) errors.push(name + ': "refs:" must be pull request or issue numbers, "512" or "512, 514".');
    for (const lang of LANGS) {
      const text = fields[lang] || '';
      if (!text) errors.push(name + ': "' + lang + ':" is missing: every entry is written in every language of changelog/languages.json.');
      else if (/^- /.test(text)) errors.push(name + ': "' + lang + ':" starts with "- ": write the bullet without it.');
      else if (/\(#\d+/.test(text)) errors.push(name + ': "' + lang + ':" names a pull request: put its number in "refs:".');
      else if (fields.kind === 'compat' && !/^\*\*[^*]+\*\*: \S/.test(text)) errors.push(name + ': "' + lang + ':" must read "**Mod**: What changed with it.", the mod named first.');
      else if (fields.kind !== 'compat' && /^\*\*[^*]+\*\* — /.test(text)) errors.push(name + ': "' + lang + ':" has a bold title: write one plain sentence, "Fixed ..." or "Added ...".');
    }
    const fragment = { file, part: fields.part, kind: fields.kind, refs: fields.refs || '' };
    for (const lang of LANGS) fragment[lang] = fields[lang] || '';
    fragments.push(fragment);
  }
  return { fragments, errors };
}

/** Where the body of a language's Unreleased section is: { start, end } offsets, or null. */
function unreleased(text, lang) {
  const open = unreleasedHeading(lang).exec(text);
  if (!open) return null;
  const start = open.index + open[0].length;
  const next = text.slice(start).search(/^## /m);
  return { start, end: next < 0 ? text.length : start + next };
}

/** A bullet as it is written: its text, then its refs, "(#512, #514)". */
function bullet(text, refs) {
  const numbers = (refs || '').split(',').map(r => r.trim()).filter(Boolean);
  return numbers.length ? text + ' (' + numbers.map(n => '#' + n).join(', ') + ')' : text;
}

const REPOSITORY = 'https://github.com/MC-Skin-Creator/living-horizon';

/** Markdown for the web: each "#512" of a bullet's refs a link to its pull request or issue. */
function linked(markdown) {
  return markdown.replace(/\((#\d+(?:, #\d+)*)\)$/gm, (all, refs) =>
    '(' + refs.split(', ').map(r => '[' + r + '](' + REPOSITORY + '/issues/' + r.slice(1) + ')').join(', ') + ')');
}

/** The entries written straight under Unreleased: [{ part, kind, text }], kind summary for its paragraph. */
function written(body, lang) {
  const entries = [];
  let part = null, kind = null, last = null;
  for (const raw of body.split(/\r?\n/)) {
    const line = raw.trim();
    const h3 = /^### (.+)$/.exec(line), h4 = /^#### (.+)$/.exec(line);
    if (h3) { part = PARTS[AREAS[lang].indexOf(h3[1].trim())] || null; last = null; }
    else if (h4) { kind = KINDS[HEADINGS[lang].indexOf(h4[1].trim())] || null; last = null; }
    else if (line.startsWith('- ')) {
      if (line.slice(2).trim() === MORE[lang]) { last = null; continue; }
      entries.push(last = { part: part || 'client', kind: kind || 'added', text: line.slice(2).trim() });
    }
    else if (line && last) last.text += ' ' + line;
    else if (line && !part) entries.push(last = { part: 'client', kind: SUMMARY, text: line });
  }
  return entries;
}

/**
 * One version's body: its summary, then Server and Client, each with Added, Changed, Fixed
 * and Compatibility; the Client's Fixed list ends with "More bug fixes and improvements".
 * '' with no entry.
 */
function render(entries, lang) {
  const out = [];
  const summary = entries.filter(e => e.kind === SUMMARY).map(e => e.text).join(' ');
  if (summary) out.push(summary, '');
  PARTS.forEach((part, p) => {
    const ofPart = entries.filter(e => e.part === part && e.kind !== SUMMARY);
    if (!ofPart.length) return;
    out.push('### ' + AREAS[lang][p], '');
    KINDS.forEach((kind, k) => {
      const ofKind = ofPart.filter(e => e.kind === kind);
      if (!ofKind.length) return;
      const more = part === 'client' && kind === 'fixed' ? ['- ' + MORE[lang]] : [];
      out.push('#### ' + HEADINGS[lang][k], ...ofKind.map(e => '- ' + e.text), ...more, '');
    });
  });
  return out.join('\n');
}

/** What goes under Unreleased of a language: what is written there, then the fragments. */
function entries(text, lang, fragments) {
  const at = unreleased(text, lang);
  const before = at ? written(text.slice(at.start, at.end), lang) : [];
  return before.concat(fragments.map(f => ({ part: f.part, kind: f.kind, text: f.kind === SUMMARY ? f[lang] : bullet(f[lang], f.refs) })));
}

module.exports = { DIR, ROOT, LANGUAGES, LANGS, PARTS, KINDS, SUMMARY, AREAS, HEADINGS, UNRELEASED_WORD, MORE, REPOSITORY, files, read, unreleased, written, bullet, linked, render, entries };
