---
name: trailer
description: Make or change Living Horizon's trailer (or any film of the mod) - the real game plays the shots by itself and is filmed frame by frame, then the takes are cut on the music with titles, labels and sound, in English and French. Use when the user asks for a trailer, a video, gameplay footage or a clip of a feature, a new shot, or the same trailer again for a new version.
---

# The trailer

Everything is a script: the places, the camera's paths, the cast, the cut, the words. The same
commands give the same film, so a shot is changed by changing its lines, and a new version of the mod
is filmed again without anyone playing. `HANDOVER.md` sets a new machine up and says what is left to film.

```
python trailer.py fetch                      the mods and packs of setup.json that are missing here
python trailer.py prepare                    the game's folder, copied from the launcher's profile
python trailer.py game                       the game, on a desktop nobody sees (leave it running)
python trailer.py world                      only where there is no world to copy: makes it from its seed
python trailer.py land                       then its land, and the survey of it: in `game --far land`
python trailer.py stage overworld            the cast, once per world (--only horses,villagers: those groups)
python trailer.py film village daisy         takes, in 1440p and 60 frames a second
python trailer.py stop
python edit.py --language en,fr              the film, from the takes there are; each picture is made once for both
python edit.py --shots ghasts,piglins --height 720 --out clip.mp4   a clip of some shots, with their sound
python trailer.py film horses_plain          a take of the mod's pages: the film's, without what it hides
python pages.py                              the pages' GIFs, small videos and stills, a feature each (--list, --gifs or --videos alone, --zip)
```

Python with numpy, Pillow, OpenCV and scipy; `ffmpeg` on the path; Windows and an NVIDIA card for the
filming. All it makes goes to `build/trailer/` (git leaves it out), or for the heavy files to the folder
named in `build/trailer/heavy.txt`. Films and pictures are never committed.

## Who does what

| File | What it holds |
|---|---|
| `storyboard.py` | the music's bars and the shots on its beats, their words, labels and sounds, and the takes to film for them |
| `scenes.py` | each scene: the camera's path as a function of the second, the hour, the shader pack and its options, who is there and how they move |
| `setup.json`, `cast.json` | the versions of everything, each file's address and fingerprint, the world's seed and the settings; where the cast stands (`trailer.py cast` writes it again after a change to the groups) |
| `director/` | the mod that films: a clock of its own (each frame is 1/60 s of the game, however long it takes to draw), the camera, the picture sent to ffmpeg. Never shipped |
| `shots/` | scripts loaded into the running game each time they are asked for: `Film`, `Look` (one picture), `Scout`, `Populate`, `Who`, `Survey`... No restart to change one |
| `land.py`, `world.py`, `guesses.py`, `camera.py`, `animatic.py` | the world and the mod's guessed mobs read from their files, and the shots drawn without the game: frame a shot there first |
| `look.py` | pictures to judge by: a scene in the open game, frames of a take, a moving mob close up over time; the same moments under other settings of the shader pack (`try`), how light a picture is (`tones`) |
| `textures.py` | the resource pack, fitted to the film's game: its overlays folded in, each picture where 26.3 looks for it |
| `pages.py`, `Gif.java` | what the mod's pages show: a GIF, a small video and a still of each feature, and the same view without the mod and with it; the GIFs come from an encoder of its own, sharp under the 5 MB of Modrinth's gallery |
| `mix.py`, `sound.py` | the music, bars of one of the game's own tracks, and over it the game's sounds and those of the edit |
| `score.py` | the music of the fourth version, written note by note and played by arithmetic; of it the film uses the last touch alone (`master`) |
| `edit.py` | the cut: waves between two takes of one path, blur of the fast moves, the haze taken off a long zoom |
| `seams.py` | what jumps in a take from a frame to the next: land whose light changes as it passes from Voxy to the game, which the edit brings over gently, and the frame in between, half of each, which it mends from the one before; land or a mob missing for longer (`--holes`); a mob that turns at once (`--turns`) |
| `jerks.py` | what goes forward in jerks in a take, or in the finished film (`--film`): points of the picture followed over 41 frames, the camera's movement taken off |
| `words.py`, `logos.py` | everything written, in the game's own font, read from its jar at its own pixels: sentences, labels that follow a mob with its real distance, the game's sliders; and the logos of the other mods, each read from its own jar |

## The look

The game's own trailers: square white clouds, light everywhere, plain textures, a light line along the blocks, sharp
to the horizon. Photon and Bare Bones, set and changed for it:

