# Store listing: Modrinth, CurseForge and Nexus Mods

Everything to fill in on the three platforms, field by field. Not shipped in the jar, and a
change here does not trigger a release (`**.md` is ignored by `release.yml`).

Do first: **make the GitHub repository public.** It is private today, and a project
with a source link that leads nowhere will be refused or distrusted.

## One project

**Living Horizon** (the mod): the jar, on the clients and, to share the positions, on the
server. There is no data pack any more: a data pack project published before is to be
archived, with a note that the mod on the server replaces it.

## Modrinth: the mod

Create > Project > **Mod**.

| Field | Value |
|---|---|
| Name | `Living Horizon` |
| URL (slug) | `living-horizon` |
| Summary (256 max) | `Unlimited mob render distance: all mobs rendered beyond your simulation distance, in an optimized way, also on the blocks rendered by Voxy and Distant Horizons. Players too, at any distance, if the server has the mod.` |
| Visibility | Public once ready (draft until the first version is approved) |
| Categories (pick up to 3 featured) | `Decoration`, `Mobs`, `Utility` |
| Client side | **Required** |
| Server side | **Optional** (shares the players and the mobs) |
| Description | the Modrinth block below |
| License | **Custom license**, link to the `LICENSE` file of the repository (Living Horizon License) |
| Issue tracker | `https://github.com/MC-Skin-Creator/living-horizon/issues` |
| Source code | `https://github.com/MC-Skin-Creator/living-horizon` |
| Discord | `https://discord.gg/THSV9dexNj` |
| Wiki | empty until it exists |
| Donation | your link (Ko-fi, GitHub Sponsors, Patreon, PayPal), labelled as support for you |
| Icon | `src/main/resources/assets/livinghorizon/icon.png` (512x512) |
| Gallery | the five shots below; first one featured |

Versions: one per jar, that is one per game version and loader (Fabric, Quilt, NeoForge,
Forge; the tables of `stonecutter.properties.toml`). The release workflow uploads them all
once `MODRINTH_TOKEN` and `MODRINTH_ID` exist; create the project by hand first, to have
the id. What each version gets:

| Field | Value |
|---|---|
| Version title | `Living Horizon 0.1.0 (1.21.11)` on Fabric, `(Quilt 1.21.11)`, `(NeoForge 1.21.11)`, `(Forge 1.21.11)` on the others |
| Release channel | **Beta** below 1.0.0, for every target (`mod.release_type` in a table overrides it) |
| Loaders | the jar's own: Fabric, Quilt, NeoForge or Forge |
| Game versions | the `mod.mc_releases` of its table (1.20 to 1.21.11, 26.1 to 26.4.1) |
| Dependencies | Fabric and Quilt: Fabric API **Required**, Voxy **Optional**. NeoForge: Ecstatic **Optional**. Every loader: Distant Horizons **Optional** |
| Changelog | a link to the GitHub release |

## CurseForge: the mod

Create > Project > Class **Mods** (Minecraft).

| Field | Value |
|---|---|
| Project name | `Living Horizon` |
| Slug | `living-horizon` |
| Summary (200 to stay safe) | `Unlimited mob render distance. Mobs and players rendered beyond your simulation distance, in an optimized way, also on the blocks rendered by Voxy and Distant Horizons.` |
| Main category | **Cosmetic** |
| Additional categories | **Mobs**, **Utility & QoL** |
| License | **Custom** (Living Horizon License), link to the `LICENSE` file |
| Description | the CurseForge block below |
| Logo | `src/main/resources/assets/livinghorizon/icon.png` (512x512) |
| Links | Source and Issues as above; Donation: your link |
| Allow others to distribute | leave **allowed**: the license allows the unchanged jar in modpacks, with credit |
| Environment | **Client** and **Server** (the server side is optional) |

Files: one per jar, uploaded by the release workflow once `CURSEFORGE_TOKEN` and
`CURSEFORGE_ID` exist, with the same title, release type, loader and game versions as on
Modrinth, plus **Client** and the Java version (17 up to 1.20.4, 21 up to 1.21.11, 25 for
26.x). Relations: Fabric API required on Fabric and Quilt; Voxy and Distant Horizons
optional, where they have a CurseForge page, and Lodistance and Ecstatic (NeoForge) optional.

CurseForge reviews a new project before it goes public; it takes from hours to days.

## Nexus Mods: the mod

