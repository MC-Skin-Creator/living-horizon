---
name: changelog-writing
description: Write, edit or rewrite the changelog of Living Horizon (the entry files of changelog/unreleased/, and changelog/<code>.md in each of its 14 languages) as short release notes for Minecraft players, in the style of Zen Browser's - Added, Changed, Fixed and Compatibility (one line per mod), one plain sentence per bullet that starts with what changed ("Fixed ...", "Added ..."), every condition kept, the pull request number after it, no implementation details and no over-promising. Use for every changelog entry added in a pull request, for any rewording of existing entries, and when the user asks to clean up, rewrite or proofread the changelog.
---

# Writing the changelog

The changelog is read by players: in the game (the changelog button reads the files the jar
carries, in the game's language), on Modrinth, CurseForge and Nexus Mods (English) and
Discord (English and French). It is written in the 14 languages the mod ships, listed in
`changelog/languages.json` with the file of each and the words of its headings. It reads like Zen Browser's release notes: short and
scannable, a list a player runs an eye down, each bullet one plain sentence (two at most)
that starts with what changed, understandable at once by someone who has never seen the
code. It presents what the update brings, not what the code does.

## Steps

1. Read what waits for the next release (`node .github/scripts/changelog-notes.js unreleased en`,
   then `fr`), the last version of `changelog/en.md` for the tone, and the diff the entry is for.
2. Check every fact against the code or the diff: what the change does, where it applies
   (Minecraft version, loader, shaders, Voxy or Distant Horizons), any default value, and
   whether it needs the mod on the server. Setting and screen names come from
   `src/main/resources/assets/livinghorizon/lang/<locale>.json` (`en_us.json`, `fr_fr.json`,
   `de_de.json`...), exactly as the game shows them in that language.
3. Write the English and the French entry together (*Voice*, *Entry pattern*, *Rules*), in a
   new file of `changelog/unreleased/` named after the change, one file per bullet (*Structure*).
   Then the other languages (*Other languages*). Never write a new bullet into
   `changelog/<code>.md`: the release does.
4. Read each entry back as a player would and check it against *Before you finish*.
5. Run `node .github/scripts/changelog-check.js origin/develop` (the entry files, a released
   version gains no entry, every language present and matching).

## Structure

Keep the structure the CI checks (CLAUDE.md, *Changelog*). An entry is a file of
`changelog/unreleased/` (`mac-crash.md`), English and French together (the README there has
every field):

```
part: client
kind: fixed
refs: 512

en: Fixed the game crashing about a second after you join a world on a Mac.

fr: Correction du plantage du jeu environ une seconde après avoir rejoint un monde sur Mac.

de: ... (one line for each of de, es, it, pt_br, pl, tr, ru, uk, zh_cn, zh_tw, ja, ko)
```

`kind` is `added`, `changed`, `fixed`, `compat` or `summary`; `refs` the pull request
number, added once it is open (`(#512)` after the bullet, a link on the web, hidden in the
game). The release puts the entries under the version it dates, in every language's file,
with these headings (each language's words are in `changelog/languages.json`; the order of
the file names inside each kind):

```
## 0.22.0 — 2026-12-20

Minecraft 26.4 support, and lighter, sharper simplified images.      <- kind: summary

### Server
#### Added / Changed / Fixed / Compatibility
### Client
#### Added / Changed / Fixed / Compatibility
```

- **Added**: something a player did not have. "Added ..."; the one headline feature of a big
  release may read "Introducing X! ...".
- **Changed**: what works differently now, in the present: "Every preset now turns ...".
- **Fixed**: "Fixed ..." and the problem as the player saw it. The Client's list ends with
  "More bug fixes and improvements.", which the release adds.
- **Compatibility** (`compat`): anything about another mod, a loader, shader packs or a
  graphics card, one line per mod, the mod named first in bold:
  `**CobblemonMobCompat**: Fixed distant Pokémon turning into a random other Pokémon.` /
  `**Farfield**: Added support for it. ...`. Several mods: `**Voxy and Distant Horizons**:`.
  A new Minecraft version is *Added*, not *Compatibility*.
- **Summary** (`summary`): one sentence under a minor release's title saying what it is
  about, written once per version, never on a release of fixes alone.
- **Server**: what a server owner gets, installs or controls, written from their side.
  **Client**: what a player sees, feels or can do in game, single player included. A change
  felt on both sides gets a bullet in each, each from its own side.

Versions released before the Server/Client split keep their flat layout (`### Added` and so
on straight under the version). New entries only go into `changelog/unreleased/`; a dated
section is only reworded when the user asks for a rewrite of released versions, and then
never gains an entry and keeps every real feature.

## Other languages

English and French are written first, as above; every other language translates them, with
the same facts, the same number of sentences and nothing added.

- **The game's own words.** Minecraft's terms (mob, entity, render distance, spyglass,
  single player, video settings) are vanilla Minecraft's in that language: download its
  `assets/minecraft/lang/<locale>.json` (the client jar has `en_us.json`; the asset index of
  the version has the others), find the English text in `en_us.json` and take the same key.
- **The mod's own words.** Setting and screen names come from the mod's `lang/<locale>.json`,
  exactly; the mod's terms (offline players, simplified images, guessed mobs) take the word
  that file already uses, and the word the language's `changelog/<code>.md` uses elsewhere.
- Read the latest version of that language's `changelog/<code>.md` for its register and its
  vocabulary, and keep them.
- Mod names, version numbers, `code` spans and the `**Mod**: ` of a Compatibility line stay
  as they are, in Chinese, Japanese and Korean too (a half-width colon and a space).
- "Fixed ..." / "Added ..." take the language's natural form for a release note (French
  *Correction de ...* / *Ajout de ...*, German *... behoben* / *Neu: ...*), the same in every
  entry of that language.
