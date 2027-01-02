# The trailer on another machine

Where the film stands on 2 January 2027, how to go on with it anywhere from this repository alone, and
what is left. `SKILL.md` says how the tool works; read it first. Keep this page true as shots are filmed,
and delete it once the film is out.

## What was asked

A trailer for the mod, made by a script that records a video: it plays scenes of gameplay by itself and
shows what the mod does, all of it, and that one really sees without limit. The mobs first, with concrete
cases: a group of pillagers far away, a village far away, someone looking for a horse; in the End, all the
endermen on the islands; in the Nether, the ghasts flying far away and all the piglins. It must show that
the mod works with the far terrain (LOD) mods. Shots and gameplay prepared in advance, everything measured,
wanted and calculated.

After a first draft, the author asked for this, and it is what the film follows now:

- music free of any right, in the spirit of the game's own; the game's font for everything written;
- the logos of Voxy, Distant Horizons and every mod the film names;
- the game's settings shown at the start, a very short render distance and the simulation distance, to say
  that the mod takes over and nobody has to touch them again;
- the mobs coming with the light of the wave, none before it, and less abruptly;
- a village much farther away; the pillagers, the horses, the cow and the offline players as they were;
- the cow's distance alone, without where the game stops; three thousand is no limit, it is a setting;
- the End in one shot without a cut: an island, one farther, one very far, each enderman with its distance;
- three players in one wide picture (by the tents, on the mountain, in the sky), then each in turn;
- the birds for longer; at the end the three players starting close and flying away over the herds;
- a few easter eggs one has to look for (`Eggs`; not to be named anywhere).

