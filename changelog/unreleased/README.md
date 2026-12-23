# Entries for the next release

Each change a player notices gets a file of its own here, in every language the mod ships,
instead of a bullet written into `changelog/<code>.md`. Two pull requests then never touch the
same lines, and never conflict over the changelog.

Name the file after the change (`mac-crash.md`, or the branch's name), and write:

```
part: client
kind: fixed
refs: 512

en: Fixed the game crashing about a second after you join a world on a Mac.

fr: Correction du plantage du jeu environ une seconde après avoir rejoint un monde sur Mac.

de: Absturz des Spiels etwa eine Sekunde nach dem Betreten einer Welt auf einem Mac behoben.

es: ...
```

- `part`: `server` or `client` (*Server* / *Client* in the changelog);
- `kind`: `added`, `changed` or `fixed` (*Added*, *Changed*, *Fixed*); `compat` for what
  changes with another mod (*Compatibility*), whose bullet opens with the mod's name:
  `**Cobblemon**: Fixed distant Pokémon turning into another Pokémon.`; or `summary`, the one
  sentence under the version's title that says what the release is about (one at most per
  version: two are joined);
- `refs` (optional): the pull request or issue numbers, `512` or `512, 514`, shown after the
  bullet as `(#512)`, a link on Modrinth, CurseForge and Discord, left out in the game. Add it
  once the pull request is open;
- then one line per language of `changelog/languages.json`: `en`, `fr`, `de`, `es`, `it`,
  `pt_br`, `pl`, `tr`, `ru`, `uk`, `zh_cn`, `zh_tw`, `ja`, `ko`. Each is the bullet, without
  its leading `- ` and without a bold title, as the `changelog-writing` skill says to write
  it, every one required. A line that names no field carries the one above on.

One file is one bullet: a change with two entries has two files. The release puts them all
under the version it dates, in the order of their names, Server then Client, ends the
Client's *Fixed* list with "More bug fixes and improvements.", and deletes them; the jar's changelog screen shows them under *Unreleased* until then. See them as they
will read, in any language:

```
node .github/scripts/changelog-notes.js unreleased en
```

`node .github/scripts/changelog-check.js origin/develop` checks them, as the CI does.

A branch started before these files, with bullets written into `changelog/<code>.md`: run
`node .github/scripts/changelog-split.js` on it, fill in the languages it leaves empty, commit,
then merge `develop` and keep `develop`'s `changelog/<code>.md` where they conflict.
