/*
 * The build targets: the nodes settings.gradle.kts creates, the tables of
 * stonecutter.properties.toml the release and the CI read (release-targets.py), and
 * what each loader's table must hold.
 *
 *   node --test .github/scripts/test/*.test.js
 */
'use strict';

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..', '..', '..');

/** The nodes settings.gradle.kts creates, read from its `targets` and `noNeoForge` lists. */
function settingsNodes() {
  const text = fs.readFileSync(path.join(ROOT, 'settings.gradle.kts'), 'utf8');
  const list = /val targets = listOf\(([\s\S]*?)\n\s*\)/.exec(text)[1];
  const names = [...list.matchAll(/"([^"]+)" to "[^"]+"/g)].map(m => m[1]);
  const noNeo = [.../val noNeoForge = setOf\(([^)]*)\)/.exec(text)[1].matchAll(/"([^"]+)"/g)].map(m => m[1]);
  return [
    ...names,
    ...names.map(n => n + '-quilt'),
    ...names.filter(n => !noNeo.includes(n)).map(n => n + '-neoforge'),
    ...names.map(n => n + '-forge'),
  ].sort();
}

/** The tables of stonecutter.properties.toml as release-targets.py prints them. */
function releaseTargets() {
  const out = execFileSync('python3', [path.join(ROOT, '.github', 'scripts', 'release-targets.py'),
    path.join(ROOT, 'stonecutter.properties.toml')], { encoding: 'utf8' });
  return JSON.parse(out);
}

/** Every table of the TOML: { node: { key: rawValue } }, keys as written ("mod.pack_format"). */
function tables() {
  const result = {};
  let current = null;
  for (const line of fs.readFileSync(path.join(ROOT, 'stonecutter.properties.toml'), 'utf8').split(/\r?\n/)) {
    const header = /^\["?([^"\]]+)"?\]\s*$/.exec(line);
    if (header) { current = result[header[1]] = {}; continue; }
    const kv = /^([a-z_.]+)\s*=\s*(.+)$/.exec(line);
    if (kv && current) current[kv[1]] = kv[2].trim();
  }
  return result;
}

test('every node settings.gradle.kts creates is released, and nothing else', () => {
  assert.deepStrictEqual(releaseTargets().map(t => t.node).sort(), settingsNodes());
});

test('each release target names its loader from its suffix', () => {
  for (const t of releaseTargets()) {
    const expected = t.node.endsWith('-neoforge') ? 'neoforge' : t.node.endsWith('-forge') ? 'forge'
      : t.node.endsWith('-quilt') ? 'quilt' : 'fabric';
    assert.strictEqual(t.loader, expected, t.node);
    assert.ok(t.releases.length > 0, t.node + ' names no game release');
    assert.ok(['release', 'beta', 'alpha'].includes(t.type), t.node + ': ' + t.type);
  }
});

test('every Forge table names the resource pack format (issue #390)', () => {
  for (const [node, table] of Object.entries(tables())) {
    if (!node.endsWith('-forge') || node.endsWith('-neoforge')) continue;
    assert.match(table['mod.pack_format'] || '', /^"\d+"$/, node + ' has no mod.pack_format: its jar would have no pack.mcmeta');
  }
});

test('the mod version is a plain X.Y.Z', () => {
  const text = fs.readFileSync(path.join(ROOT, 'stonecutter.properties.toml'), 'utf8');
  assert.match(text, /^mod\.version = "\d+\.\d+\.\d+"$/m);
});

test('the release targets script reads a TOML given to it', () => {
  const tmp = fs.mkdtempSync(path.join(require('os').tmpdir(), 'lh-targets-'));
  const file = path.join(tmp, 'props.toml');
  fs.writeFileSync(file, 'mod.version = "1.0.0"\n\n["1.21.11"]\nmod.mc_releases = ["1.21.11"]\n\n'
    + '["26.1.x-neoforge"]\nmod.mc_releases = ["26.1", "26.1.1"]\nmod.release_type = "release"\n');
  const out = JSON.parse(execFileSync('python3', [path.join(ROOT, '.github', 'scripts', 'release-targets.py'), file], { encoding: 'utf8' }));
  assert.deepStrictEqual(out, [
    { node: '1.21.11', loader: 'fabric', releases: '1.21.11', type: 'beta' },
    { node: '26.1.x-neoforge', loader: 'neoforge', releases: '26.1\n26.1.1', type: 'release' },
  ]);
});