- `TRAILER_LOOK`, `NETHER` and `THE_END` in `scenes.py` hold the options of the pack, each with its reason;
  `CLEAR_AIR` and `air` take the haze off. `LOOKS` in `storyboard.py` only adds a little contrast at noon.
- `setup.json` lists, one by one, the words changed in the film's own copy of Photon and why: grain and width of the
  far shadows, the outline on the mobs too, no stripes far off, no trace of the frame before. `prepare` makes that
  copy; a shot that names the pack is filmed with the pack itself (`photon itself`).
- Each frame is drawn six times with the clock stopped (`AGAIN`), a little beside each other, and is their plain mean:
  that is what takes the grain and the jagged edges away without a blur.
- `look.py tones` gives the light of a picture next to that of the game's trailers; `look.py try` films a moment under
  other options. Judge at full size: a picture made smaller hides the grain, one made larger makes a blur of its own.

## The music and the cut

"otherside" by Lena Raine, 92 beats a minute, a beat every 39.13 frames. Mojang has it on its list of tracks a video may
use ([its page](https://www.minecraft.net/en-us/article/can-i-use-minecraft-music-)); the last picture credits it. It is
read from the launcher's files, the heaviest copy there (newer versions of the game hold a lighter one), and never
copied into the repository.

- `BARS` names the bars heard from the light on (frame `LIGHT`, the track's bar 9, where its drums come in). None is
  heard twice: the music jumps on a bar line, between two chords that follow each other in the track. `mix.py` joins
  them there, lets what is cut off ring a little, and raises the quiet bars (`RAISED`).
- Two clocks. Every shot is cut on a beat of the music (`beats`). What happens inside it is told in units of 36 frames
  from the start of its take (`BEAT`), so a shot may move without its words, labels and sounds being written again.
- `skips` leaves out the first frames of a take, so that what it shows falls on a beat: the eye in the village, the last
  island of the End as the drums come back.
- `python storyboard.py` checks that the shots follow each other, that their takes are long enough, and that the music
  ends with the picture. Another track: its first bar must start with the file, or `song` in `mix.py` be told where it does.

## The words

Those of the mod's site, by its skill `player-writing` (repository `living-horizon-website`): read it before writing any.
Every sentence says something the mod does: what it renders, how far, with what. No image ("gives life", "live on"), no
slogan, no exclamation mark; a guess is always called one; what a limit contradicts is not promised. How far chunks are
drawn is not this mod's: of the game's settings the film shows the simulation distance alone.

## Rules

- **The computer is the user's.** The game never starts while they have one open or when memory is
  short, and leaves by itself when they open one (`watch`): two games at once took all the memory and
  theirs crashed. Never go around that guard, never stop their game.
- **Nothing of theirs is changed.** Mods, settings and the world are copied from the profile
  (`PROFILE`, `WORLD` in `trailer.py`), never written there. Only `fetch` downloads: ask them first.
- **What is shown is what the mod does.** Far mobs are real ones on the server or the mod's own
  guesses, drawn by the mod in the game. Mobs may be placed by command, a camp built, a light put; a
  picture is never painted over, and the "before" is the same path filmed with the mod off.
- **Players have the game's default skins**: never the skin or the name of someone real, the mod's own
  test players included.
- **The simulation distance on the picture is that of the game that filmed it**: 5 chunks (`SIMULATION`), the lowest
  there is, in every take, with a render distance of 2. Another one means filming everything again.
- **No limit is said with what it is**: a setting, which each player suits to their machine.
- **The easter eggs stay secret.** `easterEggs` is off in every take but those whose scene asks for one by its
  number (`Eggs`), somewhere one has to look for it. The film never names one, and nothing here, in a commit or
  in a pull request says more than its number. The mod's pages show none at all: where the film hides one, they have
  a take of their own (`PLAIN_TAKES` in `storyboard.py`), and `pages.py` refuses any other.
- **The packs stay on this computer**, those made here included, and so do the films and the music's file: never
  committed, never sent.
- The last picture says it is not an official Minecraft product.

## All of it again

One pack and one far-terrain mod per game: a shader pack loaded twice leaves 1 to 1.5 GB behind it.
`trailer.py game ... &`, its takes, `trailer.py stop`. The takes go one at a time, with nothing beside them,
neither the edit nor the music; `daisy` and the opening take minutes. Every new place keeps memory too: from
14 GB free a game films four takes or so, then start another. About an hour in all.

| Game | First | Takes |
|---|---|---|
| `--pack photon` | `stage overworld` | `open_far` `open_far_depth` `open_life` `village` `pillagers` `lookout` `horses` `ride` `daisy` `players` `camp` `birds` `outro` `button` `compat_photon` |
| `--pack photon --far none` | | `open_near` |
| `--pack photon` | `stage the_nether`; `stage the_end` | `ghasts` `piglins`; `endermen` |
| `--pack none`, `complementary`, `bsl`, `solas` | | `compat_voxy`, `compat_complementary`, `compat_bsl`, `compat_solas` |
| `--pack photon --far distanthorizons` | its land, from the mountain: `run Scout "do=tick freeze" x=-2080 y=260 z=20`, ten minutes the first time, until no bare stone is left up there (`look.py scene x.jpg compat:0.5`) | `compat_dh`, after `tick unfreeze` |

`setup.json` holds Distant Horizons 3.3.4: the later ones refuse this Iris.

For the pages: every take but `open_near`, `ride`, `outro` and `button`, `horses_plain` and `birds_plain` in place of
those two, then the views held still, one without the mod and one with it: `opening`, `village`, `pillagers`,
`ghasts`, `endermen`, `camp` and `birds`, each with `_without` and `_with` after its name (`HELD` in `storyboard.py`:
the second of the path at which the camera stays).

In `open_near`, `open_far` and `open_far_depth` nothing lives, not even the game's own mobs near the camera
(`entities: 0`): `open_life` brings everybody at once, with the light of its wave (`WAVES`).

## A new shot

1. **Find the place** on a map of the land (`run Survey`, then `land.py`), and check the lines of sight:
   a mob needs 70 pixels of height to be seen for what it is. At 1440p a block one block away is
   `720 / tan(fov / 2)` pixels, divided by its distance: an enderman 400 blocks away wants a lens of 6 degrees.
2. **Write the scene** in `scenes.py` and the shot in `storyboard.py`; `python storyboard.py` checks the cut.
3. **Look at it without the game**: `python animatic.py --sheet out.jpg name:0,2,4`.
4. **Look at it in the game**, a picture or a small take (`film name --height 360`), then film it.
5. Look at the pictures of every take before cutting: a mob in a wall, a chunk not loaded, a label over a face.
6. **Look at it moving**: stills say nothing of what lasts a frame. `python seams.py --holes --turns name` names the
   frames; look at each with its neighbours, at full size (`python look.py`). The same with `--film` on the cut.
   `python jerks.py name` says what moves in jerks: legs and wings do by two or three pixels, the rest should not.

A mob that must be somewhere at a given moment is moved by the server along a path (`movers`, left to
itself before its `since`), its copy follows as in any game. Before a take the cast is placed first and the
copies are made again (`Copies.renew`), so that none walks to its place under the camera. Villagers and
piglins walk away: `stage` them right before their take.

Whoever is found by a long zoom keeps still (`ai=False` in its `Group`), and takes the pose it is found in
while it is too far to be seen turning: `poses`, by the name of its mark: from when, its body, its head.
Low among a herd, `"entities": 0`: the game draws none of its own, only the mod's copies, or each mob near
the camera turns or nods at once as the game's takes over. A camera high up that looks at mobs a thousand
blocks away starts to draw farther than the game does (`near`, in blocks, with nothing nearer than that;
`nearFrom`, from which second on, where the shot begins close to something).
At a hundred blocks a second and more the player goes ahead of the camera (the scene's `player`), or the
edge of the game's own land shows on the water.

A label follows one of a group by its rank, or the nearest to a place among several (`marks`: `ranks`,
`near`): a herd moves between two takes. The shot's `follows` turns the blur of the fast moves off from that
beat on, for whoever the eye goes along with, and `LOOKS` in `storyboard.py` sets a take's light and colours,
from one frame to another if need be (`then`: the blue air of three kilometres taken off as the lens gets there).

Photon's sky goes by the day of the world, not by `clouds` (the shaders' clock: the water, the leaves): a
scene's `time` picks it, `CLEAR + hour` for one clear to the horizon. The low clouds of the other days stand at
a height of 183: they hide the top of a higher mountain in one take and pass behind it in the next, and it
popped up between the two. Wherever such a mountain matters, or two takes follow one path, film under `CLEAR`.

A server shares where the animals, the villagers and the golems are, never the monsters: the mod shows
far away those the player has met. Nor does it share a villager's trade: one never seen here is in plain
clothes. `Film` sends the player to each of these this client does not know (`Meeting`) before it takes its
place; the take's report says how many stops it took, and `never met` must be 0. `prepare` empties the
game's `config`, and with it all those met.

While a take is filmed Sodium and Voxy draw whole frames (`WholeFrames`, their "flawless frames" mode
for recorders): no chunk comes up late, no far hill is refined under the camera. The report's
`wholeFrames` says how many of them listen: two with Voxy, one with Distant Horizons.

## When something is off

- **A mob drawn twice, one that stays behind**: something sends it past where the game does. Voxygen did,
  as far as its land, so it only runs to make the land (`game --far land`). `film <take> --height 360
  --doubles ghast` lists every figure of a kind halfway through; `run Shared dimension=... group=...` says
  what the client knows of a group.
- **Land missing for one frame, near the camera**: a shader pack mixes a frame with the last ones, and a piece
  of Sodium's terrain came in between. The director draws the frame again until it is whole (`SectionsMixin`,
  `terrainWhole`), the clock stopped; whatever else changes at once before the camera calls `Director.unsettled`.
- **Ground that turns darker or lighter at once**: Voxy drew it, the game does now, piece by piece. The edit
  eases it (`seams.py`), except on water, whose waves change with it.
- **Plants one sees through, a lake without its water, a cave through a hill, for one frame**: with `again`, a frame is
  the mean of several pictures, and that land changed hands between two of them. The edit shows the frame before there,
  moved on as the camera went; `python seams.py name` names those frames: look at a few once they are cut.
- **A ladder of thin dark lines behind whatever goes by close to the lens** (Complementary, over the far
  land): the pack mixes a frame with those before it. `"again": 6` in the scene's `args` draws every frame six
  times more, the clock stopped: they are gone and all is sharper, at a third of the speed.
- **Black strokes on the water, at the sides of a shot that goes fast**: Voxy is a frame late with the pieces of
  its land that come into view. `again` as well: 4 was enough at a thousand blocks a second.
- **Clouds in specks or stripes at the edges of a shot that moves** (Photon): it draws a sixteenth of them in a
  frame and takes the rest from those before. `OPTIONS` in `scenes.py` has it draw them all in each.
- **A far player who flies in jerks**: the server shares the players five times a second, and the mod's copy
  speeds up and slows down as often: nothing from where one plays, twenty pixels through a telescope. A take
  shares them at every tick (`Online.share`); `SHOWN_LATE` in `scenes.py` is how late they are drawn then.
- **Plants that glow far away** (sugar cane, bamboo): Voxy and Distant Horizons draw them in a plain green. A
  take's `green` in `LOOKS` holds back what is greener than the grass.
- **Another hour, another sky in the first take after the Nether or the End**: each dimension has a clock of its
  own, and `time set` turns that of the one the player stands in. `Stage.hour` names the one it means.
- **A whole village behind a bank from one frame to the next** (a shader pack, mobs a thousand blocks away):
  their depth is rounded, by 0.4 block at 800 blocks and nearly 3 at 1,500. `near`, above.
- **Somebody of another take standing about, in a stranger's skin**: they were online there and are offline
  players since. `Resting.nobody` has them forgotten as a take starts.
- **A label that follows nobody**: the mob it names by its id (`copy`) is not drawn from there; the mod
  guesses none in the chunks the client holds. `run Who type=enderman` lists those it draws.
- **Mobs missing far away**: Voxy has no land there yet (*Only Over Terrain*), more than 2000 are staged,
  or their chunks are not loaded on the server (`Cast.load`).
- **Something wrong in one take only, or "the server does not answer"**: nothing heavy beside a take, the
  edit least of all: it takes memory too, and the game leaves when little is left. A take cut short leaves
  a broken file.
- **"the film could not be written"**: the graphics card has no memory left to encode with, most often
  after several shader packs in one game. One game per pack; `film` falls back on the processor.
- **A pack too dark or foggy far away**: far copies have the full light of the sky and none of the blocks'.
  Set the pack's own options in `OPTIONS` or in the scene's `options`, never its files.
- **The Distant Horizons shot** needs a game of its own: `game --far distanthorizons`. So does the render
  distance with its own fog, as without any of those mods: `game --far none`.
- **Stripes on far walls at a long zoom** (Photon): its far shadows, on the sides the sun grazes. Another hour.
- **A crash while land is generated**: hold voxygen (`run Scout do="voxygen pause"`) as a dimension opens.
- **Land cut along a straight line far away**: never made there. Add the place to `LAND` in `trailer.py`, and
  make it in `game --far land` as `land` does.
- **The game leaving after many tries**: each change of the picture's size keeps some memory for good. Look at
  things in the size they are filmed in, or start again.
- **A wave over a take filmed without the mod**: the mod is what reads the far terrain's depth. The same
  moment is filmed once more with it (`open_far_depth`), and `DEPTHS` in `storyboard.py` says whose it is.