The API cannot create a page: create it by hand, once, under the game **Minecraft** (domain
`minecraft`; Nexus has no separate Java or Bedrock game). The page is
`https://www.nexusmods.com/minecraft/mods/1376`, so the repository variable `NEXUSMODS_ID` is
`1376`, beside the `NEXUSMODS_TOKEN` secret (an API key from the account's settings).

| Field | Value |
|---|---|
| Name | `Living Horizon` |
| Category | **Miscellaneous** (no category fits a client-side visual mod better) |
| Summary | the CurseForge one |
| Description | the Nexus Mods block below |
| Requirements | Fabric API (off-site link to Modrinth), noted "Fabric and Quilt only"; Voxy, Distant Horizons, Lodistance, Ecstatic and Mod Menu as optional, in the description |
| Permissions | the Living Horizon License: no modified upload, no asset reuse, redistribution of the unchanged jar with credit, link to `LICENSE` |
| AI content | Nexus asks every page to declare generative AI use: tick it and say what for |
| Images | a banner of about 1400x400 and the gallery below, in 16:9 |

Files: none by hand. The release workflow creates one file per jar, named after its target
(`Living Horizon (Fabric 1.21.11)`, `(NeoForge 26.2.x)`, ...), with the loader and game
versions in its description, then adds a version to that same file on every release and
archives the previous one. The page's changelog gets the release notes once per release.
Renaming a file on Nexus makes the next release create a new one beside it.

## Description of the mod

The same text three times, in the format each platform takes: a change goes into the three
blocks. It is written with the `player-writing` skill of the website
([living-horizon-website](https://github.com/MC-Skin-Creator/living-horizon-website),
`.claude/skills/player-writing/`), and takes its sentences from the website's English texts.

The clips are the website's (`public/media/` there, listed in its README), from
`https://livinghorizon.app/media/`, but on Modrinth. Never from `github.io`: the old `github.io` address redirects there through plain
`http`, which a browser may block.

| Platform | Clips | Why |
|---|---|---|
| Modrinth | `<clip>-animated.avif`, from `raw.githubusercontent.com` | It shows pictures of other sites through a proxy, which refuses AVIF; it loads those of GitHub directly. Never rename or move a clip in the website's repository: the page would lose it |
| CurseForge | `<clip>-animated.avif` | The lightest and sharpest; its editor drops videos and `<details>` |
| Nexus Mods | `<clip>.gif` | The safest in BBCode |

### Modrinth

Markdown, pasted as it is.

```markdown
<iframe width="560" height="315" src="https://www.youtube-nocookie.com/embed/3ChD5P7Aj0E" allowfullscreen></iframe>

**Unlimited mob render distance.**

All mobs and all players can now be rendered at any distance, in an optimized way, beyond your render and simulation distance. Works with **Voxy** and **Distant Horizons**, including on the blocks they render.

**This is not extra simulation.** Distant mobs are copies of the real mobs: no AI, simple animations, and simplified images far away.

> **The mod is in beta: expect bugs.** I mainly play on 1.21.11 with Voxy, and I have not tested every loader and game version. Found a bug? Tell me on the [issues](https://github.com/MC-Skin-Creator/living-horizon/issues) page or on the [Discord](https://discord.gg/THSV9dexNj).

More pictures, before and after, on [livinghorizon.app](https://livinghorizon.app).

## Distant mobs

![A village and its villagers, 1,500 blocks away.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/village-1500-blocks-animated.avif)

- All mobs are rendered beyond your simulation distance, other mods' mobs included. It is unlimited: how far you can go depends on how powerful your computer is.
- Distant mobs are fake mobs: copies of the real ones, not simulated. Each shows where your game or the server last simulated or loaded the real mob, which takes its place when you come near.
- Chunks nobody has explored have mobs too, guessed from the seed. They may differ, or be gone, once you get there.
- **Only visual**: mob farms, spawning and the mob cap do not change.

*In single player and on any server.*

## Distant players

![Your friends rendered at any distance, if the server has the mod too.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/distant-players-animated.avif)

- Players are rendered at any distance.
- The server owner chooses what is shared: how far, with teammates only, and which players and dimensions stay hidden.
- Players in spectator mode and invisible players are never shared.

*On LAN, and on servers with the mod.*

## Offline players

![Players who logged off stay where they left.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/offline-players-animated.avif)

- Players who log off stay in your world and wander around until the real player comes back.
- They have all kinds of behaviours, for you to discover.
- **Only visual**: they are simulated in your game only, and mobs ignore them.

*In single player and on any server.*

## Birds

![Flocks of birds in the sky.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/birds-animated.avif)

- Adds birds to the sky: flocks, geese, birds of prey, gulls, ducks, and bats at night.
- You choose how far they fly, and which ones show.
- **Only visual**: nobody else sees them, and nothing is added to your world.

*In single player and on any server.*

## Optimized rendering

![A wild horse, found with a spyglass 345 blocks away.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/wild-horses-spyglass-animated.avif)

- Far away, mobs, players, vehicles and birds are rendered as simplified images instead of 3D models. They cost much less, so you can see many more.
- Distant mobs have no AI, only simple animations: you can lower your simulation distance and still see mobs far away.
- The more mobs you render, the more FPS it costs. A preset sets everything at once.
- **Careful**: with no limit on both the number of mobs and their render distance, the game can crash.

## Compatibility

![Works with Voxy, Distant Horizons and shader packs.](https://raw.githubusercontent.com/MC-Skin-Creator/living-horizon-website/main/public/media/works-with-animated.avif)

You see mobs and players on the blocks rendered by the mods below, with nothing to set up. Without one, you see them on the game's own blocks, out to your render distance.

- **[Voxy](https://modrinth.com/mod/voxy)**: shader packs included.
- **[Distant Horizons](https://modrinth.com/mod/distanthorizons)**: version 2.3 and later.
- **[Farfield](https://modrinth.com/mod/farfield-lakio)**: without shaders.
- **[Lodistance](https://www.curseforge.com/minecraft/mc-mods/lodistance)**: Fabric, Minecraft 26.3, with OpenGL and without shaders.
- **[Far View](https://www.curseforge.com/minecraft/mc-mods/far-view)**: mobs only. Forge and NeoForge, Minecraft 1.20.1 to 1.21.4.
- **[Ecstatic](https://modrinth.com/mod/ecstatic)**: mobs only. NeoForge, Minecraft 1.21.1, single player, without shaders.
- **[Bobby](https://modrinth.com/mod/bobby)**: on the blocks it keeps past the server's view distance.
- **[Iris](https://modrinth.com/mod/iris)**: shader packs work, such as Photon and Complementary Unbound.

See [which other mods work](https://livinghorizon.app/mods), and which nobody has tested yet.

## Multiplayer

Everything works in single player. On a server, some features need the mod on the server:

| Feature | Single player | LAN world | Server with the mod | Server without the mod |
|---|---|---|---|---|
| Distant mobs | ✓ | ✓ | ✓ | Only the mobs you met |
| Players at any distance | — | ✓ | ✓ | ✗ |
| Players who logged off | ✓ | ✓ | Even those who left before you joined | Only those you saw leave |
| Guessed mobs | ✓ | ✓ | ✓ | Only with Voxy or Distant Horizons |
| Birds | ✓ | ✓ | ✓ | ✓ |

- **Install it on your server**: put the same file in its `mods` folder, plus the Fabric API on Fabric and Quilt. Nothing to set up.
- Players without the mod can still join.
- **Tell your players**: the server shares every player's position with the players who have the mod.
- The server can also share the world's seed, so your game guesses mobs farther away. This is off by default: whoever has the seed knows the whole world.
- The owner chooses what is shared in the [server settings](https://github.com/MC-Skin-Creator/living-horizon#server-settings).

## Download

- Minecraft 1.20 to 1.21.11, and 26.1 to 26.4.1.
- Fabric and Quilt, with the [Fabric API](https://modrinth.com/mod/fabric-api). Not on Quilt for 26.4 yet.
- NeoForge (Minecraft 1.20.6 and later) and Forge: nothing else needed.

Pick the file for your game version and loader, then put it in your `mods` folder.

## FAQ

<details>
<summary>Are distant mobs simulated?</summary>

No, and it is on purpose: that is what makes the mod optimized. Minecraft stops simulating entities past the simulation distance. Living Horizon goes beyond that distance, but it does not simulate: it renders copies of the mobs, which imitate what could happen there.

</details>

<details>
<summary>Will it lower my frame rate?</summary>

A little: drawing more mobs costs frames. If your game slows down, keep the simplified images on and pick a lower preset.

</details>

<details>
<summary>Do I need Voxy or Distant Horizons?</summary>

No. Without them, you see distant mobs and players on the game's own blocks, out to your render distance. With one of them, you also see them on the blocks it renders.

</details>

<details>
<summary>Do mobs from other mods show far away?</summary>

Yes, unless their mod makes them in a way too different from Minecraft. If one does not show, ask for support for its mod in an [issue](https://github.com/MC-Skin-Creator/living-horizon/issues) or on the [Discord](https://discord.gg/THSV9dexNj).

</details>

<details>
<summary>Does it change my world or load chunks?</summary>

No. It changes nothing in your world and loads no chunk. It keeps what it remembers in files of its own. Removing the mod leaves your world as it was.

</details>

<details>
<summary>I see no distant mobs or players. Why?</summary>

To see distant players, the server needs the mod too. Its owner may also limit who is shared. On a server without the mod, you only see the mobs you met. With Voxy or Distant Horizons, you also see guessed ones.

</details>

<details>
<summary>Does it work on Paper or Spigot servers?</summary>

You can play on them with the mod, as on any server without it. But the mod itself only goes on Fabric, Quilt, NeoForge and Forge servers, so a Paper or Spigot server shares nothing. A plugin for Paper is discussed in [#156](https://github.com/MC-Skin-Creator/living-horizon/issues/156).

</details>

<details>
<summary>Can it be used to cheat? Is it allowed on servers?</summary>

Distant players only show on a server that has the mod, and its owner chooses what it shares. Sneaking players are shared, for now ([#269](https://github.com/MC-Skin-Creator/living-horizon/issues/269)).

On other servers, you only see what your own game saw, and mobs guessed from the blocks Voxy or Distant Horizons recorded. The mod sends nothing to the server. Each server has its own rules about mods, though: ask its staff.

</details>

<details>
<summary>Can I put it in a modpack?</summary>

Yes. Use the official file and credit it.

</details>

<details>
<summary>Was it made with AI?</summary>

Yes, on purpose. Living Horizon is first of all a playground for me, where I build my skills in orchestrating AI. AI is now part of how software is made, and one day it will run locally for everyone: we need to get ready for it, and I chose to do it with this project. I also made it because this mod did not exist and I needed it.

AI writes much of the code. I decide how the mod works, test every change in the game and fix what goes wrong. I know how it works: its techniques, such as impostors, LODs and ready-made animations, are common in game development, my job. Without AI, this project could not exist: it runs on four loaders and about fifteen Minecraft versions, alongside many other mods, and every version brings a lot to adapt and fix.

What this project taught me most is automation: what can be automated, how to organise the project, what AI can and cannot do. I understand everything that has been set up, and I keep challenging its structure. Asking AI to do everything does not work: you need to know the craft and guide it. A project like this is not within everyone's reach, not yet. It still takes me time: tests, reading, understanding what the automations do, a lot of thinking.

I understand that this can put you off. But software development as it used to be is over. I was a modder myself on Call of Duty: Black Ops III, starting in 2017: my mods were downloaded over a million times on the Steam Workshop (see my [portfolio](https://clixmods.github.io/)). Sadly, you have to keep up with progress.

</details>

<details>
<summary>Is it on Modrinth?</summary>

Yes, on [its Modrinth page](https://modrinth.com/mod/living-horizon). Modrinth had rejected the project, and it is now back, but unlisted: it does not show in Modrinth's search, you need the link. [Modrinth's rules](https://modrinth.com/legal/rules) do not allow a project made mainly with AI to be public.

The same files are on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/living-horizon), [Nexus Mods](https://www.nexusmods.com/minecraft/mods/1376) and the [GitHub releases page](https://github.com/MC-Skin-Creator/living-horizon/releases).

Unlisted does not mean unsafe. The code is public in its [GitHub repository](https://github.com/MC-Skin-Creator/living-horizon), GitHub builds every release from it with public build logs, and the mod has no code of its own that connects to the internet.

</details>

More answers in the [full FAQ](https://livinghorizon.app/#faq).

## Links

[Website](https://livinghorizon.app) · [Source](https://github.com/MC-Skin-Creator/living-horizon) · [Report a bug](https://github.com/MC-Skin-Creator/living-horizon/issues) · [Discord](https://discord.gg/THSV9dexNj)

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
```

### CurseForge

HTML, pasted in the editor's source view (`<>`).

```html
<p><strong>Unlimited mob render distance.</strong></p>
<p><a href="https://www.youtube.com/watch?v=3ChD5P7Aj0E">Watch the video on YouTube</a></p>
<p>All mobs and all players can now be rendered at any distance, in an optimized way, beyond your render and simulation distance. Works with <strong>Voxy</strong> and <strong>Distant Horizons</strong>, including on the blocks they render.</p>
<p><strong>This is not extra simulation.</strong> Distant mobs are copies of the real mobs: no AI, simple animations, and simplified images far away.</p>
<blockquote><p><strong>The mod is in beta: expect bugs.</strong> I mainly play on 1.21.11 with Voxy, and I have not tested every loader and game version. Found a bug? Tell me on the <a href="https://github.com/MC-Skin-Creator/living-horizon/issues">issues</a> page or on the <a href="https://discord.gg/THSV9dexNj">Discord</a>.</p></blockquote>
<p>More pictures, before and after, on <a href="https://livinghorizon.app">livinghorizon.app</a>.</p>
<h2>Distant mobs</h2>
<p><img src="https://livinghorizon.app/media/village-1500-blocks-animated.avif" alt="A village and its villagers, 1,500 blocks away."></p>
<ul>
<li>All mobs are rendered beyond your simulation distance, other mods' mobs included. It is unlimited: how far you can go depends on how powerful your computer is.</li>
<li>Distant mobs are fake mobs: copies of the real ones, not simulated. Each shows where your game or the server last simulated or loaded the real mob, which takes its place when you come near.</li>
<li>Chunks nobody has explored have mobs too, guessed from the seed. They may differ, or be gone, once you get there.</li>
<li><strong>Only visual</strong>: mob farms, spawning and the mob cap do not change.</li>
</ul>
<p><em>In single player and on any server.</em></p>
<h2>Distant players</h2>
<p><img src="https://livinghorizon.app/media/distant-players-animated.avif" alt="Your friends rendered at any distance, if the server has the mod too."></p>
<ul>
<li>Players are rendered at any distance.</li>
<li>The server owner chooses what is shared: how far, with teammates only, and which players and dimensions stay hidden.</li>
<li>Players in spectator mode and invisible players are never shared.</li>
</ul>
<p><em>On LAN, and on servers with the mod.</em></p>
<h2>Offline players</h2>
<p><img src="https://livinghorizon.app/media/offline-players-animated.avif" alt="Players who logged off stay where they left."></p>
<ul>
<li>Players who log off stay in your world and wander around until the real player comes back.</li>
<li>They have all kinds of behaviours, for you to discover.</li>
<li><strong>Only visual</strong>: they are simulated in your game only, and mobs ignore them.</li>
</ul>
<p><em>In single player and on any server.</em></p>
<h2>Birds</h2>
<p><img src="https://livinghorizon.app/media/birds-animated.avif" alt="Flocks of birds in the sky."></p>
<ul>
<li>Adds birds to the sky: flocks, geese, birds of prey, gulls, ducks, and bats at night.</li>
<li>You choose how far they fly, and which ones show.</li>
<li><strong>Only visual</strong>: nobody else sees them, and nothing is added to your world.</li>
</ul>
<p><em>In single player and on any server.</em></p>
<h2>Optimized rendering</h2>
<p><img src="https://livinghorizon.app/media/wild-horses-spyglass-animated.avif" alt="A wild horse, found with a spyglass 345 blocks away."></p>
<ul>
<li>Far away, mobs, players, vehicles and birds are rendered as simplified images instead of 3D models. They cost much less, so you can see many more.</li>
<li>Distant mobs have no AI, only simple animations: you can lower your simulation distance and still see mobs far away.</li>
<li>The more mobs you render, the more FPS it costs. A preset sets everything at once.</li>
<li><strong>Careful</strong>: with no limit on both the number of mobs and their render distance, the game can crash.</li>
</ul>
<h2>Compatibility</h2>
<p><img src="https://livinghorizon.app/media/works-with-animated.avif" alt="Works with Voxy, Distant Horizons and shader packs."></p>
<p>You see mobs and players on the blocks rendered by the mods below, with nothing to set up. Without one, you see them on the game's own blocks, out to your render distance.</p>
<ul>
<li><strong><a href="https://modrinth.com/mod/voxy">Voxy</a></strong>: shader packs included.</li>
<li><strong><a href="https://modrinth.com/mod/distanthorizons">Distant Horizons</a></strong>: version 2.3 and later.</li>
<li><strong><a href="https://modrinth.com/mod/farfield-lakio">Farfield</a></strong>: without shaders.</li>
<li><strong><a href="https://www.curseforge.com/minecraft/mc-mods/lodistance">Lodistance</a></strong>: Fabric, Minecraft 26.3, with OpenGL and without shaders.</li>
<li><strong><a href="https://www.curseforge.com/minecraft/mc-mods/far-view">Far View</a></strong>: mobs only. Forge and NeoForge, Minecraft 1.20.1 to 1.21.4.</li>
<li><strong><a href="https://modrinth.com/mod/ecstatic">Ecstatic</a></strong>: mobs only. NeoForge, Minecraft 1.21.1, single player, without shaders.</li>
<li><strong><a href="https://modrinth.com/mod/bobby">Bobby</a></strong>: on the blocks it keeps past the server's view distance.</li>
<li><strong><a href="https://modrinth.com/mod/iris">Iris</a></strong>: shader packs work, such as Photon and Complementary Unbound.</li>
</ul>
<p>See <a href="https://livinghorizon.app/mods">which other mods work</a>, and which nobody has tested yet.</p>
<h2>Multiplayer</h2>
<p>Everything works in single player. On a server, some features need the mod on the server:</p>
<table>
<thead>
<tr><th>Feature</th><th>Single player</th><th>LAN world</th><th>Server with the mod</th><th>Server without the mod</th></tr>
</thead>
<tbody>
<tr><td>Distant mobs</td><td>✓</td><td>✓</td><td>✓</td><td>Only the mobs you met</td></tr>
<tr><td>Players at any distance</td><td>—</td><td>✓</td><td>✓</td><td>✗</td></tr>
<tr><td>Players who logged off</td><td>✓</td><td>✓</td><td>Even those who left before you joined</td><td>Only those you saw leave</td></tr>
<tr><td>Guessed mobs</td><td>✓</td><td>✓</td><td>✓</td><td>Only with Voxy or Distant Horizons</td></tr>
<tr><td>Birds</td><td>✓</td><td>✓</td><td>✓</td><td>✓</td></tr>
</tbody>
</table>
<ul>
<li><strong>Install it on your server</strong>: put the same file in its <code>mods</code> folder, plus the Fabric API on Fabric and Quilt. Nothing to set up.</li>
<li>Players without the mod can still join.</li>
<li><strong>Tell your players</strong>: the server shares every player's position with the players who have the mod.</li>
<li>The server can also share the world's seed, so your game guesses mobs farther away. This is off by default: whoever has the seed knows the whole world.</li>
<li>The owner chooses what is shared in the <a href="https://github.com/MC-Skin-Creator/living-horizon#server-settings">server settings</a>.</li>
</ul>
<h2>Download</h2>
<ul>
<li>Minecraft 1.20 to 1.21.11, and 26.1 to 26.4.1.</li>
<li>Fabric and Quilt, with the <a href="https://modrinth.com/mod/fabric-api">Fabric API</a>. Not on Quilt for 26.4 yet.</li>
<li>NeoForge (Minecraft 1.20.6 and later) and Forge: nothing else needed.</li>
</ul>
<p>Pick the file for your game version and loader, then put it in your <code>mods</code> folder.</p>
<h2>FAQ</h2>
<h3>Are distant mobs simulated?</h3>
<p>No, and it is on purpose: that is what makes the mod optimized. Minecraft stops simulating entities past the simulation distance. Living Horizon goes beyond that distance, but it does not simulate: it renders copies of the mobs, which imitate what could happen there.</p>
<h3>Will it lower my frame rate?</h3>
<p>A little: drawing more mobs costs frames. If your game slows down, keep the simplified images on and pick a lower preset.</p>
<h3>Do I need Voxy or Distant Horizons?</h3>
<p>No. Without them, you see distant mobs and players on the game's own blocks, out to your render distance. With one of them, you also see them on the blocks it renders.</p>
<h3>Do mobs from other mods show far away?</h3>
<p>Yes, unless their mod makes them in a way too different from Minecraft. If one does not show, ask for support for its mod in an <a href="https://github.com/MC-Skin-Creator/living-horizon/issues">issue</a> or on the <a href="https://discord.gg/THSV9dexNj">Discord</a>.</p>
<h3>Does it change my world or load chunks?</h3>
<p>No. It changes nothing in your world and loads no chunk. It keeps what it remembers in files of its own. Removing the mod leaves your world as it was.</p>
<h3>I see no distant mobs or players. Why?</h3>
<p>To see distant players, the server needs the mod too. Its owner may also limit who is shared. On a server without the mod, you only see the mobs you met. With Voxy or Distant Horizons, you also see guessed ones.</p>
<h3>Does it work on Paper or Spigot servers?</h3>
<p>You can play on them with the mod, as on any server without it. But the mod itself only goes on Fabric, Quilt, NeoForge and Forge servers, so a Paper or Spigot server shares nothing. A plugin for Paper is discussed in <a href="https://github.com/MC-Skin-Creator/living-horizon/issues/156">#156</a>.</p>
<h3>Can it be used to cheat? Is it allowed on servers?</h3>
<p>Distant players only show on a server that has the mod, and its owner chooses what it shares. Sneaking players are shared, for now (<a href="https://github.com/MC-Skin-Creator/living-horizon/issues/269">#269</a>).</p>
<p>On other servers, you only see what your own game saw, and mobs guessed from the blocks Voxy or Distant Horizons recorded. The mod sends nothing to the server. Each server has its own rules about mods, though: ask its staff.</p>
<h3>Can I put it in a modpack?</h3>
<p>Yes. Use the official file and credit it.</p>
<h3>Was it made with AI?</h3>
<p>Yes, on purpose. Living Horizon is first of all a playground for me, where I build my skills in orchestrating AI. AI is now part of how software is made, and one day it will run locally for everyone: we need to get ready for it, and I chose to do it with this project. I also made it because this mod did not exist and I needed it.</p>
<p>AI writes much of the code. I decide how the mod works, test every change in the game and fix what goes wrong. I know how it works: its techniques, such as impostors, LODs and ready-made animations, are common in game development, my job. Without AI, this project could not exist: it runs on four loaders and about fifteen Minecraft versions, alongside many other mods, and every version brings a lot to adapt and fix.</p>
<p>What this project taught me most is automation: what can be automated, how to organise the project, what AI can and cannot do. I understand everything that has been set up, and I keep challenging its structure. Asking AI to do everything does not work: you need to know the craft and guide it. A project like this is not within everyone's reach, not yet. It still takes me time: tests, reading, understanding what the automations do, a lot of thinking.</p>
<p>I understand that this can put you off. But software development as it used to be is over. I was a modder myself on Call of Duty: Black Ops III, starting in 2017: my mods were downloaded over a million times on the Steam Workshop (see my <a href="https://clixmods.github.io/">portfolio</a>). Sadly, you have to keep up with progress.</p>
<h3>Is it on Modrinth?</h3>
<p>Yes, on <a href="https://modrinth.com/mod/living-horizon">its Modrinth page</a>. Modrinth had rejected the project, and it is now back, but unlisted: it does not show in Modrinth's search, you need the link. <a href="https://modrinth.com/legal/rules">Modrinth's rules</a> do not allow a project made mainly with AI to be public.</p>
<p>The same files are on <a href="https://www.curseforge.com/minecraft/mc-mods/living-horizon">CurseForge</a>, <a href="https://www.nexusmods.com/minecraft/mods/1376">Nexus Mods</a> and the <a href="https://github.com/MC-Skin-Creator/living-horizon/releases">GitHub releases page</a>.</p>
<p>Unlisted does not mean unsafe. The code is public in its <a href="https://github.com/MC-Skin-Creator/living-horizon">GitHub repository</a>, GitHub builds every release from it with public build logs, and the mod has no code of its own that connects to the internet.</p>
<p>More answers in the <a href="https://livinghorizon.app/#faq">full FAQ</a>.</p>
<h2>Links</h2>
<p><a href="https://livinghorizon.app">Website</a> · <a href="https://github.com/MC-Skin-Creator/living-horizon">Source</a> · <a href="https://github.com/MC-Skin-Creator/living-horizon/issues">Report a bug</a> · <a href="https://discord.gg/THSV9dexNj">Discord</a></p>
<p>Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</p>
```

### Nexus Mods

BBCode, pasted in the editor's source view (`[ ]`). It has no tables: the multiplayer one is a list.

```bbcode
[center][youtube]3ChD5P7Aj0E[/youtube][/center]

[b]Unlimited mob render distance.[/b]

All mobs and all players can now be rendered at any distance, in an optimized way, beyond your render and simulation distance. Works with [b]Voxy[/b] and [b]Distant Horizons[/b], including on the blocks they render.

[b]This is not extra simulation.[/b] Distant mobs are copies of the real mobs: no AI, simple animations, and simplified images far away.

[quote][b]The mod is in beta: expect bugs.[/b] I mainly play on 1.21.11 with Voxy, and I have not tested every loader and game version. Found a bug? Tell me on the [url=https://github.com/MC-Skin-Creator/living-horizon/issues]issues[/url] page or on the [url=https://discord.gg/THSV9dexNj]Discord[/url].[/quote]

More pictures, before and after, on [url=https://livinghorizon.app]livinghorizon.app[/url].

[size=5][b]Distant mobs[/b][/size]

[center][img]https://livinghorizon.app/media/village-1500-blocks.gif[/img][/center]

[list]
[*]All mobs are rendered beyond your simulation distance, other mods' mobs included. It is unlimited: how far you can go depends on how powerful your computer is.
[*]Distant mobs are fake mobs: copies of the real ones, not simulated. Each shows where your game or the server last simulated or loaded the real mob, which takes its place when you come near.
[*]Chunks nobody has explored have mobs too, guessed from the seed. They may differ, or be gone, once you get there.
[*][b]Only visual[/b]: mob farms, spawning and the mob cap do not change.
[/list]

[i]In single player and on any server.[/i]

[size=5][b]Distant players[/b][/size]

[center][img]https://livinghorizon.app/media/distant-players.gif[/img][/center]

[list]
[*]Players are rendered at any distance.
[*]The server owner chooses what is shared: how far, with teammates only, and which players and dimensions stay hidden.
[*]Players in spectator mode and invisible players are never shared.
[/list]

[i]On LAN, and on servers with the mod.[/i]

[size=5][b]Offline players[/b][/size]

[center][img]https://livinghorizon.app/media/offline-players.gif[/img][/center]

[list]
[*]Players who log off stay in your world and wander around until the real player comes back.
[*]They have all kinds of behaviours, for you to discover.
[*][b]Only visual[/b]: they are simulated in your game only, and mobs ignore them.
[/list]

[i]In single player and on any server.[/i]

[size=5][b]Birds[/b][/size]

[center][img]https://livinghorizon.app/media/birds.gif[/img][/center]

[list]
[*]Adds birds to the sky: flocks, geese, birds of prey, gulls, ducks, and bats at night.
[*]You choose how far they fly, and which ones show.
[*][b]Only visual[/b]: nobody else sees them, and nothing is added to your world.
[/list]

[i]In single player and on any server.[/i]

[size=5][b]Optimized rendering[/b][/size]

[center][img]https://livinghorizon.app/media/wild-horses-spyglass.gif[/img][/center]

[list]
[*]Far away, mobs, players, vehicles and birds are rendered as simplified images instead of 3D models. They cost much less, so you can see many more.
[*]Distant mobs have no AI, only simple animations: you can lower your simulation distance and still see mobs far away.
[*]The more mobs you render, the more FPS it costs. A preset sets everything at once.
[*][b]Careful[/b]: with no limit on both the number of mobs and their render distance, the game can crash.
[/list]

[size=5][b]Compatibility[/b][/size]

[center][img]https://livinghorizon.app/media/works-with.gif[/img][/center]

You see mobs and players on the blocks rendered by the mods below, with nothing to set up. Without one, you see them on the game's own blocks, out to your render distance.

[list]
[*][b][url=https://modrinth.com/mod/voxy]Voxy[/url][/b]: shader packs included.
[*][b][url=https://modrinth.com/mod/distanthorizons]Distant Horizons[/url][/b]: version 2.3 and later.
[*][b][url=https://modrinth.com/mod/farfield-lakio]Farfield[/url][/b]: without shaders.
[*][b][url=https://www.curseforge.com/minecraft/mc-mods/lodistance]Lodistance[/url][/b]: Fabric, Minecraft 26.3, with OpenGL and without shaders.
[*][b][url=https://www.curseforge.com/minecraft/mc-mods/far-view]Far View[/url][/b]: mobs only. Forge and NeoForge, Minecraft 1.20.1 to 1.21.4.
[*][b][url=https://modrinth.com/mod/ecstatic]Ecstatic[/url][/b]: mobs only. NeoForge, Minecraft 1.21.1, single player, without shaders.
[*][b][url=https://modrinth.com/mod/bobby]Bobby[/url][/b]: on the blocks it keeps past the server's view distance.
[*][b][url=https://modrinth.com/mod/iris]Iris[/url][/b]: shader packs work, such as Photon and Complementary Unbound.
[/list]

See [url=https://livinghorizon.app/mods]which other mods work[/url], and which nobody has tested yet.

[size=5][b]Multiplayer[/b][/size]

Everything works in single player. On a server, some features need the mod on the server:

[list]
[*][b]Distant mobs[/b]: single player: yes; LAN world: yes; server with the mod: yes; server without the mod: only the mobs you met.
[*][b]Players at any distance[/b]: single player: no other players; LAN world: yes; server with the mod: yes; server without the mod: no.
[*][b]Players who logged off[/b]: single player: yes; LAN world: yes; server with the mod: even those who left before you joined; server without the mod: only those you saw leave.
[*][b]Guessed mobs[/b]: single player: yes; LAN world: yes; server with the mod: yes; server without the mod: only with Voxy or Distant Horizons.
[*][b]Birds[/b]: single player: yes; LAN world: yes; server with the mod: yes; server without the mod: yes.
[/list]

[list]
[*][b]Install it on your server[/b]: put the same file in its mods folder, plus the Fabric API on Fabric and Quilt. Nothing to set up.
[*]Players without the mod can still join.
[*][b]Tell your players[/b]: the server shares every player's position with the players who have the mod.
[*]The server can also share the world's seed, so your game guesses mobs farther away. This is off by default: whoever has the seed knows the whole world.
[*]The owner chooses what is shared in the [url=https://github.com/MC-Skin-Creator/living-horizon#server-settings]server settings[/url].
[/list]

[size=5][b]Download[/b][/size]

[list]
[*]Minecraft 1.20 to 1.21.11, and 26.1 to 26.4.1.
[*]Fabric and Quilt, with the [url=https://modrinth.com/mod/fabric-api]Fabric API[/url]. Not on Quilt for 26.4 yet.
[*]NeoForge (Minecraft 1.20.6 and later) and Forge: nothing else needed.
[/list]

Pick the file for your game version and loader, then put it in your mods folder.

[size=5][b]FAQ[/b][/size]

[b]Are distant mobs simulated?[/b]
No, and it is on purpose: that is what makes the mod optimized. Minecraft stops simulating entities past the simulation distance. Living Horizon goes beyond that distance, but it does not simulate: it renders copies of the mobs, which imitate what could happen there.

[b]Will it lower my frame rate?[/b]
A little: drawing more mobs costs frames. If your game slows down, keep the simplified images on and pick a lower preset.

[b]Do I need Voxy or Distant Horizons?[/b]
No. Without them, you see distant mobs and players on the game's own blocks, out to your render distance. With one of them, you also see them on the blocks it renders.

[b]Do mobs from other mods show far away?[/b]
Yes, unless their mod makes them in a way too different from Minecraft. If one does not show, ask for support for its mod in an [url=https://github.com/MC-Skin-Creator/living-horizon/issues]issue[/url] or on the [url=https://discord.gg/THSV9dexNj]Discord[/url].

[b]Does it change my world or load chunks?[/b]
No. It changes nothing in your world and loads no chunk. It keeps what it remembers in files of its own. Removing the mod leaves your world as it was.

[b]I see no distant mobs or players. Why?[/b]
To see distant players, the server needs the mod too. Its owner may also limit who is shared. On a server without the mod, you only see the mobs you met. With Voxy or Distant Horizons, you also see guessed ones.

[b]Does it work on Paper or Spigot servers?[/b]
You can play on them with the mod, as on any server without it. But the mod itself only goes on Fabric, Quilt, NeoForge and Forge servers, so a Paper or Spigot server shares nothing. A plugin for Paper is discussed in [url=https://github.com/MC-Skin-Creator/living-horizon/issues/156]#156[/url].

[b]Can it be used to cheat? Is it allowed on servers?[/b]
Distant players only show on a server that has the mod, and its owner chooses what it shares. Sneaking players are shared, for now ([url=https://github.com/MC-Skin-Creator/living-horizon/issues/269]#269[/url]).

On other servers, you only see what your own game saw, and mobs guessed from the blocks Voxy or Distant Horizons recorded. The mod sends nothing to the server. Each server has its own rules about mods, though: ask its staff.

[b]Can I put it in a modpack?[/b]
Yes. Use the official file and credit it.

[b]Was it made with AI?[/b]
Yes, on purpose. Living Horizon is first of all a playground for me, where I build my skills in orchestrating AI. AI is now part of how software is made, and one day it will run locally for everyone: we need to get ready for it, and I chose to do it with this project. I also made it because this mod did not exist and I needed it.

AI writes much of the code. I decide how the mod works, test every change in the game and fix what goes wrong. I know how it works: its techniques, such as impostors, LODs and ready-made animations, are common in game development, my job. Without AI, this project could not exist: it runs on four loaders and about fifteen Minecraft versions, alongside many other mods, and every version brings a lot to adapt and fix.

What this project taught me most is automation: what can be automated, how to organise the project, what AI can and cannot do. I understand everything that has been set up, and I keep challenging its structure. Asking AI to do everything does not work: you need to know the craft and guide it. A project like this is not within everyone's reach, not yet. It still takes me time: tests, reading, understanding what the automations do, a lot of thinking.

I understand that this can put you off. But software development as it used to be is over. I was a modder myself on Call of Duty: Black Ops III, starting in 2017: my mods were downloaded over a million times on the Steam Workshop (see my [url=https://clixmods.github.io/]portfolio[/url]). Sadly, you have to keep up with progress.

[b]Is it on Modrinth?[/b]
Yes, on [url=https://modrinth.com/mod/living-horizon]its Modrinth page[/url]. Modrinth had rejected the project, and it is now back, but unlisted: it does not show in Modrinth's search, you need the link. [url=https://modrinth.com/legal/rules]Modrinth's rules[/url] do not allow a project made mainly with AI to be public.

The same files are on [url=https://www.curseforge.com/minecraft/mc-mods/living-horizon]CurseForge[/url], [url=https://www.nexusmods.com/minecraft/mods/1376]Nexus Mods[/url] and the [url=https://github.com/MC-Skin-Creator/living-horizon/releases]GitHub releases page[/url].

Unlisted does not mean unsafe. The code is public in its [url=https://github.com/MC-Skin-Creator/living-horizon]GitHub repository[/url], GitHub builds every release from it with public build logs, and the mod has no code of its own that connects to the internet.

More answers in the [url=https://livinghorizon.app/#faq]full FAQ[/url].

[size=5][b]Links[/b][/size]

[url=https://livinghorizon.app]Website[/url] · [url=https://github.com/MC-Skin-Creator/living-horizon]Source[/url] · [url=https://github.com/MC-Skin-Creator/living-horizon/issues]Report a bug[/url] · [url=https://discord.gg/THSV9dexNj]Discord[/url]

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
```

## Gallery, in this order

The first image is the card in search results: it has to read at a glance.

1. A village on the far terrain (Voxy or Distant Horizons) in the distance with visible figures: villagers, animals, a golem.
2. A far-off player on a hill in front of far-terrain mountains, with their mount.
3. A flock of birds or geese in a V over a coastline, at sunset.
4. The settings screen (mobs and birds lists).
5. The same view with the mod off and on, side by side.

Icon: the mod's own, `src/main/resources/assets/livinghorizon/icon.png`.

## First version changelog

Same as `changelog/en.md` once dated; the release workflow links to the GitHub release.
