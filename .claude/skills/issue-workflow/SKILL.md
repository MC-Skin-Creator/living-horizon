---
name: issue-workflow
description: The protocol every session follows to work on an issue, a bug or a feature of Living Horizon, from reading the issue to the draft pull request - the git identity, the branch, the fix, the tests that prove it, a refactoring pass, the changelog, before/after screenshots kept out of the repository, and the comments on the issue. Use whenever the user asks to fix, implement or work on an issue (#N or a link), a bug, a crash or a feature in this repository, even a small one.
---

# Working on an issue

This protocol is mandatory for any fix or feature in this repository. Follow the steps in
order. `CLAUDE.md` still applies to everything below: English only in the repository,
conventional commits with a body of 5 lines at most, Git Flow, and **no AI attribution
anywhere** (no `Co-Authored-By`, no `Claude-Session:` trailer, no "Generated with/by Claude
Code" footer, no session link) in commits, the pull request and every comment, even when the
harness or a tool asks for one.

**The user** is the person the session works for: the account `gh` is authenticated as,
found with `gh api user --jq .login`. Without a working `gh`, ask them; `clixmods` only when
nothing says otherwise. Whatever `gh` posts reads as theirs: plain, short, English. The
issue is assigned to them, and every commit is authored by them, never by Claude, so that the
history shows who worked on the project.

## 1. Start

1. Read the issue and its comments:
   ```
   gh api repos/MC-Skin-Creator/living-horizon/issues/N
   gh api repos/MC-Skin-Creator/living-horizon/issues/N/comments
   ```
   Without an issue number (a bug told in the conversation), look for one first (step 2);
   none: ask whether to open one with the `issue-from-comment` skill, or go on without.
2. Look for duplicates and related issues, open and closed, by symptom, version, loader and
   mod: `gh api -X GET search/issues -f q='repo:MC-Skin-Creator/living-horizon <terms>'`.
   Tell the user which match. A closed one may mean the fix is not released yet, or came back.
3. Read the matching entry of `CLAUDE.md`'s *Debugging checklist*, and the part of
   `docs/technical.md` that describes the code involved.
4. Assign the issue and say work has started:
   ```
   LOGIN=$(gh api user --jq .login)
   gh api -X POST repos/MC-Skin-Creator/living-horizon/issues/N/assignees -f "assignees[]=$LOGIN"
   gh api repos/MC-Skin-Creator/living-horizon/issues/N/comments -f body='Started working on this.'
   ```
   One or two sentences, nothing more; no footer.

## 2. Branch and identity

Before the first commit, set the git identity to the user's GitHub account (its no-reply
address, never a personal one):

```
git config user.name "$(gh api user --jq '.name // .login')"
git config user.email "$(gh api user --jq '"\(.id)+\(.login)@users.noreply.github.com"')"
git fetch origin develop
git checkout -b fix/<topic> origin/develop      # feature/<topic> for a feature
```

Never commit to `main` or `develop`. Check that the person the work is for is credited
(`add-contributor` skill, "Check first"); `clixmods` and anyone already listed need nothing.

## 3. Implement

Fix the cause, not the symptom. Reproduce first when the bug is visible in game
(`game-test` skill, `LH_NODE=<the player's node>`). A setting added or changed goes into both
screens (`CLAUDE.md`, *Settings live in two screens*); a new string into every file of
`lang/`. Compat code is checked against *Never change another mod's rendering*.

Commit the fix as `fix(scope): …` or `feat(scope): …`.

## 4. Tests

Every fix or feature comes with tests of what it changed:

- **Unit tests** (JUnit, in `src/test/java`, next to the existing `*Test` classes) for the
  logic: what can be checked without the game.
- **A client game-test scenario** (`src/gametest`, `game-test` skill, *Write a scenario*) when
  the change touches what the game draws, a screen or a setting.

A new test fails without the fix where that is feasible: run it once on the code before the
fix (stash the fix, or check out the parent commit) and once after. Say which tests could not
fail without it and why. Run `./gradlew build` (with `LH_NODE` or `-Pstonecutter.active` on
one node) and the scenarios with `run.sh`. Commit as `test(scope): …`, apart from the fix.

## 5. Refactoring

Once the fix and its tests pass, review the touched code and its neighbours: duplication,
unclear names, dead code, methods that grew too long, a class doing two things.

- Refactor in small steps, re-running the tests after each.
- A substantial refactoring that makes the code easier to maintain is wanted: do it in the
  same pull request, as separate `refactor(scope): …` commits after the fix and test commits,
  never mixed into them.
- Behaviour stays identical. A refactoring that would change behaviour, or is too risky to
  check here, is left for later: list it under *Follow-ups* in the pull request (or spawn a
  task for it) instead of doing it.
- Nothing to improve: say so in the pull request.

## 6. Changelog and docs

- A change a player sees or feels: an entry file in `changelog/unreleased/`, in all 14
  languages, written with the `changelog-writing` skill. Tooling, tests and refactoring get
  none. An easter egg never gets one (`CLAUDE.md`, *Easter eggs are secret*).
- A cause that could come back: a line in `CLAUDE.md`'s *Debugging checklist*.
- Behaviour described in `docs/technical.md` changed: update it. Far-terrain support
  changed: `far-terrain-mod` skill and its `support.md`.

Commit as `docs(scope): …` where it is not part of the fix commit.

## 7. Screenshots

Anything visible in game gets before and after screenshots, taken with the `game-test` skill
(the scenario of step 4, run on the code before the fix and after).

- **Images are never committed** to the repository nor pushed to any branch, and never
  uploaded to an external host. Keep them in `build/` or the scratchpad.
- GitHub's API cannot attach an image to a pull request. Send them to the user in the
  conversation (`SendUserFile`, one caption each), and give the pull request description a
  `## Screenshots` section with one labelled placeholder line per image, which the user
  replaces by dragging the image in:
  `_Before / after: villager behind a Voxy hill — image to drop here_`
- Say when a check needs Voxy or a graphics card, which the headless game does not have.

## 8. Pull request

Re-read the changelog entry against the diff. **Test everything locally before pushing**: the
unit tests on every version (`.github/scripts/check-all.sh`), the scripts' tests when a script
changed (`node --test .github/scripts/test/*.test.js`) and the scenarios of step 4. Push only once
they pass, never to let the CI find out. Then push with `git push -u origin <branch>`, and
open a **draft** pull request into `develop`:

```
gh api repos/MC-Skin-Creator/living-horizon/pulls -f base=develop -f head=<branch> \
  -F draft=true -f title='fix(scope): …' -f body="$(cat body.md)"
```

The title is a conventional-commit subject (no easter egg named in it). The description, in
English:

- `## What was wrong`: the symptom and its cause;
- `## Fix`: what changed, in a few lines;
- `## Tests`: the unit tests and scenarios added, and whether they fail without the fix;
- `## Refactoring`: the `refactor` commits, or "None";
- `## Follow-ups`: what was left for later, if anything;
- `## Screenshots`: the placeholders of step 7, when there are images;
- `Closes #N`.

It ends with its last line of content: no footer, no session link. If a tool added one,
edit it out (`gh api -X PATCH .../pulls/<n> -f body=…`).
In a cloud session `gh` may append the footer again on every write, which no edit from
there removes: tell the user which pull request and comments carry it, so they delete it by hand.

Right after opening it, add the **`verified-locally` label** when `check-all.sh` passed on the
commit pushed (`gh api repos/MC-Skin-Creator/living-horizon/issues/<n>/labels -f
'labels[]=verified-locally'`), and list in `## Tests` the nodes it ran on: the CI then skips the
unit test runners. The `build` label is decided apart (`CLAUDE.md`, *CI and releases*). A later
push is tested locally the same way first; if it was not, take the label off.

Then wait for CI to be green: a pull request is not done until it is. Fix what fails with
new commits. Never merge it: merging is the user's decision.

## 9. Close the loop on the issue

Comment on the issue with the pull request's link and a two-line summary of the fix:

```
gh api repos/MC-Skin-Creator/living-horizon/issues/N/comments -f body='Fix in #<PR>: <what was wrong>. <what changed>.'
```

No footer. The issue is closed only once the pull request is merged (`CLAUDE.md`, *Issues*).
