# Living Horizon: technical notes

How the mod works, for whoever works on it: what each part does, where it lives in the code,
the debug tools, the commands and every setting. Players want the [README](../README.md).

Code paths are relative to `src/main/java/fr/clixmods/livinghorizon/`. Pitfalls that depend
on the game version, on Voxy's or Distant Horizons' version, or on shader packs are listed in
the *Debugging checklist* of [CLAUDE.md](../CLAUDE.md).

## Contents

- [Overview](#overview)
- [Distant players](#distant-players)
- [Sharing positions from the server](#sharing-positions-from-the-server) ([server plugins](#server-plugins))
- [Players who logged off](#players-who-logged-off)
- [Distant mobs](#distant-mobs)
- [Birds](#birds)
- [Impostors](#impostors)
- [Far terrain depth](#far-terrain-depth)
- [Fog on distant figures](#fog-on-distant-figures)
- [Skipping hidden mobs](#skipping-hidden-mobs)
- [Debug tools](#debug-tools)
- [Commands](#commands)
- [Settings reference](#settings-reference)

## Overview

Living Horizon draws life past the render distance, on top of the far terrain of Voxy or
Distant Horizons. Everything is drawn on the client. A server with the mod only shares
positions with the clients that have it.

| Part | What is drawn | Where it comes from |
|---|---|---|
| [Distant players](#distant-players) | Online players past the server's view distance | Positions shared by a server with the mod |
| [Players who logged off](#players-who-logged-off) | Players at the spot they left, living around it | This client's memory and the server's file |
| [Distant mobs](#distant-mobs) | Mobs out of range, playing an animation in a loop | This client's memory, or the server's, and the world's seed for land never explored |
| [Birds](#birds) | Flocks, perched birds, ducks, bats, parrots | Made up on the client from the terrain |
| [Impostors](#impostors) | Flat pictures in place of far models | Baked by the game's own renderers |
| [Far terrain depth](#far-terrain-depth) | Nothing of its own: hides our figures behind the far terrain | Voxy's or Distant Horizons' depth |

The figures are **puppets**: entities the mod makes and draws with the game's own renderers,
never added to a level (`track/Puppets`).

### Code map

| Package | What is in it |
|---|---|
| root | `LivingHorizonCommon` (entry point on both sides, opens the network channel), `LivingHorizonClient` (client entry point), `FarConfig` (the settings file), `QualityPreset`, `Stats` |
| `track/` | What is followed and remembered: online players (`FarPlayer`, `FarPlayerTracker`), players who logged off (`RestingPlayers`, `RestingPuppet`, `RestingLoop`, `RestingMount`, `Walkway`, `Footing`), mobs (`MobMemory`, `MobPaths`, `MobAnimations`, `MobMotion`, `MobGait`, `MobScan`, `ServerMobs`, `SeedDraws`, `SeedMobs`, `Foresight`), what the server shares (`PublisherCore`, `PositionPublisher`, `PositionsMessage`, `SharedPositions`, `WorldPlayers`) |
| `render/` | Adding the puppets to the frame (`GhostRenderer`, `Sink`), the far plane (`DepthFar`) and the depth arithmetic (`DepthMath`), `Occlusion`, the distance settings drawn in the world (`DistancePreview`); `impostor/` for the impostors; `state/` for the render state stand-ins used before 1.21.2 |
| `compat/` | Other mods, one package per family: `terrain/` the far-terrain mods (their contract and fog; `depth/` the merge of their depth, `world/` the reading of their world, `mod/` one adapter per mod, `<Mod>Terrain`, `<Mod>Link`, `<Mod>World`), `shader/` the shader packs, `mob/` other mods' creatures (the roles and their registry; `mod/` one adapter per mod, `<Mod>MobCompat`), `gl/` the OpenGL helpers they share. Voxy, Distant Horizons, Lodistance, Farfield and Far View: reading their world (`FarWorld`, `VoxyWorld`, `DistantHorizonsWorld`, `LodistanceWorld`, `FarfieldWorld`, `FarViewWorld`, `DrawnGround`) and their depth (`FarDepth`, `FarDepthGpu`, `DistantHorizonsDepth`, `OcclusionQueries`), through one link per mod (`VoxyLink`, `DistantHorizonsLink`, `LodistanceLink`, `FarViewLink`), shader packs through `ShaderPacks` ([Shader packs](#shader-packs)); the creatures of other mods, one adapter per mod taking the `MobCompat` roles it needs, asked through `MobCompats` ([Other mods' creatures](#other-mods-creatures)): Entity Culling, told which entities the mod draws (`EntityCullingMobCompat`); Lycanites Mobs, whose queued models are drawn in time (`LycanitesMobCompat`); FAUNA Engine (Book of Dragons), told to draw the mod's figures at once (`FaunaEngineMobCompat`); Valkyrien Skies, whose ships' entities are left to it (`ValkyrienSkiesMobCompat`); Minecraft Comes Alive, handed the look of the players who logged off (`MinecraftComesAliveMobCompat`; `MinecraftComesAliveLook` is the server's reader); Entity Texture Features, asked which texture a mob wears and told which entity the mod draws (`EntityTextureFeaturesMobCompat`); Entity Model Features, asked which of a pack's models a mob wears (`EntityModelFeaturesMobCompat`); GeckoLib, Cobblemon, Useless Reptile, Ice and Fire, Epic Fight, Ambient Birds and The Graveyard |
| `ambient/` | The birds (`Ambience`, `BirdModels`, `BirdFigure`, `AmbientRenderer`) and the easter eggs |
| `platform/` | What differs between loaders: events, network, config folder |
| `ui/` | The settings screens (`FarConfigScreen` and its sub-screens, `SodiumOptions`), the impostor screen, the text under the crosshair (`OfflineHud`) |
| `debug/` | The debug panel, boxes and F3 lines |
| `command/` | `/livinghorizon` |
| `mixin/` | The hooks into the game |

Code a dedicated server loads (`LivingHorizonCommon`, `platform/Network`,
`track/PositionPublisher`, `mixin/MinecraftServerMixin` and what they use) never touches a
client class. `track/PublisherCore` and what it uses never touch the game at all: the server
plugins (`plugins/`) are built from them.

## Distant players

| Distance from you | What the client knows | What is drawn |
|---|---|---|
| Inside the server's view distance | The entity itself | The real player (the mod only keeps their mount from being culled) |
| Past it | The position a server with the mod shares | A copy, at that position |
| Past it, nothing shared | Nothing | Nobody |

- **Drawn by the game's own renderer** (`render/GhostRenderer`). The copy's render state is
  extracted like a real player's and added to the same list, so skins, capes, elytras,
  armour, mounts and shader packs all work.
- **Drawn where they really are, at their true size**, so terrain in front of them hides
  them. Voxy writes its terrain into the game's depth buffer and removes the render distance
  fog (its own fog on the figures: see [Fog on distant figures](#fog-on-distant-figures));
  for Distant Horizons and shader packs, see [Far terrain depth](#far-terrain-depth).
- **The far clipping plane** (four times the render distance) is pushed out past the farthest
  figure drawn the frame before, players, mobs and birds alike (`extendFarPlane`): a tenth
  farther and 64 blocks more, up to 65536 blocks. A figure still near or past the plane (95%
  of it) is drawn closer along the same line of sight and smaller by the same ratio: the same
  picture, but in front of the terrain between.
- **Mounts.** A player is drawn on the mob they ride (`FarPlayer.mountPuppet`), and the
  remembered mobs leave that mob out (`MobMemory.carried`), so it is never drawn twice. Several
  players on one mount or ship: `FarPlayer.share` names the one who draws it, the others only sit.
  A boat or a ship standing still keeps the way it faced, or the server's last word on it; a living
  mount turns with its rider.
- **The dead.** A player waiting to respawn is left out by the server (`PositionPublisher.gone`),
  or their copy would stand where they fell.
- **Elytras.** A player the server says is gliding flies: `FarPlayer.glide` sets the copy's
  gliding flag, counts its `fallFlyTicks` (the body lies along the flight after ten) and, from
  1.21.2, ticks its `ElytraAnimationState` (the wings spread), all of which the game does in
  the player's tick, which a copy never runs; its pitch follows the server's, its legs hang
  still. A glider is never an impostor, and never baked into one: the pictures are baked
  standing. A copy made as a player leaves mid-flight keeps how long they glided and their pitch.

What breaks it:

- No shared positions (no mod on the server or the LAN host): no copy at all.
- Another dimension: the copy is hidden until they are back in yours.
- A player who was **never** close to you is drawn with the skin and gear the server shares,
  standing until the server's copy of their mount arrives (every five seconds).

## Sharing positions from the server

A server with the mod tells the clients that have the mod where everyone is
(`track/PositionPublisher`, which reads the game's world for `track/PublisherCore`, where every
rule of what is sent, to whom and when, and of the world's file, lives). A server that cannot load
the mod shares the same with a plugin (Paper and its forks, [below](#server-plugins)). It uses the mod's own network channel,
`livinghorizon:positions` (`platform/Network`, on the loader's networking: Fabric's payloads,
a named channel before 1.20.5; NeoForge's; Forge's channels, its `NetworkRegistry` before
1.20.2). Nothing goes through the scoreboard or any other part of the
world, and a player without the mod is sent nothing.

A server without the mod sends nothing either. Ten seconds after joining a server (never a
world played alone) with nothing received, the client says so once, in its log and, while
*Show Players* is on, in the chat (`FarPlayerTracker.warn`); the `nomodserver` game test
checks it.

### What is sent, and when

- **Five times a second**, to every player online: each player's position, yaw, dimension
  and the id of what they ride, whatever it is, so that a far player is drawn on their own
  mount, and a client that remembers that mount or vehicle (shared by the server, or met) does
  not draw it a second time on its own. A server of an older version names only the kinds of
  `track/MobKinds.TYPES`: the client then keeps the mount it knew while the server's copy is of
  its kind (`FarPlayer.mountFrom`). And whether they glide with an elytra, with their pitch then.
- **Every five seconds**, to every player online, each at a publication of their own drawn from
  their id (`track/PublishPhase`), so that a full server never builds every update in one tick;
  the mobs are read again as a player's turn comes, a second apart at the least, so that what
  each is sent is never more than a second old:
  - how the 64 players nearest them look, online or logged off (skin, armour and what they
    hold, read every second), and what they ride, as the server saves it;
  - every player who logged off, and the host's test players: where they were last and when
    they left, with how they looked and the mount they took away for those among the 64. The
    server sends them all; each client chooses how many it draws (`maxOfflinePlayers`);
  - the remembered mobs within 2048 blocks of them, with what they wear (saddle, harness,
    armour, carpet, chest; see [Distant mobs](#distant-mobs)), and the animals foreseen in the
    chunks not generated yet within `seedMobRange` of them (see
    [Animals of unexplored land](#animals-of-unexplored-land)). What a mob wears and its
    variant come from its saved data, read 16 mobs per publication (80 a second), those never
    read first, then each one again after thirty seconds or more: never all at once. A mob never
    read is shared once it is; one the file kept keeps what the file says until then;
  - the world's seed, when the owner shares it (`shareSeed`), and which dimensions a client can
    build the generator of; otherwise an empty one, which tells the client the server shares
    none. A kind of message older versions leave unread.
- **At once, to a player who joins**: all of it, without waiting for the next five seconds.

The messages (`track/PositionsMessage`) are written with plain Java streams, the same on
every loader and version. The client keeps what it receives in `track/SharedPositions`.

Their layout, from version 3:

- two numbers first: the version written (`VERSION`) and the oldest version that reads it
  (`READABLE_FROM`). A version that only adds fields at the end of a record, or after the
  records, keeps `READABLE_FROM` and older clients skip what they do not know; one that
  changes what is there raises it. A client that cannot read the server's messages says so in
  its log, with both versions, ten seconds after joining, and in the chat which side needs the
  update;
- the kind of message, then the table of the dimensions it names, by id
  (`minecraft:overworld`, `aether:the_aether`): a record names its dimension by its place in
  the table. Version 2 numbered them 0 to 2 and gave 3 to every other one, so players in two
  dimensions of mods were drawn in each other's; it is still read, those in 3 left out;
- the records, each after its length (a varint). The players who logged off come after which
  part of their list the message is and how many parts there are. Version 4 marks a gliding
  player with the last bit of their flags, and writes their pitch at the end of the record:
  version 3 leaves both unread, and reads the rest of the record as before. Version 6 writes,
  after which part of their list a message of players who logged off is, whether the server
  lets the client list them in its player list (Tab): version 5 reads them as listed.

A message stays under 1 MiB, past which the game refuses it (`MAX_BYTES`). The players who
logged off go in as many messages as it takes, none left out; the client takes the list once
its last part has come, and drops a list whose parts come out of order. Players online that do
not fit are sent by their position alone, then left out, the first in the list kept, so the
nearest come first. Mobs that do not fit leave out the farthest, and the circle they were
chosen in shrinks so that the client does not take those left out for gone.
`PositionsMessageTest` holds the exact bytes of three messages: a change to the layout fails
it, and is a new version.

### Where it runs

- **A world played alone, or opened to LAN**: the server runs inside the host's game, which
  reads its messages back like any other client. Players who logged off show as soon as the
  world opens.
- **A dedicated server**: the same jar in the server's `mods` folder (with the Fabric API on
  Fabric and Quilt).

`mixin/MinecraftServerMixin` drives it from the start of the server's tick, so that what it
sends goes out when that tick flushes the connections.

### Server plugins

A server that cannot load the mod shares the same positions with the plugin of `plugins/`
(`livinghorizon-plugin-<version>.jar`), so that a client with the mod sees it as a modded server;
the client changes nothing. Today: **Paper and its forks** (Purpur, Pufferfish, Leaf),
**Spigot** and **Folia**, from 1.20.1, one jar.

- It runs the mod's own `PublisherCore`, compiled into the plugin from the mod's sources with
  `PositionsMessage`, `ShareRules`, `ServerConfig` and what they use (plain Java, no class of the
  game's), against `plugin/BukkitServer`, which reads the world through the server's API alone:
  one jar for every game version from its `api-version` on, compiled against the oldest Paper API
  and checked against the newest.
- The saved data a client loads (a mount, what a mob or a player wears) comes from Paper's
  serializers, or on Spigot from the text it writes (`Entity.getAsString()`, from 1.20.6), read
  and written back as the game's own text, without the platform's keys (`plugin/GameData`,
  `plugin/SavedData`, `plugin/Nbt`). Spigot before 1.20.6 gives no entity's data: mobs go
  without their variant, players who log off without their mount.
- The plugin's code is compiled against Spigot's API, which Paper keeps; what only Paper has
  (`plugin/PaperData`) is compiled apart and loaded on Paper only.
- On Folia, which has no main thread, each player's region thread takes a snapshot of them and of
  the mobs around them every publication, and the core runs on the global thread from those
  (`plugin/FoliaServer`). The mobs shared are those within the simulation distance of a player.
- A message goes on `livinghorizon:positions` as a plugin message, its length first as a VarInt,
  which is how every loader's codec reads a byte array (`plugin/Channel`); only to a player whose
  client registered the channel (`minecraft:register`).
- The world's file is the mod's (`livinghorizon-positions.dat` in the world's own folder, found by
  `plugin/WorldFolder`: Paper 26.3 gives `world/dimensions/minecraft/overworld` for the main world), and the
  owner's settings the same file, in `plugins/LivingHorizon/livinghorizon-server.json`.
- Not shared by a plugin yet: the players the world saved before it first ran, and the mobs of
  unexplored land the server works out from the seed (the seed itself is shared, for the main
  overworld and the End, so the clients still foresee them).

#### Behind a proxy

A network of servers behind **Velocity** or **BungeeCord** needs no plugin on the proxy: each
backend server runs the mod or the plugin, and the proxy passes the channel through as it is. The
client's registration of `livinghorizon:positions` reaches the backend, and the backend's messages
reach the client (checked with Velocity 4.4.1 and BungeeCord in front of Paper 1.21.11, the
`pluginserver` scenario with `--proxy`). A player is shared by the backend they are on, with those
on the same backend: the players of the other backends are in other worlds, which the client could
not place in its own.

What a proxy changes is on the client: it knows the server by the address it joined, the proxy's,
which every backend shares. So each server names its world (`PositionsMessage.WORLD`, message
version 8): a name made once at random and kept beside the world's file
(`PublisherCore.WORLD_FILE`, `livinghorizon-world.txt`), sent first with everything else as a
player joins and every few seconds after. The client keeps what it remembers of a server (players
it saw log off, remembered, guessed and grounded mobs, the easter eggs' calendar) under its
address and that name (`FarPlayerTracker`, `address~name`), and waits two seconds at most for the
name before opening it (`WORLD_WAIT`): a server without the mod, or an older one, names nothing,
and its memory is kept under the address alone, as before. What an address kept before its servers
named their worlds goes to the first one named (`MemoryFiles.adopt`), moved once: the others start
afresh. A single player world is known by its folder already, and never takes the name. Before
1.20.2 a proxy switches backends without leaving the world: a backend without the mod names
nothing, and the client keeps the last backend's name until it leaves the proxy.

`.claude/skills/server-plugin/` says how the plugins are laid out, tested and released, and
`support.md` there which platform shares what.

### What the owner chooses

`ServerConfig` reads `config/livinghorizon-server.json` (the host's config folder in a world
played alone or opened to LAN). It is written with every setting the first time the server
shares, filled in with those a newer version adds, and read again at the next full share
(five seconds at most) after its modification time changes; everyone is then sent everything
again. A file that does not read at start is kept as `.bad` and the defaults are written; one
that does not read later, while being edited, keeps the settings as they were and the file
alone. An unknown key is said in the console and dropped.

`track/ShareRules` decides, for each player sent the lists, who is left out, with no type of
the game's but a team's name:

- `seedMobs` (on) and `seedMobRange` (512 blocks, 0 to 2048) share the animals foreseen in the
  chunks not generated yet, with the mobs: off, none are worked out at all. `shareSeed` (off)
  sends the world's seed to the players with the mod, for their game to foresee them anywhere
  itself, where the dimension's generator is the game's own: whoever has the seed knows where
  everything in the world is.
- `offlineInTabList` (on) lets the clients list the players who logged off in their player
  list (Tab); off, the list of players who logged off says so (from version 6) and the clients
  list those online only. A client of version 5 or older lists them whatever it says.
- `offlineInLocatorBar` (on) lets the clients point at them on the locator bar, where the
  `locatorBar` game rule of the dimension the player stands in is on; the same list says so,
  from version 7.
- `sharePlayers`, `shareOfflinePlayers`, `shareMobs` switch each list off. The players
  message is still sent, empty but for the player themselves, so the client knows the
  server has the mod. Mobs switched off, or a player in a hidden dimension, get an empty
  list in a circle that covers nothing (radius -1): the client keeps what it remembers.
- `hiddenPlayers` (names, any case) and `hiddenDimensions` (ids) leave records out of both
  lists of players, whoever looks.
- `playerRange` (blocks across the ground, 0 for any) and `teamsOnly` (the scoreboard's
  teams, the same team on both sides) depend on who looks: with either on, the five times a
  second message is made for each player instead of once for all (`sameForAll`).
- `hideSpectators` and `hideInvisible` are applied by the publisher itself, as it reads the
  players online: such a player's record is not updated and not sent, online or logged off.
  They log off from where they were last seen, with the mount they had then. A player seen
  only hidden has no record; `WorldPlayers` also leaves out those saved in spectator mode.

These only change what the server sends. What a client already received is kept in its own
memory of players who logged off.

### The server's file

The server keeps the players and the mobs in `livinghorizon-positions.dat`, at the root of
its world folder, so that a player who joins later sees them too.

- It is saved every minute and when the server stops, into a temporary file moved over it.
  The minute's save is written on the game's IO pool, one after the other: the server's thread
  only copies the records. The one at the stop waits for it, then writes at once.
- It starts with a version of its own (`PositionsMessage.FILE_VERSION`, 3, and
  `FILE_READABLE_FROM`), apart from the messages' `VERSION`: a new message layout must not make
  servers drop their file. Its layout is the messages', without the kind: the table of
  dimensions, the players, the mobs. A file of version 2 is read, those it put in a dimension
  of a mod left out, then read again from `playerdata`, which names it. A file that does not
  read (another version, damaged) is kept as `livinghorizon-positions.dat.bad`, with a line in
  the console, and a new one is started; one from a newer version that still reads is copied to
  `livinghorizon-positions.dat.v<version>` first.
- Players still online when the server stops are kept as they were, as if they logged off
  then.
- A mob is forgotten when its chunk is loaded and it is not there any more, and the oldest
  go past 4000 mobs. Every player who logged off is kept, however many.
- The first time the server shares in a world (no file yet, or one that did not read or is
  of an older version), it also adds the players the world saved that the file does not have
  (`track/WorldPlayers`: every one in `playerdata`, however many, with their position and
  gear, named from `usercache.json`, last seen when their file was written, no skin), so
  players from before the mod show as logged off at once. They are read on the IO pool and
  sent to everyone as soon as they are; a server stopping first waits for them. A player the
  cache does not name is left out, and the game keeps only the 1000 profiles used last in it
  (`CachedUserNameToIdResolver`), so that is the bound on a server without a mod that keeps more.
- Test players placed by the host with `/livinghorizon debug offline test` are shared too,
  marked as tests: the other clients show them while the host keeps them, and nobody saves
  them.

## Players who logged off

A player who logs off stays where they were last, until they come back. It is all a picture
on this client: nothing is sent to the server, they block nobody, and nothing can hurt them.

### Where they come from

- Remembered per server, across sessions, in `config/livinghorizon/resting/<server>.json`
  (`track/RestingPlayers`), written off the game's thread every five seconds when something changed, not at each
  player the server reports. Each spot names its dimension by id (layout 2); a file of layout
  1 numbered them, and its spots in 3, a dimension of a mod, are left out.
- On a server with the mod, even players who logged off before you joined are there: the
  server keeps everyone's last position, skin and gear. Without the server's word, their skin
  is fetched from Mojang by name (from 1.21.9; before, the default skin), one at a time,
  1.5 seconds apart at least, each name once.
- When the world or the server closes, or you leave it, everyone you saw stays where they
  were last, as they looked, on what they rode: as far as this client knows, they logged off
  then.
- With Minecraft Comes Alive (MCA), a player can look like a villager, or a player dressed and
  shaped as one. MCA hands that look to a client only while the player is online, by their id
  (`MCAClient.playerData`), so the puppet of one who logged off wore their plain skin. The
  look, MCA's saved villager without what is long (an inventory, memories, the chat prompt;
  `compat/mob/mod/MinecraftComesAliveLook.trim`), now goes with the spot: the server reads it from MCA's player data as
  they log off and shares it with their look (message version 5, last in the record; read once
  for those offline when the server starts), and a client without the server's word keeps
  what MCA showed it as they left (`MinecraftComesAliveMobCompat.seenLook`). As a puppet is made, `MinecraftComesAliveMobCompat.dressOffline` puts a villager
  of that look into MCA's map under the puppet's id, unless MCA has one of its own; the
  impostor key counts it (`MinecraftComesAliveMobCompat.lookHash`). All by reflection, `net.mca` on 1.20.1 and
  `net.conczin.mca` after.
- `offlinePlayers` off turns all of it off: nobody is shown or remembered.
- `maxOfflinePlayers` of them are drawn at once (256; up to 1000 on the slider, then no limit): the nearest the
  camera in its dimension, chosen again every tick (`RestingPlayers.shown`). The others stay
  remembered and lose their puppet until they are among the nearest again.
- Each puppet is dressed and given its mount from saved data, so they are made a few a frame
  (a millisecond, one at least; `GhostRenderer.rest`), the nearest in view first, then those
  out of view: joining a server where many logged off spreads them over a few frames.

### Their life, near the camera

With `offlineLife` on (the default), they live around their spot (`track/RestingPuppet`),
within `offlineRoam` blocks of it (50, about a village; up to 128). This runs only near the
camera and where the chunk they stand in is loaded: it stops past 64 blocks and starts again
under 48.

- **By day** they stand and look around, sit down, stroll, or stand in front of a chest, a
  crafting table or a villager's workstation and look at it.
- **At night** they walk to a free bed they can reach and sleep in it. With none, they stay
  on their feet, looking around, and look for one again every 10 to 20 seconds: they never
  lie on the ground. In the morning they get up. Night is whenever the sky is dark: a thunderstorm
  too, and always in the Nether and the End.
- **Walking** (`track/Walkway`) only where a player could: one block up, two down, no corner
  cut, nothing walked through but doors and fence gates, which they cannot open. It is worked
  out on the client from the blocks it has, off the game's thread: the chunk sections around
  their spot (`roam` + 4 blocks across, 32 below and 48 above) are copied a few at a time (96
  sections per tick for all of them and their mounts together, `track/BlockCopy`), then
  searched on threads of their own (`track/GroundWork`), beds and chests looked for in the
  same go. The area is read again every 30 seconds, when they find themselves off it, or when
  a step of their way can no longer be stood on. Each way is searched towards where they go,
  in the copy the area was read from. Dodging and walking back after a blast are small
  searches made on the spot.
- **Monsters** within 10 blocks and in plain sight put them on guard: an iron sword drawn,
  the shield up, eyes on the nearest, a step away when it comes closer than 3.5 blocks. They
  never fight. Safe indoors, behind walls, shut doors or windows, they ignore them.
- **A creeper** blowing up within 7 blocks, in sight, throws them, shield up, and they walk
  back.
- **Hit by you**, they raise their shield.
- **Looked at** by you (the nearest under your crosshair, within 6 blocks, nothing in
  between), they look back for as long as you look and 1.5 seconds more: standing, they turn
  to you, and facing you they crouch while you crouch; walking, seated, fishing or on a
  mount, they turn their head only and never crouch.
- **In the rain**, six players in ten (by their name, always the same ones) walk to a spot
  they can reach with a roof or leaves within 20 blocks above, one of the four nearest, as soon
  as the rain reaches them, and stay there, standing or seated, while it rains; at night, after
  looking for a bed. The others carry on.
- **In the evening** (from 11000 ticks into the day until dark), at each choice they go, six
  times in ten, to stand in front of a campfire, a soul campfire, a furnace, a blast furnace or
  a smoker they can reach, one of the three nearest, on a spot beside it nobody else stands on
  or walks to, for 15 to 30 seconds.
- **A chat**: by day one of them may walk up to another within 24 blocks who is idle, seated
  or looking at something, to a spot 2 blocks from them; the other waits, turned to it, then
  both talk face to face for 20 to 40 seconds, each nodding while it speaks, in turn. Never a
  third, and never another pair within 16 blocks. Night, a monster, a hit or a push of more
  than a few blocks ends it.
- **At the water's edge**, where open water runs 3 blocks out from a spot they can reach, they
  may fish for a minute or so: a rod in hand, the bobber on the water with the game's line,
  a fish's wake now and then, a bite that pulls the bobber under, the line reeled in and cast
  again. Nothing is caught. Never two within 16 blocks of each other at once, those walking
  to the water included; at night they leave it for a bed.
- **Walked into** by you or what you ride, they are shoved out of your way (a quarter of a
  block per tick at most, never into a wall), getting up if they sat; never out of a bed. A
  walk that runs into you for two seconds in a row is given up.
  They never push you: nothing of them exists on the server.
- **In lava or fire** they show the swirls of fire resistance; **under water**, those of
  water breathing.

Where the blocks are not loaded, they only stand or sit where they are, standing at night. With
`offlineLife` off, they sit on their spot.

### Far from the camera

Past 64 blocks they have no life of their own (`track/RestingLoop`): nothing is decided,
but once a second they are still kept out of water (below). They play one of the animations
distant mobs play (`track/MobAnimations`) in a loop around where they stand, on the ground
read there (`track/MobPaths`, read again every 30 seconds while some of it is missing),
sitting in some of its pauses by day. At night they stand in those pauses, or stay in their
bed until the morning if they are in one. All the loops together, riders' mounts included,
start at most two such reads a tick (`RestingLoop.READS_PER_TICK`), each copying the blocks
around on the game's thread first.

- Where none of the mobs' animations fits (indoors, on a roof, a balcony), they play a
  cramped one (`MobAnimations.CRAMPED`: a step or two and back). Where not even that fits,
  or while the ground is not read, they turn on their spot every 8 seconds, as mobs do, and
  sit in one stance out of three: never a statue.
- The loop starts wherever their life left them (beside the bed in the morning): they never
  walk back to their spot. Their spot stays the middle of where they may go: ground farther
  than `offlineRoam` from it is left out when the animation is chosen (`MobPaths.within`).
  Mounts do the same.
- Only a figure left standing in water when its rest place is found (`forgetShore`), or one
  that logged off flying and is put on the ground under it, is moved there.
- When the camera comes near again, their life goes on from where the loop left them.

### Ground and water

Whether they live or sit, they keep to the ground:

- Break the pile they sit on and they fall to the floor below; bury them and they reappear
  on top.
- Sitting with `offlineLife` off, their own spot wins again once it has room and something
  under it, since that is where they will come back.
- With nothing below down to the bottom of the world, they stay where they are.

They are kept out of the water, `offlineLife` on or off:

- Someone who logged off swimming or wading rests on the nearest place to stand within 10
  blocks of their spot (a bank or a beach, from the water's surface up to three blocks above
  it), decided once the blocks around are loaded. Living, their life and their loop go on
  from that shore; sitting, they sit there.
- With no shore that near, they get an oak boat on the surface, which carries them as a
  mount does (below), whether `showVehicles` is on or not. Once its water is gone, they are
  back on foot.
- One thrown into the water while their own spot is dry, with no shore within 10 blocks,
  stays in it.

Someone who logged off in the air (flying with an elytra, jumping, falling) rests on the
ground under their spot, or on the water under it as above.

Where they rest, when it is not their spot (`RestingPlayers.Rest`: the ground under it, the
shore, or the boat and the water's surface), is kept with the spot and saved in the file: the
figure is made again whenever they leave the nearest drawn and come back, or the world is
opened again, and starts there at once, near or far, its blocks loaded or not. Until the
blocks around the spot have been loaded once, the far world (Voxy or Distant Horizons) is
asked what is under it: a spot well above its ground rests on it, one on or over water in a
boat. That guess is not kept; the blocks decide again once they are there.

### Mounts

A player who logs off riding something keeps it when `showVehicles` is on
(`track/RestingMount`):

- The server takes the mount away with them, so this client keeps a copy of it as it last
  saw it (coat, saddle, armour) with their spot, and draws it under them, never as a
  remembered mob of its own.
- A server with the mod keeps its own copy with their last position and shares it, so a
  player who never saw them log off sees them riding too, when they are among that player's
  64 nearest (see [What is sent](#what-is-sent-and-when)).
- Players who shared their mount with another player rest on foot: the server leaves the
  mount to the other one.

With `offlineLife` on, the mount carries them about their spot, within `offlineRoam` blocks,
then rests a while and goes again:

| Mount | Near the camera | Away from the camera |
|---|---|---|
| Horse (any mount that walks) | Only where it has room for itself and its rider (0.9 blocks wide at most), worked out like a walk on foot | A loop on the ground read around the spot |
| Boat | On the water it floats on; stays put on land | A loop on the water |
| Happy ghast | Straight lines through open air, at most 24 blocks from its spot and 4 up or down | A loop in the air, at its height |
| Aircraft left flying | Round and round at its height, near or far: from its spot along the way it faced, at the pace it went (0.2 to 1.2 blocks a tick), round a point 16 to 48 blocks beside it | The same |
| Aircraft left still in the air | Hovers on its spot | The same |

Another mod's mount goes by what it is: a living one walks like a horse, or flies like the
happy ghast without gravity; a water creature stays put. A vehicle its rider steers, left off
the ground, is an aircraft (`RestingMount.kindOf`, `HOVER` or `CIRCLE`): one going at least
0.15 blocks a tick circles, as a plane cannot stop in the air, one slower hovers. How fast it
went is in its save; where the client never saw it move by itself (a vehicle the server moves,
a copy the mod moves), `RestingMount.keepMotion` writes there the fastest its rider went over
the last two seconds (`FarPlayer.Pace`): the last positions of a player logging off come to a
stop before they leave. Off the ground or not is the vehicle's own word while the server sends
it, else the server's last copy of it; a copy older than the flight (made while it stood) says
it stands, and it is found in the air once the blocks under it are known. Anything else
neither alive nor a boat (a minecart, a vehicle on the ground) stays where it was. In the saddle they look
around and raise their shield when hit; no bed, no chest, no sword. With `offlineLife` off,
rider and mount wait on the spot.

### Names

- Their name shows above them, followed by *(offline)*, as close as the game shows names (64
  blocks).
- Aiming at one from right next to it (3 blocks) shows under the crosshair when they were
  last seen, in the game's language (`ui/OfflineHud`). A player known only from the server
  shows the time the server saw them leave; *offline* without a date only comes from a file
  an older version saved.
- That time is kept in the file with their spot (`lastSeen`, milliseconds since 1970).
- `offlineNames` turns both off; `offlineTag` leaves the name and drops *(offline)* after it.

### In the player list

- The player list (Tab) lists them after those online (`ui/OfflineTabList`,
  `mixin/PlayerTabOverlayMixin`): every one known on this server, any dimension, the last to
  leave first, within the list's 80 rows, their head, their name in grey, and the bars of a
  player with no connection. An entry is kept per player while their skin stays
  the same.
- In a world played alone the game opens the list only when someone else is in it; with such
  players to list it opens (`mixin/GuiTabListMixin`, on the game's `isLocalServer` test there).
  Forge before 1.20.6 draws the list in an overlay of its own, which this misses.
- `offlineTabList` turns it off; the server's `offlineInTabList` too, for everyone with the mod.

### On the locator bar

- From 1.21.6 the game's locator bar points at every player online in the dimension, however
  far (60 million blocks). `ui/OfflineLocator` adds the players who logged off: the 16 nearest
  of those drawn, within *Player Render Distance*, before the game's own, so that a player
  online is drawn on top.
- The game draws them (`mixin/ClientWaypointManagerMixin` hands them over as the bar asks for
  its waypoints, never into the game's own list), in the colour it gives the player's id. Their
  icon is a hollow ring where a player online is a full dot, in three sizes by distance
  (128 and 332 blocks, as the game's): the style `livinghorizon:offline`, a resource of the
  mod's a resource pack may change. The smallest ring stays larger than the game's smallest dot:
  hollow, it would not read at 3 pixels.
- `ui/OfflineWaypoint` points at where they are drawn, between two ticks; the game's own
  waypoint points at a block, and would go in steps as they stroll near the player.
- The server with the mod says whether they may be there. One without it, or too old to say,
  leaves it unknown: they are then added only while the game shows waypoints of its own, since a
  server that turned the bar off sends none.
- With someone to point at, the bar takes the place of the experience bar, as with a player online.
- `offlineLocatorBar` turns it off; the server's `offlineInLocatorBar` too, for everyone with the mod.

## Distant mobs

Animals, villagers, golems, allays and named mobs stay visible once out of range, where they
were, playing an animation in a loop: a stroll of a few blocks, with pauses to graze or look
around, and back. No AI runs anywhere. The animations are written once
(`track/MobAnimations`), the blocks around the mob choose which one it plays, and each mob
starts its loop at its own moment, drawn from its UUID. `track/MobMemory` keeps them.

### Where the mobs come from

- **On a server with the mod**, the server shares the remembered mobs loaded anywhere with
  every player within 2048 blocks of them, every five seconds: position, kind, variant (horse
  coat, sheep colour, llama, rabbit, axolotl, parrot), age and what they wear, by the mob's
  UUID. Whoever was last near a mob leaves its
  position for everyone, and a mob gone from its loaded chunk disappears for everyone. The
  server shares the 31 mobs and the boats of `track/MobKinds.TYPES`, numbered in that order.
- **Otherwise**, each client remembers the mobs it met itself (the types in `mobTypes`), in
  `config/livinghorizon/mobs/<server>.json`. Every kind is in it by default, monsters too: one
  that despawned is forgotten like any other (below).
- **Land never explored**: a server with the mod also shares the animals the game will put
  in the chunks it has not generated yet, from the world's seed (see below).
- **Look.** A mob met up close keeps its exact look (the game's own save of it); one known
  only from the server is built from kind, variant and age, read off the game's thread
  (with `optBackgroundBuild`), since the server's first message can bring thousands. Its
  look is put into text only when the server says something new of it.
- **Saved data.** Kept as the game's tag, as it was saved or read, and never changed after:
  every copy is loaded from it, and a change (a pet sitting down) makes a new tag. It becomes
  text only when the file is written, every minute and when the world closes, on the files'
  thread (`track/SaveThread`): the game's thread only copies what the file keeps of each mob.
  What never shows (`MobMemory.UNSEEN`: a villager's memories, gossip and trades, which a
  scanned mob carries) is left out of the file, never out of the tag.
- **Opening.** The file is read on the files' thread too, and its mobs taken in on the first
  tick after (`MobMemory.adoptRead`): a mob met, shared or forgotten in between is newer than
  the file, which never brings it back. A save waits for the read first.
  A mob that leaves joins the list drawn at once, all those that left in one go added together.
- **Forgetting.** Coming back within range of a remembered mob that is not there forgets it.
  One seen to die, or taken out of the world where the server would still send it
  (`MobMemory.goneInSight`), is forgotten at once, and the server's words on the mobs gathered
  before that are not believed of it (`MobMemory.departed`, `SharedPositions.mobWords`).
- **Every kind of mob**, the game's and other mods', is shown from the start, walking, then left
  as the player sets it (`knownMobTypes`, offered once the game has registered them). Each client
  remembers other mods' mobs itself: the server only shares vanilla kinds.
- **Hidden kinds.** `hiddenMobs` beats every other choice, name tags included: a mob of a kind
  there (or of a mod named `modid:*`) is neither remembered nor drawn (`FarConfig.showsMob`).
- **Vehicles** that are neither mobs nor the game's boats (an aircraft, a car, a minecart) are
  told by what their class does, never by a list of ids (`track/Vehicles`): one whose class
  answers who steers it (`getControllingPassenger`, as a boat's does: Immersive Aircraft's
  planes, another mod's boat) is shown from the start; one that only places its riders
  (`positionRider`: a minecart, Superb Warfare's vehicles, Create's seats and moving
  contraptions, whose copies could cost a lot) is listed but waits to be chosen
  (`seatedVehicles`, kept by *Defaults* and a reset). Both methods are found on `Entity` by
  their shape, since their names differ between loaders. The class is the one the kind's
  renderer is declared for (`MobList.vehicle`, read from the game's map of renderers with
  Guava's `TypeToken`), so a kind is under the *Entities* tab of *Mobs & Entities...* from the
  start; a renderer declared for any entity tells nothing, and then the first one met does
  (`knownVehicles`; the *Mobs* tab holds the living kinds, mannequins excepted). A copy
  stands where it was left, as a boat does: no animation, and only this client remembers it.
  So a kind that is not alive, a boat included, is only *Shown* or *Hidden* there, never
  *Roaming* or *Still*.
- **Chained mobs** of other mods, a head pulling a line of body parts that are entities of their
  own (Alex's Mobs' anaconda, bone serpent, cave centipede and void worm), are told by their
  shape (`track/Segments`): the head and every part have a `getChild()` that returns an entity.
  Their parts are remembered even when they are not mobs (the anaconda's are bare living
  entities: a copy was a head alone), and none of them walks its loop: each link would stroll
  its own way and the body come apart. The whole chain stands where it was left. What a head
  hands its parts every tick and nobody saves (the anaconda's colour, a baby's size) is handed
  to the copies when they are built (`Segments.inherit`: up the chain by `getParentId()` to the
  head, then the part's `copyDataFrom(head)`).
- **Minecarts rolling on.** The server sends a minecart 128 blocks away at most (8 chunks, two
  less than an animal), but moves it in every chunk within its simulation distance of a
  player. One still moving when the server stops sending it rolls on along its rails
  (`track/MinecartCoast`: the server's rail physics, `OldMinecartBehavior.moveAlongTrack`,
  with its slopes, curves, powered rails and friction), while it stays within
  `getServerSimulationDistance()` of this player and on blocks this client has; off its rails
  it stops. In single player `ServerMobs` puts it where the server has it every few ticks, and
  its run ends once the server no longer moves it.
- **Mobs riding something** (a villager in a minecart, a cow in a boat) are drawn with their
  ride while the server sends them; only a stack with a player in it is left to that player's
  copy. A copy remembered riding keeps the id of the bottom of its stack (`Remembered.vehicle`,
  set by the scan too) and rides that one's copy (`MobMemory.ride`), seated and placed by the
  vehicle's own `positionRider`, wherever it goes; with no copy of it, it stays where it sat.
  The game makes a vehicle's passengers get off before it says the vehicle left, so
  `MobMemory.riders` keeps who rode what as of the last tick.
- **A save that fails.** On the client a chest boat or minecart has the game's own hold, 27
  slots, sized again only when it is loaded from a save, which the client never does: another
  mod's larger one that writes its slots one by one (Shippy Ships' galleon, 504) threw as the
  client saved it, and was never remembered. `EntityNbt.save` first makes the client's hold
  again, empty, at its size; the client never knows what is in it anyway. A kind whose save
  or copy still fails is not drawn far away, and the log says why, once per kind.
- **Other mods' mobs known by name**, through their mod's adapter
  ([Other mods' creatures](#other-mods-creatures)), get more: how they fly far away
  (`MobCopyCompat.flight`, read by `MobFlight`), and what their copy needs to be drawn the way
  their mod draws them (`prepareCopy`). Known now: the nine birds of
  [Ambient Birds](https://modrinth.com/mod/ambient-birds) (`compat/mob/mod/AmbientBirdsMobCompat`), which wheel
  in the sky, their copy told it flies past as Ambient Birds tells its flocks (wings out, and
  past its fade-in, or it would be drawn perched and invisible); and the crows, ravens and
  magpies of [The Graveyard](https://modrinth.com/mod/the-graveyard-fabric) (`compat/mob/mod/GraveyardMobCompat`),
  which wheel the same way, their copy put in the flight state the server would send (flapping:
  the state is not saved, and a copy kept the idle one).
- **Mobs this client made itself** (Ambient Birds' birds, which no server knows) can go where
  this client holds no chunk, which the server's never do. The game stops moving an entity
  there, and it would hang still for as long as the level lasts. Every half second the live
  mobs are looked at (`MobMemory.strand`): one outside the held chunks is remembered as if the
  server had stopped sending it, and its copy flies or walks on. Once its chunk is back and
  the game moves it again, the copy hands over to it, as to a mob sent again.
- **Mannequins** (from 1.21.9) are shown too, standing still: Distant Friends uses them as its fake
  players. Mobs in `stillMobTypes` (happy ghast, mannequin) stand still instead of walking
  their loop. A copy wears its mannequin's skin, from a player's name or a texture of a
  resource pack: the game looks it up when the copy is loaded, and `Puppets.skin` hands it
  over, since the game only does it in a tick a copy never runs. Its cape is hung from where it
  stands (`Puppets.cape`), where the tick would move it over time, or it would reach out
  towards 0, 0, 0.
- **Sitting pets.** A cat, wolf or parrot sitting when it was last seen sits in its copy and stays
  on its spot. The game saves a pet's order to sit from a field only the server has, so a save
  made on the client always stands it up: `MobMemory.onUnload` writes the pose the client sees
  (`isInSittingPose`) into the save's `Sitting` instead. In single player the server's pose is
  taken with each answer (below), and a copy walking up to its real pet sits or stands as it does.

### Animals of unexplored land

A chunk gets its first animals as the game generates it, from a random seeded by the world's
seed and the chunk's position alone (`NoiseBasedChunkGenerator.spawnOriginalMobs`). The same
draws are made for the chunks not generated yet (`track/SeedDraws`), so land nobody has explored
has its herds from afar, about where the game will put them.

- **How.** The biome is the generator's, read at the chunk's corner at the top of the world
  through the game's own zoom, as the game reads it; on 26.3 the animals and their odds are
  environment attributes, the dimension's then the biome's. The terrain is the generator's bare
  noise (`getBaseColumn`): no grass, trees or snow yet. A column topped with water or lava is no
  place for an animal, any other is, and a turtle only lower than the sea plus 4 blocks, as the
  game's rule says; the draws then go on as the game's do, so a herd stands where the game puts
  it wherever the bare terrain is right. Where the game turns a spot down for what the bare
  terrain lacks (no grass under it, a tree in the way), its draws and these part ways for the
  rest of the chunk: that herd is missing or elsewhere. The `seedmobs` game test generates
  a square of such chunks and counts how many stand within 2 blocks of the game's (about half).
- **Look.** The game draws a coat, colour or age with a random nothing can foresee: they are
  drawn from the mob's id, with the game's odds (a herd of horses one coat, a family of rabbits
  one fur, the first of a group never a baby; sheep by climate from 1.21.5). What the biome alone
  decides is the game's own answer, from the biome under the mob's feet: the climate of a cow, a
  pig, a chicken (from 1.21.5) or a frog, and, from the first of the group's for all of it, a wolf's
  coat (from 1.20.6) or a fox's. Those variants are saved by name: `MobKinds.NAMED` numbers them
  for the messages and the file, for the real mobs a server shares too. The `seedmobs` game test
  compares them with the game's.
- **Ids.** Each has a name-based id (version 3, from the seed, the dimension, the chunk and its
  place in it): the same every time, whoever works it out, and no mob the game makes has one
  (`SeedDraws.foreseen`).
- **Where.** Only a dimension of the usual terrain (`NoiseBasedChunkGenerator`, mobs not
  switched off by its settings, no ceiling) with mobs spawning (`doMobSpawning`, from 1.21.11
  where the game reads it there too).
- **The End.** The End (its own biome source, `TheEndBiomeSource`) gets no first animals: its endermen spawn
  round the players and despawn once they leave, so a generated chunk keeps none either. Its
  monsters are guessed instead (`SeedDraws.Source.filled`, `SeedDraws.filled`): three chunks in
  ten get a group of one to four of a kind its biome lists (endermen), on columns of land, drawn
  from the seed and the chunk, never the game's draws. Generated chunks are not left out there,
  only loaded ones. The enderman has a kind number (`MobKinds`) for that alone: a server never
  remembers nor shares a real one (`MobKinds.shared`). A server sharing its seed names the End's
  generator too (`minecraft:end`, `SeedDraws.END_BIOMES`), which a client builds again with the
  game's `TheEndBiomeSource`.

Three ways in, all of them the same draws:

1. **The server, around its players** (`track/SeedMobs`): within `seedMobRange` (512 blocks) of
   each player with the mod, on a thread of its own, a pass every five seconds, up to 2048
   chunks a pass, the nearest first, shared with the remembered mobs. Any server with the mod,
   the one in a world played alone included.
2. **This client, by itself** (`track/Foresight`): within *Mob Render Distance* plus 64 blocks
   (4096 blocks without a limit), so that the far terrain of Voxy or Distant Horizons has its
   animals as it is drawn: 1024 chunks at a time, as soon as the last are done (every five ticks
   at most), those within 75° of where the player looks first, then the rest, each the nearest
   first (`Foresight.around`), so that a wider *Mob Render Distance* fills in where they look
   within seconds; and through a spyglass, along where it looks, up to 256 chunks, where
   they are then drawn whatever *Mob Render Distance* says and chosen before any other. The
   spyglass asks every four ticks for 256 chunks, the line of sight first and then wider, half a
   degree at a time (`Foresight.coneChunks`, only the chunks in view), on threads of its own that
   never wait behind a scan (`SeedMobs` `URGENT`, `URGENT_DRAWS`); what it finds is made into
   remembered mobs at once, and again every five ticks while it moves.
3. **By hand**: *Guess Nearby Mobs* (a button next to *Scan Nearby Mobs*, or
   `/livinghorizon foresee [radius]`), every chunk within `foreseeRadius` (64 chunks, up to
   1024) not asked for yet, the nearest first, in parts of 4096 chunks, saying in the chat how
   far it got. The button opens `ui/ProgressMapScreen`, which stays open while it runs: *Start*
   (greyed while one runs, or once every chunk within the radius was asked for:
   `Foresight.guessedWithin`, counted from the bits of each 32-by-32 block), *Stop* (`Foresight.stop`:
   ends after the part under way), the radius, and how far it has come. The chunks are drawn in the
   world behind it as a distance is (`DistancePreview.showChunks`): the orange fence of the radius,
   and a green one along the edge between the chunks done and those left, worked out four times a
   second on at most 192 squares across. *Scan Nearby Mobs* opens the same screen; `MobScan` reads
   the saved chunks a part of 1024 at a time, the nearest first, marks each as read
   (`MobScan.Progress`) and drops what it found when stopped. The `scanprogress` scenario checks both.

Who works out what this client asks for:

- **A world played here or hosted on LAN**: the server in this game (`SeedMobs.foresee`), one
  request at a time on a thread of its own, the draws on half the cores (the game and its server
  keep the others).
- **Another server with the mod whose owner shares the seed** (`shareSeed`, off by default): the
  server sends it (a `SEED` message, every five seconds) with, for each dimension whose generator
  is the game's own, its noise settings and biome preset (`SeedDraws.vanillaKeys`: the overworld,
  large biomes or amplified, with no biome of a mod or a data pack, and the End). This client builds that
  generator again from the game's own registries (`SeedDraws.vanilla`, `VanillaRegistries`, a
  second or two the first time) and draws on a thread of its own. It knows only the chunks it has
  held itself; a chunk generated elsewhere may show its foreseen animals beside its real ones.
  The `seedmobs` game test checks that the generator built again draws exactly the server's.
- **Any other server** (without the mod, or that keeps its seed): this client too, from the biomes
  and the ground a far-terrain mod recorded (*Guessed without a seed*, below).

What this client foresees is kept per chunk, four numbers a mob (`Foresight.index`, 32 bytes): a
guess of 1024 chunks around finds about a million animals, some 40 MB. Only the nearest become
remembered mobs, every second (those where the spyglass looks first), as many as `maxDistantMobs`
lets be drawn, since no other could be; the others wait in the index. Which ones is worked out on
the thread the mobs are chosen on (`Foresight.wanted`, from a copy of the index made when a chunk
came or went: `Foresight.Wanting`), from the packed numbers: the nearest are selected
(`ByDistance.nearest`), never all sorted, and only those kept are unpacked. It is asked for at tick
18 of each second and taken in by the next ticks (`MobMemory.applyWanted`), so that the choice of
tick 0 has them. The chunks to ask for next (`Foresight.around`) are searched from where the last
search left off (`Foresight.Frontier`: how far from the player every chunk is asked for), not
from the player out each time.

The index is saved per world and dimension, apart from the mobs met
(`config/livinghorizon/foreseen/<server>/<world>-<dimension>.bin`, `Foresight.write`): on
leaving the world or the dimension, every five minutes, and once a guess is done. Gzipped, with
the chunks asked for (a bit each) and, per mob, its place among its chunk's draws (its id is
drawn again from the seed: `SeedDraws.id` keeps that place in its last 16 bits), where it stands
in the chunk to a 256th of a block, its height, kind, age and variant: about five bytes a mob,
some 5 MB for a guess of 1024 chunks around (a mob in the memory file takes a kilobyte). Read
again on coming back; in a world played here, the server first leaves out the chunks generated
since (`SeedMobs.unexplored`). *Forget All* deletes this server's files.

**Guessed without a seed** (`track/RecordedLand`). The seed is always the first choice; where none is
known, Voxy, Distant Horizons or Ecstatic still tells the biome and the top block of each column it
recorded (`FarWorld.surfaces`, `FarWorldSource.knowsBiomes`: Lodistance, Farfield and Far View
do not). The same draws are made on that land (`SeedDraws.Land`: the generator's, or the recorded
one) with a number of our own for a seed (`RecordedLand.seed`), so they are the same at each visit.
They are likely animals for the place, never the server's.

- **When.** Ten seconds after coming into a world or dimension (`SEED_WAIT`: a server sends its
  seed every five), and never where a saved file holds animals foreseen from a real seed. A server
  that shares its seed after all has what was guessed without it dropped (`Foresight.dropGuesses`).
- **What lives there.** A client is told a biome's name and colours, not its animals: they come
  from the game's own registries, by the biome's name. A mod's or a data pack's biome gets none.
- **Where they stand.** On the natural ground the game lets one animal or another spawn on
  (`RecordedLand.stand`, by the game's block tags), under grass, flowers or thin snow: never on
  water, a tree, a field, a road or a roof. The End's on end stone. Nothing under a ceiling, where
  the top of a column is that ceiling.
- **Land nothing is recorded of** is not marked as done: it is asked for again after a minute, then
  twice as long each time up to eight, or a minute after the player moved eight chunks.
- **Land seen already.** What is recorded was mostly travelled, so a chunk held is not left out for
  good as it is with a seed: only within the distance this server was seen to send animals to
  (`MobMemory.creaturesSeenWithin`). While it is held, none is drawn in it either way.
- **A server with the mod that keeps its seed** tells every mob around the player, those it foresees
  too: none of ours is added within that circle (`SharedPositions.told`).
- The columns are read 256 chunks at a time (`RecordedLand.Reads`), the middle of each first, an
  area of 4 by 4 chunks per task so that other reads get their turn, no farther than the far terrain
  is drawn. The thread the draws are made on waits for them, 20 s at most, never the game's: a chunk
  not read in time is unknown. The `noseed` game test checks it over a far
  terrain of its own, and over Distant Horizons' with `--with distanthorizons`.

- **Generated.** A chunk is left out once it has its animals. On the server: loaded, or saved in
  its region file past the step that puts them there. The region's header says which chunks are
  saved (read again when the file changes); the game's storage thread is then asked, in the
  background, the status each was saved at (`chunkScanner`, that one field). A chunk the game
  only began, around one it generated (up to `features` or `light`), still gets its animals
  later: those stay foreseen. Its own mobs are there once generated, remembered by the server
  like any other, and the client forgets those foreseen as it forgets a mob the server stopped
  sharing. The client never draws one in a chunk it holds, and drops those chunks from its index.
- **On the client.** *Show Guessed Mobs* (`seedMobs`, on, beside *Show Mobs*) hides them and stops foreseeing. The screens call them guessed mobs: a guess of where the world would put them, not a sighting.
  They are never saved in the memory file (the index has its own), those the server shares are taken only within
  *Mob Render Distance* plus 64 blocks, and they do not count in its 2000 mobs. The debug boxes
  and outlines show them in pink (*Foreseen Mobs*).
- **Meeting the real mobs** (`track/GuessMeeting`). A guess's id is not its real mob's, so nothing
  says which one it stood for. A guess drawn as its land becomes known (its chunk held, a real mob
  remembered in it, or the server's word) stays, waiting; one not drawn yet is never drawn there. A
  real mob of its kind sent within 10 blocks (`GuessMeeting.WITHIN`) is kept out of view while the guess walks up to it, as
  a copy walks to its own mob (the *Join* settings). `Pairing` hands out one guess each, the nearest
  first, one of the same age and coat before another. One only shared by the server, out of
  range yet, has its copy start from where the guess stands (`MobMotion.takeOver`). A guess none
  came for (missing where the server would have sent one, as any copy, or after 10 s where nothing
  can say) walks into a real one of its kind as close (*Join Within* if less): two guesses for one
  mob become one. Of several, it takes one the fewest guesses went to, then the nearest (`Pairing.join`):
  four for two sheep go two by two, not all to one. With none so close it goes where it stands. A guess
  not drawn for half a second (out of view, behind terrain) is let go at once, waiting or walking, and
  its real mob shown. With
  *Join Within* at 0, and for endermen, guesses are dropped as their chunk comes in. The
  `guessmeeting` game test flies up to herds and follows each guess.

### Scanning nearby mobs

*Scan Nearby Mobs* (a button in the settings, or `/livinghorizon scan [radius]`) reads the
mobs of every chunk within `scanRadius` chunks from the world itself (`track/MobScan`) and
remembers them at once, with no need to walk there. Single player only.

- Chunks the integrated server has loaded give their mobs as they are. The others are read
  from the save, the way the game reads a chunk's entities, without loading or generating it.
- A remembered mob in the scanned chunks that is not found any more is forgotten.
- On another server there is nothing to read: the server only sends the mobs near you, and a
  server with the mod is what shares the others.

### Following the server in single player

In single player the server runs in the game itself. Four times a second it is asked where
the remembered mobs are (`track/ServerMobs`), the guessed ones left out: the server never has
them. Its answer is applied to the mobs it found, and to those it moved the time before.

- The ones it still moves (past the distance it sends them at, but inside the simulation
  distance) are followed by their copies, at its pace and facing the way they face, with no
  animation of their own. A copy away from its mob (it strolled before the server moved the mob
  again) walks to it, never faster than the mob itself goes and its kind's walk together
  (`MobMotion.followPace`).
- A pet sits or stands as it does there, which the client is never told once it is far.
- One that dies there is forgotten, and what the server shared of it before is set aside until
  it says something new: read again, it brought the copy back for a few seconds.

Without this, the copy would stand where the mob was last seen while the real one wandered
off, then run or jump to it once it was sent again.

### Ground and animation

Once its copy is drawn, the blocks within 8 blocks of a mob (a square of 17 by 17 columns,
`track/MobPaths`) are read, a few mobs per tick, from loaded chunks or from the far world
(Voxy, Distant Horizons, Lodistance, Farfield, Far View or Ecstatic): the loaded sections are copied on the game's thread
(`track/BlockCopy`) and the ground and animation worked out on `track/GroundWork`'s threads,
so the answer comes a tick or so later. They are read again when the mob moves, and later and later while
columns are missing; a ground read whole is saved with the mob and used at once next time.
Mobs that stand still and mobs the server moves read nothing, phantoms and ghasts fly (see
below), and other flyers and swimmers get a flat disc at their own height.

- **The ground**: in each column, the floor nearest the mob's height with room above it.
  Grass, flowers, crops and snow layers count as air; a path dug with a shovel counts as
  ground; water, leaves, fences and walls are not ground. Voxy gives every block of the
  column, Distant Horizons only its top one, Lodistance up to three runs of blocks, Farfield its
  top one, Far View its top one and, under trees, the ground and where the leaves start, Ecstatic only the height of
  its ground.
- **Choosing an animation**: every animation is laid on that ground, turned eight ways and
  mirrored. It fits when it never leaves the ground and never climbs or drops more than a
  block at a time: never off a cliff, never over a fence. Those at least 0.6 times as wide as
  the widest that fits are kept and the mob's UUID picks one; with none, the mob turns on the
  spot.
- **Playing it**: nothing is computed but a point of the animation (`track/MobMotion`). Head
  glances come at their own pace; animals graze in the pauses the animation marks for it.
- **Gaits** (`track/MobGait`): each kind covers the way as its real one does. Most walk.
  Slimes, magma cubes and rabbits hop: still on the ground between two hops and along an arc
  in the air, a slime stretching as it leaves the ground and squashing as it lands, a
  rabbit's legs kicking. A chicken flaps while it steps up or down a block. The ender dragon
  beats its wings at the pace its own tick gives them (slower the faster it flies, quicker as
  it climbs) and records its heights and headings each tick, which its renderer reads to turn
  its body and bend its neck and tail; its yaw points behind it, so `MobMotion` turns what it
  reads from it and writes into it by 180 degrees (`MobGait.backwards`). Impostors are baked
  with all of it at rest; the dragon is never one (`GhostRenderer.unpictured`).
- **Flying** (`track/MobFlight`): a phantom circles 5 blocks above where it was last seen, 7 to
  13 blocks out, either way round, now wider, now tighter, rising and dipping; a ghast drifts
  in slow loops within 10 blocks of its spot, 3 up or down; a bird of another mod
  (its adapter's `flight`) flies figures of eight 6 blocks above its spot, 6 to 11 blocks out, at a bird's
  pace (0.22 blocks a tick, Ambient Birds' own), 2 up or down; the ender dragon soars in rounds
  30 to 45 blocks out, either way round, at 0.45 blocks a tick, climbing and diving 5 blocks on
  either side. Like an animation, where it is
  comes from its UUID and the clock alone, and no ground is read. It faces where it flies and
  tilts as it climbs or dives, and flies back to its spot as the player comes near.
- **No teleporting**: when the server reports a drawn mob somewhere else, its copy walks to
  the new spot in a straight line (the ground there is read again meanwhile), then plays the
  animation chosen there.

### Handing over to the real mob

- **The near zone.** A copy is never drawn where the real mob would be sent
  (`MobMemory.nearRange`): the smaller of how far the server sends that kind (the *Entity
  Distance* slider in a single player world) and the server's view distance, less 16 blocks,
  never under 24. There the copy would stand where the real mob is not, close enough to walk
  up to. The simulation distance does not shrink that zone. With the debug boxes on, it shows
  as "too close for a copy".
- **The server's view distance, not the render distance** (`track/ServerView`). The game's
  effective render distance is both in the game alone. Bobby makes it the client's whole
  setting, since it draws the chunks it saved past the server's; those hold no entities. What
  is about terrain (far depth, the ground under a mob, birds) reads the render distance; what
  is about entities the server sends (this zone, a far player lost inside it) reads
  `ServerView`, the render distance cut to the view distance the server announced.
- **Coming back.** Coming up to the distance where the server starts sending a mob
  (`MobMotion.home`), its copy is drawn back from its animation to where it was last seen:
  the pull starts 48 blocks before that distance and is whole 8 blocks before it. When the
  server sends the real mob, the copy walks the rest of the way up to it (faster the farther
  it is) while the real one is kept out of the frame. The real one takes over once both stand
  in the same place, or after 6 seconds. This is the one time a copy is drawn in the near
  zone. A copy not drawn, not a living mob, riding or ridden, or more than 48 blocks from the
  real one is forgotten instead, and the real mob shows at once.
- **No gap.** A mob the server still sends but the game does not draw (past the *Entity
  Distance* slider, or in a part of the world it does not draw) is drawn by the mod. The
  moment the server stops sending it, its copy takes its place, in the same frame (on the next
  ticks only when a crowd goes at once).
- **Sending distance.** In single player it is the server's own, scaled by the *Entity
  Distance* slider. On another server, how far it sends each category of mob is learnt from
  what it sends, up to the game's tracking range for the type (vanilla: up to the view
  distance; Paper: 48 blocks for animals). A copy is only judged missing well inside that
  distance, never just because its chunk is loaded.

### How many are drawn and animated

- `maxDistantMobs` of them are drawn at once (512, up to 4000 on the slider, more when typed, then no limit at the slider's right end): the nearest remembered
  ones, one already drawn counted a tenth nearer (`MobMemory.rank`), and the last places, one in 32, kept
  for those already drawn (`MobMemory.taken`), or those about as far as the last allowed came and went at
  every choice: with more mobs than places, a few fewer than the limit may be drawn. Past `mobMaxDistance` (512 blocks) none are drawn. Both that distance and the near zone
  are applied after the choice, so copies there still take places and fewer may show.
- With `onlyOverTerrain` (*Only Over Terrain*, in *Debug Options...*, on), a mob is drawn only where terrain is drawn
  under it (`compat/terrain/world/DrawnGround`): a chunk the client holds (its chunk source says, not the
  level, which says yes for all) within its render distance, measured
  as the game picks its sections, or else a chunk the far world has terrain in, within Voxy's or
  Distant Horizons' own render distance (`FarWorld.drawnDistance`). The far world is asked a
  chunk at a time, on four threads of their own (`FarWorld.ground`), 256 chunks at most waiting,
  each answered as it comes. Distant Horizons is asked through its database (`DistantHorizonsSections`):
  it keeps its terrain by sections of 4 by 4 chunks, with how far each column was generated, and
  one small query a section says which of its chunks hold terrain. Where it has no such section, its
  coarser ones are asked, one level after the other (a column of them stands for several blocks);
  from 3.5.0 the holes of a section are looked for there too, since it draws those in them; a column read through its API
  loads or builds the section's terrain, a quarter of a second each. A version whose classes
  differ reads columns instead, as Voxy does. Any read of the far world that finds blocks (a
  mob's ground, most often) notes its chunk as terrain too (`DrawnGround.noted`). A chunk found
  empty is asked again after 1, 2, 4... up to 10 seconds, as the far world fills in after a world
  is opened, and all of them at once when one turns out to hold terrain; one with terrain stays
  so until the world changes. Never a blink: only a "no terrain" answer hides a mob; while its
  chunk has no answer yet (or the far world's reads are paused), it stays as it was the frame before
  (`DrawnGround.Decisions`, by the mob's id, shared by the real mob and its copy). The game's
  chunks within three of the edge of its render distance are asked ahead, so the answer is there
  before a mob or the edge crosses them. The debug marks call a hidden one *over the void*.
- With `hideUndergroundMobs` (*Hide Underground Mobs*, off by default; its key flips it), mobs
  and entities underground are left out before the nearest are picked, so their places go to
  those on the surface (`track/Underground`). Underground is no sky light where it stands and a
  block above it that blocks the view (`canOcclude`): sky light also fades to nothing deep under
  water, and the roof keeps a fish deep in the sea drawn, and a mob at the bottom of a ravine.
  It is read as the mob unloads, from the chunks this client holds (asked of the chunk source,
  never `ClientLevel.hasChunk`), and saved with it (`Remembered.underground`). One never met
  (the server's word, a scan) is read once a second, 512 at most, once its chunk is held, or
  from the far world: its top block 6 or more blocks above the mob, neither leaves nor water;
  with no answer it is drawn, and the far world is asked again a minute later. A mob the server
  moves is read again where it is now. The real mobs the mod draws are read again whenever they
  move to another block. Only in a dimension with sky light and no ceiling
  (`Underground.applies`): in the Nether everything is under the bedrock roof, and the End has
  no sky light to read. The guessed mobs are never read: the world puts them on the surface.
- A mob smaller on screen than `animationMinPixels` (10 pixels; 0 always animates; its height
  or width, whichever is larger, and never under `minApparentPixels`) stops walking about
  (`optStillTiny`): its animation's clock stops (`MobMotion.held`), so it stands where the
  animation had it and goes on from there, with no jump, once played again. What still moves it
  (the server, walking back to its spot) moves its legs too: a mob sliding with its legs at rest
  looked like a glitch. Its `tickCount` goes on every tick, still or not: the game plays idle
  movements at `tickCount` plus the frame's part of a tick, and a stopped `tickCount` made them
  run one tick's worth and snap back twenty times a second, a trembling mob. It resumes at that
  size plus a quarter and a pixel, so it never flickers. Sizes use the field of view the frame
  is really projected with (`DepthFar.pixelsPerRadian`), so a spyglass's zoom counts.
- `animationMaxDistance` (blocks; 0 is no limit) stills every mob past it, however big
  (`MobMemory.isStill`).
- A still copy standing with nothing left to walk or turn (`MobMotion.settled`) is looked at once
  in sixteen ticks, each on a tick of its own (by its id): with Mob Render Distance at 4000 blocks
  and the land's animals guessed, tens of thousands far off would otherwise be gone through every
  tick. In between it is not touched at all: the ticks it rested are counted, and its clocks
  (tick count, legs, the animation's) are made up all at once (`MobMemory.catchUp`,
  `MobMotion.rest`) before it is drawn as a model or looked at again, so its idle movements do
  not snap back. A simplified image needs neither: it is baked with no age and its legs at rest. One that moves (the server's, one called back to its spot) is moved every tick:
  looked at once in sixteen, it went in jerks.
- Copies are built (`MobMemory.build`) within 2 ms a tick, those in front of the player first
  (70° either side), each the nearest first. A short saved text (a foreseen mob, one built from
  what the server said) is read at once: queued on the game's background executor, it waited
  behind the world being generated, a few copies a second.
- With `optFreezeHidden` (*Debug Options...*, on by default), a copy not drawn for half a
  second (out of view, hidden, too small) is not ticked at all until it is drawn again: no
  animation, no ground read, only moved where the server says it is. The tick passes it over
  like a resting copy, without reading it (`Glance.rest`), and the frame that draws it again
  ends that (`MobMemory.thaw`): the ticks it stood are made up as ticks standing
  (`MobMotion.rest`), so it walks on from where it was, without a jump. With every copy
  walking (*Min. Animated Size* 0, *Animation Distance* unlimited) 3,700 copies took 4 to 8 ms
  a tick in a player's log, 60 to 300 of them drawn; here 7 ms without the switch, 0.2 with.

### Entity Model Features, Entity Texture Features and Fresh Animations

The figures are drawn by the game's own renderers, so a mod that changes those changes the
figures too: EMF's models and its animations (Fresh Animations), ETF's random and emissive
textures. The `entityfeatures` game test runs with them (`--with
entitytexturefeatures,entity-model-features --pack fresh-animations`). What they need of a copy:

- **Its id**: ETF picks a mob's texture from its UUID, which a remembered copy keeps (it is read
  from the mob's saved data), so a copy wears the texture its mob wore.
- **In water**: EMF's animations ask the entity, not the render state, whether it is in water.
  A copy is in no world and never ticks, so a fish's copy is put in water once, when it is made
  (`Puppets.inWater`), or Fresh Animations lays it on its side, flapping.
- **Seated**: a pack's `is_riding` reads the entity too (`EMFMath.isRiding`), and a figure the mod
  draws seated (a player who logged off, sitting on the ground or on its mount; before 1.21.2 any
  figure in the riding pose, a far player drawn on its mount too) rides nothing the game knows of.
  `EmfMathMixin` answers true for it (`MobCompats.animatesSeated`, `EntityModelFeaturesMobCompat.animatesSeated`,
  `Posture.drawnSeated`). The entity itself never says it rides: other mods walk a passenger's
  vehicles (`getRootVehicle`), and a far player on its mount, said to ride with no vehicle,
  crashed Hybrid Aquatic (NeoForge 1.21.1).
- **Before 1.21.9**, ETF and EMF only act inside the game's own draw of an entity, which tells
  ETF which entity it draws; the mod draws through the renderer, and tells ETF itself
  (`EntityTextureFeaturesMobCompat.drawing`), as that draw does.
- **Impostors**: the texture ETF picks is in the impostor key (see
  [Same look, same picture](#same-look-same-picture)), and so is the model EMF picks when a pack
  gives a kind several (`EntityModelFeaturesMobCompat.modelVariant`: its model root's picker, ETF's
  `ETFVariantSuffixProvider.getSuffixForEntity`; Fresh Animations picks a cow's, a pig's, a
  villager's from the block under it). A model EMF changes on a resource reload is baked again:
  the fingerprint on disk holds the packs.
- **Baked standing**: EMF plays Fresh Animations on the entity's own stride and whether it is on
  the ground, not on the render state's. `ImpostorAtlas.steady` stands the figure on the ground and
  sets its own stride (`ImpostorAtlas.stride`: rest, or the step of a walk) while it is baked:
  a copy is not on the ground, and a cow was pictured as if it jumped, head down and hindquarters
  up; a mob baked mid-stride had its legs apart in some views. Its age is left alone, since Fresh
  Animations lays a pig down on timers counted from it, and a mob is turned in its state only,
  since Fresh Animations smooths a body turning: turned on the entity, a cow seen from behind was
  pictured from the side. EMF's own pause (`pauseAllCustomAnimationsForEntity`) is no answer: its
  models stand upright without their animations, bodies vertical.
- EMF slows the animations of far entities on its own (*Animation LOD distance*, in its
  settings): far copies animate at its pace, as far entities of the game do.

### Other mods' creatures

Everything the mod does for another mod's creatures goes through one adapter per mod in
`compat/mob/mod/`; the rest of the mod asks `MobCompats`, never a mod by name. Supporting a mod is
one adapter class and one line in `MobCompats.KNOWN`: the `creature-mod` skill holds the
causes that come back, how to write one and how well each is supported.

- **Roles.** An adapter takes only the roles its mod needs, each a small interface whose hooks
  do nothing unless overridden: `MobCopyCompat` (`flight` by type id, `prepareCopy`, `animate`,
  `saved` and `loaded` around a copy's data: the copies, made from saves and never ticked), `MobDrawCompat` (`leftToGame`, `drawn`, `drawing` around each figure
  before 1.21.9, `drawDeferred`: a figure drawn outside the game's own draw of an entity),
  `MobLookCompat` (`picturedFromHeights`, `lookHash`, `modelVariant`, `reloaded`) and
  `MobTextureCompat` (`wornTexture`: what tells two pictures apart), `OfflinePlayerLookCompat`
  (`seenLook`, `dressOffline`, `leftServer`) and `OfflinePlayerTickCompat` (`beforePuppetTick`,
  `afterPuppetTick`: players who logged off). `MobCompats` says how answers combine (any
  true, first not 0, each handed the last). A new role is an interface and a line in
  `MobCompatRegistry.ROLES`.
- **Made only when installed.** Each line of `KNOWN` names the mod, how it is found (its mod id,
  or its classes for Entity Texture Features and Entity Model Features) and the adapter's
  constructor, run only then, which reaches nothing of the mod: an absent mod costs nothing.
- **One way to reach a mod.** Every adapter extends `ReflectiveMobCompat`: its `link()` looks the
  mod's classes and members up once, from any thread, the first time they are needed; a version
  it does not know is said once in the log ("found, but not the version this mod knows", and what
  is lost) and the adapter is off; a call that throws later turns it off the same way (`fail`).
  `cover` names the mod's entity class. Stonecutter's branches for a mod stay in its adapter.
- **Per class, once.** A hook that takes an entity is asked only of the adapters in its role that
  cover its class, worked out the first time that class is met and kept in a `ClassValue`, in an
  array of the role's own type: empty for the game's own mobs unless a mod covers every entity
  (Entity Culling, ETF). A role no installed adapter takes returns at once, without looking at the
  class. These are asked for every figure, every frame, of thousands of copies: never a loop over
  every adapter, a map lookup, an allocation or a reflective lookup per call.
- **Client only.** A dedicated server never loads an adapter; `MinecraftComesAliveLook`, which reads MCA's
  player data on the server, is not one.

| Mod | Adapter | Roles: hooks |
|---|---|---|
| Ambient Birds | `AmbientBirdsMobCompat` | copy: `flight`, `prepareCopy` |
| The Graveyard | `GraveyardMobCompat` | copy: `flight`, `prepareCopy` |
| Ice and Fire | `IceAndFireMobCompat` | look: `picturedFromHeights` |
| Entity Culling | `EntityCullingMobCompat` | draw: `drawn` |
| Valkyrien Skies | `ValkyrienSkiesMobCompat` | draw: `leftToGame` |
| GeckoLib | `GeckoLibMobCompat` | draw: `drawing` (its state's light, 1.21.5 to 1.21.8) |
| Lycanites Mobs | `LycanitesMobCompat` | draw: `drawDeferred` |
| FAUNA Engine (Book of Dragons) | `FaunaEngineMobCompat` | draw: `drawing` |
| Cobblemon | `CobblemonMobCompat` | copy: `saved`, `loaded` (a Pokémon's species and aspects, which its client-side load throws away) |
| Useless Reptile | `UselessReptileMobCompat` | copy: `animate` |
| Entity Texture Features | `EntityTextureFeaturesMobCompat` | texture: `wornTexture`; draw: `drawing` (before 1.21.9) |
| Entity Model Features | `EntityModelFeaturesMobCompat` | look: `modelVariant`, `reloaded`; draw: `animatesSeated` |
| Minecraft Comes Alive | `MinecraftComesAliveMobCompat` | look: `lookHash`; offline look: `seenLook`, `dressOffline`, `leftServer` |
| Epic Fight | `EpicFightMobCompat` | puppet tick: `beforePuppetTick`, `afterPuppetTick` |

## Birds

Purely a picture, on this client (`ambient/Ambience`): nothing is spawned and no AI runs.

| Kind | `hiddenBirds` id | Where and when |
|---|---|---|
| Flocks | `flocks` | Crossing the sky |
| Geese | `geese` | Flying in a V |
| Birds of prey | `raptors` | Circling |
| Seagulls | `gulls` | Over the coast, landing on the beach now and then |
| Pigeons | `pigeons` | Sitting on tall buildings |
| Robins | `robins` | Hopping in fields |
| Tits | `tits` | In the trees |
| Ducks | `ducks` | Swimming on lakes and rivers |
| Bats | `bats` | At night, some hanging under leaves and roofs |
| Parrots | `parrots` | Now and then |

### Behaviour

- Robins and tits fly off when you come within 7 blocks and land 12 to 22 blocks farther.
  Pigeons circle and land back on their perches; gulls on the beach take to the air again.
- Ducks never let you near: they take off together for farther along the water, or for
  another water known around.
- Birds that leave never vanish at once: they scatter and shrink away. All of them go at
  once only when the world changes or the birds are switched off. Birds live in the
  Overworld only.

### Where they go

Where each kind goes is read off the terrain a few columns at a time: from the chunks loaded
here, or farther from the far world (`compat/terrain/world/FarWorld`, which reads Voxy through
`VoxyWorld` or Distant Horizons through `DistantHorizonsWorld`, its public API). Robins look for crops or
farmland, tits for leaves, ducks for water, pigeons for a man-made block well above its
neighbours, gulls for a beach, shore or ocean biome.

### How they are drawn

- **3D** (`birdStyle` = `3d`, the default): small models (`ambient/BirdModels`) made of boxes
  in pixels, like the game's mobs, coloured box by box over a feather grain
  (`textures/misc/birds_3d.png`). The wings beat and bend at the tip, perched birds stand on
  their legs, ducks float. Past the impostor distance they are pictures of themselves (see
  [Impostors](#impostors)).
- **2D** (`birdStyle` = `2d`): pixel sprites from `textures/misc/birds.png`
  (`ambient/AmbientRenderer`). Flying, seen from above, one plane per wing; perched, seen from
  the side, facing the camera.
- Bats and parrots are the game's own either way.
- Without a far-terrain mod (`FarWorld.installed`), the game's fog ends at the render distance
  and paints a bird past it the colour of the fog, a pale ghost against the sky. Birds then live
  and are drawn within the render distance only (`Ambience.seenWithin`): with 800 blocks of
  *Bird Distance*, three groups in four used to fly where nobody could see them.
- A 3D bird is measured for its picture as a mob is, by its largest size (`AmbientRenderer.extent`):
  its wingspan flying, its own body perched (`Meshes.perched`, 0.65 to 0.8 of its wingspan).
  Measured by its wingspan perched, it stayed a model a quarter to a half farther than *Simplification Size* says.
- A 3D bird is one piece of geometry: its boxes are turned into faces once per model
  (`AmbientRenderer.Meshes`: positions, grain, normals and colours), and each frame only
  writes them, its wings turned on their hinges as they are written.
- Birds past the render distance in open sky leave the far terrain's depth alone
  (`ambient/OpenSky`): once a second the far world is asked, off the game's thread
  (`FarWorld.blocked`), whether its terrain stands on the line from the eye to 8 blocks under
  each of them. A bird found clear only pushes the far plane out (`GhostRenderer.noteFarthest`)
  while the camera stays within 6 blocks of where it was asked from, for 3 seconds at most;
  otherwise, or under Distant Horizons' fade (`FarDepth.fadesOverFigures`), it asks for the far
  depth around it (`FarDepth.around`, `needed`) as any far figure does.
- Birds fly past the render distance whatever else is shown: the far terrain's depth, the far
  plane and the far fog follow `FarConfig.anyFar` (the distant figures or the birds), so a bird
  hides behind the far terrain even with every distant player, mob and entity off.

### Calling birds

`/livinghorizon bird <kind>` calls a group of that kind at once, whatever the pace, the hour
or the weather (`Ambience.summon`).

- Those that fly come within 100 blocks.
- Those that perch go to the place the player looks at, up to 128 blocks away, when it suits
  them (a tree for tits, water for ducks, a field for robins, a tall building for pigeons,
  the coast for gulls). Otherwise they go to the nearest such place around, never close
  enough to take fright at once.
- The chat says when there is no such place, or when that kind is switched off.

## Impostors

In game: four settings, each on by default and on its own, each a mode (`Simplification`: *OFF*,
*Classic*, *Octahedral*; the birds *OFF* or *Classic* only): *Simplified Mobs* (`impostors`),
*Simplified Birds* (`impostorBirds`: the 3D birds, whatever else is drawn far away, so the
pictures are baked with nothing but birds on, `FarConfig.birdImpostors`), *Simplified Entities* (`impostorEntities`: boats, vehicles and mannequins, the
*Entities* tab of the list of mobs, `GhostRenderer.creature`) and *Simplified Players*
(`impostorPlayers`). Past `impostorDistance` blocks, a distant figure is not extracted and
submitted as a model: a flat picture of it, always turned to the camera, is drawn instead
(`render/impostor/ImpostorRenderer`). A figure 200 blocks away is a handful of pixels tall, so the
picture loses nothing, and the game no longer builds a render state and a model for it every
frame. A boat or a vehicle is pictured from every height, as a phantom or a ghast is
(`ImpostorViews.HEIGHTS`): an aircraft flies overhead, and a parked one is seen from a cliff.

### Octahedral impostors

A kind in the *Octahedral* mode (`Simplification.OCTAHEDRAL`, each kind's default: mobs, entities and
players each on its own, never the birds; *Octahedral Settings...*, `ui/OctahedralScreen`, and the same
rows on Sodium's page) bakes its figures into an octahedral sheet instead: `impostorOctaGrid` by `impostorOctaGrid` frames (8 by default, 4 to 16) over the
half sphere above the figure, unfolded on a hemi-octahedron, the edge of the grid on the horizon
and its middle straight above (`ImpostorViews.frameDirection`). Each frame is drawn round the
figure's middle. A frame is a whole 64-pixel tile, baked at the size a classic view is, eight
tiles a row, the rows stacked (`ImpostorPixels.octahedral`, `stack`; `ImpostorViews.frameX`,
`frameY`): a sheet of grid 8 is eight rows of tiles tall, of grid 16 thirty-two. At 32 pixels, four
frames to a tile, a face (a villager's eyes and nose, a pig's snout) was lost in a blur.
Such a sheet takes a run of tile rows that tall (`tall`) on the pages every kind shares, counted
as many rows against the budget, and the files on disk hold them as they are. The disk's fingerprint says how they
were baked (the `octahedral` line, with the frame's side: sheets of an older layout are baked again).
An octahedral sheet has a key of its own (`ImpostorKey.octahedral`: the classic key, the grid,
for the shader or a pack, with normal maps or not), so classic and octahedral sheets live side by
side, in the pages and on disk: switching the mode, the grid or the normal maps only changes which
keys are asked for (`ImpostorAtlas.shown`) and bakes nothing already baked. A page gets its normal
map with the first sheet that has one. Turning a shader pack that reads normal maps on or off still
bakes every sheet again (`relief`).

**Drawn by the mod's shader** (no shader pack): a render type of its own (`OctahedralImpostors`),
one pipeline per variant of the options, made the first time it is drawn, so that an option off
costs nothing. The CPU writes four vertices per figure that differ only in their corner: its
middle, its yaw and the grid (in the colour), its size and where its sheet is. The vertex shader
(`octahedral_impostor.vsh`, the maths in `include/octahedral_impostor.glsl`) turns the quad to the
camera, folds the way to the camera onto the grid and picks the frames:
- *Blend Views* (`impostorOctaBlend`, `BLEND`): the three of the half cell it falls in, with
  their weights; off, the nearest of the cell's four corners by angle.
- The fragment shader reads each frame where the line of sight meets its plane. *Parallax*
  (`impostorOctaParallax`, `PARALLAX`) moves that point, in one step, to where the frame's depth
  puts the surface. The depth is the blue of the normal map, or the alpha of a packed page (below):
  0 at the front of the frame's sphere, 1 at its back, read filtered as the page's sampler filters it.
  The normal's part towards the camera is worked out from red and green.
- The frames' coverages are blended, each read back from the alpha the page stores (a steep ramp
  through `ImpostorPixels.CUT`, 0.1, at half coverage: none at 0, all at 1), and the figure is kept
  where they cover half: one frame alone is cut where the game cuts a classic picture, and a frame
  weighing little leaves no fringe round the others. The `octafront` scenario checks it.
- Each frame is read texel by texel (`octaTrimmedTexel`, `texelFetch`), from the mip level whose texels are
  nearest a pixel's size on screen, rounded to the finer one, worked out from the frame's plane: as
  the game reads a model's texture, never blended with the texels round it nor with another level.
  The levels of an octahedral sheet's colours are crisp (`ImpostorPixels.crisp`): each pixel the colour
  most of the four below it have, its alpha their coverage. Filtered and averaged, a picture was half
  as sharp as its model far away, a villager's eyes and a pig's snout a blur.
- *Normal Map* (`impostorOctaNormals`, `NORMALS`): frames baked lit evenly, their normals turned
  into the world's and lit with the game's two lights; off, baked with the game's shading and no
  normal map (no parallax, whose depth it holds).
- **Packed** (`ImpostorAtlas.PACKED`, `PACKED`): with normal maps, a sheet's colours, normals, alpha
  and depth share one texel (`PackedTexels`): red the colour's place in the sheet's palette, green
  and blue the normal's five bits across and down (hemi-octahedral, 31 steps, a face seen straight
  on exact) with three of the alpha's six bits over each (the values the ramp stores, the cut
  exact), alpha the depth. The palette, 256 colours, then the frames' rectangles (`TrimmedFrames`),
  is a row beside each of the sheet's tile rows in a texture of the page's own (`TABLES`), which
  the shader reads by the normal map's name. Half the memory of the colours and a normal map. A
  frame's colours are those of the figure's textures (crisp levels), 3 to 116 for most of the game's
  mobs; a look of more (see-through layers blended over others, a skin of many shades: the creeper's
  576; most mobs of a painted resource pack, Default HD 128x's pig 5 885), or one with a glow layer
  (below), is not packed (`MANY_COLOURS`): its row is given back once its pixels are worked out and it is placed on a page
  with normal maps, trimmed all the same. Each layout (`PLAIN`, `NORMAL_MAPPED`, `PACKED`) has pages
  of its own, and the variant of the shader follows the page, never the options alone. Sheets saved
  before are trimmed, and packed where they may be, as they are read (`ImpostorDisk.trimmed`). The
  screens cannot show a packed page as it is, nor any trimmed sheet: `ImpostorPreview` reads the page
  back when one asks, a packed one with its tables, and shows its colours, each sheet laid out again
  untrimmed for the impostor screen from the rectangles its `Sheet` keeps.
  Measured with the `octafront` and `octahard` scenarios: the pictures change by less than a level
  on average. A byte of normal (15 steps) changed them as little; four bits of alpha moved the
  outlines by a pixel here and there, so the alpha keeps the ramp's own values (6 bits).
- **Trimmed** (`TrimmedFrames`): every octahedral sheet's frames, whatever its layout, keep only the
  rectangle of their tile where some alpha shows at any level, its edges on multiples of 8 pixels (a
  texel of every level), packed in shelves, the tallest first, across the sheet's 512 pixels: a grid
  of 8 takes 3 to 6 tile rows instead of 8. A sheet's colours and its normal map are cut by the same
  rectangles. Each frame's rectangle is one value (where it starts in its tile, its size, where it
  went): a texel of the sheet's table after the palette's 256 colours, empty without a palette, on a
  plain or packed page (`TABLES`, the shader's `Sampler1`); beside a normal map, which leaves no room
  for a table and is `Sampler1` itself, its four bytes in the alpha of the normal map's first texels
  (`TrimmedFrames.inAlpha`, `octaNormalMapRect`; the shader reads no other alpha there). The shader
  reads its rectangle (`octaRect`), a texel only inside it (`octaTrimmedTexel`), and blends the
  parallax's depth by hand between the four texels round the point (`octaTrimmedDepth`, from the
  packed page's alpha or the normal map's blue), as the page's sampler read it before: the nearest
  texel magnified, two levels blended farther (read at one level only, a texel here and there moved
  across the figure); kept in the rectangle within 3 texels, the depth the tile's bled border held,
  and the frame's plane farther. Where a shader pack draws the nearest frame through the game's
  sampler (without live tiles, below: `ImpostorRenderer.quad`), the quad covers the frame's
  rectangle, `INSET` in, from the rectangles kept on the CPU (`Sheet.rects`); those sheets keep
  `TrimmedFrames.MARGIN` round the figure, so that the sampler never reaches the next rectangle, and
  a sheet baked for the other path is left out the frame a pack comes on or goes (`Sheet.forShader`).
  A palette was the only thing that trimmed a sheet before: a resource pack of many shades, *Normal Map* off or a shader pack lost
  the trimming, and with frames a whole tile each a sheet took four times v0.20.0's. An octahedral
  sheet's bake sets aside half its frames' rows (`room`), and once
  trimmed the sheet takes the first run it fits, often a gap another left: set aside whole and kept
  there, the gaps were too short for the next bake and pages were opened as large as before (seven
  mobs took 13 MB instead of 8). A sheet read back from disk takes the rows it was saved with. The bands are read in the rectangles
  (`TrimmedFrames.bands`).
- *Outline Strips* (`impostorOctaBands`, off by default): at the bake, each frame's outline is
  kept as eight strips of sixteen columns (`ImpostorPixels.bands`, a byte a strip: its left and right column, four bits each). The
  CPU picks the frames the shader will pick (`ImpostorViews.pick`), unites their strips, and writes
  a rectangle per strip (`UV1`) instead of one quad: two, four, then one strip as the figure gets
  under 32, 16 and 8 pixels. Off by default: every vertex is written by the CPU here, and most
  figures are a few pixels tall.

Then the light where the figure stands and the fog, as `entity.fsh` does. A model is never turned
to a picture's angle before the switch (`impostorTurn`): the picture shows the way it faces.

**Under a shader pack** the pack draws every entity with its own shaders, which know nothing of
ours, so our shader first draws the octahedral figures into tiles the pack draws (*Live tiles*,
below). Only where our shader is missing or drawing the tiles failed is the nearest frame picked on
the CPU (`ImpostorViews.pick`) and drawn through the classic render type, turned to the camera and
leant (`ImpostorLean`), its normal map in the pack's packing (`ImpostorPixels.normals`) when the
pack reads normal maps. No blending, parallax or strips there. Its octahedral sheets have keys of
their own (baked for the pack or for our shader), so a pack turned on or off throws away only the
classic sheets, whose normal maps depend on it (`keepOctahedral`): turned back, the octahedral ones
are still there.

**Live tiles** (`LiveTiles`, on every version: `BakeBackend.drawsLive`): under a pack the sheets
stay our shader's (`octahedralShader()` means "sheets for our shader", `octahedralLive()` "and a
pack on", read once in `settle`), and our shader draws each figure into a tile of a texture of the
mod's own, `livinghorizon:impostors/live` (1024 to 8192 square, one level, read texel by texel), as it would
on screen: its `LIVE` variant (`OctahedralImpostors.LIVE`, `liveType`) places the corners at the
tile through an orthographic projection, while the point of the quad stays the billboard square
(`octaCorner`), so the frames, weights and parallax are worked out as on screen; no fog, no light
where it stands, no cut-out: the coverage goes into the alpha on the pages' ramp (`octaCutoutAlpha`),
where the pack's cut-out at 0.1 cuts it at half. The pack then draws each figure as one classic
picture of that tile (`ImpostorRenderer.liveQuad`: the same square, square to the line of sight, never
leant). The pack lights that quad as one side facing the camera, so the tile is shaded for the pack,
not with the game's light: each pixel by how the pack lights a side facing its normal, against how it
lights the quad (`octaPackShade`, in `include/octahedral_impostor.glsl`), from the pack's sun or moon,
which the tiles' vertices carry in their normal (`ShaderPacks.shadowLight`: Iris's own
`CelestialUniforms`, made with the pack's `sunPathRotation`). A side facing the camera, most of what
shows of a model, gets the quad's light exactly, whatever share of the pack's light is ambient; the
others are off by that share only (`OCTA_PACK_AMBIENT`). Shaded with the game's light, on a quad leant
up towards the sun, the pictures were lit twice: 10 to 20 % brighter than their models under most
packs, twice as bright under MakeUp, and flat. Without the pack's light (an Iris without
`CelestialUniforms`), the game's light is used as before. From 1.21.9 to 26.1, where impostors have outlines, one drawn from its
tile is outlined through that tile's cut-out (`ImpostorRenderer.drawOutlines`). The tiles are drawn
once a frame, before the bakes, which may give a sheet's rows to another: in the GUI pass from
1.21.6 (`GuiRendererMixin`, at the end of `preparePictureInPicture`), from that frame's figures;
before, at the start of the next frame (`GameRendererMixin`, `render` HEAD), from the frame before's
(`ImpostorRenderer.FRAME` is emptied by the next extraction only). Either way a frame draws its
figures from the tiles drawn before it, and tiles are drawn only after a frame that extracted the
world (a menu or a loading screen gives them back: `ImpostorRenderer.takeExtracted`; before 1.21.6 a
world left in between too). Before 1.21.6 a tick runs between a figure's lookup and its tile: a
board keeps the sheets' generation (`ImpostorAtlas.generation`) and is skipped once a reset threw
its sheet away (`submitLive`). Each backend draws them in colour alone, into a texture cleared once
as it is made and never again, through an orthographic projection in its pixels (y down), with the
world's light (`drawLive`; `Lighting.Entry.LEVEL` from 1.21.6):

- **From 26.3** (`OverrideBake`): a render pass of its own on the live texture (`livePass`: from 26.4
  with the layout `RenderPassLayouts.COLOR_ONLY`, none on 26.3), from a storage of its own through
  the feature dispatcher.
- **1.21.6 to 26.2** (`OverrideBake`): each render type opens a pass of its own, on its output's
  target. The live one's output (`OctahedralImpostors.LIVE_OUTPUT`: an `OutputTarget` set with
  `RenderSetup.setOutputTarget` from 1.21.11, an `OutputStateShard` on the composite state before,
  whose `setOutputState` the access widener opens) is a target of colour alone round the live
  texture (`OverrideBake.LiveTarget`), handed out by `BakeBackend.liveTarget` only while the tiles
  are drawn, the output overrides set aside meanwhile. The figures go through a storage of its own
  on 26.2, the feature dispatcher's then `endBatch` from 1.21.9 to 26.1, the game's buffer source
  before. The live pipeline has no depth (`NO_DEPTH_TEST` and no depth write up to 1.21.11, no depth
  stencil state from 26.1): the game's checks want a depth texture otherwise, and Vulkan binds a
  pipeline in a pass without depth only when it has no depth state.
- **1.21.5** (`DeviceBake`): the same `OutputStateShard` round a target of its own
  (`DeviceBake.LiveTarget`; the access widener opens `setOutputState` from 1.21.5), filled through
  the game's buffer source at the start of the frame, with an identity model view and the level's
  light (`Lighting.setupLevel`, `setupNetherLevel` where the light is constant).
- **Before 1.21.5** (`GlBake`): plain OpenGL into a `TextureTarget` without depth that owns the live
  texture and stands in for the main target meanwhile (`ImpostorAtlas.drawing`, which
  `MinecraftMixin` hands out: from 1.21.2 every render type binds the main target as it is set up;
  before, `MAIN_TARGET` binds nothing and the target bound by `bindWrite` takes them), with an
  identity model view and the level's light, along the world's axes before 1.20.5
  (`Lighting.setupLevel(new Matrix4f())`). Making or deleting a target leaves no framebuffer bound,
  so the one bound before is bound again. The target stays out of `GlBake`'s own, so the live
  texture is counted once (`LiveTiles.memory`).

**The live texture's size** (`LiveSlots.side`): 1024 square (4 MB), it holds a few hundred figures.
When no tile is free, once those nobody claims have given way, its side doubles, up to 8192 (256 MB,
about 14 000 figures of 60 pixels): `LiveTiles.largest`, 4096 (64 MB) where that is more than a quarter
of the mobs' budget, or where the graphics card refused a larger one. A cell stays where it was as it grows (`LiveSlots.column`, `row`: the
new cells go to the right and under), so the slots are kept. `LiveTiles.make` makes the texture again
right before the tiles are drawn, after the world drew from the old one, and every figure in view is
drawn in the new one at once: none shows its model for it. Until then the quads read the old one at its
own size (`LiveTiles.side`). It shrinks the same way once few of its cells have been taken for 300 frames, the
figures left in the outer ones moved in first, shown from their old tile until the new one is drawn.

**A crowd past the largest texture** is drawn with fewer pixels each, never as models: left without a
tile, 14 000 mobs in view made 12 000 models a frame. `LiveSlots` counts what the frame's figures ask
for, those left out included (`LiveDemand`), and `settle`, before the tiles are drawn, finds the most
`detail` (the share of its pixels a tile keeps) that fits them in seven eighths of the cells, then lays
every tile claimed this frame out anew. The boards follow (`ImpostorRenderer.moveLive`), every tile is
drawn where it went at once, and those left out have one the frame after. The same layout is made for a
figure come too close for its tile (every 20 frames at most), for a texture that may no longer be as
large, and to give the detail back once there has been room for it for 300 frames. The tiles come in
nine sizes from 16 to 256 pixels, as many as fit a cell side by side, so that little of a cell is left
empty.

Up to 1.21.10 the tiles' render types set the game's shader textures 0 to 2 (a page, its normal map
or table, the lightmap), which its texture states never clear, and the next draw binds whatever it
finds there: before 1.21.5 Iris binds them for each shader of its own, the sky's first; from 1.21.5
the game's render types bind every one into their pass, as Iris's batched entities (up to 1.21.8)
and its sky horizon (1.21.6 to 1.21.10) do. A page the bakes threw away right after (a resource
reload) left a deleted name there, on which the driver crashed (1.20.4). Each `drawLive` gives them
back as they were: a texture name before 1.21.5, a `GpuTexture` on 1.21.5, a `GpuTextureView` from
1.21.6. From 1.21.11 a render type binds its textures into its own pass, and the game keeps none.

A tile is its figure's by id (`LiveSlots`, claimed with the figure's UUID, the slot kept on
`GhostRenderer.Shown` to find it at once), so a copy and its real mob, or a puppet made again, share
it; what it shows stays until it is drawn again, so a figure back in view after a few frames is
drawn from its last picture; one that changes size class is drawn from its old tile until the new
one is drawn (`LiveSlots.showing`), and the quad is as large as the sheet the tile was drawn from
(`drawnFor`: a walk's steps differ). Out of room, the tiles nobody claimed for longest give way to a
newcomer, a tier at a time until one fits (`LiveSlots.IDLE`: 60 frames, then 16, 4 and 1), never
those claimed in the last frame, so a figure hidden a moment behind a hill keeps its own; a figure
keeps its tile (drawn as large as it holds), one without is not drawn until the tiles are laid out anew. Only a figure new to its
tiles is missing for a frame, or its model as it passes the threshold; a mob the game left to the mod is
drawn by the mod (`GhostRenderer.forced`), which draws nothing out of view, so nothing out of view takes a tile.
The `liveflicker` scenario counts, frame by frame and by cause, each figure drawn otherwise than
from its tile (`LiveTrace`). The read-back rows run bottom up on OpenGL and Vulkan alike
(`BakeBackend.liveFlipped`). The pack gets no normal map for a tile: `IrisNormalMaps` registers its
loader for the pages' class, and the live texture is another (each backend's `LiveTexture`, never a
`PageTexture`), so the pack lights each tile as a flat picture over the light our shader gave it.
*Shader Lighting* (`impostorShading`, `relief`) then changes only the classic pictures; the
octahedral ones follow *Normal Map* (`impostorOctaNormals`), as without a pack. A normal map of the
tiles would need one drawn beside them, which there is not. Once drawing them threw (logged once),
the pack draws the nearest frame as above for the rest of the game. With Vulkan a pack is on from
26.3 only: Iris for 26.2 draws with OpenGL alone. The `octaswitch` scenario logs how much the
picture changes per 3 degrees and saves the tiles; like every client game test it runs from 1.21.4,
and the older versions are checked by hand (`runClient` with Iris and Sodium).

On every version, the shader too (`OctahedralImpostors.supported()`). 1.21.6 to 26.2 share
`octahedral_impostor` (the includes it reads are the same there), whose normal map is a sampler up
to 26.1 and a bind group on 26.2; before 1.21.11 its render type is built from a composite state,
opened by the access widener. 26.3's shaders take their includes and locations another way
(`octahedral_impostor_renderpearl`). From 1.20.1 to 1.21.5 `octahedral_impostor_legacy` reads the
game's plain uniforms: a pipeline on 1.21.5, a `ShaderProgram` the game makes when asked from 1.21.2
(`octahedral_impostor_program.json`), and before that a `ShaderInstance` the game makes with its own
as resources load, registered by `Events.shader` (`octahedral_impostor_legacy.json`). The variant is
the define `VARIANT` where the game takes defines, a uniform set by the render type's texturing
state before, the live types' with `LIVE` (32) added. The live paths are behind `#ifdef LIVE` from
1.21.6 and under `(Variant & 32) != 0` in the legacy shader, where the quad's corner comes from
`UV1.x` and the tile's pixel from `UV2` and `UV1.y`. From 1.21.2 to 1.21.4 the game draws nothing
with a `ShaderProgram` that did not compile, and says nothing: `OctahedralImpostors.typeOf` asks
`ShaderManager.getProgram` for a live variant first and throws, which turns the tiles off. Before
1.20.5 the entities' vertices come turned with the camera: `IViewRotMat` turns them back, and the
normals into the lights' space; not on the live path, whose vertices come at an identity pose, along
the world's axes. Before 1.21.2 the game resolves no other mod's include, so the build writes
`octahedral_impostor.glsl` into the legacy shaders, and each jar holds only the shaders its version
reads (`gradle/target.gradle.kts`): from 1.21.2 the game resolves every mod's includes as resources
load, and the 1.21.6 ones' made it drop every resource pack. `DeviceBake` (1.21.5) and `GlBake`
(before) read each view's depth straight from OpenGL for the octahedral normal maps (`readsDepth`),
lit evenly (before 1.20.5, whose light shader makes the directions of unit length, from the camera's
side). Not done yet: outlines (debug boxes) of octahedral figures the shader draws on screen (one
drawn from its live tile has its tile's), and a camera below a figure (it sees the horizon's
frames).

The mobs, boats and vehicles (`Vehicles.is`) the game draws itself are pictures past the same thresholds as the copies (*Simplification
Distance*, *Simplification Size*): the game leaves such a mob to the mod
(`GhostRenderer.forcedPicture`, from `EntityRenderDispatcherMixin`), which draws it when in view
(`GhostRenderer.forced`); until it is baked, neither draws it. *Always Simplify* (`debugAllPictured`,
*Debug Options...*) does it whatever the distance and size, through a spyglass too. The presets turn
every pictured kind octahedral (a kind off stays off), with a *Simplification Distance* of 24 (Potato),
32, 40 (the default), 52 and 64 blocks (Ultra); settings version 16 moves settings that were on a preset
to its new values (`QualityPreset.matchesFormer`). Up to settings version 16 one switch, *Octahedral
Mode* (`impostorOctahedral`), chose for every kind at once; version 17 gives its choice to each kind that
was on (`FarConfig.migrate`, first, so that the older steps see the modes), and a mode written wrong in
the file takes its default. Which kind a sheet is for comes from its key's type
(`ImpostorAtlas.octahedral(ImpostorKey)`: a player's, or `MobKinds.creature(String)`, mobs against the
other entities, as `GhostRenderer.creature` sorts them).

Past the thresholds a figure is a picture however large on screen (a giant close by, *Minimum
Size* raised): it was a model past twice its picture's pixels, which made those settings look
broken. A picture larger than its pixels is magnified sharp (the pages' magnifying filter is nearest).
Through a spyglass too: the same two settings count, the size as it is with the zoom. It used to set
the distance aside, so that a mob brought close was its model: a crowd was drawn as models at once.

*3D Models in Spyglass* (`scopedModels`, off by default, on the simplification's *Advanced* screen) brings
those models back for the largest figures only, *Max Spyglass Models* at most (`maxScopedModels`, 64, up to
256; those within *Simplification Distance*, models anyway, are not counted). `GhostRenderer.scopedModel`
is asked wherever a figure past the thresholds would be a picture: the game's own mobs (`forcedPicture`),
other players (`pictureInstead`), the copies (`picture`, and the quick view check). It takes one in the
zoomed view only (the game culls its own mobs by the view of the options, whatever the zoom), as tall on
screen as *Simplification Size* (`ImpostorThreshold.worthModel`; 10 pixels when that is off), once the view
has narrowed to half the usual one. `LargestModels` picks the largest of a frame's figures for the next,
the nearest first among those of one size, one chosen keeping its place until another of its size is 5%
nearer: by distance alone, a giant stayed a picture behind a herd of cows. Birds stay pictures, and *Always Simplify* wins. The game's own mobs behind terrain
count among the largest: only the copies are known to be hidden.

### Baking the pictures

- **No time limit.** Every figure waiting is baked in the frame that finds it (`ImpostorAtlas.BUDGET`
  is unlimited, at the author's request: the pictures as soon as possible, a long frame meanwhile).
  A backend still draws the views a few at a time (`BakeBackend.start`, `resume`;
  `ImpostorAtlas.PENDING`), which a limit set again would spread over frames. Its frames are drawn at 64 pixels, half a
  classic view's. The read-back pixels are worked out (mip levels, normal maps, frames laid out) on a
  few threads of their own (`ImpostorAtlas.PIXELS`, `levels`), and only placed in the pages on the render
  thread (`finish`). `ImpostorAtlas.costs` sums the render thread's time per step for the game tests.
- **Replayed views** (from 1.21.11, `BakeReplay`). The game builds every vertex of a figure on
  the CPU for each view: most of a sheet's cost. The first view of a mob or a player is drawn by the
  game and its vertices are kept, on every version: before 1.21.1 from what the render types draw
  (`RenderTypeEndMixin`, a built buffer read in its format's layout, replayed through the old vertex
  builder), up to 26.1 from the meshes they draw (`RenderTypeDrawMixin`; `CompositeRenderTypeDrawMixin`
  from 1.21.5 to 1.21.10, where the composite render type draws), from 26.2 from the feature
  renderers' vertex builders (`RenderTypeFeatureRendererMixin`). Every view is then those vertices
  moved from the first view's frame to its own (`ImpostorAtlas.placement`: the pose, the lift, the
  body turned by `180 - facing`). Before 1.21.6 (`GlBake`, `DeviceBake`) the views are replayed one by
  one into the bake's target, each read back as before; from 1.21.6 they go to a cell of one target
  holding all of them, eight a row (`OverrideBake.replayAll`), handed to
  the same render types through a `Sink` and drawn in one go. Colour and depth are read back once for
  the whole sheet and cut into views (`readBackCells`): one wait for the GPU instead of one a view.
  A piece with elements other than position, colour, texture, overlay, light and normal makes the
  figure drawn view by view, as do boats, vehicles and the mod's own figures (turned otherwise).
  Something a mod draws past the render types would be missing. `-Dlh.bakeReplay=false` draws every
  view; the `bakereplay` scenario bakes both ways and logs the cost (26.3, llvmpipe: an octahedral
  sheet 35.7 ms drawn, 7.8 ms replayed; a classic one 15.0 and 3.1).
- **On a thread of its own** (every version, `BakeThread`, `debugBakeThread`; with Vulkan from 26.2). Once the first
  view is kept, the views are drawn by a context of the mod's on a hidden window (SDL's from 26.3,
  GLFW's before, OpenGL 3.3 core) sharing the game's
  textures, on the thread "Living Horizon picture drawing", with a shader doing what the entity
  shader does for a picture (texture, vertex colour, the two lights, the cut-out). The game's frame
  pays for the first view only (26.3, llvmpipe: an octahedral sheet 0.8 ms instead of 37.8). Each
  render type is drawn through an adapter (`BakeThread.adapter`, from its pipeline's name from 1.21.5,
  the render type's own before; its first texture from its setup or composite state, opened by the
  access widener before 26.1, where the game is obfuscated and reflection finds nothing): solid or
  translucent for entity, armour, item and other mods' types; glowing eyes added at full light; a
  glint, a charged creeper's swirl or a beam added as a still frame (the game scrolls them); emissive
  textures blended at full light; shadows, outlines, leashes skipped. A piece without texture
  coordinates, not in quads, or whose texture is not found keeps the figure on the game's path, said
  once per type in the log. The `threadadapters` scenario bakes a spider, an enderman, a charged
  creeper and an enchanted zombie both ways. The game hands every SDL window's events to its own window, so
  the thread's hidden one is left out (`WindowEventMixin`): its 1×1 size made the game 1×1 on Windows.
  From 26.3 its context is made with SDL's own `SDL_GL_CreateContext`, past LWJGL's Java method, on the
  game's thread, where the game's context is current: Ixeris hands that method to the main thread, where
  none is, and the context shared nothing (every picture red, from the thread's own depth texture). Not
  on macOS, whose contexts are made on the main thread. Whatever the cause, the first job checks that its
  textures are textures in the thread's context (`glIsTexture`, before the thread makes any of its own),
  and turns the thread off if not. The colours and depth
  come back to the game's thread (`BakeThread.drain`, at the head of the bake). A failure turns the
  thread off for the session, said in the log ("Simplified images are drawn on the game's thread").
  **With Vulkan** (26.2 and later, `VulkanBake`) the same jobs are drawn with the game's own Vulkan
  device, reached by reflection (`backend` of its `GpuDevice`, the game unobfuscated there): a render
  pass, pipelines (one per blending and depth write), images, buffers and a command buffer of the
  mod's, the same shader compiled to SPIR-V with the shaderc the game ships, the game's textures read
  through their image views in the layout the game keeps them in (`GENERAL`). The thread records;
  a queue takes one submitter at a time, so the game's thread submits what was recorded
  (`VulkanBake.submitReady`, from `BakeThread.drain`), unless one of its textures was closed meanwhile
  (the figure is then asked for again). Each job reads its textures through views of the mod's own,
  made as it is queued and closed on the game's thread once it is done (`VulkanBake.hold`,
  `BakeThread.finish`): the game destroys an image only once its last view is closed, so a texture it
  closes while the job waits stays readable, and neither thread waits for the other. The texture is
  looked up by its location for every job, never kept: one made again has another view, and another
  OpenGL name. The `closedtextures` scenario closes the mobs' textures between jobs and under them. The thread waits on its fence, reads colour and depth back
  from memory asked for cached (`BakeThread.memoryType`: 8 MB a sheet, which took a tenth of a second from the first
  type NVIDIA lists),
  laid out as the OpenGL thread's (its projection's depth from 0 to 1). Replayed octahedral views
  need their depth, which only the thread reads with Vulkan: without the thread they are drawn view by
  view. `LH_GRAPHICS=vulkan LH_VK_VALIDATION=1` runs the game tests with Vulkan and its validation
  layers (here Mesa's lavapipe): `threadadapters` and `octahedral` pass with no validation message
  but the leaks reported as the game closes.
- **Nearest first.** The queue hands out the figure nearest the camera first, one behind it as if
  sixteen times farther (`ImpostorAtlas.nearest`): what the player looks at gets its picture first.
  The steps of a walk wait in a queue of their own, behind every resting picture. They are octahedral
  sheets on the resting picture's grid, whatever it is (`ImpostorAtlas.shown`): on 4×4 sheets, whose only
  frames above the horizon stand 63 degrees up, a step seen from above or half way up was another
  figure for a moment, stretched or cut, between two resting pictures (the `octawalktop` scenario).
- **Awaited pictures.** A figure past the thresholds whose picture is asked for and not yet baked
  is drawn not at all (`ImpostorAtlas.awaited`, from `GhostRenderer.picture`, `forcedPicture` and the 3D
  birds), however long it takes, never as the model its picture saves: hidden for 8 s at most, thousands
  of mobs came back as models while the bakes still ran, which slowed them further. A figure refused for
  want of room waits the same way, asked for again every 10 s, said in the log ("found no room in the
  pages"). Under a shader pack, one whose first live tile is not drawn yet is missing for that frame, but
  for one just past the threshold (`ImpostorThreshold.justPast`), its model until then, which would blink.
  Models are left to what no picture can show (`UNDRAWABLE`, the ender dragon, a glider, a mount carrying
  several) and to a bake that failed for good. The `nomodels` scenario looks every tick.
- **Asked ahead.** Once a second `GhostRenderer.prewarm` asks for the pictures of the copies, of
  the far players, and of the players and mobs the game draws itself (`pictureable`: what
  `forcedPicture` asks, distance and size aside), 1024 at most: a figure asked for only once in
  view waited whenever the player looked away.
- **Player postures** (`impostorPlayerPostures`, from 1.21.2). A player online is keyed in the
  posture they are in (`ImpostorKey.posture`: asleep, swimming, crouching), baked in it
  (`Posture.baked`: `isCrouching`, `isVisuallySwimming` and `swimAmount` on the humanoid state),
  and every posture of each player is asked for ahead (`ImpostorKey.PLAYER_POSTURES`). Off, players
  are pictured standing whatever they do. The `playerpostures` scenario checks all five sheets.
- **Progress.** While pictures wait to be made, `ui/BakeProgress` draws a bar at the top of the screen
  with *Progress Bar* on (`debugBakeProgress`, *Debug Options*; off by default), for a wave of a few or
  one lasting a second; the first wave of a game whose pictures were never made
  (none on disk) says once in the chat that the game may stutter.

- **By the game's own renderers.** `ImpostorAtlas` draws each figure the way the inventory
  draws a player (an orthographic picture through the entity's own renderer), eight views
  around it, at twice the size of a tile. Skins, armour, other mods' models and the resource
  packs in use are all followed, because nothing is drawn but by the game.
- **Into an atlas page.** The views are read back and written into an atlas page. The game's
  texture-to-texture copy cannot be used: it only copies right at the corner of a texture and
  stretches anything written elsewhere.
- **Mip levels** (`ImpostorPixels`), from 64 down to 8 pixels, are worked out per tile on the
  CPU:
  - colours are averaged by how opaque they are;
  - the see-through pixels round a figure are given its colour, so its outline does not turn
    dark;
  - an alpha ramp crosses the cut-out shader's 0.1 at half coverage, so a small figure is
    neither a ghost nor fatter than its model.

  The page is sampled smoothly when small, by pixels when large.
- **Light.** Colour only, without a shader pack that reads normal maps: the game's entity
  shaders have no use for one. The pictures are lit by the game's world light as a model is (turned over, the way the picture
  is drawn), and the quad's normal points up, which that light leaves at full brightness.
  Only the light where the figure stands (sky, torches, night) is applied on top. Under a
  shader pack, Iris works out a quad's normal from its corners, so `ImpostorLean` leans the
  quad back, without changing how it looks on screen, to face it where the light should come
  from. A figure is baked at full light: some renderers keep the light they read as they
  extract (Immersive Aircraft's, from 26.1), so `GhostRenderer.extract` hands the light over
  then too, through `EntityRendererLightMixin`, and does the same for the models it draws far
  away, where the client may have no light yet.
- **Translucent parts** (a slime's outer layer, an allay's wings) are blended over the empty picture
  as they are drawn, their colour multiplied by their alpha, while every reader of a picture takes
  the colour as it is beside its alpha. The views are straightened as they are stored
  (`ImpostorPixels.straighten`); the picture thread keeps its opaque parts multiplied by their alpha
  too, so that it is exact there. Left so, a slime had a dark edge round its core.
- **What glows.** The light where a figure stands would put out what the game draws bright in the
  dark. A kind whose renderer answers for its own light (a blaze, an allay: `render/OwnLight`, found
  by the method's shape) hands it to its picture, and under a shader pack the picture is drawn under
  the kind's number in the pack's `entity.properties` (`compat/shader/IrisEntityId`, put back right after),
  in a batch of its own on its page (`ImpostorRenderer.litBatch`): a page holds several kinds.
  Glowing eyes and emissive textures (`BakeThread.Adapter.glows`) get a **glow layer**: the picture
  thread draws the views twice, the second time with everything else black (`BakeThread.withGlow`),
  and the lit pixels go into a texture beside the page (`ImpostorAtlas.glowId`), made only for the
  pages with such a figure. It is drawn over the picture at full light, a hair nearer: by the
  octahedral shader (`GLOW`: a pixel only part of which glows is that much as bright, as the model's
  eyes are on average; twice as bright, an enderman's eyes came out larger and brighter), or as the game draws a spider's eyes for classic pictures and packs.
  An octahedral figure drawn from its live tile under a pack gets the frame nearest the camera of its
  glow layer over the tile, as without live tiles (`ImpostorRenderer`: the board goes into its page's
  batch for that layer alone), and the tiles are handed over in a batch per kind that gives itself
  light, each under that kind's number.
  Glints and a charged creeper's swirl stay in the picture alone: at night they come out dimmer than
  on the model, which draws them at full light. A figure drawn on the game's
  thread has no glow layer. Its levels are kept apart from the colours and the normal map, in memory
  and on disk (after them, counted on their own), so that how many levels a sheet has always says how
  it is laid out. On an octahedral sheet it is cut by the rectangles of the trimmed frames and put
  where they went (`TrimmedFrames.cut`), and the sheet is never packed: the `GLOW` variant reads the
  glow's colours where the others read the page's, and the depth and normals beside them. The
  `nightglow` scenario checks it.
- **Normal maps** (`impostorShading`, from 1.21.6). Under a pack that samples normal maps
  (Iris's `shouldBindPBR`: Photon with *Normal Mapping*, labPBR packs), the pictures are baked
  lit evenly (two opposite lights far stronger than the cap, `ImpostorAtlas.EVEN_0`) and each
  page gets a normal map beside it: the bake's depth is read back with the colours, the slope
  between neighbouring pixels gives each pixel's normal (`ImpostorPixels.normals`, no slope read
  across a step of more than 3 pixels), turned onto the quad `ImpostorLean` leans back by 45
  degrees, red along the picture's right, green along its down. Iris is handed them by a loader
  registered for the page textures' class (`compat/shader/IrisNormalMaps`, its loader registry, not its
  API), which answers with a texture that only borrows the normal map, since Iris closes what
  it is handed when it reloads. A sheet then has twice the levels, saved under a fingerprint
  of its own, and takes twice the memory in the budgets below. Only the classic sheets get one:
  the octahedral ones reach the pack through the live tiles, which have none (*Live tiles*).
  A pack that reads no normal map
  keeps the pictures the game shades: lit evenly, they came out brighter than their models.
  From 26.3 the game's copy of a depth texture reads a colour buffer that is not there (an
  OpenGL error, the screen black under a pack), so the depth is read straight from OpenGL there
  (`OverrideBake.readDepth`); under another renderer the normal maps are flat.
- **When.** Every figure on hand (distant players, remembered mobs) is queued about once a
  second, near or far, and baked a little each frame (from the GUI pass from 1.21.6; see
  below), 3 ms of it, checked after each sheet, one sheet at least, so it is ready when the
  figure crosses the distance. Sheets read back from disk are uploaded all at once. A figure
  whose sheet is missing is not drawn meanwhile (*Awaited pictures*, below).
- **Resource reload.** A reload throws every sheet away. The mobs' sheets are read back from
  disk when the fingerprint (see [On disk](#on-disk)) is the same, and baked again otherwise;
  the others are always baked again.

### Older game versions

- **From 1.21.6 to 26.2** the views are drawn the way the GUI draws its pictures, through the
  game's output overrides. **On 26.3** they are drawn through a render pass on a target of the
  mod's own.
- **Before 1.21.6** they are drawn at the start of the frame into a target of the mod's own,
  which `MinecraftMixin` and `LevelRendererTargetMixin` hand the game as its main target and
  its Fabulous item target while a figure is drawn:
  - on 1.21.5, one view at a time through the GPU device;
  - before 1.21.5, the eight views side by side in plain OpenGL, read back at once and
    written into a page with its mip levels.
- **Before 1.21.2**, with no render states, the figure is posed through the mod's stand-ins
  (`render/state/`), which set the entity's body, head, stride and age for the time it is
  drawn.

Each range has a backend of its own (`BakeBackend`: `OverrideBake` from 1.21.6, `DeviceBake` on
1.21.5, `GlBake` before), in a file wrapped whole in a Stonecutter guard: it makes the page
textures, draws and reads back the views, writes a sheet into its page, and makes and draws the
live tiles under a shader pack, where and when the views are drawn (*Live tiles*). Everything else
(the queue, the rows, staging a figure, what is done with the pictures) is shared in
`ImpostorAtlas`. Up to 1.21.5 the memory a sheet is written from is freed once a fence says the GPU
is past the write (`DeviceBake.upload`, `GlBake.freeOnceRead`): AMD's driver reads it after the call
has returned.

### Same look, same picture

`ImpostorKey` decides which picture a figure gets. Figures with the same key share one sheet.

- **In the key**: the type, the player's skin, the synched data that changes the look
  (variant, colour, profession, baby, pose; not health, air, score or being on fire), what
  it wears, however worn, and its box to about 6%: some mods' mobs take their size from a
  value that keeps changing (an Ice and Fire dragon's age), which the key leaves out.
- **Random textures**: with Entity Texture Features, the texture a pack dresses the mob in, by
  name, when it is not the game's own (`compat/mob/mod/EntityTextureFeaturesMobCompat`); never a blink. It comes from the mob's
  UUID, which is in none of its synched data: without it, every far cow of a pack of random cows
  wore the first one baked. The game's texture it stands in for is asked of the renderer once per
  look. With Entity Model Features, which of a pack's models it wears too (`compat/mob/mod/EntityModelFeaturesMobCompat`).
- **Left out**: what never shows (positions, times, owners, sound variants, names but the four
  the game draws differently: Dinnerbone, Grumm, jeb_ and Toast) and,
  learnt per kind of mob, what keeps changing on one (a dolphin drying, a zombie raising its
  arms).
- **The same in every game**: the key is hashed so that the same figure has the same key in
  every world and every game (variants by name, records by parts).
- Two looks of the same kind whose pictures come out the same (their full-size pixels hash
  the same) share one sheet too.
- **Worked out again every five to nine seconds** per figure, each at a moment of its own
  (`ImpostorKey.look`): worked out for the whole crowd in one frame, it made the frame rate drop
  every few seconds. The figures not asked about for a while are forgotten, never all of them
  at once, which had thousands worked out again every second.
- **Asked for ahead**: once a second, the pictures of the figures on hand are asked for, near or
  far, so that they are baked before a figure walks past `impostorDistance`; past 1024 copies,
  a share of them each second (`GhostRenderer.prewarm`).

### No blinking

- A figure becomes an impostor past `impostorDistance`, or shorter on screen than `impostorPixels`
  (its height or width, the larger, in the window's pixels), and a model again only 5% inside both
  (`ImpostorThreshold`). Birds too. Either may be 0, off: the other alone decides.
- A figure the game draws itself is never a picture, and the game draws other players ten times
  as far as other entities, far past both thresholds. `GhostRenderer.pictureInstead` takes them
  out of the game's frame (`EntityRenderDispatcherMixin`, with the mount carrying one alone) once
  they pass a threshold, and the mod draws them: a picture, or the model while it is baked.
- It keeps its model while its picture would be shown more than twice the 64 pixels it holds
  (a dragon twenty blocks long just past the distance), and a picture kept stays one until 5%
  past that.
- It keeps a picture until it has turned 8 degrees past the edge between it and the next one.
- A mob or player model nearing its picture turns to it: over the last *Smooth Turn Distance*
  blocks (`impostorTurnDistance`, 5) before the point a picture would come back (95% of the
  distance, or where its size on screen would be 5% over the size, worked out from how that size
  falls with the distance), its body is eased to the yaw the picture will show it at
  (`ImpostorViews.yaw`, the same 8-degree stickiness), head straight and level
  (`ImpostorThreshold.approach`, `GhostRenderer.turn` / `turned`). A share of the thresholds
  before (from 80%) turned a figure over 20 blocks at 128 and two at 16. Only once its sheet is
  baked and not too large to be shown; never on a mount or in a bed. The picture then starts on
  the view the model had turned to. Another player online is drawn by the game itself until it is
  a picture: `GhostRenderer.pictureInstead`, which the game asks as it culls, notes its turn, and
  `EntityRendererTurnMixin` gives it to the state the game extracts (`turnedByGame`, from 1.21.2;
  before, such a player still turns at once). *Smooth Simplification* and *Smooth Turn Distance*
  are on the simplification's *Advanced* screen.
- When its look changes, a player or a mob keeps its old picture until the new one is baked;
  a 3D bird is not drawn meanwhile.

### Coming in and going out

With `dissolveMobs` (*Gradual Appearance*, on), a mob that appears or vanishes by itself does so
over a second (`render/Dissolve`): reaching *Mob Render Distance* or leaving it, given a place among
*Max Mobs* or losing it, terrain found or lost under it, its first picture ready, forgotten.

- Each mob has a `Presence`: whether it is coming or going, how much of it was there as it turned, and
  when. Turned back half way, it goes on from there. A remembered mob holds its own; one the server
  sends has one in `Dissolve.SENT`. The mob and its copy hand it to each other.
- Through a spyglass a mob comes in at once, and goes out little by little all the same.
- One out of view, behind terrain or drawn by the game is there all the same (`Presence.whole`): it
  comes back whole. One not drawn for half a second goes at once
  (a still copy is noted as drawn every two to four ticks only).
- A copy the memory lets go (`MobMemory.dissolve`) is drawn from `Dissolve.LEAVING` until it is gone,
  standing where it was, 256 at most. One gone in the smoke of `vanishPuff` is not, nor a guessed mob
  that reached its real one (`handOver`, `GuessMeeting.giveWay`): the real one is there as much as it was.
- `ImpostorRenderer` puts the share shown (0 to 254, 255 whole) in the alpha of the octahedral quad's
  colour, and `octaDissolved` leaves pixels out by an 8x8 Bayer matrix, on screen or in the live tile
  a shader pack draws. It is asked after the frames are read, whose level needs the neighbours. No
  blending: the depth written is the pixels'.
- A classic picture is drawn by the game's own shader, and by a variant of the octahedral one while it
  comes or goes (`OctahedralImpostors.CLASSIC`): the game's lines, less the pixels `octaDissolved` leaves
  out, so that nothing changes as it gets there (`dissolveclassic` compares the two). Under a shader pack,
  whose shader draws it, its quad is cut into squares of two pixels or more instead (`Squares`).
- A model comes and goes at once; a mob near enough for its model is its picture meanwhile, when it has one.
- A mob coming or going is read each frame, never drawn again from its `Glance` row: 380 at once cost
  0.5 ms a frame, nothing once they are there (the `dissolvecost` scenario). `dissolve` checks the rest.

### Walking

*Animated Pictures* (`impostorAnimation`, on by default) keeps whatever is pictured moving, rather
than gliding along in its resting pose (`ImpostorWalk`): mobs, players and mannequins walk, a rider's
mount walks under it, a boat's oars row (from 1.21.2), up to *Animated Picture Distance*
(`impostorAnimationDistance`, 256 blocks; 128 on *Potato* and *Low*, 512 on *High*, 1024 on
*Ultra*). Past it a picture stands, and a copy's walk is never asked for: the distance bounds the
video memory the walks take as well as which mobs walk.

- **The stride.** The game's models swing legs and arms by `cos(position * 0.6662)` times the
  walk's speed: a stride every 9.43 of walk position. It is cut into four steps
  (`ImpostorWalk.PHASES`). Half way between its two ends the legs cross straight down, as they
  stand at rest, so those two steps show the resting picture every figure has; only the two ends
  are baked, two sheets more per look (`ImpostorWalk.FRAMES`). Eight steps would take six.
- **Keys.** Each picture of a walk has a key of its own, as a height has for a flyer:
  `ImpostorKey.frame(key, n)`, `n` from 1, salted and the same in every game, so the allocator,
  the disk, the aliases and the budgets need nothing new. A step whose pixels come out the same
  as the resting picture (a fish, a slime: models that do not swing) is an alias of it.
- **Baking.** `ImpostorAtlas.staged` sets the state's `walkAnimationPos` to the step and its
  `walkAnimationSpeed` to `ImpostorWalk.BAKED_SPEED` (0.5, a mob strolling; at the game's 1 a
  cow's legs reach out at 80 degrees). Before 1.21.2 the stand-ins of `render/state/` set the
  same on the entity, so every backend bakes them. They wait in a queue of their own, baked once
  every resting picture asked for is, within the same 3 ms; a step starts as large as the
  resting picture was grown.
- **One mob per walk.** Every picture of a look's walk, and its resting picture, is baked from
  one mob (`ImpostorAtlas.walking`): the first seen walking asks for the whole walk, and its
  resting picture is baked again from it when it came from another mob, replacing the old one in
  a row of its own once ready (`Request.anew`, `SheetAllocator.put` gives the old row back), never
  missing meanwhile. Two mobs of one look may differ in what no key reads (a pack's random parts,
  Fresh Animations' values drawn from a mob's id, a second layer's texture): baked from two, a far
  sheep had horns on one step and none on the next. Another mob of the look leaves the walk to its
  owner (`WALKERS`) unless the owner has not had it baked within 20 s.
- **Asked for.** A copy's walk is asked for by `GhostRenderer.prewarm` once its resting picture
  is baked and the copy is within *Animated Picture Distance*, and by any picture showing a step not
  baked yet, which shows the resting picture meanwhile: never a model.
- **Shown.** `GhostRenderer.stride` reads the figure's own legs (`walkAnimation` at the frame's
  partial tick, times 3 for a baby before 1.21.2) and picks the nearest step; below a walk speed
  of `ImpostorWalk.WALKING` it is at rest. A step's sheet is drawn at its own size and feet; the
  thresholds read the resting one, so a step never decides between model and picture. A copy
  resting untouched (`MobMemory.Remembered.resting`: its legs were not caught up) is at rest
  without its legs being read.
- **Scope.** Anything living on its legs: mobs, players (online, far, logged off and standing) and
  mannequins, each under its own switch (`GhostRenderer.walks`). A rider's picture takes its mount's
  stride, or the stroke of its boat's oars while they row (`GhostRenderer.carrying`, the same phases
  over a stroke of 2 pi, shifted by `ImpostorAtlas.OARS` so that its two ends are the pictures). A
  picture of a movement seen from a height (a boat) keeps that height (`ImpostorKey.elevation` reads
  its resting key's) and stands where its resting picture was centred. Not animated: flyers seen from
  every height (phantoms, ghasts), whose wings and tentacles follow their age, not a stride; vehicles
  of other mods, which give nothing to read; a boat's oars before 1.21.2, which the game reads from
  the boat itself; the 3D birds, which beat their wings sheet to sheet already. Players' walks are
  asked for only while one is drawn walking, never by `prewarm`: their sheets are thrown away once
  unused.
- **Cost.** Two sheets more per look of a mob that walks: 340 KB more video memory (680 KB with
  normal maps), three times its resting picture. The frame's cost is unchanged: one quad a figure.
  `walkingpictures` shows the stride in two screenshots and the three sheets of each look.
- **Preview.** *Simplified Images...* shows a walk as one card, not three: *Animated* under its name
  while every picture of its walk is baked, its views stepping through them; *Still* otherwise
  (the setting off, past the distance, not baked yet). The line under the memory counts the
  animated looks and what their walks take.
- **Potato** (`QualityPreset.POTATO`), the lowest preset, draws every mob the mod draws as a
  picture from 16 blocks: walking pictures stand in for the models the weakest computers cannot
  afford. The presets set *Animated Picture Distance*; settings saved on a preset before it existed
  are given that preset's (`FarConfig.migrate`, version 15).

### Video memory

- **Layout.** Every kind of figure shares the pages of its budget and of its layout (how its
  texels are stored), a classic sheet one row of 8 tiles (512 pixels wide), an octahedral one a run
  of rows (`tall`), every tile 64 pixels. A new sheet takes the first run free that is tall enough;
  the pages grow two by two, 16 rows, 16, 32, 32, then 64 each, so that the last one opened is never
  far from full. A row takes 170 KB of video memory (512 by 64 pixels and three smaller levels),
  twice that with a normal map beside it, and 172 KB plain or packed, the table of the palette and
  the frames' rectangles included. A page per kind, opened whole for several sheets, left three quarters of the memory
  unused.
- **Large figures.** A figure larger than its box (a horse's muzzle) is drawn smaller in its
  tile rather than cut off: at a hundred blocks a figure is a dozen pixels tall. Its picture
  covers up to five times its box (an Ice and Fire dragon's tail needs nearly four); one still
  cut off there keeps its model far away, and the log says so once per kind.
- **Copies' size.** A copy loaded from a mob's saved data works its box out again
  (`EntityNbt.load`): mods that size their mobs in the tick (Ice and Fire's dragons, by age)
  left a copy, which never ticks, with a newborn's box.
- **Mobs** keep their sheets, up to their budget (`GraphicsMemory.budget`, below) in all, taken only as looks are
  met (50 sheets take about 11 MB, of one kind or of fifty). Past that, the sheets unused for longest
  give way, whatever their kind, or the figure stays a model for 30 seconds. Any kind, since the
  kinds share the pages: after Normal Map or a shader pack was switched, or the grid made larger,
  no kind alone could empty a page of the old layout or free a taller run.
- **Players** (riders with what they ride included) have a budget of
  their own, half as large, their sheets thrown away after a minute unused. They never take
  the mobs' room, nor the mobs theirs.
- A sheet drawn or asked for in the last 10 seconds is never replaced.
- **A budget that comes down** (the card running out of memory, a slider lowered) takes back the pages
  past it, every 5 seconds, those whose sheets went unused for longest first (`SheetAllocator.shrink`);
  a page with a sheet still in use stays. The mobs' sheets come back from disk.

`SheetAllocator` holds the pages, their rows and the budgets. It asks the game nothing (the
clock and the page textures are handed in), so `SheetAllocatorTest` checks it on its own.

### On disk

`ImpostorDisk` keeps the mobs' and the 3D birds' sheets in `config/livinghorizon/impostors/<fingerprint>/`, so
that a mob met in an earlier game is read back rather than baked.

- The fingerprint is the game version, the resource packs chosen and their files, the jars in
  `mods/` and how a sheet is baked (`BAKE`). It is worked out on the disk's thread, at the start
  and after each reload; the mobs wait the moment it takes, so they are read back rather than
  baked. The folders of the last three fingerprints are kept: a resource pack switched off and on
  again finds its sheets. Its text is kept beside the sheets (`fingerprint.txt`), and the log says
  which lines changed when an older folder is thrown away ("the saved mob pictures of ... are
  thrown away").
- Each file holds when and in which world or server its sheet was baked, and how far down its
  tiles the figure's origin stands (file `FORMAT` 7, which may hold any octahedral sheet trimmed,
  its table a level of its own after its colours and normal map, and a glow layer after them,
  counted on its own, read by no older game; a file of 6 still reads, its packed sheets as they are
  and its others trimmed as they are read, one of 5 or 4 too (a sheet of 4 with its glow layer after
  its other levels fits no sheet and is baked again), one of 3, its origin where its kind puts it,
  and one of 2, its date unknown). The impostor screen shows it under each name, with
  where the pictures come from (`ImpostorAtlas.Origin`): *Shared*, read back from disk; *New*,
  baked in this game and saved; *Not saved* (players, riders).
- A sheet read back is checked against the size of a sheet (`ImpostorDisk.decode`) before
  anything is allocated: a damaged file is baked again, it never asks for more memory.
- 4096 sheets are kept per fingerprint, some 35 KB each once compressed (about 140 MB), counted
  when the folder is opened, at the start and after a reload: a game may write more until then. The
  ones met longest ago go first.

### Special figures

- **3D birds** (`ambient/BirdFigure`) are baked from their model as figures of the mod's own
  (`ImpostorFigure`), not entities:
  - one sheet per species, pose (perched, or flying with its wings up, level or down) and
    height it is seen from (well below, below or above when flying; below, level or above
    when perched);
  - all the sheets of a pose are baked together the first time one is needed, on pages of
    their species;
  - the picture faces the camera entirely, not only round, since it was baked as seen from
    that height, and the wing beat goes on from one sheet to the next;
  - they are kept on disk like a mob's (`ImpostorAtlas.request` with a figure, `Loaded.figure`):
    baked again each game, the 96 sheets of the eight species made the first seconds of every
    world a burst of baking on the render thread. Named after the species in the impostor screen.
- **Phantoms, ghasts and other mods' birds** (happy ghasts included, `MobFlight.pictured`) are
  mostly seen from below: like a bird, one sheet per height they are seen from (well below,
  below, level, above: `ImpostorViews.HEIGHTS`, part of the key through `ImpostorKey.seenFrom`), baked
  turned round their middle (`ImpostorAtlas.MIDDLE`), facing the camera entirely when drawn.
  All four are asked for together; kept on disk like any mob's. Boats and vehicles are
  pictured the same way, and so are Ice and Fire's flying mobs (dragons, amphitheres,
  hippogryphs: its `IFlyingMount`, looked up by name in `compat/mob/mod/IceAndFireMobCompat`). A picture turned up to the camera round the middle shows what is
  nearer than that middle (an aircraft's nose, the wheels under it) farther along the line of
  sight, under the ground the figure stands on when seen from above: `GhostRenderer.picture`
  moves it nearer by half its size and makes it as much smaller, the same on screen.
  The middle is the box's, which is not always the figure's: Shippy Ships' galleon has a box
  9 blocks high and masts 40 blocks up, so half of its pictures stayed empty below the hull and
  its masts were cut off even five times larger. One cut off is first moved down or up its tiles
  until it stands in their middle (`ImpostorPixels.centred`, between `FEET` from the top and as
  far from the bottom), then grown if it still needs room; how far down its tiles its middle
  stands is kept with the sheet, on disk too.
- **Players who logged off** are impostors in every posture: standing, seated on the ground,
  or in a bed. A posture other than standing is part of the key
  (`ImpostorKey.posture`), and the picture is baked in it:
  - seated: in the riding pose, drawn lowered to the ground as the model is;
  - in a bed: along its body, baked raised (`Posture.BAKED_LIFT`) so that none of it
    falls below the tile, and laid along the bed.

  `render/Posture` seats or lays a figure down the same way for the model and for the picture.
- **Riders** (players online or not, on a horse, a camel, a happy ghast, in a boat, a raft, a
  minecart...) are baked in one picture with what carries them (`ImpostorKey.riding`,
  `ImpostorAtlas.Rider`): the rider seated where it sits, turned as it is turned. A vehicle has
  no body to turn in its state, so the entity itself is turned for each view and put back
  after the bake. Filed as a player's sheet, never kept on disk. On what is pictured from
  every height (a boat, a vehicle, a happy ghast), the rider is too, both turned round the
  middle of the two together (`ImpostorAtlas.middle(mount, rider)`).
- **Mobs drawn by another mod's own renderer** whose state is not a living one (Ambient Birds'
  birds) read their body from the mob itself: the mob is turned for each view the same way,
  or all eight pictures would show the side it faced.
- **Never impostors**: a vehicle carrying more than one passenger (drawn as models, all of
  them), a mob carrying another that is not a player, the 2D birds, parrots and bats, and the
  types whose renderer failed once (`GhostRenderer.drawable`). Nor drawn far away at all: what
  Valkyrien Skies carries on a ship (`compat/mob/mod/ValkyrienSkiesMobCompat`), which sits in its shipyard and which
  its renderer places on the ship itself.
- **GeckoLib** mobs. From 1.21.2 to 1.21.8 its renderers (GeckoLib 4, then 5 from 1.21.5) make
  no state of their own: `createRenderState()` returns null and `createRenderState(entity, tick)`
  fills the one state they reuse. `render/ReusedStates` gives each figure a state of that class,
  filled for it, keeps its entity, and hands the renderer that entity again just before it is
  drawn, since GeckoLib 4 draws the entity it was last handed, whatever state it is given. What
  the mod changed in the state since (the body turned for each view, the legs stilled) is given
  to the entity while it is drawn, then put back. GeckoLib 5 throws when its state lacks the
  light, which it adds only in its hook on the game's own draw of an entity: `compat/mob/mod/GeckoLibMobCompat`
  gives it, by reflection, around each figure drawn (`MobCompats.drawing`). A renderer that throws while it draws is left out, and the poses it
  pushed are popped. GeckoLib 4
  (up to 1.21.4) plays a mob's walk only when it moves, read from its motion: `MobMotion.apply`
  gives a copy the step it just took as its motion. GeckoLib 5 reads the legs' speed, which
  copies have; both move their clock with the tick count, which copies keep going. The
  `geckolib` scenario checks it (`run.sh geckolib --with geckolib,untitled-duck-mod`).
- **Useless Reptile** (from 1.21.11) animates its dragons with Biscuit Roll, whose controllers
  play what the dragon chose in its tick (on the server only from 0.15), and a copy never ticks:
  `compat/mob/mod/UselessReptileMobCompat` chooses walk or idle, and blink, from the copy's motion (`MobMotion`).
- **Lycanites Mobs** (Forge 1.20.1) queues most of its models and draws them at a later stage of
  the frame: `compat/mob/mod/LycanitesMobCompat` draws that queue after each view is baked, and after the far
  figures, before the far terrain's depth is taken back.
- **FAUNA Engine** (Book of Dragons; Forge 1.20.1, NeoForge 1.21.1) queues its creatures during the
  entity pass and draws them at the loader's "after entities" stage: `compat/mob/mod/FaunaEngineMobCompat` tells it
  the pass is over around each figure the mod draws (`drawing`), so they are drawn at once, inside
  the bracket.

### Preview

*Simplified Images...* in the settings and in *Debug Options*, or `/livinghorizon impostors`
(`ui/ImpostorScreen`). On the left, the figures baked, by tab (mobs, entities, players) and by name;
on the right, the one chosen, in one of four views:

- *Figure*: what a camera sees that the mouse turns round it (`OrbitCamera`, which picks a picture as
  the world does, through `ImpostorViews`), beside a map of its pictures: the octahedral grid, its
  middle straight above and its edge the horizon, or the eight classic views round the figure. The one
  shown is outlined in yellow, the three the octahedral shader blends in blue, with their weights;
- *Images*: the whole sheet, a tile a picture, numbered, with the side each was taken from;
- *Atlas*: a page as the graphics card holds it, the rows of the figure outlined; its colours, its
  texels as stored (a packed page), its normal map, its glow layer;
- *Shaders*: the texture octahedral pictures are drawn from under a shader pack (`LiveTiles`), turned upright where
  the backend writes it bottom row first (`LiveTiles.flipped`); the `impostorviews` scenario checks it (`--shaders`).

The first two show a layer (`SheetLayer`): the colours, the alpha, the normals, the depth or the glow,
those the sheet has. `ImpostorPreview` reads the page back, once however many layers are asked for,
and lays each out in a texture of its own, dropped 5 s after the screen last asked for it. A walk
plays, or stops at one of its steps. The sheet and the two textures are zoomed with the wheel and
moved with the mouse (`PanZoom`). `ImpostorScreen.still` stops the figures for the game tests, which
compare screenshots. *Rebuild* throws every picture away, on disk too, and bakes the figures on hand
anew, even after a failed bake.

### The graphics card's memory

Above the rows of the mod's screen, of the octahedral settings and of the advanced ones, a panel that
never scrolls (`VideoMemoryPanel`, `SideOptionsScreen.showsVideoMemory`) holds a bar for the whole card:
what others use, about what the pictures take with these settings, the most they may take (under a shader
pack, what the live texture may grow to as well, `LiveTiles.growth`), what is free. When the most is
more than is left, or nothing is left, the text under it is an error in red; Sodium's page says the
same at the end of the tooltips of the settings that weigh on it, for the value chosen there, and the
debug panel, F3 and the pictures' screen too.

What the pictures take with these settings is worked out by `PictureNeed`, before anything is made
again: the looks met so far (`ImpostorAtlas.met`, once a second), each with the sheets its kind's mode,
*Animated Pictures*, *Player Postures* and, under a shader pack, *Shader Lighting* give it, of the rows
*Octahedral Grid* gives, in whole pages. How much of its rows a sheet keeps once trimmed, how many need
a normal map apart (*Normal Map*) and how many have a glow layer are read from the sheets there are. Before
any look was met, on the title screen, there is no estimate and only the two memory settings move the bar. What is
taken now does not come down with the settings at once: the sheets made with the older ones stay for
coming back, and give way when room is needed, or the budget comes down.

**The budgets** (`GraphicsMemory.budget`) are the mod's own choice with `impostorMemoryAuto`, on by default:
`CardMemory.automatic`, half of what is free and of what the pages hold already, up to the sliders' start (1024
and 512 MB), a quarter of it past that, two thirds for the mobs. 9 GB free give 1472 and 736 MB, 2 GB give
640 and 320. Never under 256 and 128, even on a full card: a look without room for its picture is not drawn at
all. When one finds none, every image being in use, `GraphicsMemory.grow` allows 64 MB more than they hold while
the card keeps about 200 MB free. The limit coming down never takes an image in use, so what is shown as the limit
(`ImpostorAtlas.memoryLimit`) is what they hold when that is more, and only a full card is an error
(`Forecast.chosenByTheMod`). The `automaticmemory` scenario plays it on a card of 4 GB. The glow layers count
in the budgets, the player's own numbers too. A card that says
only its size is taken as half free, between 256 and 128 MB and the sliders' start (1024 and 512); one that says
nothing gets 256 and 128. Read again every 5 seconds, and kept while it moves by less than an eighth
(`Budget.settled`): what is free changes all the time, and the live texture's largest size follows the mobs'
budget. Off, the two sliders, greyed out meanwhile, say it. Settings from before (version 18) keep their
numbers, the choice turned off, when the player had changed one. As no slider can be lowered then, the
error of a full card names what else to do (`videoMemory.fullAuto`).

`GraphicsMemory` asks the driver, once a second at most while something shows it, every 5 seconds for the budgets:

| Graphics | Total | Free |
|---|---|---|
| OpenGL, NVIDIA's `GL_NVX_gpu_memory_info` (Mesa answers it too) | yes | yes |
| OpenGL, AMD's `GL_ATI_meminfo` | asked of the system (OSHI) | yes |
| OpenGL, neither (Intel on Windows, macOS) | asked of the system | no |
| Vulkan with `VK_EXT_memory_budget` | yes | yes |
| OpenGL on the processor (llvmpipe, the game tests) | no: it answers random numbers | no |

Without the free part there is nothing to compare with, and never an error. A processor's own
graphics count the system's memory they may take. `CardMemory` compares and `VideoMemoryText` puts it
in words, both without the game: `CardMemoryTest` and `VideoMemoryTextTest` check them; the
`videomemoryleft` scenario puts made-up cards (`GraphicsMemory.pretend`) above the settings and compares the
estimate with what the pictures take once made again with a finer grid, and the `sodium` one
reads Sodium's tooltips.

## Far terrain depth

Our figures must hide behind the far terrain pixel by pixel, like any mob behind any block.
That needs the far terrain's depth in the game's depth buffer while the entities are drawn,
and only then (`depthOcclusion`). `compat/terrain/depth/FarDepth` does it, then puts everything back, so
that the far terrain mod and the shader pack see exactly what they would without Living
Horizon (on 26.3 the game's GPU device path works otherwise, see
[Distant Horizons](#distant-horizons)).

| Setup | Who puts the far terrain into the game's depth |
|---|---|
| Voxy, no shader pack | Voxy itself, for good: nothing to do |
| Voxy, under a pack that keeps it out of the game's depth (Photon sets `excludeLodsFromVanillaDepth`) | `FarDepth`, around the entities only |
| Distant Horizons | `FarDepth`, from Distant Horizons' own depth texture (`compat/terrain/mod/DistantHorizonsDepth`) |
| Lodistance with Sodium | Lodistance, at twice its terrain's distance: `FarDepth` moves it to its real depth, around the entities only |
| Lodistance without Sodium | `FarDepth`, from Lodistance's own depth texture, the same way as Distant Horizons' |
| Farfield | `FarDepth`, from the copy of its depth its client API shares, the same way as Distant Horizons' ([Farfield](#farfield)) |
| Far View | Far View itself, with the game's projection: nothing to do (not with its *Seamless* option, see [Far View](#far-view)) |
| Ecstatic | Nobody: it draws after the entities, tested against their depth ([Ecstatic](#ecstatic)) |

### Links to Voxy, Distant Horizons, Lodistance, Farfield, Far View, Ecstatic and Iris

None of the seven has an API for what the mod needs, or not all of it: they are reached by
reflection, each through one class, `VoxyLink`, `DistantHorizonsLink` (what `DistantHorizonsDepth` and `DistantHorizonsWorld` share),
`LodistanceLink`, `FarfieldLink`, `FarViewLink`, `EcstaticLink` and `IrisShaderPipeline`. A rename on their side is
followed there and nowhere else. A single piece an older or newer version lacks and the mod can do
without is a fallback (`Links.optional…`), noted by the link; a part read otherwise from one version
to the next has [a behaviour per range of versions](#a-behaviour-per-range-of-versions); what it
cannot do without turns that part off for the session. `/livinghorizon lod` has one line per link: linked, not
installed or off and why, the fallbacks in use, and how often the mixins into Voxy
(`renderOpaque`) and Distant Horizons (its fades) ran. Those two may find nothing to hook
(`require = 0`): a count that stays at 0 while the mod draws is a renamed method.

Voxy changed its renderer more than any of them, and players keep each version with its game:

| Voxy | Minecraft | What is particular to it |
|---|---|---|
| 0.1 | 1.20.4 | Its renderer is `VoxelCore`. Always writes its depth into the game's, so there is nothing to merge. Its sections' voxels are a field, its blocks' opacity is not kept, its world is closed without waiting for its readers |
| 0.2.0 to 0.2.2 | 1.21.6, 1.21.7 | `VoxyRenderSystem`, without a pipeline: always writes its depth too; its world is a field of it |
| 0.2.4 to 0.2.6 | 1.21.6 to 1.21.10 | The level renderer hands the renderer over (`getVoxyRenderSystem()`). 0.2.4 writes its depth whatever the pack says, and takes part in a shader pack only in a game started with `-Dvoxy.enableExperimentalIrisPipeline=true`: without it its terrain does not show under a pack |
| 0.2.7 to 0.2.14 | 1.21.9 to 1.21.11, 26.1 | `IGetVoxyRenderSystem.getNullable()`; its own depth is OpenGL's usual one |
| 0.2.15, 0.2.16 | 1.21.11, 26.1 | `RenderProperties` says how its depth is laid out |
| 0.2.17 to 0.2.21 | 26.1.2 to 26.3 | The same method on `IVoxyRenderSystemHolder`; from 0.2.19, `getFogMode()` for its fog |

Each part that changed has its table ([next section](#a-behaviour-per-range-of-versions)), chosen through
`VoxyLink`; the versions were measured on every jar Voxy published:

| Part | Class | Its lines |
|---|---|---|
| How its renderer and its world are handed over | `VoxyRenderer` | 0.2.17, 0.2.7, 0.2.4, 0.2.0, older |
| The pipeline and viewport it draws with | `VoxyPipeline` | 0.2.4, 0.2.0 and older (none) |
| What a shader pack asks of it, and the depth it keeps (with Iris only) | `VoxyShaderPipeline` | 0.2.5, 0.2.4 |
| The layout of its own depth | `VoxyDepthLayout` | 0.2.15, older |
| Its sections, voxels and opacity | `VoxySections` | 0.2.0, older |
| Whether it draws, how far, its fog and where that stops | `VoxySettings` | 0.2.19, 0.2.7, 0.2.4, 0.2.0, 0.1.2, older |

An old version is known by something it had (`IGetVoxelCore`, a holder without `getNullable`), never by what is
missing: a newer one that renames a class would be read as 0.1, and its world as one that never closes.

Voxy closes its world with the player still in theirs (`/voxy reload`, *Enable Voxy* turned off), and
waits on the game's thread, with no time limit, until nobody holds a section of it. The mod's readers keep
some between two reads, so `VoxyInstanceMixin` has them let go first (`FarWorld.closing`), and that world
is not opened again. The `voxyreload` scenario checks it, `voxyhill` the rest.

### A behaviour per range of versions

Players run versions of a mod years apart, and what one of them renamed or changed must not reach the
others. `compat/VersionTable` holds one part of a mod (its depth texture, its projection, how it keeps
its sections) as a list of ways to read it, each a class of its own named after the first version that
has it, newest first:

```java
static final VersionTable<DistantHorizonsTexture> VERSIONS = VersionTable.<DistantHorizonsTexture>of("depth texture")
        .from("3.3", ByItsApi::new)
        .from("3.0", ByItsRenderer::new)
        .older(OpenGlOnly::new);
```

`InstalledMod` is the mod as installed: its version (from the loader) and its classes. The table goes down
its lines and keeps the first that links, that is, whose classes, methods and values the installed version
has. The version number does not choose: a snapshot, a fork or a build for another game version has what
it has, whatever it is called. The number is for the reader: `/livinghorizon lod` says "version 3.2.0, read
as: depth texture from 3.0, before 3.3; …", and a version at or past the newest line that does not link
to it is a warning in the log, the sign that the mod changed again. The choice is made once, and what
is kept are method handles: a frame costs the same with a table as without.

`ReflectiveFarWorld` is the other shared base: every far world is linked once, read again 20 s after a
read that failed, and off for the session when its version is not known. Off, it is `unreadable()`, and
the ground under a mob is unknown, never the void, so *Only Over Terrain* hides none.

Two tests hold each table. One plays the generations with stand-in classes, in the CI. The other
(`DistantHorizonsJarsTest`, `VoxyJarsTest`) links the real code to every published jar, once
`.claude/skills/far-terrain-mod/jars.py <distanthorizons or voxy> <game versions>` has downloaded them into
`build/mod-jars/`; without them it is skipped. `ModJars.members` empties the methods of the jars it reads, for a
link that runs nothing of its mod (Voxy's): Java would check their code against the empty classes that stand
for the game's.

### Shader packs

Shader packs are reached the way the far-terrain mods are: through adapters, and nothing else in
the mod names Iris or a pack. A `ShaderPipeline` is a mod that draws the world with packs
(`IrisShaderPipeline` for Iris and Oculus, found by Iris's classes, never by a mod id; `ShaderPipelines.NONE`
without one), held in order in `ShaderPipelines`, the first installed being the one in use. It
answers facts: whether a pack is on, whether its shadow pass is drawing, the planes it draws
Distant Horizons' terrain with, whether it samples normal maps (and takes the impostors' through
`IrisNormalMaps`), and the pack in use with its options. What one pack does that another does not is
a `ShaderPackProfile`, chosen from those options by `ShaderPackProfiles` once per pack (Iris builds a new pack
whenever an option changes): `PHOTON`, known by its `TAAU` options, gives the render scale its
TAAU draws the world at; `DEFAULT`, any other pack, says what the mod has always assumed of a pack
(it draws the far terrain itself, fogs the entities, shades past the render distance from the far
terrain's depth, at the full scale).

The rest of the mod asks `ShaderPacks`, by what it wants to know: `fogsEntities` (`FarFog`),
`drawsFarTerrain` (Distant Horizons' fade and GPU path, Farfield's depth), `packPrograms` (the
mod's own shaders, the game's debug quads, Lodistance's merge and Far View's *Seamless*), `shadowPass` (`FarDepth`'s brackets),
`renderScale` (`DepthMerge.picture`), `shadowsFromFarDepth` (our figures in Voxy's depth),
`readsNormalMaps`; `packOn` alone only for a report that says a pack is on (the benchmark's). Nothing there takes a lock or
looks anything up by name after the first call. `/livinghorizon lod` has a line per pipeline and
one for the pack in use: its profile and the render scale read. Another pipeline (Angelica on
1.7.10, OptiFine) is an adapter and a line in `ShaderPipelines`; another pack, a profile and a
line in `ShaderPackProfiles`.

### One frame

`FarDepth`'s steps run in this order, each frame: `noteView` (the matrices; everything kept for
the frame, `FarDepth.Frame`, is forgotten here), `noteTarget` (a far-terrain mod draws its terrain: Voxy's hook), `arm`
(the entities are submitted), `before` and `after` around the solid step, from 26.1
`beforeTranslucent` and `afterTranslucent` around the translucent one, `beforeFade` and
`afterFade` around each fade of a far-terrain mod (Distant Horizons'), then `drawDebugView` with the HUD. A step
that finds the one before it missing (a hook lost to a rename, another mod changing the order)
says so once in the log and in `/livinghorizon lod` ("steps out of order"); the `depthview`
game test fails on it.

`FarDepth` holds only that sequence: the brackets, the restore, the fade mask and the timings,
and names no mod. Around it, each a class of its own: `DepthRegion` (the part of the picture
worked on, the spheres handed over), `DepthCopies` (the copies of the depth and their size),
`DepthView` (the debug view), `GlState` (the GL state a step saves). `FarFog`, `ForeignDepth`
and the interfaces below name no mod either.

A far-terrain mod is an adapter, a `FarTerrainMod` (`VoxyTerrain`, `DistantHorizonsTerrain`,
`LodistanceTerrain`, `FarfieldTerrain`, `FarViewTerrain`, `EcstaticTerrain`), held in order in `FarTerrainMods`. The
interface is small: `name()`, `status()` (its line in `/livinghorizon lod`, `Links.report`),
`source()` (its world, for `FarWorld`), `whyNot()`, and what the mod can do, each a capability
it has or not:

- `depth()`, a `DepthMerge`: `usable()`, worked out once a frame in `noteView` (a few cached
  answers, no reflection, nothing allocated), the first usable one of the list merged;
  `merge(frame, late)`, which works only through the `MergeFrame` it is handed (`useTarget`,
  `begin`, `written`, `skip`, the region, the copies), never through `FarDepth`; `glSave()`,
  the GL state it touches, which the bracket around the merge and the occlusion test saves;
  `picture()` (a pack's render scale), `beforeTerrain()` (a hook into its renderer, through
  `FarDepth.noteTarget`), `depthChanged()` (the window resized), `started()`, `compile()` (its own
  programs, for the `depthview` game test). Two capabilities of its own: `figures()`, a
  `FigureDepth` (our figures written into its own depth, for a pack's shadows), and `gpu()`, a
  `GpuDepth` (its depth through the game's GPU device, `FarDepthGpu`);
- `fade()`, a `FarTerrainFade`: it fades its terrain over the picture (`active()`, `hooked()`
  through `FarDepth.beforeFade`), and our figures are kept out of it;
- `fog()`, a `FarTerrainFog`: asked by `FarFog.ask` in the list's order, the mods that take the
  game's fog away before those that cap it; whose fog it is goes to the `Note` it is handed.

None usable: `whyNot()` of the first that says why, for `/livinghorizon lod`. Far View and
Ecstatic have no `depth()`. The adapters reach their mods through the `*Link` classes, by
reflection, as before. Supporting a new far-terrain mod is one adapter and one line in
`FarTerrainMods`; `FarTerrainModsTest` checks the choice and the reasons, `FarTerrainFogChoiceTest`
the order of the fogs, both with fake adapters.

The shaders' depth arithmetic is written once, `shaders/include/far_depth.glsl`: the OpenGL
programs splice it in (`GlPrograms`), 26.3's take it with `#include`, and `DepthMath` mirrors it
in Java for `DepthMathTest`. The `depthview` game test compiles every program, those only Voxy,
Distant Horizons or Lodistance would use included.

### Voxy under a shader pack

Left alone, anything drawn past the render distance would show through Voxy's mountains. So,
around the call that draws the entities:

1. Just before, `FarDepth` saves the game's depth and writes Voxy's into it, with Voxy's own
   depth blit.
2. The entities are drawn, tested against Voxy's terrain like against any block.
3. Just after, the saved depth comes back, except where an entity was drawn.

The pack still finds the depth it expects.

- **From 1.21.9 to 26.1** the game's call only fills its buffers, and draws what is left in
  them after it (the last batch, items and their glint): that is drawn before the saved depth
  comes back. Before 1.21.9 the mod brackets the entities itself and ends the batch first.
- **From 26.1** the translucent parts (a slime's outer layer) are drawn in a step of their
  own, just after Iris copies the depth for the pack. Voxy's depth goes back in at the start
  of that step and out at its end.
- **Render scale.** Under a pack's render scale (Photon's TAAU), the pack draws the world in
  the bottom left corner of the depth texture and says so to Voxy (`useViewportDims`). Voxy's
  depth, the depth view and the occlusion queries all go in that corner too.

Some versions fail under a pack by themselves. Under Complementary (headless, software OpenGL), both
of these fail the same way with this mod's rendering mixins taken out: on 26.2, Voxy 0.2.19 with
Sodium 0.9.2 and Iris 1.11.4 draws no far terrain at all (with Sodium 0.9.1 and Iris 1.11.2 it does,
and the merge hides the mobs behind it); on 1.21.11, Voxy 0.2.13 with Iris 1.10.7 stops the game in its
own `DepthFramebuffer` ("Framebuffer incomplete", a viewport of no size).

### Distant Horizons

Distant Horizons draws its terrain into a framebuffer of its own and never writes its depth
into the game's. `compat/terrain/mod/DistantHorizonsDepth` reads that depth texture and the projection it was made
with, each the way the installed version gives it (`DistantHorizonsTexture`, `DistantHorizonsLayout`,
`DistantHorizonsProjection`; its database `DistantHorizonsSections`), and `FarDepth` converts it into the game's depth the same way (and undoes it after the
entities).

From 26.1 it may draw through the game's Blaze3D instead of OpenGL. Its API hands that depth over
from 3.3; versions 3.0 to 3.2 say they have none, so it is read from the public fields of their
renderer (`BlazeDhMetaRenderer.dhDepthTextureWrapper`). Before 3.3.2 its API does not
say how its depth is laid out: which end is far comes from its renderer's definition
(`getRenderDepth`, from 3.1; its OpenGL renderer up to 3.2 is not reversed on 26.2, its Blaze3D one
is), and the range is the one the game sets OpenGL to, 0..1 from 26.2.

Without a shader pack, Distant Horizons fades the game's picture into its terrain after the
entities. `FarDepth.beforeFade` keeps that fade off our figures (`optDhFade`); otherwise it
paints its terrain over distant mobs. While it runs, their pixels hold the depth that version's fade takes for sky
(`DistantHorizonsLayout.sky`: 3.3.0 and 3.3.1 read the game's depth as laid out like their own). The mod knows them by their depth, compared exactly with what the
entities left: the restore after the entities writes only where the far terrain was merged and
nothing drawn over it. The game's depth is kept as an integer there (24 bits before 1.21.5, 32
after), and a figure's depth read and written back came out another one.

**On 26.3**, with Vulkan, or with OpenGL over Distant Horizons without a shader pack (unless
Distant Horizons draws with OpenGL itself, as it does with Iris installed), all of this goes
through the game's own GPU device (`compat/terrain/depth/FarDepthGpu`). Nothing can be copied in the middle
of the world's pass there, so the merge is a draw in that pass and is not taken back: Distant
Horizons' depth stays in the game's for the rest of the frame.
It is merged only where its terrain lies past the chunks the game holds: over them the game
draws its own terrain, and its water, drawn after the entities against this depth, fought with
Distant Horizons' own water (issue #469). Which chunks of the render distance (`DepthMath.chunks`)
the game holds goes to the shaders as a texture, a texel per chunk, written before the world's
pass (`FarDepthGpu.uploadChunks`): one it has not loaded yet is Distant Horizons' to draw, and
its depth is merged there as past the render distance.
From Distant Horizons 3.4.1 on 26.4 its terrain is laid into the picture inside the world's
pass, after the entities, where the game left sky (`BlazeDhMcCompositeRenderer`): `DistantHorizonsComposite`
has it laid in before the merge, and again after *Improved Fog*'s sky.

All of this guessing is only the fallback now. The game's main pass is handed to it as a
`SplitPass` whenever Distant Horizons' depth is there: it passes every
call through to the real pass and keeps the state the game set on it (pipeline, uniforms,
buffers, scissor, debug groups). Before the entities it is closed, the depth copied, the merge
drawn without any chunk of the game's left out, in a pass of its own with no colour, and the pass
opened again on the same targets (nothing cleared) with that state replayed
(`FarDepthGpu.mergeSplit`). After them it is split again, and `far_depth_restore.fsh` gives the
depth before the merge back wherever the depth is still what the merge wrote, keeping the
entities' (`FarDepthGpu.restore`); the translucent step does the same. "Still what the merge
wrote" is a comparison in proportion to the depth (`lhSameDepth`, `DepthMath.sameDepth`): the two
shaders agree to three ten-millionths of it, and a mob's pixel a hundredth of a block off the
ground is already further. A fixed tolerance took away the mobs' pixels near the ground, more of
them the farther they were (seen from 300 blocks up, the whole mob). Nothing of the merge is left for the game's water, Distant Horizons' composite and fades,
or the depth view's other readers, as on the OpenGL path. Which mobs are hidden
(`FarDepthGpu.testVisibility`) is read right after the merge, before any entity is drawn, as on the
OpenGL path: read after them, mobs a few pixels high were hidden by their own pictures and blinked.

**Under a shader pack** (Iris 1.12) Distant Horizons draws nothing into its
own depth: Iris draws its terrain, as the main pass opens, into a depth of its own, which
`ShaderPacks.farTerrainDepthView` reads, with Iris's planes (`DistantHorizonsDepth.frame`). With OpenGL the merge stays the
OpenGL path's, from that depth's texture (`DistantHorizonsDepth.read`). With Vulkan, Iris's pass in place of the
game's draws only what the pack has a program for, and leaves alone a pass with no colour: the
reason the merge has its own. Before the translucent step Iris closes the main pass, copies the
depth for the pack (`beginTranslucents`) and opens another: the depth was given back by then, and
that other pass is split as well (`FarDepthGpu.splitTranslucent`), closed by the mod as Iris
closes only the one it opened. Iris's shadow pass is left out, and nothing of the pack's picture
changes: with the mobs off, the `dhhill` scenario finds the same picture with and without the merge.
A pack may draw the world in the bottom left corner of the textures (Photon's TAAU): the merge,
the giving back, the visibility test and the depth view take that fraction (`ShaderPacks.renderScale`)
to go between the depth and the screen.

`FarDepthGpu.beforeFade` keeps the fade off our figures on a copy of the depth, put back
after, as the OpenGL path does: the pixels emptied (`far_fade_mask.fsh`) are those whose depth
changed as the entities were drawn, in the solid step or the translucent one (`FarDepthGpu.Step`
keeps the depth on both sides of each), and that nothing was drawn over since. The game's terrain
and water keep theirs, and fade as without the mod. The pass is split for the fade alone too, with
*Hide Behind Far Terrain* off; one that could not be split leaves the fade alone, our figures
painted over. With OpenGL the merge and both fades (a copy, the mask and the copy back, for each of
its two fades) are held to the figures' rectangle (`FarDepth.gpuRegion`, see
[Only around the figures](#only-around-the-figures)): over the whole screen they were seven
full-screen passes a frame. With Vulkan, whose scissor counts from the top, they cover the
whole screen.

### Lodistance

Lodistance (Fabric, 26.3 only) has no API and no source code: `LodistanceLink` reads the fields
of its own classes, never writes one, and turns itself off for the session when one is missing.
It refuses Voxy and Distant Horizons (`conflicts`), so it is always alone. Its jar was
decompiled to find out how it draws (0.8.7: no network but its own server channel, no files
outside the game folder); nothing of it is copied here, its licence reserves all rights.

It draws its terrain one of two ways:

- **With Sodium** (`PearlLodRenderer`, its default), inside Sodium's opaque terrain pass, into
  the game's own depth. Its vertex shader replaces the depth of each point by
  `A + 0.5 * m32 / w` (A 0 when the depth is reversed, 1 otherwise), half the depth the game's
  projection gives that distance, so that the game's terrain always wins over it. A distant mob
  behind one of its hills is hidden only past twice the hill's distance, and shows through it
  otherwise. (Its formula leaves out the projection's far plane: past half of it, its terrain
  comes in front of the game's depth for the same distance instead.) `LodistanceTerrain.merge`
  moves those pixels to their real depth around the entities, either way, past the far plane to
  the far plane, and `restore` puts Lodistance's back. A pixel is taken for its terrain only where,
  read as the game's own, it would lie farther across than any of the game's chunks
  (Lodistance leaves out the chunks within the render distance less one, and the game draws
  none past it): the game's terrain is never touched.
- **Without Sodium** (`LodRenderer`), into a framebuffer of its own, at `prepareTranslucents`
  inside the world's pass before the solid step, then laid over the picture where the game drew
  nothing. None of it reaches the game's depth: it is merged like Distant Horizons', through the
  inverse of the projection it was drawn with.

The occlusion queries read the merged depth, so *Skip Hidden Mobs* works behind its terrain too.
Its fog: it pushes the game's render distance fog out to where its own terrain's fog runs
(from `fogStart` times its distance to its distance), but its terrain has none of the game's
atmospheric fog (1024 blocks in a clear overworld), which still reached the entities: a mob a
thousand blocks away was a flat patch of fog colour on clear hills. `LodistanceTerrain`'s fog gives
the entities its ramp alone, so within the game's render distance they are a little clearer
than the game's terrain behind them; where the atmospheric fog ends before the render distance
(the Nether, thick weather) the game's stays.

`LodistanceWorld` reads the ground of its regions held in memory (up to three runs of blocks
per column, the block at the top of each, water over them; no biomes) without its locks, and
`FarWorld.drawnDistance` its distance setting. Not done yet: Vulkan (the GPU device path, where
the merge could not be taken back and would change how its terrain looks against clouds and
particles) and shader packs, where it is left alone (`LodistanceTerrain.merge` says why).

### Farfield

Farfield (Fabric 1.20.1 to 26.3, NeoForge 1.21.1 to 26.3, Forge 1.20.1; LGPL-3, its source on
GitHub) draws its terrain into the game's main target after the sky and before the game's
terrain, with near and far planes of its own, then clears that depth for the game's terrain:
none of it is in the game's depth when the entities are drawn, and they would show through its
hills. It turns itself off beside Voxy or Distant Horizons.

Its client API (`io.lakio.farfield.api.client`, API version 1, Farfield 1.2.0 and later) shares
that depth: asked once (`requestLodDepth`, which `FarfieldLink` calls the first time it links),
Farfield copies it each frame just before its clear, and `lodFrame()` hands out the copy, the
inverse of the view-projection it was drawn with (to a position from the camera, view bobbing
included) and the farthest of its terrain drawn. The copy is this frame's from the moment it
draws until the next frame starts, so the solid and the translucent steps both read it.
`FarfieldTerrain.merge` writes it into the game's depth through that inverse, as Distant
Horizons' (`ForeignDepth`); the restore gives the game's depth back. Its other request,
`requestGameDepth`, which has Farfield write its terrain into the game's depth for every mod
after the level, is never made. The copy costs Farfield one screen-sized depth copy a frame.

Under a shader pack Farfield draws through the pack's Voxy or Distant Horizons contract, into
the pack's own buffers, and its API shares no depth (`lodFrame()` inactive). It still draws its
terrain before the entities, into a depth texture of its own that it hands the pack
(`vxDepthTexOpaque` / `dhDepthTex`), cleared at the next frame: `FarfieldLink.packFrame` reads it
from its internal `IrisLod` (`opaqueDepthTexture`, `dhProjection`, by reflection, only read) and
it is merged the same way. Not checked in game yet: under Complementary on llvmpipe the game is
too slow for the `farfield` scenario. Its fog needs nothing: it moves the game's fog out to its
own distance (from six tenths of it), the entities' with it, and fogs its terrain with that fog.

Its world has no API: `FarfieldWorld` reads its internal classes by reflection (read, never
copied): the world of the player's dimension (`LodWorldProvider.current`, asked on the game's
thread twice a second), whose sections of 32³ voxels at 16 levels of detail are decoded from
its store on every read, a copy of their own, safe on any thread. A column is read at the finest
level that holds it, down to voxels of 16 blocks, the top block and the water over it; where
no section was built, its preview of the terrain from the seed (tiles of 512 blocks) answers.
No biome is read yet. Its drawn distance is the farthest of its terrain drawn, from its API.

### Far View

Far View (Forge and NeoForge, 1.20.1 to 1.21.4, no API, no source published) keeps a height
grid of the terrain the client has received, in regions of 128 by 128 columns (`FVWorld`), and
in single player also reads the world's region files and generates chunks around the player
on the integrated server. It meshes that grid and draws it with NeoForge's
`AFTER_SOLID_BLOCKS` stage into the game's own picture and depth, before the entities, with the
game's projection pushed out to its distance (`getProjectionMatrix`). Our figures are hidden
behind it like any mob behind a block, and the occlusion queries see it; its haze is the game's
terrain fog, which the entities share. Under a shader pack it draws in Iris's terrain phase.

- **Its world** (`compat/terrain/mod/FarViewWorld`): the top block of each column and, under trees, the
  ground and where the leaves start. Its map of regions is a plain one, filled on the game's
  thread: once a second the game's thread copies the regions' arrays into a map of ours
  (`tick`), which the reader threads read. It draws nothing in a dimension with a ceiling,
  nor once switched off (Ctrl+H): its world reads as empty there.
- **Its *Seamless* option** (off by default, never under a shader pack) draws its terrain with
  a projection of its own squeezed into the back of the depth range (`glDepthRange`). A
  figure's depth cannot be compared with it there: a mob shows through its hills. *Skip Hidden
  Mobs* then asks the lines of sight through its grid instead of the depth
  (`FarViewLink.squeezesDepth`); a mob half behind a hill is still drawn whole.
- **Its far mobs** (on by default): past 128 blocks and up to the render distance it cancels
  the game's model of a live mob (`EntityRenderDispatcher.shouldRender`) and draws a box of its
  own. The game leaving it out, `GhostRenderer.unseen` would draw it too: it asks
  `FVFarMobs.suppressModel` first (`FarViewLink.drawsMob`) and leaves those to Far View. With
  its boxes off, the game draws them and we draw the rest past the render distance. In single
  player it also has the built-in server send mobs out to the render distance.

### Ecstatic

Ecstatic (NeoForge 1.21.1) draws the overworld past the render distance from the world's seed,
in single player only. It draws its terrain into the game's framebuffer after the entities
(`RenderLevelStageEvent`, `AFTER_PARTICLES`), tested against the game's depth and written into
it: our figures are already there, so its hills hide them like any block, and nothing is
merged. But it projects its terrain with a far plane of its own (at least 16,800 blocks; the
game's near plane), and depths agree only between projections with the same planes. With the
game's nearer, a hill a hundred blocks behind a mob 300 blocks away has a smaller depth than the
mob and is painted over it (`DepthMathTest`). So while Ecstatic draws, the game's far plane is
Ecstatic's (`EcstaticLink.farPlane`, read from its renderer, in `GhostRenderer.farPlane`). The
depth view's first three pictures are taken around the entities, before Ecstatic draws, and
never show it; its fourth, *Whole World*, is copied once the world is drawn
(`FarDepth.worldDrawn`, at the end of `renderLevel`): its hills there sit at their real
distances, shaded like the game's terrain, only when the two far planes agree.

Its fog: it moves the game's fog out to a hundred times the far distance (the entities'
included) and fogs its terrain itself, without a shader pack, with the game's `linear_fog` in
its own shaders: every way round, from the render distance to an end past its outermost ring
(its fog reaches 45% there, times its *fog falloff*), in the game's fog colour. Distant mobs had
no fog on its fogged hills. `EcstaticLink.fog` gives the world's entities that same ramp
(`FarFog.chooseSmooth`, set around the entities through `GameFog`), which the entities' shaders
apply the same way. Under a shader pack the pack's fog stays. Ecstatic advises against shader
packs for now and its Iris support is not done: not checked here.

Nothing of it runs in the game tests (NeoForge 1.21.1, which has no client game tests): it is
checked by starting the `1.21.1-neoforge` client. Its source was read at 1.4.1 (October 2026): no
network at all, no process, no class loading; files only under `config/ecstatic` and the
world's save, and a PNG the player picks in a file dialog; `Unsafe` only to unmap its files.

`compat/terrain/mod/EcstaticWorld` reads its grid of heights and biomes (one file per level of detail, a
sample every 2 to 32 blocks): the ground for the mobs and *Only Over Terrain*. Ecstatic frees a
file's memory as its server stops, without forgetting it; a read holds the file's lock, as its
own reads and its closing do, and reads nothing from a closed file.

### Only around the figures

All of this only matters where far figures are, often a narrow band near the horizon. So
`FarDepth.region` works out one rectangle of the picture per frame, and every copy
(`GlCalls.copyDepth` of that rectangle) and every pass (the merge, Voxy's blit and
Lodistance's included, the restore, the fade's mask) is held to it with the scissor
(`optDepthRegion`, *Local Far Depth*):

- it holds every far figure (`FarDepth.figure`), the nearer ones and the birds that terrain
  could hide (`FarDepth.around`; not those in open sky, `ambient/OpenSky`), and each box the occlusion queries test, eight pixels wider;
- outside it the game's depth is never written, so nothing has to be put back there, and the
  copies hold an older frame that nothing reads (`VoxyTerrain.write`'s rectangles are held to it too);
- it is the whole texture when the figures are not all known before the entities are drawn
  (before 1.21.9 the birds and impostors are drawn after `FarDepth.before`;
  `FarDepth.figuresKnown` says when they are), when something far is drawn with no place
  given (`FarDepth.neededAnywhere`), when a sphere reaches behind the camera, past three
  quarters of the picture, and with the depth view on.

On 26.3's GPU device path the same rectangle holds Distant Horizons' merge and its fades
(`FarDepth.gpuRegion`); the `dhregion` scenario checks that its picture and the mobs hidden are
the same as over the whole screen.

Voxy's depth blit (0.2.4 to 0.2.21) leaves the scissor alone; one that turned it off would be
caught after the blit and the whole texture used from then on. The `depthregion` scenario
checks the rectangle and that the occlusion queries answer the same with it as without.

### Shadows under Photon

Such a pack also reads Voxy's own depth textures (`vxDepthTexOpaque`, `vxDepthTexTrans`)
where the game's depth ends. Photon's screen-space shadows, used past its shadow map, start
from the point Voxy's depth gives. At a distant mob, that point is the terrain behind it,
whose shadow then fell across the mob.

So right after the entities are drawn, `VoxyTerrain.write` (its `FigureDepth`) writes our figures into both of
Voxy's depth textures, and nothing else:

- only inside the screen rectangles of the figures drawn past the render distance
  (`FarDepth.figure`);
- only where they were just drawn, past the render distance and nearer than Voxy's terrain.

Anywhere else, what Voxy draws is left exactly as it is. *Voxy Shadow Fix* (`optVoxyShadows`)
turns it off.

### Asking OpenGL as little as possible

With the driver on a thread of its own (NVIDIA's *Threaded optimization*, Mesa's glthread),
every `glGet*`, `glIsEnabled` or `glGetQueryObject` stops the game until the driver has caught
up. The depth steps and the occlusion test keep those few:

- **Uniform locations** are looked up once, when each program is made (`GlPrograms.uniforms`).
- **Texture sizes and formats, framebuffer attachments** come from `compat/gl/GlCache`. It asks
  again once the main render target changes size, and once a second whatever happens. The
  copies `FarDepth` makes are noted as they are made (`GlCache.made`, `deleted`), never asked
  about.
- **`GlState`** reads only what a step changes: the texture units it binds, and only
  for the steps that move them the scissor box (`FigureDepth.write`, Voxy's blit), the read framebuffer
  (Voxy's blit) and blending and the colour mask of every draw buffer (Voxy's blit, the
  restore into Voxy's framebuffer, the depth view). Our own framebuffers have no colour: the
  steps drawing there (the occlusion test, Distant Horizons' merge, the fade mask, `FigureDepth.write`)
  leave blending and the colour masks alone. Where a bracket runs two steps (the merge and the
  occlusion test, the restore and `FigureDepth.write`), one save covers both, as much as the merged
  mod's `DepthMerge.glSave()` says. One object, reused (`GlState`).
- **Voxy's framebuffer** (`VoxyTerrain.beforeTerrain`) is asked for only under a pack that keeps Voxy's depth
  apart, the one case the merge reads it.

### OpenGL 4.1 and older

macOS never goes past OpenGL 4.1, and LWJGL answers a call to a function the context lacks
by aborting the JVM (`jni_FatalError`, no exception, no crash report). Every call past 4.1
goes through `compat/gl/GlCalls`, which asks the context once and goes another way where the
function is missing:

- **Direct state access** (4.5): objects are bound, changed, and the binding found there put
  back. `bindTextureUnit` leaves its unit active, inside a `GlState` that saved it.
  The impostors' depth read back on 26.3 (`OverrideBake.readDepth`) is `glGetTexImage` there.
- **`glCopyImageSubData`** (4.3): the depth copies are blits between two framebuffers of its own,
  the scissor test off for them.
- **`glTexStorage2D`** (4.2) and the depth-stencil texture mode (4.3): `glTexImage2D`, and the
  mode's default, which is the depth already.

The one-draw occlusion path needs OpenGL 4.3 anyway (`OcclusionQueries.wordsUsable`); below it
the per-box queries run, as before. `OpenGlVersionTest` fails on a call past 4.1 anywhere else.
The game test checks it with Mesa held at 4.1: `MESA_GL_VERSION_OVERRIDE=4.1` and
`MESA_EXTENSION_OVERRIDE="-GL_ARB_direct_state_access -GL_ARB_copy_image"` (the log then says
"has no direct state access and image copies"); a call that slips through aborts the game there
as on a Mac.

## Fog on distant figures

From 1.21.6 the game fogs the world twice: a render distance fog at the edge of the loaded
chunks, and an environmental fog, linear from its start to its end (0 to 1024 blocks in a
clear overworld, nearer in rain). Voxy removes the first while it draws, and fogs its own
terrain with the second, which it stops growing past a limit: the render distance, at least
320 blocks, times the square root of 3 (1.5 render distances up to Voxy 0.2.6). The game's
fog on entities has no such limit: past it, a far mob was paler than the land under it, down
to a flat patch of fog colour near the fog's end.

The game's shaders mix an entity's colour with the fog colour by the fog times that colour's
alpha. `compat/terrain/FarFog` ends the fog at Voxy's limit and multiplies the alpha by the fog Voxy
reaches there: the same fog up to the limit, Voxy's from there on.

- `FogRendererMixin` writes that fog into the game's fog buffer, after the game's own (256
  bytes in, room made for it), whenever the game writes its own.
- It is bound while the world's entities are drawn, solid and translucent steps, and the
  game's is bound again before anything else draws: the batch left in the buffers is drawn
  first.
- The terrain, the sky and the clouds keep the game's fog. Only the enchantment glint and
  lightning, which read the fog without its alpha, fade a little sooner.
- Without Voxy, with its fog off, with a shader pack (which fogs everything its own way), or
  with the game's render distance fog on, the game's fog stays. *Voxy Fog Fix* (`optVoxyFog`,
  debug screen, on by default) turns it off, glint and lightning included.

The `farfog` scenario checks it, with a limit standing in for Voxy's.

**Distant Horizons** takes the game's fog away altogether while it draws (both ramps pushed out
to 4×10¹⁴ blocks, `MixinFogRenderer`) and fogs its own terrain in a pass of its own: the
entities had no fog at all, a far mob sharp against fogged hills. Its far fog's thickness at a
distance `d` (`shaders/fog/*/frag.fsh`, its settings through its API) is, with `x = d / R` (its
render distance `R` in blocks) and `u = (x - start) / (end - start)`, `min + (max - min)` times
`u` kept to 0..1 (linear), `1 - e^(-u·density)` (exponential) or `1 - e^(-(u·density)²)`
(exponential squared, its default), across the ground or in every direction (height fog mixed
`SPHERICAL`). `compat/terrain/mod/DistantHorizonsFog` gives the entities the same through the game's two ramps, whose
larger one times the colour's alpha is the fog: the alpha is `max`, one ramp a floor at `min`
(running from 10⁷ blocks behind to as far ahead, flat over any distance seen), the other the
slope, on the distance Distant Horizons uses. The slope is exact for a linear fog and a least
squares fit over two render distances for the others (off by 0.12 at most for the exponential
squared, 0.2 for the exponential, which thickens fastest at its start). Fitted again when its
settings change, read once a second. Left out: its height fog, and its *sky colour* fog colour
(the world's stays). *DH Fog Fix* (`optDhFog`, debug screen, on) turns it off. `DistantHorizonsFogTest`
checks the fit against Distant Horizons' formula, and the `dhfog` scenario the mobs in the real
game with Distant Horizons (26.3, `--with distanthorizons`), its fog made thick from 0 to 205
blocks. `/livinghorizon lod` says whose fog the figures get, its ramps in blocks, and how many
frames it was bound (`FarFog.status`, the *Fog on distant figures* line).

`FogRendererMixin` writes ours next to the game's own fog alone: up to 1.21.11 Distant Horizons calls
`setupFog` on a `FogRenderer` of its own every frame, to read the fog's colour.

Before 1.21.6 the game's fog is not a buffer but one value (`RenderSystem`'s fog start, end,
shape and colour; `FogParameters` from 1.21.2), read by every draw until it is set again, and
a single ramp, smooth (`smoothstep`) from its start to its end. Distant Horizons pushes it out
to 4×10¹⁴ blocks there too, in `FogRenderer.setupFog` for the terrain; from 1.21.2 to 1.21.5 it
hands the game `FogParameters.NO_FOG` instead, black and clear, so `GameFog.colour` asks the game for
its fog's colour again. `FarFog.begin` and `end`,
around the world's entities in `LevelRendererMixin`, set Distant Horizons' fog through
`compat/terrain/GameFog` and put the game's back: one smooth ramp, in every direction or across the
ground, its colour's alpha times `max`, fitted by least squares over two render distances
(`DistantHorizonsFog.fitSmooth`; off by 0.044 at most for its default, 0.04 for a linear fog, 0.19 for the
exponential). There is no floor: a `min` above 0 is only followed on average. Voxy is not
there before 1.21.6, so nothing else changes. The block entities, drawn after, keep the game's.

**Ecstatic** (1.21.1) moves the game's fog out to a hundred times the far distance while it
draws and fogs its terrain with the game's own smooth ramp, in its own shaders, every way round:
from the render distance to `R + (E - R) / 0.45 × falloff`, `E` the edge of its outermost ring
and `falloff` its *fog falloff* setting (0.95 by default), in the game's fog colour. The same
`FarFog.begin` sets exactly that ramp around the entities (`EcstaticLink.fog`), as long as the
game's start is past fifty render distances: Ecstatic's own fog is on. Water, lava, blindness,
a foggy biome or a boss keep the game's.

## Skipping hidden mobs

*Skip Hidden Mobs* (`hideOccludedMobs`) does not draw a distant mob the terrain hides
entirely, which is cheaper with many mobs. `compat/terrain/depth/OcclusionQueries` asks the GPU, against
the depth of the picture, where Voxy's or Distant Horizons' terrain already is (merged by
`FarDepth`):

1. Just before the entities are drawn, the box around each distant mob is drawn against that
   depth, writing nothing, with the matrices of the frame (`LevelRendererMixin`, `renderLevel`;
   `render` from 26.2). From OpenGL 4.3 every box of the frame goes in one instanced draw: the
   fragment shader runs after the depth test (`early_fragment_tests`) and writes a word for its
   box into a shader storage buffer, which is copied to a buffer of that batch behind a fence
   (`drawWords`): a dozen GL calls a frame, however many mobs. Without it, each box is drawn
   inside an occlusion query of its own (`GL_ANY_SAMPLES_PASSED_CONSERVATIVE`, or
   `GL_ANY_SAMPLES_PASSED` without `GL_ARB_ES3_compatibility`), five calls per box
   (`drawQueries`); a failure of the one draw falls back to it for the session. A mob whose answer
   is recent is asked about every other frame (`OcclusionQueries.itsTurn`, `optOcclusionHalf`): with
   the one draw, which costs the same for one box or a hundred, all of them in the same frame, the
   next frame drawing nothing and asking OpenGL nothing; with a query per box, half of them each frame.
   The depth is the merge's copy, or a copy of the game's where a far-terrain mod is installed but
   nothing was merged. With no such mod installed it is the game's own depth, attached to the
   test's framebuffer and never written: nothing is copied (`FarDepth.testOnGameDepth`). And no
   copy is made for the test in a frame with no box to draw, or while the GPU is behind with its
   answers (`OcclusionQueries.wantsDepth`).
2. The answers are read once the GPU has them (the fence passed, or the last query of the
   batch done), up to 4 frames of them waiting, never waited for.
3. A mob whose last answer is "no pixel passed" is not drawn, once it has not shown for 2 s
   (`Sighting`): at the edge of a hill the answer turns several times a second, or once a second as
   the player walks by. It is asked about again on the next frame that has room for a batch, so it
   comes back as soon as one pixel of it would show.

On 26.3's GPU device path (see [Distant Horizons](#distant-horizons)), the boxes are tested
in `compat/terrain/depth/FarDepthGpu` and the answers read back from there, a capped number per frame.

Why the answer can be trusted:

- The GPU projects the box exactly as the mob is drawn, so the answer is the picture's. With a
  *Minimum Size*, the box is as large as the mob is drawn: model, picture and box take their
  size from the same arithmetic (`render/Apparent`), never under a player's height.
- Depth clamping keeps a box past the far plane at the far plane: the sky never hides a mob,
  terrain in front does.
- A mob never asked about, or whose answer is more than six frames old, is drawn.

The `occlusion` scenario checks the answers: a row of remembered cows 200 blocks away, half
of them hidden behind a wall, none once it is gone.

With `optOcclusionQueries` off, or once the queries have failed, the mobs are tested in the
far terrain's world instead (`render/Occlusion`). The two answers are never mixed. With
Vulkan, once Distant Horizons' depth is merged, no mob is skipped: the depth test hides them
pixel by pixel. Which way the frame goes (`DepthFar.openGl`, `FarDepth.gpuPath`) is worked out
once, as the level starts to render (`FarDepth.noteView`): with Vulkan, asking OpenGL throws, and
the GPU path asks Distant Horizons and Iris through reflection, too much for every mob.

## Debug tools

The switches are in *Debug Options...* in the settings, the F3 entries in the game's own
debug options. `/livinghorizon debug` turns the panel and the boxes on or off together.

What the mod says of itself is a list of subjects, `debug/DebugTopic`: mobs, impostors, far terrain,
costs, spikes. Every view goes through that list, never one of its own: the panel has a page for each,
the F3 screen an entry (`DebugHudEntry`), the performance log a group of lines (`PerfLog`). A new
subject has to say what it shows to compile, and is then in all three; `DebugTopicTest` checks it.

| Tool | Switch | What it shows |
|---|---|---|
| Panel | `debugHud` | Top left, hidden with the interface (F1) and while the F3 screen is open, under the lines kept on without F3 (`DebugOverlayMixin` says how far down they go), in pages that fit the screen at any window size and GUI scale (`debug/panel/PanelLayout`: columns as tall as the screen, a page too wide for it split into parts, long text wrapped, tables shortened). A header on every page: the frame rate, the average frame time, the slowest 1 in 100 kept frames and the worst of 10 s, and a graph of the last 240 frames, a bar every two pixels for the worst of two frames (green, yellow over 33 ms, red a spike, cyan the mod's costliest section in that frame; `debug/FrameHistory`). The pages: *Mobs* (cost per tick and frame, the mobs remembered, chosen and built, and what became of every distant mob in the last frame), *Impostors* (the polygons, birds and simplified images of the last frame, the video memory these take, the graphics card's), *Far terrain* (its reads and depth, occlusion, how far this server sends mobs, which optimisations are on), *Costs* (the cost per section below, as a table), *Spikes* (the 8 worst frames of the last 30 s, a spike being a frame over twice the usual and 8 ms longer, each with the three sections of the mod that cost the most in that very frame, or none). Page Down and Page Up turn the pages and their parts, End freezes the panel (numbers, graph and spikes) and lets it go on, Home (or `/livinghorizon debug reset`) forgets everything measured so far: the frames, the spikes, every section's times; rebound in the game's Controls. Only the page shown is read and laid out, once a tick (the numbers change no faster), and drawn every frame from what was laid out; only the *Costs* page asks for the GPU's times. With the panel off nothing is recorded. `DebugPages` builds the pages from numbers read beforehand, so `DebugPanelLayoutTest` lays them out in every language at the issue's window sizes and scales with the game's font and draws them into `build/ui-preview/debug-panel/` |
| Cost per section | `debugHud` | The panel's *Costs* page, and `/livinghorizon`: for each part of the mod the last time, a smoothed average and the worst of the last 5 seconds, which an average alone hides (a save of 100 ms once a minute). A time is that of one call: choosing runs once a second (guessed mobs included, nested in it), so its time is spread over twenty ticks, while the other parts of the tick run every tick and those of the frame every frame. Sections: the client tick (following the server's mobs, choosing, building copies, reading the ground, motion, the copies resting between two looks included, resting players, birds, hidden mobs), the frame (extraction, each step of the far terrain's depth, the occlusion queries, baking and storing the flat pictures, submitting birds and flat pictures, drawing the debug panel itself), the saves with their size in bytes, the server's publication (whole, then its parts: reading the mobs, the guessed mobs, building and sending the messages, with the bytes sent) and the client's handling of what it receives. Over 2 ms shows yellow, over 8 ms red. With OpenGL the GPU's time is shown too for the depth steps, the occlusion boxes and the baking (`GL_TIME_ELAPSED` queries read a few frames later, never waited for), and so is what the game's thread allocates per tick; both are measured only while the panel or the command was asked for in the last 10 seconds. Each section is named `livinghorizon:<section>` in the game's profiler (F3 pie chart, spark). Code: `Profile`, `debug/ProfileHook`, `debug/GpuTimer` |
| Panel in F3 | `living_horizon_mobs`, `fake_entities`, `living_horizon_terrain`, `living_horizon_costs`, `living_horizon_spikes` in the game's debug options (F3 + F6, from 1.21.9) | Each page of the panel as an entry of the F3 screen, turned on one by one; `/livinghorizon debug` turns them all on. Each is a group under a title with the mod's name (the group's own title from 26.4, a first line before), which no line of it repeats. `fake_entities` (*Impostors*) is on from the start |
| Impostors | the panel's *Impostors* page, `fake_entities` in F3 | The polygons of the mod's own entities (distant players and mobs, never the game's), split into full models and impostors (one quad each); with birds shown, a line of the birds drawn, as 3D models and as impostors; a line of impostor sheets baked and waiting; the video memory the impostors take now, from the textures and buffers that exist (`ImpostorAtlas.videoMemory`): the mobs' pages (normal maps, glow layers and tables included) out of *Mob Picture Memory*, the players' out of *Player Picture Memory*, the impostor screen's previews, and what drawing views keeps (targets, read-back buffers, the picture thread's) and the live tiles' texture under a shader pack (`LiveTiles.memory`, 4 MB once made), the last two under *baking*; the live texture; and the graphics card's memory. The `videomemory` scenario checks the count against OpenGL's own sizes |
| Boxes (from 1.21.11) | `debugBoxes` | A box around every distant mob and player, seen through terrain, coloured by what became of it (below). A dot in the middle keeps it visible when the box is smaller than its lines. The nearest 1500 in view only, and the nearest 300 labels (`DebugMarks.MOST_BOXES`, `MOST_LABELS`) |
| Game's mobs | `debugGameMobs` | Boxes around the mobs the game draws itself too |
| Boxes per kind | `box*`, in *Boxes...* | The boxes and labels of one kind on their own switch: real ones drawn by the mod, copies, foreseen animals, players, those not drawn (the game's are `debugGameMobs`) |
| Labels (from 1.21.11) | `debugLabels` | State, kind, distance and size on screen above each box, at a constant size |
| Outlines | `outline*`, in *Outlines...* | An outline around each kind of figure, and a cross where a mob is not drawn (below) |
| Statistics | *Statistics...* (`ui/StatsScreen`) | What is kept, counted when opened and on *Refresh*: remembered mobs (met, shared by the server, guessed), chosen, built and waiting; the guessed mobs kept apart, the chunks looked at and the memory they take; the size on disk of each folder of `config/livinghorizon`, this server's and all |
| Depth view | `debugDepthView` | Bottom right: the game's depth alone, with the far terrain merged in, after the entities, or once the whole world is drawn (a far terrain drawn after the entities, Ecstatic's, shows only there; copied only while chosen). Near is white, far black, sky blue |
| Far terrain | `/livinghorizon lod` (or `voxy`) | Which far terrain mod is read (Voxy, Distant Horizons, Far View or Ecstatic), whether reading it failed, and the state of its depth |
| Optimisations | `opt*`, `depthOcclusion`, `hideOccludedMobs` | Every optimisation has its own switch, to compare the cost (see [Optimizations](#optimizations)) |

### Box colours

| Colour | What became of the mob |
|---|---|
| Green | Copy drawn |
| Pink | Copy of an animal foreseen from the seed, never seen |
| Cyan | Real mob drawn by the mod |
| Blue | Player |
| White | Real mob drawn by the game (with `debugGameMobs`) |
| Yellow | Too small (under about half a pixel) |
| Orange | Behind blocks |
| Brown | Too close for a copy (the [near zone](#handing-over-to-the-real-mob)) |
| Red | Outside the view |
| Purple | Being built |
| Grey | Past `maxDistantMobs` |
| Dark teal | Underground (with `hideUndergroundMobs`) |

### Outlines

Outlines are seen through terrain, in the colours of the boxes, each on its own switch. They
are made for screenshots that compare optimisations.

| Switch | In game | Outline |
|---|---|---|
| `outlineGameMobs` | Real (game) | White, around the mobs and players the game draws |
| `outlineLiveMobs` | Real (mod) | Cyan, around the real mobs the mod draws |
| `outlineCopies` | 3D Copies | Green, around the 3D copies |
| `outlineForeseen` | Foreseen Mobs | Pink, around the copies of animals foreseen from the seed |
| `outlinePlayers` | Players | Blue, around the distant players |
| `outlineImpostors` | Impostors | Magenta, around the impostors |
| `outlineLeftOut` | Not Drawn | A cross a few pixels wide where a distant mob is not drawn at all, in the colour of why: where it is, not what it is |

Outlines need 1.21.9 (impostor outlines: 1.21.9 to 26.1); crosses need 1.21.11.

### Test players who logged off

To try that feature alone in single player:

| Command | What it does |
|---|---|
| `/livinghorizon debug offline test spawn [name] [minutes]` | Places one where you stand, wearing your skin, logged off that many minutes ago (default: `Sleeper1`, `Sleeper2`..., just now), on a copy of what you ride if you ride something |
| `... test spawn <name> <minutes> <count> [radius]` | Places that many (`name1`, `name2`...), up to 100, each on the ground somewhere within the radius around you (16 blocks by default, up to 256), facing a way of its own, on your mount at your height if it flies. Each wears the skin of a different real player (50 of them, then again from the first), fetched from Mojang (from 1.21.9; before, the default skin of its name) |
| `... test crowd <count> [radius] [minutes]` | The same, with names of their own (`Sleeper1`...) |
| `... test glide <count> [radius] [height]` | The same, `height` blocks above the ground (30 by default, up to 256), wearing an elytra: as if they logged off gliding. They come to rest on the ground, or the water, under them |
| `... test clear` | Removes them |
| `... test list` | Shows everyone resting on this server, where and since when |

Test players are never written to the file: they are gone at the next start. In a world the
host shares, the other players see them too (see
[The server's file](#the-servers-file)).

### Performance log

A game started with `-Dlh.perfLog=true` (`debug/PerfLog.ON`) writes, every five seconds of play, a
block of lines starting `[LH-PERF]` into its log: the frame rate and the frame time's 50th, 95th and
99th percentiles and worst, each `Profile` section's CPU milliseconds per frame (summed over the window
by `Profile.Stat.drain`, costliest first, with its calls per second and worst call) and its GPU
milliseconds where measured, what the last frame drew, the garbage collector's collections and time,
what the game's thread allocated (megabytes a second in all, and the share of the mod's ticks and of
its extraction: `debug/Allocation`), and the debug panel's lines. A section's worst far above its
average in a window that had a collection is that collection's pause, wherever it fell. Once, at the start: the mod's version, Java, the graphics card and every
setting. It is read on the player's log when a frame rate problem comes from their own play rather
than the fixed scene `/livinghorizon benchmark` measures. Without the switch nothing is summed or written.

### Benchmark

`/livinghorizon benchmark [seconds]` (`debug/Benchmark`) measures what the mod costs where the
player stands, on their own machine. It is not a player's command: it and its sub-commands are
there only in a game started with `-Dlh.benchmark=true` (`Benchmark.ON`, a JVM argument in the
launcher), and without it they are not even suggested. The player stands still; the settings go through phases:
a warm-up of 20 seconds that is not measured, the mod off, the player's settings, each preset,
the mod off again, distant players, mobs and birds each on their own, then mobs with
*Simplified Entities*, *Skip Hidden Mobs* and *Hide Behind Far Terrain* off in turn, and the mod
off a third time. Each phase settles for 4 seconds, then is measured for `seconds` (8 by
default, 3 to 60): about three minutes in all. `/livinghorizon benchmark stop` ends it early,
and it stops by itself if the world closes or the game pauses.

While it runs, the debug views and the easter eggs are off, and the frame rate cap, vsync and
the game's slowdown when idle (from 1.21.2) are lifted; `MinecraftFrameMixin` times every
frame from the top of `Minecraft.runTick`. Everything is put back at the end, and nothing is
saved. The report goes to `livinghorizon/benchmarks/benchmark-<date>.txt` in the game folder
and to the log. Per phase: frames per second, the 1% low, the 99th percentile and worst frame
times, and the cost in milliseconds against the mod off (the mean of its three phases, whose
spread is given as the drift: a smaller cost is noise); then the mod's own counters, the
game, GPU, mods and settings. A phase where the player moved or a screen was open is marked.

`/livinghorizon benchmark world` (`debug/BenchmarkWorld`) makes a world to run it in, the same
every time it is made. It is a new single player world, "Living Horizon benchmark", added to
the world list: the world the player is in is saved and closed first (as *Save and Quit*),
never changed. The command says so and only goes ahead on `/livinghorizon benchmark world
confirm`. Nothing in it is random:

- a flat world of a fixed seed, without structures, creative, filled in through the world
  creation screen (`CreateWorldScreenAccessor` presses *Create*);
- time stopped at noon, clear weather, and no mob, patrol, trader or phantom spawning, no
  random ticks, no fire (the game rules under their old names and their 1.21.11 ones);
- a flat world spawns animals as its chunks are generated, so every chunk within 48 of the
  start is generated first with `/forceload`, 16 by 16, and emptied;
- then every mob is summoned with data: its kind, place and facing chosen, a fixed id, no AI,
  the tag `lh_bench`. Given data, `/summon` does not pick a random variant.

The player stands at 0, 0 facing south, where each part of the mod has its zone: mobs the
game draws (20 to 56 blocks), mobs past its entity distance (72 to 136), part of them behind
a wall, about 500 remembered copies (192 to 480), part of them behind a hill, a herd past the
default mob distance (576 to 672), and a pond, a wheat field, a tree and a tower for the
birds. The far herds are never sent to the client: a scan of 48 chunks remembers them once
the world is built.

Players who logged off cannot be built into the world: test players are never saved. While the
benchmark runs there, it places a crowd of 48 of them itself (`BenchmarkWorld.placeCrowd`), on a
grid from 48 to 240 blocks clear of the mobs' rows, near enough to be drawn as models, far
enough to be pictures, some behind the wall and the hill. They wear the default skin of their
names (`LhBench1` and on), so nothing is fetched, and are taken away as it ends; test players
placed by hand stay. With *Offline Player Activity* on they still move about as they like.

Once built, the world gets a marker file, `livinghorizon-benchmark`, in its folder. In a world
with that file, the benchmark puts the player back at 0, 0 facing south and fixes the render
distance (12), the entity distance (100%) and the field of view (70) for the run, then puts
them back; the report says it ran there. Two reports from that world, before and after an
update, measure the same scene. Birds still choose where they fly by chance.

## Commands

`/livinghorizon` is a client command: it never reaches the server.

| Command | What it does |
|---|---|
| `/livinghorizon` | Whether positions are shared, how many mobs are remembered and drawn, the cost per tick and per frame, and every distant player followed, with where their position comes from and how far they are |
| `/livinghorizon config` | Opens the settings |
| `/livinghorizon impostors` | Opens the impostor preview (*Simplified Images...*) |
| `/livinghorizon scan [radius]` | Reads the mobs of the chunks around, in single player (see [Scanning nearby mobs](#scanning-nearby-mobs)) |
| `/livinghorizon foresee [radius]` | Foresees the animals of the land nobody explored within that many chunks, up to 1024 (see [Animals of unexplored land](#animals-of-unexplored-land)) |
| `/livinghorizon bird <kind>` | Calls a group of birds of that kind (see [Calling birds](#calling-birds)) |
| `/livinghorizon lod` (or `voxy`) | Which far terrain mod is read and the state of its depth |
| `/livinghorizon debug` | Turns the debug panel and the boxes on or off together |
| `/livinghorizon debug offline test ...` | Test players who logged off (see [Test players](#test-players-who-logged-off)) |
| `/livinghorizon benchmark [seconds]` | Measures what the mod costs, part by part, and writes a report (see [Benchmark](#benchmark)); only with `-Dlh.benchmark=true` |
| `/livinghorizon benchmark world` | Makes the benchmark's world, the same every time, after saying so; `... confirm` goes ahead |

Three key bindings, unbound by default: *Toggle Distant Players* (flips `enabled`), *Toggle
Underground Mobs* (flips `hideUndergroundMobs`) and *Open Living Horizon Settings*.

## Settings reference

Every setting is in `config/livinghorizon.json` (`FarConfig`). The file is read at start and
written back with every setting in it, including the ones a newer version adds. Its
`version` field is the file's layout, not a setting: an older file is brought up to date on
load, one step per version (`FarConfig.migrate`, each step tested in `FarConfigTest`).
`src/test/oldconfig` holds the file each released version wrote on its first start, its defaults
as Gson saved them: `OldConfigTest` reads every one, brings it up to date, and checks that a
player's choices survive. A release that changes the file's layout adds its own.

### The client's files

The settings, the remembered mobs and the players who logged off are written through
`JsonStore`:

- into a temporary file beside the real one, then moved over it: a game that stops while
  saving leaves the old file whole;
- the remembered mobs and the players who logged off on a thread of their own, one file after
  another (`track/SaveThread`), which closing a world waits for, 20 seconds at most;
- a file that does not read (a typo made by hand, a file cut short) is moved aside as
  `<name>.bad`, said in the log, and the mod starts from the defaults or an empty list;
- the lists keep the version of their layout, `{"version": 1, "mobs": [...]}` and
  `{"version": 1, "players": [...]}`; a bare list, as files were before, reads as version 0.
  A file of a newer version is read as well as this one can, after a copy is kept as
  `<name>.v<version>`.

In game, the settings are in the mod's screen: the *Living Horizon...* button of the Options
screen, Mod Menu (Fabric, Quilt) or the mods list (NeoForge, Forge), the settings key, or
`/livinghorizon config`. From Sodium 0.8 the main screen's settings are on Sodium's video
settings pages too, with the same names, and its sub-screens open from there.

The mod's screens sit in a column on the left and leave the world in view. While a distance
setting of the main screen is hovered or dragged, and for a moment and a half after it
changes from the keyboard, `render/DistancePreview` draws what it measures in that world
(`SideOptionsScreen.distance` marks the setting, with its shape):

- blocks from the player (*Simplification Distance*, the render distances, *Roaming Radius*,
  *Bird Distance*): a sphere of that radius round the camera, from its bottom up to a fence
  of `16 + distance / 50` blocks above the camera, with a bright rail along the top. Where
  the terrain meets it is that distance; the fence looks lower the farther it is. 0 (no
  limit, or off) draws nothing;
- *Scan Radius*: the same fence along the edge of the chunks a scan reads
  (`dx² + dz² <= radius²`, as `MobScan`);
- *Min. Flight Height*: a ceiling at that height above the player or the sea, as wide as
  *Bird Distance*, with the chunk lines on it.

It is submitted with the entities, like the birds, so that terrain in front of it hides it,
the far terrain's included while its depth is merged. From 1.21.11, without a shader pack, it
is drawn as the game's debug quads: no fog, no depth written. Before, those write depth (water
and clouds behind would be lost), and under a shader pack Iris gives them no program of the
pack (its `IrisPipelines` leaves them out), so Photon's passes paint over them: a glowing
entity's render type draws it there, which Iris gives one, fogged as entities are (without a
pack, past the game's fog it only shows with Voxy or Distant Horizons). The screen asks for it every frame
and it fades out once it stops asking; it is gone as soon as no screen is open. Sodium's page
does not show it.

The *Preset* button (*Low*, *Normal*, *High*, *Ultra*) sets only the settings that scale the
cost: `impostorDistance`, `maxDistantMobs`, `mobMaxDistance`, `birdDensity` and
`birdMaxDistance`. *Normal* is the defaults. Changing one of them by hand shows *Custom*.
No preset goes without a limit: *High* is 1500 mobs to 1024 blocks, *Ultra* 3000 mobs to
2048 blocks (`NumberSliderTest` checks every preset and the defaults). No default goes without
one either; settings version 13 moves the old High and Ultra and the old unlimited default
distances (players, animation, entities) to the new values, and keeps a no limit set by hand.

The sliders of whole numbers on the mod's screens are `ui/NumberSlider`, which the game's own
option lists build through its `OptionInstance.ValueSet` (made public by the access widener
before 26.2, where the game made it so). Only a slider with no limit at its end (the counts and
the render distances, `NumberSlider.typable`) takes a typed value; one within bounds does not,
its ends being what the mod can do. A right click turns it into a text field, which
`SideOptionsScreen` hands the keys until Enter (kept when it reads as a value), Escape or a
click. It takes digits only, and shows the slider's last number on no limit. A number below the
range is brought up to it; past the last number it is kept as typed (shown at that last place,
`NumberSlider.beyond`). No limit is a value of its own (`NumberSlider.UNLIMITED`, `FarConfig.UNLIMITED_MOBS` and
`UNLIMITED_OFFLINE` for the counts, 0 for the distances), reached only at the slider's right
end, never typed. Sodium's rows show a typed number past their end as their last place's value
(`SodiumOptions.typedPast`) and leave it as it is when saved there. The arrow keys move it one value, ten with Shift, where the
game moves it a pixel. `NumberSlider.asksBeforeUnlimited` names every
setting whose right end is no limit (the three counts and the four distances), none of them
safe without one: dragged there, the slider shows it and keeps it on release once the player
says yes; stepped there, at once. The release is heard by the screen too (`SideOptionsScreen`,
`NumberSlider.afterRelease`): before 1.21 the game hands it only to the widget under the cursor,
and a slider dragged past its end is released beside it. Sodium's page cannot ask as its slider moves:
`SodiumOptions.asking` holds the value at *Apply* and asks then, and no reads the page back.

### Target FPS

With `targetFpsOn`, off by default, how far and how many are drawn go up from the player's settings while the
game holds the target, and down while it does not. The player's numbers are never written over: they are where it starts
from, again whenever they change (a preset), and what is used the moment it is off.

- `FrameTarget` decides how far: 12 steps down (positive) and 12 up (negative), from the frames and the time the mod takes of them, without asking the
  game anything (`FrameTargetTest` plays made-up games). It judges two seconds at a time, freezes left out (five times
  the usual frame, one frame in twenty at most: uneven frames count, as on the game's counter), and waits two more
  after each change. Under 95 % of the target twice in a row (once, when far under) it goes down.
  - **How far at once**: where the mod's milliseconds cover what the frame has too many, the step that takes them off
    (each step takes the same share off, a tenth is left at the least). Where they do not, the rest may be the
    graphics card's work, which is not measured: one to four steps, then twice as many each time that was not enough.
  - **Up again**: once held, one step up is tried after 6 s, since a game held to its limit never says how much room it
    has; a step that does not hold is taken back and tried again twice as late, up to 2 minutes.
  - **Past the player's settings** it climbs the same way, a step at a time, as long as 97 % of the target holds (`SPARE`):
    until the game slows down, or the last number of each slider. Never past a slider's end, and no limit is never set.
  - **Feeling its way** (`feel`): short of the target even at the least, something else takes the rest, and whatever
    gains no frames is given back. Back up by one step, two, four while the frame rate stays within 2 % of the least
    settings', then between what does and what does not; straight to where it came from when the way down gained
    less than 3 %. It ends on the most that costs nothing: the player's own settings under a heavy shader pack
    (`ELSEWHERE`), somewhere between otherwise. A difference counts only past what the frames
    waver by on their own (three times, told from how much a look's four parts differ), after up to three looks; in doubt, the
    settings are given back. It asks again after one minute, then two, up to ten, or as
    soon as the game slows down or the mod takes half as much time again.
- `FrameCost` is the time the mod takes of a frame on the game's thread: its tick, its extraction and the sections
  timed there (`Profile`), one inside another counted once. The game's own drawing of the mod's figures and the
  graphics card's work are not in it: it is the least the mod takes, which is why the frame rate has the last word.
- `AdjustedSettings` says what the settings are at a step, each by the same share at every step: Max Mobs, Mob, Entity and
  Player Render Distance, Max Offline, Bird Density and Bird Distance, **and nothing else**: neither from where
  mobs are simplified, nor Animation Distance, nor Max Entities. One at 0 (none wanted) stays there.
- Those seven are greyed out on both screens while it is on (`FarConfigScreen.adjusted`, `SodiumOptions.notAdjusted`):
  one more in `AdjustedSettings` is greyed out there too. They show what is used right now, yellow below the player's
  number and green above (`NumberSlider.StandIn`), and their tooltip gives the player's own (`FarConfigScreen.adjustedNote`). Sodium shows no
  value on a row greyed out unless told to (`setControlHiddenWhenDisabled`): `SodiumOptions.live` gives it.
- `TargetFps` is where the rest of the mod reads them (`mobDistance`, `entityDistance`, `playerDistance`, `most`,
  `mostOffline`, `birdDensity`, `birdDistance`), **never the fields of `FarConfig`**, which the screens, the presets and
  the memory estimate use. It lowers the target to what the game may draw (*Max Framerate*, the screen's rate with
  VSync), and does not count the frames of a paused game, a window in the background, or a game that slows itself
  down while the player is away. Paused by the mod's own settings they do count, so that the sliders move there.

The row's tooltip says what the settings are right now, the frame rate and the mod's milliseconds, and so does the debug panel's *Mobs* page. The `targetfps`
scenario checks it on a herd, with made-up frame rates (`TargetFps.pretend`).

### Settings changed while the game is paused

A single player game is paused by its settings, and the mod's tick with it. `MobMemory.tickPaused` and
`RestingPlayers.tickPaused` still choose, guess and build who is drawn, twice a second, so that a distance or a number
changed there shows at once; nobody moves, and the copies' clock (`clock`) does not go on. The birds only come and go
once the game goes on. The mod's screens show the frame rate in their corner (`SideOptionsScreen.drawFps`). The
`pausedsettings` scenario checks it.

### Main screen

#### General

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `easterEggs` | Easter Eggs | `true` | | A few surprises, now and then |
| `targetFpsOn` | Target FPS | `false` | | How far and how many are drawn follow a frame rate by themselves, up and down from the player's settings (see [Target FPS](#target-fps)). No preset sets it |
| `targetFps` | Target | `60` | 30 to 240 | That frame rate; hidden while *Target FPS* is off (greyed out on Sodium's page, which hides no row) |
| `dissolveMobs` | Gradual Appearance | `true` | | Distant mobs drawn as pictures come in and go out dithered, over a second, rather than all at once (`Dissolve`) |

#### Performance

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `impostors` | Simplified Mobs | `octahedral` | `off`, `classic`, `octahedral` | Far mobs drawn as a picture of themselves (see [Impostors](#impostors)), flat or octahedral |
| `impostorBirds` | Simplified Birds | `classic` | `off`, `classic` | 3D birds past the same distance or size drawn as pictures, even with every distant figure off |
| `impostorEntities` | Simplified Entities | `octahedral` | `off`, `classic`, `octahedral` | Far boats, vehicles and mannequins drawn as pictures too, from every height; set from `impostors` when it came (layout 12) |
| `impostorPlayers` | Simplified Players | `octahedral` | `off`, `classic`, `octahedral` | Distant players become impostors too; off, they keep their whole model at any distance |
| `impostorShading` | Shader Lighting | `true` | | Under a shader pack that reads normal maps, the pictures are baked evenly lit with a normal map each, so the pack lights them like the models; twice the video memory. From 1.21.6; the classic pictures only (the octahedral ones go through the live tiles) |
| `impostorDistance` | Simplification Distance | `128` blocks | 0 to 2000 | Past this distance an impostor stands in for the model (`0`: the size alone) |
| `impostorPixels` | Simplification Size | `10` pixels | 0 to 64 | A figure shorter than this on screen is an impostor too, even closer than `impostorDistance` (`0`: the distance alone) |
| `impostorMemoryAuto` | Automatic Picture Memory | `true` | | The two below follow what the graphics card has free, and what they say is left aside |
| `impostorMobMemory` | Mob Picture Memory | `1024` MB | 64 to 4096 | Video memory the mobs' pictures may take, apart from the players' |
| `impostorPlayerMemory` | Player Picture Memory | `512` MB | 32 to 2048 | Video memory the players' pictures may take (riders with what they ride), apart from the mobs' |

#### Distant Players

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `enabled` | Show Players | `true` | | Distant players are drawn at all. The *Toggle Distant Players* key flips it |
| `showVehicles` | Mounts & Vehicles | `true` | | Draw the mount they were last seen on |
| `playerMaxDistance` | Player Render Distance | `4000` blocks | 1 to 4000, or no limit | Past this, distant players are not drawn (`0`: no limit, the right end of the slider) |
| `offlinePlayers` | Offline Players | `true` | | Players who logged off are shown and remembered; off, neither |
| `maxOfflinePlayers` | Max Offline | `256` | 0 to 1000, more when typed, or no limit | How many players who logged off are drawn at once, nearest first (`0`: none; no limit is the slider's right end, which 1000 in an older settings file becomes) |
| `offlineLife` | Offline Player Activity | `true` | | They live their life around their spot; off, they sit on it |
| `offlineRoam` | Roaming Radius | `50` blocks | 8 to 128 | How far from their spot they walk around and look for a bed or a chest (50 is about a village) |
| `offlineNames` | Offline Player Names | `true` | | Their name above them, marked offline, and when they were last seen, under the crosshair |
| `offlineTag` | Offline Mark | `true` | | *(offline)* after their name above them |
| `offlineTabList` | Offline in Player List | `true` | | They are listed in the player list (Tab) after those online, where the server allows it |
| `offlineLocatorBar` | Offline in Locator Bar | `true` | | The 16 nearest are pointed at on the locator bar, as rings, where the server allows it (from 1.21.6) |

*Clear Offline Players* forgets every player who logged off on this server. On a server with
the mod, they come back at their last position.

#### Distant Mobs & Entities

In three parts, on both screens: *General*, *Mobs* (the living kinds, mannequins excepted) and
*Entities* (boats, vehicles, mannequins).

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `mobTypes` | General: Mobs & Entities... | Every mob and boat of the game and of other mods, and the vehicles their rider steers | | Which mobs and entities are shown, and remembered by this client. A change shows at once, the game paused or not (`MobMemory.kindsChanged`) |
| `hiddenMobs` | Mobs & Entities..., *Hidden* | Empty | | Kinds never shown, over `mobTypes` and name tags: a type id, or `modid:*` for every kind of a mod (its switches then locked). A kind shown until now and switched to *Hidden* is written here, so a modpack can ship the list; *Defaults* keeps the `modid:*` entries. Ids the game does not have (a mod taken out) are kept, harmless; entries are tidied on load (lower case, a bare name read as `minecraft:`, empty ones and repeats dropped). Version 14 of the file lists there the kinds it knew and did not show that were shown by default: the game's, and other mods' that are not monsters (sorted once the game has registered them, `unsortedMobs`); other mods' monsters, hidden by default before 0.13, and kinds the game no longer has cannot be told apart from a choice and are shown |
| `stillMobTypes` | Mobs & Entities..., *Still* | Happy ghast, mannequin | | Mobs shown standing still instead of walking their loop; a boat or a vehicle is only *Shown* or *Hidden* |
| `scanRadius` | General: Scan Radius | `32` chunks | 4 to 1024 | Chunks around you read by a scan, in single player (32 chunks = 512 blocks) |
| `foreseeRadius` | General: Guess Radius | `64` chunks | 4 to 1024 | Chunks around you *Guess Nearby Mobs* foresees the animals of the land nobody explored in |
| `distantMobs` | Mobs: Show Mobs | `true` | | Remembered mobs stay visible far away |
| `maxDistantMobs` | Mobs: Max Mobs | `512` | 0 to 4000, more when typed, or no limit | How many are drawn at once, nearest first, the animals foreseen from the seed included (`0`: none; no limit is the slider's right end, which 1000 in an older settings file becomes). No limit here and in `mobMaxDistance` together can crash the game |
| `mobMaxDistance` | Mobs: Mob Render Distance | `512` blocks | 1 to 4000, or no limit | Past this, distant mobs are not drawn (`0`: no limit, the right end of the slider) |
| `rememberNamedMobs` | Mobs: Name-Tagged Mobs | `true` | | A mob with a name tag is shown whatever its type |
| `vanishPuff` | Mobs, Advanced: Vanishing Puff | `false` | | A distant mob seen vanishing does so in the game's puff of smoke, an enderman in its teleport's specks (`MobMemory.poof`) |
| `hideUndergroundMobs` | Mobs: Hide Underground Mobs | `false` | | Distant mobs and entities underground are not drawn, never in the Nether or the End. The *Toggle Underground Mobs* key flips it |
| `seedMobs` | Mobs: Show Guessed Mobs | `true` | | The animals a server with the mod foresees in land nobody has explored, from the seed, are shown |
| `animationMinPixels` | Mobs: Min. Animated Size | `10` pixels | 0 to 40 | A distant mob shorter than this on screen stops walking about and stands (`0`: always walks) |
| `animationMaxDistance` | Mobs: Animation Distance | `4000` blocks | 1 to 4000, or no limit | Past this, every distant mob stops walking about and stands (`0`: no limit, the right end of the slider) |
| `distantEntities` | Entities: Show Entities | `true` | | Remembered boats, vehicles and mannequins stay visible far away |
| `maxDistantEntities` | Entities: Max Entities | `256` | 0 to 4000, more when typed, or no limit | How many of them are drawn at once, nearest first, apart from the mobs: a crowd of mobs never pushes an aircraft out (no limit: the slider's right end) |
| `entityMaxDistance` | Entities: Entity Render Distance | `4000` blocks | 1 to 4000, or no limit | Past this, distant boats, vehicles and mannequins are not drawn (`0`: no limit, the right end of the slider; few, and an aircraft is seen from afar) |
| `knownMobTypes` | (not shown) | Those met so far | | Mob types already offered once, the game's and other mods': a new one is shown from the start, then left as you set it |
| `knownVehicles` | (not shown) | Empty | | Vehicles that are neither mobs nor boats, as found from their renderer or met, listed in *Mobs & Entities...* |
| `seatedVehicles` | (not shown) | Empty | | Those of them that only seat their riders (a minecart): listed, never shown by default |

*Forget All* forgets every mob, boat and vehicle remembered on this server; those a server with
the mod shares come back by themselves. *Scan Nearby Mobs* runs a scan.

#### Birds

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `skyBirds` | Show Birds | `true` | | Birds and bats around you |
| `birdDensity` | Bird Density | `100` percent | 0 to 500 | How many birds, all kinds together (`0`: none, `500`: five times as many) |
| `birdMaxDistance` | Bird Distance | `800` blocks | 100 to 3000 | How far away birds can be |
| `birdMinHeight` | Min. Flight Height | `30` blocks | 0 to 200 | Height above you (or the sea, whichever is higher) below which flocks and birds of prey never fly |
| `birdSize` | Bird Size | `1` times | 1 to 6 | How much bigger than life birds are drawn |
| `birdStyle` | Bird Style | `3d` | `3d`, `2d` | `3d`: small models with beating wings; `2d`: flat pixel sprites |
| `hiddenBirds` | Bird Types... | Empty | | Kinds switched off: `flocks`, `geese`, `raptors`, `gulls`, `pigeons`, `robins`, `tits`, `ducks`, `bats`, `parrots` |

### Debug Options

#### Show on Screen

| Setting | In game | Default | What it does |
|---|---|---|---|
| `debugHud` | Debug Panel | `false` | The debug panel, top left |
| `debugBoxes` | Boxes on Mobs | `false` | A coloured box around every distant mob and player, seen through terrain |
| `debugLabels` | Labels on Mobs | `false` | State, kind, distance and size on screen above each box |
| `debugGameMobs` | Game's Mobs Too | `false` | Boxes around the mobs the game draws itself too |
| `box*` | Boxes... | `true` | Which other kinds get their box and label: `boxLiveMobs`, `boxCopies`, `boxForeseen`, `boxPlayers`, `boxBirds` (amber as models, magenta as pictures, as large as they are measured for their picture), `boxLeftOut` |
| `debugDepthView` | Depth View | `0` | `0` off; `1` the game's depth; `2` with the far terrain merged in; `3` after the entities; `4` the whole world |
| `outline*` | Outlines... | `false` | See [Outlines](#outlines) |

#### Display

| Setting | In game | Default | Range | What it does |
|---|---|---|---|---|
| `extendFarPlane` | Extended View Range | `true` | | Push the far clipping plane out past the farthest figure, so terrain can hide it |
| `minApparentPixels` | Minimum Size | `0` pixels | 0 to 32 | Above 0, a distant figure (player, mob, bird) is never drawn smaller than this, and stops shrinking (`0`: off) |
| `renderTrackedVehiclesFar` | Keep Ridden Vehicles | `true` | | Never cull a mount that carries another player |

#### Optimizations

Every one is on by default. Switch one off to see what it saves.

| Setting | In game | What it does |
|---|---|---|
| `optViewCulling` | Skip Outside the View | Copies outside the view are not prepared at all: past the circle round the corners of the screen as it is zoomed this frame (`DepthFar.tanHalfFov`), and through a spyglass past its sides too (`Apparent.pastSide`); a copy the hitbox would leave out is asked again with the box the game culls it by (`render/CullBox`), its whole model |
| `optGlance` | Quick View Check | A copy out of view, or in view but behind terrain, is left out of the frame from a row of numbers kept beside the others (`track/Glance`: where it stands, its culling box, what the hidden-mob test keeps of it, whether terrain is known under it), filled when it was last left out and forgotten once the tick moved it; one standing still and drawn as a picture is drawn again from its row for two to four ticks; off, each copy is read every frame |
| `optTinyCulling` | Skip Specks | Copies smaller than about half a pixel are not prepared (only when no minimum size is set) |
| `depthOcclusion` | Hide Behind Far Terrain | The far terrain's depth on distant mobs and players, pixel by pixel (see [Far terrain depth](#far-terrain-depth)) |
| `optLazyDepth` | Lazy Far Depth | The far terrain's depth is merged only on frames that draw something past the render distance |
| `optDepthRegion` | Local Far Depth | The far terrain's depth is merged, and put back, only in the screen rectangle round the distant figures (see [Far terrain depth](#far-terrain-depth)) |
| `optParallelRead` | Parallel Reads | The far world is read on several threads at once rather than one |
| `optColumnCache` | Remember Far Ground | Ground already read in the far world is kept for two minutes |
| `hideOccludedMobs` | Skip Hidden Mobs | Distant mobs the terrain hides entirely are not drawn (see [Skipping hidden mobs](#skipping-hidden-mobs)) |
| `optOcclusionQueries` | Hide Mobs by Depth | How `hideOccludedMobs` decides: occlusion queries on the GPU; off, lines of sight in the far terrain's world |
| `optDhFade` | DH Fade | Distant Horizons' fade leaves the entities alone, without a shader pack; off, it paints its terrain over distant mobs |
| `optVoxyShadows` | Voxy Shadow Fix | Our far figures are written into Voxy's depth, on their own pixels only, so that Photon's terrain shadows do not fall across them |
| `optVoxyFog` | Voxy Fog Fix | Without a shader pack, the world's entities get Voxy's fog, which stops growing past a limit (see [Fog on distant figures](#fog-on-distant-figures)); off, the game's fog |
| `optDhFog` | DH Fog Fix | Without a shader pack, the world's entities get Distant Horizons' far fog, which takes the game's away (see [Fog on distant figures](#fog-on-distant-figures)); off, no fog on them |
| `optBackgroundBuild` | Background Build | Saved mobs are read off the game's thread and built within 2 ms per tick |
| `optStillTiny` | Still Tiny Mobs | Mobs under `animationMinPixels` stop walking about and stand |
| `optFreezeHidden` | Freeze Undrawn Mobs | A copy not drawn for half a second is not animated nor read by the tick, only moved where the server says, until the frame draws it again |

Older names are still read from the file:

| Old name | Now |
|---|---|
| `voxyOcclusion` | `depthOcclusion` |
| `optLazyVoxyDepth` | `optLazyDepth` |
| `optParallelVoxy` | `optParallelRead` |
| `optHiZ` | `optOcclusionQueries` |
