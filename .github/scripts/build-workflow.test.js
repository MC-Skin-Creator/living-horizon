'use strict';
// node --test .github/scripts/build-workflow.test.js
//
// Which pull request events build.yml runs on, and which cancel the run in progress: its
// conditions are read from the file and worked out here, event by event.

const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');

const WORKFLOW = fs.readFileSync(path.join(__dirname, '..', 'workflows', 'build.yml'), 'utf8');

/** The folded text under the line `key`: every line indented deeper than it. */
function folded(key) {
  const lines = WORKFLOW.split('\n');
  const start = lines.findIndex(l => l.trim() === key);
  assert.ok(start >= 0, key + ' is in build.yml');
  const indent = l => l.length - l.trimStart().length;
  const text = [];
  for (let i = start + 1; indent(lines[i]) > indent(lines[start]); i++) text.push(lines[i].trim());
  return text.join(' ');
}

const RUNS = folded('if: &runs >-');
const GROUP = folded('group: >-').replace(/^\$\{\{|\}\}$/g, '').trim();

/** A GitHub expression, worked out in JavaScript: the few functions and operators used here. */
function evaluate(expression, github) {
  const js = expression.replace(/github\.event\.pull_request\.labels\.\*\.name/g, 'labels')
    .replace(/ == /g, ' === ').replace(/ != /g, ' !== ');
  const contains = (list, item) => list.includes(item);
  const startsWith = (text, start) => String(text ?? '').startsWith(start);
  const format = (text, ...values) => text.replace(/\{(\d)\}/g, (_, i) => values[i]);
  return new Function('github', 'labels', 'contains', 'startsWith', 'format', 'fromJSON', 'return ' + js)(
    github, github.event.pull_request.labels, contains, startsWith, format, JSON.parse);
}

/** What an event does: whether the jobs run, and whether it cancels the run in progress. */
function outcome(action, { base = 'main', label = '', labels = [], state = 'open', merged = false, rebased = false, head = 'hotfix/x' } = {}) {
  const github = {
    workflow: 'build', ref: 'refs/pull/512/merge', run_id: '1', base_ref: base, head_ref: head,
    event: { action, label: { name: label }, changes: { base: rebased ? {} : null }, pull_request: { labels, state, merged } }
  };
  const group = evaluate(GROUP, github);
  assert.match(group, /^build-(refs\/pull\/512\/merge|idle-1)$/);
  return { runs: Boolean(evaluate(RUNS, github)), cancels: !group.includes('idle') };
}

const RUN = { runs: true, cancels: true };
const NOTHING = { runs: false, cancels: false };

test('a push, an opening and a new base run, whatever the base', () => {
  for (const base of ['main', 'develop']) {
    for (const action of ['opened', 'synchronize', 'reopened']) assert.deepStrictEqual(outcome(action, { base }), RUN);
    assert.deepStrictEqual(outcome('edited', { base, rebased: true }), RUN);
    assert.deepStrictEqual(outcome('edited', { base }), NOTHING);
  }
});

test('a close runs nothing, and cancels only for a merged working branch', () => {
  assert.deepStrictEqual(outcome('closed', { merged: true }), { runs: false, cancels: true });
  assert.deepStrictEqual(outcome('closed', { merged: true, head: 'develop' }), NOTHING);
  assert.deepStrictEqual(outcome('closed'), NOTHING);
});

test('into develop, every label of the list runs, added or removed', () => {
  for (const label of ['build', 'testing', 'testing-ping', 'testing-pr', 'testing-pr-ping']) {
    assert.deepStrictEqual(outcome('labeled', { base: 'develop', label, labels: [label] }), RUN);
    assert.deepStrictEqual(outcome('unlabeled', { base: 'develop', label }), RUN);
  }
  assert.deepStrictEqual(outcome('labeled', { base: 'develop', label: 'bug', labels: ['bug', 'testing-pr'] }), NOTHING);
});

test('into main without a testing-pr label, only adding build runs', () => {
  assert.deepStrictEqual(outcome('labeled', { label: 'build', labels: ['build'] }), RUN);
  assert.deepStrictEqual(outcome('unlabeled', { label: 'build' }), NOTHING);
  for (const label of ['testing', 'testing-ping', 'bug']) {
    assert.deepStrictEqual(outcome('labeled', { label, labels: [label] }), NOTHING);
    assert.deepStrictEqual(outcome('unlabeled', { label }), NOTHING);
  }
});

test('into main, a testing-pr label runs when added, and when the last one goes', () => {
  for (const label of ['testing-pr', 'testing-pr-ping']) {
    assert.deepStrictEqual(outcome('labeled', { label, labels: [label] }), RUN);
    assert.deepStrictEqual(outcome('unlabeled', { label }), RUN);
    assert.deepStrictEqual(outcome('unlabeled', { label, state: 'closed' }), NOTHING);
    assert.deepStrictEqual(outcome('labeled', { label, labels: [label], state: 'closed' }), NOTHING);
  }
});

test('into main, dropping the ping calls nobody again and cancels nothing', () => {
  const both = ['testing-pr', 'testing-pr-ping'];
  assert.deepStrictEqual(outcome('labeled', { label: 'testing-pr', labels: both }), NOTHING);
  assert.deepStrictEqual(outcome('unlabeled', { label: 'testing-pr-ping', labels: ['testing-pr'] }), NOTHING);
  assert.deepStrictEqual(outcome('unlabeled', { label: 'testing-pr', labels: ['testing-pr-ping'] }), NOTHING);
  assert.deepStrictEqual(outcome('labeled', { label: 'testing-pr-ping', labels: both }), RUN, 'asking for the ping calls');
});

test("into main, build beside a testing-pr label leaves the testers' run alone", () => {
  for (const label of ['testing-pr', 'testing-pr-ping']) {
    assert.deepStrictEqual(outcome('labeled', { label: 'build', labels: ['build', label] }), NOTHING);
    assert.deepStrictEqual(outcome('labeled', { label, labels: ['build', label] }), RUN);
  }
});

test("a testers' build leaves no marker for the release", () => {
  const prebuilt = WORKFLOW.slice(WORKFLOW.indexOf('\n  prebuilt:'), WORKFLOW.indexOf('\n  testing-pr:'));
  assert.match(prebuilt, /\n    if: .*needs\.version\.outputs\.pr != 'true'/);
});
