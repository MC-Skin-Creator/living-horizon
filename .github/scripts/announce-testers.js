#!/usr/bin/env node
/*
 * Calls the testers on Discord to a pre-release of develop (testing.yml), in the forum
 * channel of the DISCORD_WEBHOOK_TESTERS webhook (a repository secret). Each version
 * X.Y.Z gets a post of its own, named after it: the first build of a version opens it
 * with the whole Unreleased changelog, and each later build replies in it with the
 * entries added or changed since the build before. No dependency and no AI: the messages
 * are the template .github/discord/testers.md, the changelog what the pull requests wrote.
 *
 *   node .github/scripts/announce-testers.js --version 0.21.0-dev.990 --url <release page>
 *        [--thread <post id> --since v0.21.0-dev.984] [--dry]
 *
 * A pull request labelled `testing-pr` or `testing-pr-ping` is called to the testers before
 * it merges (testing-pr.yml), in a post of its own, in the words of
 * .github/discord/testing-pr.md, with the changelog entries that pull request adds or changes
 * alone (those that differ from its base, --within):
 *
 *   node .github/scripts/announce-testers.js --version 0.22.1-pr.512.1 --url <release page>
 *        --pr 512 --title <its title> --link <its page> --base <its base> --within HEAD^1
 *        [--thread … --since …]
 *
 * --thread and --since name the post and the tag of the version's (or the pull request's)
 * previous build, when there is one. The post's id is written to $GITHUB_OUTPUT as `thread=`, for the next
 * build to find. A post deleted since, or one Discord refuses, gets a new post.
 *
 * DISCORD_ROLE_TESTERS (a repository variable) holds the ID of the role to ping; without
 * it, no ping. testing.yml hands it over only for the `testing-ping` label, testing-pr.yml for
 * `testing-pr-ping`. Without a webhook the script says so and exits cleanly.
 */
'use strict';

const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const fragments = require('./changelog-fragments');

const LIMIT = 2000;
const PROJECT = 'Living Horizon';

/** The release X.Y.Z a dev or pull request version previews: 0.21.0-dev.990, 0.21.0-pr.512.3 -> 0.21.0. */
const baseOf = version => version.replace(/^v/, '').replace(/-(dev\.\d+|pr\.\d+\.\d+)$/, '');

