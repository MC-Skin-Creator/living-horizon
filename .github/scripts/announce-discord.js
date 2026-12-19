#!/usr/bin/env node
/*
 * Announces a released version of the mod on Discord, from the changelog
 * (changelog/{en,fr}.md). No dependency and no AI: the text is what the pull
 * requests wrote.
 *
 *   node .github/scripts/announce-discord.js --version 0.5.0   post it
 *   node .github/scripts/announce-discord.js --version 0.5.0 --dry   print, post nothing
 *
 * Webhooks are repository secrets, all optional: DISCORD_WEBHOOK_EN, _FR (one
 * channel per language), or DISCORD_WEBHOOK alone, which serves English. With none,
 * the script says so and exits cleanly.
 *
 * The role to ping (@Updates) is a repository variable, also optional: its ID in
 * DISCORD_ROLE_EN, _FR, or DISCORD_ROLE for every language (release.yml defaults it
 * to @Updates). Without one, no ping.
 *
 * The version must have its own dated section in the file: a release that carries
 * nothing for the players announces nothing, and an older version is never
 * announced again by mistake.
 */
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..');
const LANGS = ['en', 'fr'];
const PROJECT = 'Living Horizon';
const SITE_URL = process.env.LH_SITE_URL || 'https://github.com/MC-Skin-Creator/living-horizon/releases';

const fragments = require('./changelog-fragments');
// Each heading of en.md and fr.md, by kind (languages.json), and the older words too.
const KINDS = {
  new: 'added', nouveautés: 'added', improved: 'changed', améliorations: 'changed'
};
const HEADINGS = {};
for (const lang of LANGS) {
  HEADINGS[lang] = {};
  fragments.KINDS.forEach((kind, k) => {
    HEADINGS[lang][kind] = fragments.HEADINGS[lang][k];
    KINDS[fragments.HEADINGS[lang][k].toLowerCase()] = kind;
  });
}
const AREAS = { server: 'server', serveur: 'server', client: 'client' };
const AREA_NAMES = { en: { server: 'Server', client: 'Client' }, fr: { server: 'Serveur', client: 'Client' } };
const LINK = { en: 'Full changelog', fr: 'Journal complet' };
const UNRELEASED = /^(unreleased|prochaine version)$/i;
const RELEASE = /^(\d+\.\d+\.\d+[^\s]*)\s*[—–-]\s*(\d{4}-\d{2}-\d{2})$/;

function parse(markdown) {
  const releases = [];
  let release = null, section = null, open = null, area = null;
  const close = () => { if (open && section) section.items.push(open.join(' ').trim()); open = null; };
  for (const line of markdown.split(/\r?\n/)) {
    const h2 = /^##\s+(.+?)\s*$/.exec(line);
    const h3 = /^###\s+(.+?)\s*$/.exec(line);
    const h4 = /^####\s+(.+?)\s*$/.exec(line);
    if (h2) {
      close(); section = null; area = null;
      if (UNRELEASED.test(h2[1])) release = { version: null, date: null, sections: [] };
      else {
        const r = RELEASE.exec(h2[1]);
        release = r ? { version: r[1], date: r[2], sections: [] } : null;
      }
      if (release) releases.push(release);
    } else if (h3 || h4) {
      close();
      const title = (h3 || h4)[1].toLowerCase();
      if (h3 && AREAS[title]) { area = AREAS[title]; section = null; continue; }
      if (h3) area = null; // a flat "### New": a version released before the split
      const kind = KINDS[title];
      section = release && kind ? { area, kind, items: [] } : null;
      if (section) release.sections.push(section);
    } else if (/^-\s+/.test(line) && section) {
      close(); open = [line.replace(/^-\s+/, '')];
    } else if (open && /^\s+\S/.test(line)) {
      open.push(line.trim());
    } else if (!line.trim()) {
      close();
    }
  }
  close();
  return releases;
}

const markdownOf = (release, lang) => release.sections
  .map(s => '**' + HEADINGS[lang][s.kind] + '**\n' + s.items.map(i => '• ' + fragments.linked(i)).join('\n'))
  .join('\n\n');

// One message per area (Server, then Client): a single embed holds 4096 characters, and
// a long release would lose its Client half. A version from before the split is one message.
function payloads(release, lang, role) {
  const areas = [...new Set(release.sections.map(s => s.area))];
  return areas.map((area, i) => payload({ ...release, sections: release.sections.filter(s => s.area === area) },
    lang, i === 0 ? role : '', area));
}

function payload(release, lang, role, area) {
  const link = '\n\n[' + LINK[lang] + '](' + SITE_URL + ')';
  let text = markdownOf(release, lang);
  const room = 4096 - link.length - 2;
  if (text.length > room) {
    text = text.slice(0, room);
    text = text.slice(0, text.lastIndexOf('\n')) + '\n…';
  }
  const embed = {
    title: PROJECT + ' ' + release.version + (area ? ' — ' + AREA_NAMES[lang][area] : ''),
    url: SITE_URL,
    description: text + link,
    color: 0x4a90d9,
    timestamp: release.date + 'T12:00:00.000Z',
    footer: { text: 'MC-Skin-Creator/living-horizon' }
  };
  const body = { username: 'Living Horizon', allowed_mentions: { parse: [] }, embeds: [embed] };
  if (role) {
    body.content = '<@&' + role + '>';
    body.allowed_mentions.roles = [role];
  }
  return body;
}

// The ID of the role to ping, or '' when there is none or it is not an ID.
function roleOf(lang) {
  const id = (process.env['DISCORD_ROLE_' + lang.toUpperCase()] || process.env.DISCORD_ROLE || '').trim();
  if (id && !/^\d+$/.test(id)) {
    console.log('::warning::' + lang + ': the Discord role is not a role ID, announced without a ping.');
    return '';
  }
  return id;
}

const webhook = lang => process.env['DISCORD_WEBHOOK_' + lang.toUpperCase()]
  || (lang === 'en' ? process.env.DISCORD_WEBHOOK : '') || '';

async function main(argv) {
  const dry = argv.includes('--dry');
  const v = argv.indexOf('--version');
  const version = v >= 0 ? argv[v + 1] : '';
  if (!version) {
    console.error('usage: announce-discord.js --version X.Y.Z [--dry]');
    return 2;
  }
  let failed = 0;
  for (const lang of LANGS) {
    const file = path.join(ROOT, 'changelog', lang + '.md');
    const release = fs.existsSync(file) ? parse(fs.readFileSync(file, 'utf8')).find(r => r.version === version) : null;
    if (!release) {
      console.log('::notice::changelog/' + lang + '.md has no section for ' + version + ': nothing to announce in ' + lang + '.');
      continue;
    }
    const bodies = payloads(release, lang, roleOf(lang));
    if (dry) { console.log('--- ' + lang + ' ---\n' + JSON.stringify(bodies, null, 2)); continue; }
    const url = webhook(lang);
    if (!url) { console.log(lang + ': no webhook, skipped.'); continue; }
    for (const body of bodies) {
      const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
      if (res.ok) console.log(lang + ': ' + body.embeds[0].title + ' announced.');
      else { failed = 1; console.log('::error::' + lang + ': Discord answered ' + res.status + ' ' + (await res.text()).slice(0, 200)); }
    }
  }
  return failed;
}

main(process.argv.slice(2)).then(code => process.exit(code), e => { console.error(e); process.exit(1); });
