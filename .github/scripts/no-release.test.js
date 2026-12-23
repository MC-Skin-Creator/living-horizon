'use strict';
// node --test .github/scripts/no-release.test.js

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

const SCRIPT = path.join(__dirname, 'no-release.sh');

// The script's answer for commit "abc", with a `gh` that runs the given shell line.
function run(line) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'no-release-'));
  try {
    fs.writeFileSync(path.join(dir, 'gh'), '#!/bin/sh\n' + line + '\n', { mode: 0o755 });
    return execFileSync('bash', [SCRIPT, 'abc'], {
      stdio: 'pipe', env: { ...process.env, GITHUB_REPOSITORY: 'x/y', PATH: dir + path.delimiter + process.env.PATH }
    }).toString().trim();
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
}

const pull = (number, labels, sha = 'abc', merged = '2026-01-01T00:00:00Z') =>
  ({ number, merged_at: merged, merge_commit_sha: sha, labels: labels.map(name => ({ name })) });
const answer = (...pulls) => run("cat <<'JSON'\n" + JSON.stringify(pulls) + '\nJSON');

test('the merged pull request with the label is found', () => {
  assert.strictEqual(answer(pull(511, []), pull(512, ['build', 'no-release'])), '512');
});

test('without the label, or on another pull request, the push releases', () => {
  assert.strictEqual(answer(pull(512, ['build'])), '');
  assert.strictEqual(answer(pull(512, []), pull(513, ['no-release'], 'def')), '');
  assert.strictEqual(answer(pull(512, ['no-release'], 'abc', null)), '', 'closed without merging');
  assert.strictEqual(answer(), '');
});

test('a request that fails is never read as a release', () => {
  assert.throws(() => run('echo "HTTP 502" >&2; exit 1'));
});