/** The entry files added or changed between `ref` and HEAD, or null when git cannot compare them. */
function changedSince(ref) {
  try {
    const diff = execFileSync('git', ['diff', '--name-only', '--diff-filter=AM', ref, 'HEAD', '--', 'changelog/unreleased/'],
      { encoding: 'utf8', cwd: fragments.ROOT, stdio: ['ignore', 'pipe', 'ignore'] });
    return new Set(diff.split('\n').filter(Boolean).map(f => f.replace(/^changelog\/unreleased\//, '')));
  } catch (e) {
    console.log('::warning::' + ref + ' cannot be compared with this build: its entries are not told apart.');
    return null;
  }
}

/**
 * The entries a build announces, as changelog-fragments gives them: [{ part, kind, text }].
 * Those added or changed since the build before (`since`) and since the pull request's base
 * (`within`), each when given; the whole changelog with neither.
 */
function entriesOf(since, within) {
  const { fragments: waiting, errors } = fragments.read();
  for (const e of errors) console.log('::warning::' + e);
  let kept = null;
  for (const ref of [since, within].filter(Boolean)) {
    const changed = changedSince(ref);
    if (changed) kept = kept ? new Set([...kept].filter(f => changed.has(f))) : changed;
  }
  if (kept) {
    return waiting.filter(f => kept.has(f.file))
      .map(f => ({ part: f.part, kind: f.kind, text: f.kind === fragments.SUMMARY ? f.en : fragments.bullet(f.en, f.refs) }));
  }
  const file = fragments.ROOT + '/changelog/en.md';
  const text = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
  return fragments.entries(text, 'en', waiting);
}

/**
 * The changelog as Discord messages of LIMIT characters at most, split between two
 * bullets only: "# Server" / "# Client" for the parts, "**Added**" and so on for the
 * kinds, both repeated at the top of a continuation. The summary and the closing "More bug
 * fixes and improvements" are left out: a build's message lists what it brings.
 */
function changelogMessages(entries) {
  const bullets = [];
  let part = null, kind = null;
  for (const line of fragments.linked(fragments.render(entries, 'en')).split('\n')) {
    const h3 = /^### (.+)$/.exec(line), h4 = /^#### (.+)$/.exec(line);
    if (h3) part = '# ' + h3[1];
    else if (h4) kind = '**' + h4[1] + '**';
    else if (line.startsWith('- ') && line.slice(2) !== fragments.MORE.en) {
      // One bullet always fits a message with its two headings.
      const text = line.length > LIMIT - 100 ? line.slice(0, LIMIT - 101) + '…' : line;
      bullets.push({ part, kind, text });
    }
  }
  const messages = [];
  let lines = [];
  part = kind = null;
  for (const b of bullets) {
    const add = [];
    if (b.part !== part) add.push(b.part);
    if (b.part !== part || b.kind !== kind) add.push(b.kind);
    add.push(b.text);
    if (lines.length && lines.concat(add).join('\n').length > LIMIT) {
      messages.push(lines.join('\n'));
      lines = [b.part, b.kind, b.text];
    } else {
      lines.push(...add);
    }
    part = b.part;
    kind = b.kind;
  }
  if (lines.length) messages.push(lines.join('\n'));
  return messages;
}

const TEMPLATE = path.join(fragments.ROOT, '.github', 'discord', 'testers.md');
const PR_TEMPLATE = path.join(fragments.ROOT, '.github', 'discord', 'testing-pr.md');
const SECTIONS = ['title', 'first', 'first-empty', 'next', 'next-empty'];
// {pr}, {title}, {link} and {onto} are the pull request's number, title and page, and what it
// is built on; empty for develop.
const PLACEHOLDERS = ['ping', 'version', 'base', 'url', 'since', 'pr', 'title', 'link', 'onto'];

/** The template's sections, by name: the text under each "## name", its comment left out. */
function readTemplate(text) {
  const sections = {};
  let name = null;
  for (const line of text.replace(/<!--[\s\S]*?-->/g, '').split(/\r?\n/)) {
    const heading = /^## (.+?)\s*$/.exec(line);
    if (heading) { name = heading[1]; sections[name] = []; }
    else if (name) sections[name].push(line);
  }
  for (const key of Object.keys(sections)) sections[key] = sections[key].join('\n').trim();
  const missing = SECTIONS.filter(s => !sections[s]);
  if (missing.length) throw new Error('The testers\' template has no ' + missing.join(', ') + ' section.');
  for (const [key, value] of Object.entries(sections)) {
    for (const [, word] of value.matchAll(/\{([a-z]+)\}/g)) {
      if (!PLACEHOLDERS.includes(word)) throw new Error('The template\'s ' + key + ' uses {' + word + '}, which is not one of '
        + PLACEHOLDERS.map(p => '{' + p + '}').join(', ') + '.');
    }
  }
  return sections;
}

/** A section with its placeholders filled. */
function fill(template, section, values) {
  return template[section].replace(/\{([a-z]+)\}/g, (_, word) => values[word] ?? '');
}

/** The message that calls the testers, from the template. */
function announcement(template, { version, url, role, since, changes, opening, pr }) {
  const section = (opening ? 'first' : 'next') + (changes ? '' : '-empty');
  return fill(template, section, {
    ping: role ? '<@&' + role + '>' : 'Testers', version, base: baseOf(version), url, since: since || '', ...valuesOf(pr)
  });
}

/** The pull request's placeholders: { pr, title, link, onto }, all empty for develop. */
function valuesOf(pr) {
  if (!pr) return { pr: '', title: '', link: '', onto: '' };
  const onto = pr.base === 'main' ? 'the latest release' : 'the current development version';
  return { pr: pr.number, title: pr.title, link: pr.link, onto };
}

const sleep = ms => new Promise(r => setTimeout(r, ms));

/** Posts one message through the webhook and returns Discord's answer: { ok, status, message }. */
async function post(webhook, body, thread) {
  const url = new URL(webhook);
  url.searchParams.set('wait', 'true');
  if (thread) url.searchParams.set('thread_id', thread);
  for (let attempt = 0; ; attempt++) {
    const res = await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    const text = await res.text();
    if (res.status === 429 && attempt < 5) {
      let wait = 2;
      try { wait = JSON.parse(text).retry_after || wait; } catch (e) { /* the default */ }
      await sleep(Math.ceil(wait * 1000) + 250);
      continue;
    }
    let message = null;
    try { message = JSON.parse(text); } catch (e) { /* not JSON */ }
    return { ok: res.ok, status: res.status, message, text };
  }
}

function argument(argv, name) {
  const i = argv.indexOf(name);
  return i >= 0 ? argv[i + 1] || '' : '';
}

async function main(argv) {
  const dry = argv.includes('--dry');
  const version = argument(argv, '--version').replace(/^v/, '');
  const url = argument(argv, '--url');
  let thread = argument(argv, '--thread');
  const since = thread ? argument(argv, '--since') : '';
  const number = argument(argv, '--pr');
  const pr = number ? { number, title: argument(argv, '--title'), link: argument(argv, '--link'), base: argument(argv, '--base') } : null;
  const within = argument(argv, '--within');
  if (!version || !url || (pr && !/^\d+$/.test(number))) {
    console.error('usage: announce-testers.js --version X.Y.Z-dev.N --url <release page> [--thread <id> --since <tag>]'
      + ' [--pr <number> --title <title> --link <page> --base <branch> --within <base>] [--dry]');
    return 2;
  }
  const what = pr ? 'pull request #' + pr.number : baseOf(version);
  let role = (process.env.DISCORD_ROLE_TESTERS || '').trim();
  if (role && !/^\d+$/.test(role)) {
    console.log('::warning::DISCORD_ROLE_TESTERS is not a role ID: announced without a ping.');
    role = '';
  }
  const webhook = process.env.DISCORD_WEBHOOK_TESTERS || '';
  if (!webhook && !dry) {
    console.log('::notice::No DISCORD_WEBHOOK_TESTERS secret: the testers are not called.');
    return 0;
  }

  const template = readTemplate(fs.readFileSync(pr ? PR_TEMPLATE : TEMPLATE, 'utf8'));
  const send = async (opening, entries) => {
    const changes = changelogMessages(entries);
    const first = {
      username: PROJECT,
      content: announcement(template, { version, url, role, since, changes: changes.length > 0, opening, pr }),
      allowed_mentions: role ? { parse: [], roles: [role] } : { parse: [] }
    };
    if (opening) first.thread_name = fill(template, 'title', { base: baseOf(version), version, ...valuesOf(pr) }).slice(0, 100);
    const rest = changes.map(content => ({ username: PROJECT, content, allowed_mentions: { parse: [] } }));
    if (dry) {
      console.log(JSON.stringify({ thread: opening ? '(new post)' : thread, messages: [first].concat(rest) }, null, 2));
      for (const m of [first].concat(rest)) console.log('-- ' + m.content.length + ' characters');
      return { ok: true, thread: thread || 'dry' };
    }
    const answer = await post(webhook, first, opening ? '' : thread);
    if (!answer.ok) return { ok: false, answer };
    const id = opening ? answer.message.channel_id : thread;
    for (const body of rest) {
      const more = await post(webhook, body, id);
      if (!more.ok) {
        console.log('::error::Discord answered ' + more.status + ' ' + more.text.slice(0, 200));
        return { ok: true, thread: id, partial: true };
      }
    }
    return { ok: true, thread: id };
  };

  let result = null;
  if (thread) {
    result = await send(false, entriesOf(since, within));
    if (!result.ok) {
      // Deleted, locked, or the webhook moved to another channel: a new post, from the start.
      console.log('::warning::The post of ' + what + ' refused the message (' + result.answer.status + ' '
        + result.answer.text.slice(0, 200) + '): opening a new one.');
      thread = '';
    }
  }
  if (!thread) result = await send(true, entriesOf('', within));
  if (!result.ok) {
    console.log('::error::Discord answered ' + result.answer.status + ' ' + result.answer.text.slice(0, 200));
    return 1;
  }
  console.log('Testers called in post ' + result.thread + '.');
  if (process.env.GITHUB_OUTPUT && !dry) fs.appendFileSync(process.env.GITHUB_OUTPUT, 'thread=' + result.thread + '\n');
  return result.partial ? 1 : 0;
}

module.exports = { baseOf, changelogMessages, readTemplate, announcement, fill, entriesOf, TEMPLATE, PR_TEMPLATE, LIMIT };

if (require.main === module) {
  main(process.argv.slice(2)).then(code => process.exit(code), e => { console.error(e); process.exit(1); });
}