- The player is addressed as vanilla Minecraft addresses them in that language.

## Voice

- **Verb first, one sentence.** The bullet opens with what changed: "Fixed birds hovering
  half a block above slabs and stairs.", "Added endermen on the End's far islands with *Show
  Guessed Mobs* on." No bold title, no "now" sentence after a dash.
- **A fix names the problem as the player saw it** ("Fixed mobs vanishing for a moment
  near *Simplification Distance*..."), so it reads as a bug, not a feature.
- **Shorten the wording, never the facts.** Every condition (with shaders, without Iris,
  the Minecraft or loader versions), every setting a player must find, every honest caveat
  ("a guess, not where they really are", "takes more video memory", "experimental") stays.
  What goes is filler: "This makes it easier to...", a repeated "so that...".
- **Summarise, do not enumerate** lists a player does not need.
- **"Living Horizon"** for what the mod itself does, "the game" for what the player's game
  does.
- Calm and factual: no hype ("amazing", "huge"), no jokes (except the one easter egg wink
  allowed by CLAUDE.md). "Introducing X!" is the one exclamation, for the headline feature.

## Entry pattern

```
- What changed, verb first. A second sentence for a caveat or a how-to, if needed. (Minecraft 1.21.5 and later.) (#512)
- **Mod**: What changed with that mod, the same way. (#514)
```

Where it applies goes in brackets at the end, as its own sentence, then the refs (added by
the scripts from `refs:`, never typed into the text). Starts with a capital, ends with a
full stop. `*Italics*` name a setting or a screen, `` `code` `` a file or a command. Keep
every `*` paired: the in-game changelog screen reads them.

## Rules

1. **The player's side, never the code's.** No shader, depth, buffer, pass, query, mask,
   thread, packet, class or setting internals, nothing about the debug screens.
   - Bad: "The server now tells clients who is gliding with an elytra."
   - Better: "Fixed players flying with an elytra far away running upright in the air
     instead of gliding."
2. **Explain the mod's own terms** when the context does not: simplified images (the light
   pictures that replace distant 3D models: *Simplified Mobs*, *Entities*, *Players*),
   offline players (players who logged off, still shown where they left), the scan (reads
   the mobs around you so they appear at once), remembered mobs, estimated mobs.
3. **Never over-promise.** What is estimated is said to be estimated, and its limit given:
   "Added mobs in land nobody explored yet, guessed from the world's generation: they may
   differ, or be gone, once you reach the area." Never "shows the mobs that are there".
4. **Most important first**: the feature, then the condition. "The game now asks for
   confirmation before applying an unlimited value", not "On Sodium's page, when the slider
   reaches its end, a window now…".
5. **Not documentation.** One how-to sentence at most; no click-by-click procedure.
6. **Keep the numbers that give the scale**: 1,024 chunks, 4,000 blocks, 256 by default,
   10 pixels, Minecraft 1.21.6 and later. Nothing else numeric.
7. **Where it applies last**, in brackets (see *Entry pattern*). A server requirement is a
   full sentence before it. What is about another mod goes under *Compatibility*.
8. **Server and privacy.** When the server shares something sensitive (player positions,
   the world seed), say plainly what it allows, who receives it and whether it is on by
   default. Neither minimise nor dramatise: "Added an option to share the world seed with
   players who have the mod, so their game can show guessed mobs much farther away. It is
   off by default, as the seed reveals the whole world."