The second version had "display problems" and "was not beautiful", without a word of which. What was found and
mended: the texts, labels and logos drawn again on whole pixels; land missing for a frame; ground whose light
jumped; mobs that turned at once, near the camera and at the end of the longest zoom; a village stepping behind
a bank; the haze over what is far; the light of the Nether and the End; clouds through mountains; the offline
players, who now sit and warm up by the fire; the three gliders, who flew in jerks and are now in sight to the
last; the trails chorus plants left over the End; black strokes at the sides of the cow's water; a hole in the L of
the logo (in the author's own picture too); sugar cane and bamboo that glowed; clouds in specks and stripes at the
edges of the shots that move.

The third version was liked. The author then asked for the film once more, in the look of the game's own trailers:
Photon with square clouds, the Bare Bones resource pack, pixelated shadows, a light outline round the blocks and
the mobs, a picture sharp to the horizon, far shadows included, no noise, little bloom. Test pictures first; the
version before is kept. And, from the same shots in the same look, a GIF and a small video of each feature, and the
same view without the mod and with it, for the mod's pages on Modrinth, CurseForge and its site (`pages.py`). On 1 January
2027 the author said to go on, and to make this version in English only.

On 2 January, the fourth version in hand, they asked for two things more: "otherside", from the game, as its music; and
for the words to take up those of the mod's site, clearer and friendlier to a player, by the skill written there for them
(`player-writing`). That changes two points of the list above: the music is no longer one of our own, and the render
distance of 2 chunks is not shown any more, since the site says nothing of what the mod leaves as it is.

## Setting a machine up

1. **The machine**: Windows and an NVIDIA card for the filming (8 GB was enough), 32 GB of memory (15 GB
   free to start the game), 15 GB of disk for the game and its world, 40 GB for the takes and the edit
   (`build/trailer/heavy.txt` may name a folder of another disk). The edit alone runs anywhere.
2. **Programs**: JDK 25 (`LH_JDK` names its folder), Python 3.12 with
   `pip install numpy pillow opencv-python-headless scipy`, ffmpeg 7 on the path with `hevc_nvenc`.
3. **The logos**: the mod's, `living-horizon_seul_ligne-3D_mix-couchant.png`, is not in the repository: put it in
   `store/titles/` of the main checkout, or name its folder in `LH_TITLES`; without it the edit writes the name in
   plain letters. The other mods' are read from their own jars; the shader packs have none in theirs, so each has
   a little sun, unless `build/trailer/logos/` holds a picture of its name (`Photon.png`). The letters are the
   game's, read from its jar.
4. **The game**: the Modrinth app, with a profile named `Fabric 26.3` (Minecraft 26.3, Fabric Loader
   0.20.1), started once so that the app has installed it. It may hold no mod at all. `LH_PROFILE` names
   the folder of another one.
5. **The mods and packs**: `python trailer.py fetch` brings those of `setup.json` the profile and `.minecraft` have
   not, in those very versions, from the addresses written there, and checks each (`--list` only names them).
   Another version of Terralith, Tectonic, Towns and Towers or Dungeons and Taverns makes another land, and
   every camera is placed on this one.
6. **The mod**: `./gradlew :26.3.x:jar --configure-on-demand` at the root of the repository.
7. `python trailer.py prepare`, then `python trailer.py game --memory 3500m`, left running. `prepare` also makes
   the two packs of the film's look, which are nowhere else: Photon with the changes that `setup.json` lists, and
   Bare Bones fitted to 26.3 (`textures.py`). That one compares the pictures of Minecraft 1.21.11 and 26.3: a
   launcher must have installed both, or Gradle have built the mod for 1.21.11.
8. **The world**: in `game --far land`, the game with Voxygen, `python trailer.py world` makes it from its
   seed, then `python trailer.py land` has Voxygen
   make the land the cameras see (100 to 400 chunks a second) and surveys it. Or bring the first machine's,
   1 GB, from its `build/trailer/game/saves/Trailer` to the same folder before `prepare`: only the survey is
   then to make, with `run Survey dim=overworld out=<this checkout>/build/trailer/survey/overworld`, and the
   same for `the_end`.
9. `python trailer.py stage overworld` and so on. Without a survey the cast stands where `cast.json` says.

Tried from a fresh clone, with no profile, on the first machine: `fetch` (its own files standing for the
network), `prepare`, `check`, the music and pictures of the edit. **Never tried**: a real download, `world`,
`land`, and staging from `cast.json`. If `land` fails, do by hand what it does, from the places of `LAND` in
`trailer.py`: `run Scout do="voxygen pause" dim=the_end x=1100 y=160 z=0 wait=5`, then
`run Scout do="voxygen radius 56;voxygen resume"`, and `run Scout do="voxygen status"` until it says `0 left`.
A dimension is entered with Voxygen paused, or the game may crash as it makes its first chunks. Never film in
that game: Voxygen sends every mob as far as its land, and the far ones are drawn twice.

Nothing built by hand was seen in the first machine's world. The tool puts the gold and the lights of the
Nether and the camp by itself (`BUILT` in `scenes.py`).

**What only the first machine has**, and what stands for it elsewhere: the takes, the films and the files of the
pages (filmed and cut again by the commands of `SKILL.md`); the world and its far land (step 8); the mod's logo
(step 3); Bare Bones, the changed Photon and the other packs (steps 5 and 7). Nothing else: the scenes, the cast,
the music, the words and the settings are all in this folder.

**The packs are their authors'**: neither they nor the copies made here go into the repository or to anyone.
Photon's licence allows pictures and videos, sold or not, and changes for oneself; the shot that names Photon is
filmed with the pack itself (`photon itself` in `scenes.py`). Bare Bones is "All Rights Reserved": its author
asks to be written to before a commercial use, which the author of the mod is to do before the pages show it.

## Where it stands

- **The third version**, in the look it was liked in, is edited from end to end in English and in French (129.6 s,
  54 bars). It is commit `b7c184b2`: its `scenes.py` and `storyboard.py` film and cut it again. Its films are in
  `D:/living-horizon-trailer/version3/` on the first machine.
- **The fourth, in the new look** (`TRAILER_LOOK`, `NETHER`, `THE_END` and `AGAIN` in `scenes.py`), with our own music, is
  commit `9831b7b2`, sent on 2 January 2027. Its films are in `build/trailer/version4/` on the first machine.
- **The fifth**, commit `eebb18af`, sent on 2 January 2027, is the fourth's takes, cut again on "otherside" with the
  site's words (123.8 s): not one was filmed again, and each shot lost a little of its end, or of its start (`skips`).
  In `build/trailer/` on the first machine:
  `living-horizon-trailer-en.mp4`, in 1440p as it was filmed, for YouTube, and `living-horizon-trailer-en-1080p.mp4`.
  The words are still in both languages: `--language en,fr` makes the French one too.
- **The pages**: every file of `pages.py` was made in that look and sent on 28 December 2026. On 2 January 2027 the ten
  clips whose words now follow the site's were made again and sent, GIF and video: all the features but
  `wild-horses-spyglass` and `works-with`, which say what they said, as the comparisons and the stills do. Their takes
  hold no easter egg: `horses_plain` and `birds_plain` stand there for the film's `horses` and `birds`.
- The takes stay on the machine that filmed them, in the folder its `build/trailer/heavy.txt` names, one folder per
  look. Elsewhere all of it is filmed again with the table of `SKILL.md` ("All of it again").
- **The music**: nobody but a meter has listened to how its bars are joined. Mojang allows in videos the tracks of its list
  [Minecraft Creator-Safe](https://open.spotify.com/playlist/5T4KWhz9Q8r98skQBimtlH), "otherside" among them on that day,
  credited, in a video that follows its usage guidelines
  ([its page](https://www.minecraft.net/en-us/article/can-i-use-minecraft-music-)). Look it up there once more before the
  film is published: the list may change. Were the quiet bars under the End not liked, `BARS = [(9, 12), (46, 29)]` fits
  the same pictures with one jump alone.
- The shader packs' own logos wait for a yes to be downloaded.

After a change to the words or the cut, `python edit.py --language en --height 1080` cuts again only the shots
that changed (all of them: a quarter of an hour), and gives way to the player's game as the filming does;
`python mix.py build/trailer/audio/trailer.wav` makes the sound alone. A change to `seams.py` has every take looked
through and every shot cut again: `touch` the sidecars, then the parts, of those it leaves as they were.

To film the Nether again: `stage the_nether --only piglins` right before `film piglins`, since they walk away; the
End, `stage the_end` likewise. The last two endermen named there are the mod's guesses, which come from the seed;
one is only there in the chunks this client does not hold, and where it has met no real one.

## What was learnt the hard way

- Two games at once took all the memory of the first machine, and the user's own crashed. The guard is in
  `trailer.py` (`START_BESIDE`, `LEAVE_BELOW`, `user_games`): keep it.
- The first pictures of a pack were black until its clock was the film's (`Clock.computerNanos`). If one is
  black at a fresh start with Photon: `run Shaders`.
- Far copies follow the server's mob about five ticks late, and the server's word on the farthest comes every
  7.5 s: hence `Copies.jump` as a take starts.
- Far mobs drawn twice were Voxygen's doing: it has the server send every mob as far as its land, 900 blocks,
  and the game draws them beside the mod's copies. The filming game runs without it.
- Monsters are never shared by the server: filmed from their places, the far ghasts were not there at all until
  the player had been sent to meet them (`Meeting`), from 45 blocks and no closer than 32, or they are forgotten.
- The far land was coarse in the first seconds of a take: cured by whole frames (`WholeFrames`), which also film faster.
- The game sends ghasts, cows, horses and villagers to 160 blocks, endermen, piglins and pillagers to 128;
  past that the mod's copies are what is filmed. It remembers 2000 mobs: stage fewer.
- Guessed mobs are never drawn in chunks the client holds, nor where it knows a real one: placed endermen took the
  place of the guess a label was to follow. Whoever must be somewhere is put there and does not walk (`STILL`).
- The first pictures in a world, or of Distant Horizons in a game, come before the land does: look once, then film.
- The chunks round the camera were drawn before their light came in one take, black for all of it, and it was only
  seen in the edit. Each take sends their light again and waits for it (`Daylight`); its report counts them.
- A rider filmed again was five blocks ahead, half out of the picture: actors ran on while the first frame was made
  ready, longer in 1440p. They start over with the film (`Actor.begin`). Look at a take filmed again beside the old.
- The music played beside a filming game took the last of the memory, and the game left.
- The haze over the End's last island was not fog but the violet beams of its sky, which add up with distance
  (`END_BEAM_INTENSITY`). Complementary's clouds stand where the mountains do: two other heights (`CLOUD_ALT1`).
- A take in the End or the Nether waited ten minutes for its mobs: the server sends them no farther than what the
  client last said it draws, and nothing told it that had changed (`broadcastOptions`, in `Stage.distances`).
- A film is judged moving, at full size: everything wrong in the second version was fine in its stills.
- The fourth version was first sent with some thirty frames that were not whole: plants one sees through over the End, a
  lake without its water, a cave through the last hill. A frame is the mean of six pictures, and land changed hands
  between two of them. Looked for as a frame unlike both its neighbours, two of them were found; `seams.py` now takes
  what jumps as it comes to a frame, again as it goes, and at no other round it, and the edit mends that frame. Plants
  that come back as they were are mended only: easing their light left halos round those close to the camera.
- A script already running keeps the rules it was started with, and writes what it finds beside the takes with them: wait
  for it to end before looking through the takes with a new `seams.py`.
- What is followed on the picture says how it moves: a take's `.jsonl` holds its place at every frame, and one that is
  off a smooth way by pixels jerks. The gliders were by twenty, unseen in any still.
- The lava of the Nether was orange without the mod and yellow with it: Voxy keeps a picture of each block, taken as it
  starts, at whatever moment of the lava's animation that is. Two views to be compared are filmed one right after the
  other, in one `film`: the pack is not loaded again between them (`tune`), so neither is Voxy.
- Iris 1.11.7 crashed the game as a pack changed (`XHFPTerrainVertex.write`), half an hour and five packs in: start it
  again with the next pack (`--pack solas`).
- After a `prepare`, the far villagers had lost the clothes of their trades: the mod's memory was in the folder it
  empties. Whatever was filmed before is not proof that it will be so again: look at each new take beside the old.
- A file over 30 MiB does not reach the author's phone: send the film in parts, or small.
- The system's disk went from 14 GB free to none in minutes, and the export stopped for want of room: Windows had made its
  page file larger, as other programs started beside three sheets of stills. It gave the room back by itself a little later.
- Mobs wander: hours after the staging a sheep filled the lens of `ride`. Look at a take's first frames beside the old
  ones. Whoever stands in the way is moved by `run Scout do=...` once the camera is there (`look.py scene`), since a
  command reaches the mobs of loaded chunks only.
- A mob the mod draws keeps the look the client last saw it in: horses given plain coats by command had their spots
  again in the next take. Look once from near them, then film.
- After a crash the game's process may hang: end it by its own number, once its command line is seen to hold
  `lh.director.port`.
