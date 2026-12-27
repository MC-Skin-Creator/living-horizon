# The trailer on another machine

Where the film stands on 27 December 2026, how to go on with it anywhere from this repository alone, and
what is left. `SKILL.md` says how the tool works; read it first. Keep this page true as shots are filmed,
and delete it once the film is out.

## What was asked

A trailer for the mod, made by a script that records a video: it plays scenes of gameplay by itself and
shows what the mod does, all of it, and that one really sees without limit. The mobs first, with concrete
cases: a group of pillagers far away, a village far away, someone looking for a horse; in the End, all the
endermen on the islands; in the Nether, the ghasts flying far away and all the piglins. It must show that
the mod works with the far terrain (LOD) mods. Shots and gameplay prepared in advance, everything measured,
wanted and calculated.

## Setting a machine up

1. **The machine**: Windows and an NVIDIA card for the filming (8 GB was enough), 32 GB of memory (15 GB
   free to start the game), 15 GB of disk for the game and its world, 40 GB for the takes and the edit
   (`build/trailer/heavy.txt` may name a folder of another disk). The edit alone runs anywhere.
2. **Programs**: JDK 25 (`LH_JDK` names its folder), Python 3.12 with
   `pip install numpy pillow opencv-python-headless scipy`, ffmpeg 7 on the path with `hevc_nvenc`.
3. **The font and the logo**: Manrope, the variable one (`Manrope-VariableFont_wght.ttf`, Google Fonts),
   installed in Windows; and `living-horizon_seul_ligne-3D_mix-couchant.png`, which is not in the repository:
   put it in `store/titles/` of the main checkout, or name its folder in `LH_TITLES`. Without it the edit
   writes the name in plain letters.
4. **The game**: the Modrinth app, with a profile named `Fabric 26.3` (Minecraft 26.3, Fabric Loader
   0.20.1), started once so that the app has installed it. It may hold no mod at all. `LH_PROFILE` names
   the folder of another one.
5. **The mods and shader packs**: `python trailer.py fetch` brings those of `setup.json` the profile has not,
   in those very versions, from the addresses written there, and checks each (`--list` only names them).
   Another version of Terralith, Tectonic, Towns and Towers or Dungeons and Taverns makes another land, and
   every camera is placed on this one.
6. **The mod**: `./gradlew :26.3.x:jar --configure-on-demand` at the root of the repository.
7. `python trailer.py prepare`, then `python trailer.py game --memory 3500m`, left running.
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

## Where it stands

| Take | Pack | State |
|---|---|---|
| `ghasts`, `piglins` | Complementary | filmed in 1440p, good |
| `islands`, `endermen` | Complementary | filmed in 1440p, good; their light is lifted in the edit (`LOOKS`) |
| `open_near`, `open_far`, `open_far_depth`, `open_life` | Photon | framed without the game |
| `village`, `pillagers`, `lookout`, `horses`, `ride`, `daisy`, `players`, `camp`, `outro`, `button` | Photon | the same |
| `birds` | Photon | to frame in the game: flocks come by themselves (`Ambience.summon`) |
| `compat_voxy`, `compat_photon`, `compat_bsl`, `compat_complementary`, `compat_solas` | each its own | framed without the game |
| `compat_dh` | Photon | needs `game --far distanthorizons`, never tried; its land must first be made by Distant Horizons itself round (-1700, 450) |

The takes stay on the machine that filmed them. The storyboard (105.6 s, 44 bars), the music, the sounds, the
titles, the labels and the edit are written; the edit ran from end to end on drafts, in English and French.
Nobody has listened to the music yet.

## What is left, in order

1. One game per pack (each pack loaded again takes 1 to 1.5 GB that never comes back): Photon first, with
   `stage overworld` and all its takes, then Complementary, none, BSL, Solas, then Distant Horizons.
   The options written for Complementary in the Nether (`AMBIENT_MULT`) hold in the Overworld too: look at
   `compat_complementary` small first, and give it options of its own if it is too bright.
2. Look at pictures of every take, then `python edit.py --language en` and `--language fr`, and a 1080p one.
3. To film the Nether again: `stage the_nether --only piglins` right before `film piglins`, since they walk
   away. To film the End again: the endermen named in the scene's `marks` are the mod's guesses, which come
   from the seed; one is only there in the chunks this client does not hold.
4. Bring in `develop` before the pull request (draft, into `develop`): it holds later fixes of far mobs, and
   the jar filmed with should have them (last brought in on 27 December).

## What was learnt the hard way

- Two games at once took all the memory of the first machine, and the user's own crashed. The guard is in
  `trailer.py` (`START_ABOVE`, `LEAVE_BELOW`, `user_games`): keep it.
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
- Guessed mobs are never drawn in chunks the client holds: at a render distance of 12 they start 210 blocks away.
- After a crash the game's process may hang: end it by its own number, once its command line is seen to hold
  `lh.director.port`.