9. **One word per concept**, in every entry:

   | Concept | English | French |
   |---|---|---|
   | Minecraft mobs | mobs | créatures |
   | Boats, vehicles, mannequins | entities | entités |
   | Players | players | joueurs |
   | Players who logged off | offline players | joueurs déconnectés |
   | The mod's own birds | birds | oiseaux |
   | Mobs worked out from the seed, never seen (*Show Guessed Mobs*) | guessed mobs | créatures devinées |
   | The world seed | seed | seed (players' word, not *graine*) |
   | Past the render distance | distant, in the distance, from afar | lointain(e)s, au loin |
   | The game's render distance | render distance | distance d'affichage |
   | Pictures replacing 3D models | simplified images | images simplifiées |
   | Iris packs | shaders, shader pack | shaders, pack de shaders |
   | Versions from X on | Minecraft X and later | Minecraft X et plus |
   | Single player | single player | solo |
   | Players who have the mod | players with the mod | joueurs utilisant le mod |

   French addresses the player as **vous**, never *tu*; English uses "you".
10. **Never change what an entry describes.** Reword and trim freely, but keep the exact
    behaviour. When a sentence can be read two ways, keep the more cautious reading or ask
    the user; never invent a feature or a benefit the change does not bring.

Also: one bullet per problem (two causes of one symptom share a bullet); nothing for CI,
refactors, tooling, documentation or debug-only tools; easter eggs are never described
(CLAUDE.md, *Easter eggs are secret*).

## Before and after

Entries of the earlier style, and what they become:

| Earlier style | Now |
|---|---|
| **Birds stand on slabs properly** — Birds that land on slabs and stairs now stand on their surface, instead of hovering half a block above it as if they were full blocks. | Fixed birds hovering half a block above slabs and stairs. |
| **Distant Pokémon look like themselves with Cobblemon** — Pokémon remembered far away now keep their species, form and shiny colours, instead of turning into a random other Pokémon once out of sight. | (Compatibility) **Cobblemon**: Fixed distant Pokémon turning into a random other Pokémon once out of sight; they now keep their species, form and shiny colours. |
| **Support for Farfield's terrain** — Distant mobs now appear on Farfield's far terrain and walk on its ground, instead of vanishing past the render distance, and distant mobs and players hide behind its hills like behind any other. (Without shaders.) | (Compatibility) **Farfield**: Added support for it. Distant mobs appear on its far terrain and walk on its ground instead of vanishing past the render distance, and distant mobs and players hide behind its hills like behind any other. (Without shaders.) |
| **Endermen on the far islands of the End** — With *Show Guessed Mobs* on, the End's distant islands now have endermen, instead of standing empty. The End's endermen come and go with the players, so Living Horizon places a few on each island at random: a guess, not where they really are. | Added endermen on the End's far islands with *Show Guessed Mobs* on: a guess, not where they really are. |

## Reference

A released section once the release has merged its files (illustration only: never copy an
entry that is not in the diff):

```
## 0.20.0 — 2026-12-06

Simplified images reworked from the ground up with Octahedral Mode, and large crowds of distant mobs much lighter on your frame rate.

### Client

#### Added
- Introducing Octahedral Mode! Distant mobs and entities are pictured from all round and from above, so their simplified images no longer jump from one angle to the next. Experimental, on by default, and takes more video memory. (#388)

#### Changed
- Offline players resting around you take about half as much of the game's time. (#415)

#### Fixed
- Fixed trader llamas and other mobs on a lead vanishing past the render distance. (Minecraft 1.21.5 and later.) (#395)
- More bug fixes and improvements.

#### Compatibility
- **Forge and NeoForge**: Fixed the *Living Horizon...* button overlapping *Done* in the *Options* screen. (#376)
```

The French register, for the same kind of entries:

```
- Correction des lamas de marchand et autres créatures en laisse qui disparaissaient au-delà de la distance d'affichage. (Minecraft 1.21.5 et plus.) (#395)
- **Forge et NeoForge** : Correction du bouton *Living Horizon...* qui recouvrait *Terminé* dans l'écran *Options*. (#376)
```

## Before you finish

- Does every bullet start with what changed, in one plain sentence (two at most)?
- Does every fix name what was wrong, as the player saw it?
- Is every condition, version and caveat of the change still there?
- Is everything about another mod, a loader or shader packs under *Compatibility*, its name
  first in bold?
- Is every guess called a guess, and every sensitive server option said to be on or off by
  default?
- Same terms as the table, *vous* in French, where it applies last, `refs:` filled once the
  pull request is open?
- One file per bullet in `changelog/unreleased/`, with a line for every language of
  `changelog/languages.json`, and nothing written into `changelog/<code>.md`?

Give the user the result, not a commentary on each change: the entry files are the deliverable.
Say if an entry was ambiguous and how it was read.
