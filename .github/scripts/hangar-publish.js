#!/usr/bin/env node
/*
 * Publishes the server plugin's jar on Hangar, PaperMC's platform, through its v1 API.
 * No dependency.
 *
 *   node .github/scripts/hangar-publish.js --file <jar> --version <version>
 *       --channel <Release|Beta> --releases <game versions, one per line> --notes <path> [--dry]
 *       uploads the jar as that version of the project, marked for the game versions Hangar
 *       knows among those given; nothing when the project has that version already
 *
 * HANGAR_TOKEN is an API key of an account allowed to create versions of the project (a
 * repository secret), HANGAR_PROJECT the project's slug (a repository variable). The project
 * and its channels (Release, Beta) are made once on Hangar by hand.
 */
'use strict';

const fs = require('fs');
const path = require('path');

const API = 'https://hangar.papermc.io/api/v1';
const KEY = process.env.HANGAR_TOKEN || '';
const PROJECT = process.env.HANGAR_PROJECT || '';
const AGENT = 'living-horizon-release';

function args(argv) {
  const out = {};
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--dry') out.dry = true;
    else if (a.startsWith('--')) out[a.slice(2)] = argv[++i];
  }
  return out;
}

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

// Every call to Hangar. A busy server (429, 5xx) is tried again; anything else fails with
// Hangar's own explanation, which never contains the key.
async function call(method, url, { jwt, body, json } = {}) {
  for (let attempt = 1; ; attempt++) {
    const headers = { 'User-Agent': AGENT };
    if (jwt) headers.Authorization = jwt;
    if (json !== undefined) headers['Content-Type'] = 'application/json';
    const res = await fetch(API + url, { method, headers, body: json !== undefined ? JSON.stringify(json) : body });
    if (res.ok || res.status === 404) return res;
    const text = await res.text();
    if ((res.status === 429 || res.status >= 500) && attempt < 5) {
      await sleep(attempt * 10_000);
      continue;
    }
    throw new Error(`Hangar answered ${res.status} to ${method} ${url.split('?')[0]}: ${text.slice(0, 500)}`);
  }
}

/** The game versions Hangar knows for Paper, as one list. */
async function known() {
  const res = await call('GET', '/platforms/PAPER/versions');
  const versions = new Set();
  for (const group of await res.json()) {
    versions.add(group.version);
    for (const sub of group.subVersions || []) versions.add(sub);
  }
  return versions;
}

async function main() {
  const opts = args(process.argv.slice(2));
  for (const name of ['file', 'version', 'channel', 'releases', 'notes']) {
    if (!opts[name]) throw new Error(`--${name} is missing`);
  }
  if (!PROJECT || !KEY && !opts.dry) throw new Error('HANGAR_TOKEN and HANGAR_PROJECT must be set');
  const releases = opts.releases.split('\n').map(line => line.trim()).filter(Boolean);
  const hangar = await known();
  const versions = releases.filter(release => hangar.has(release));
  if (versions.length === 0) throw new Error(`Hangar knows none of ${releases.join(', ')}`);
  const skipped = releases.filter(release => !hangar.has(release));
  if (skipped.length) console.log(`Hangar does not list ${skipped.join(', ')}: left out`);

  const upload = {
    version: opts.version,
    channel: opts.channel,
    description: fs.readFileSync(opts.notes, 'utf8'),
    platformDependencies: { PAPER: versions },
    pluginDependencies: {},
    files: [{ platforms: ['PAPER'] }],
  };
  if (opts.dry) {
    console.log(JSON.stringify({ project: PROJECT, ...upload, description: `${upload.description.length} characters` }, null, 2));
    return;
  }

  const auth = await call('POST', `/authenticate?apiKey=${encodeURIComponent(KEY)}`);
  if (!auth.ok) throw new Error('Hangar refused the API key');
  const jwt = (await auth.json()).token;

  const existing = await call('GET', `/projects/${encodeURIComponent(PROJECT)}/versions/${encodeURIComponent(opts.version)}`, { jwt });
  if (existing.ok) {
    console.log(`::notice::${opts.version} is already on Hangar.`);
    return;
  }

  const form = new FormData();
  form.append('versionUpload', new Blob([JSON.stringify(upload)], { type: 'application/json' }));
  form.append('files', new Blob([fs.readFileSync(opts.file)], { type: 'application/java-archive' }), path.basename(opts.file));
  const res = await call('POST', `/projects/${encodeURIComponent(PROJECT)}/upload`, { jwt, body: form });
  if (!res.ok) throw new Error(`Hangar has no project ${PROJECT}`);
  console.log(`Published ${opts.version} on Hangar: ${(await res.json()).url}`);
}

main().catch(error => {
  console.error(`::error::${error.message}`);
  process.exit(1);
});
