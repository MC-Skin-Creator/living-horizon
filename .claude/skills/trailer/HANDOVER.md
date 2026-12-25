# The trailer on another machine

Where the film stands on 25 December 2026, how to go on with it anywhere from this repository alone, and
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
   put it in `store/titles/` of the main checkout, or name its folder in `LH_TITLES`.
4. **The game**: the Modrinth app, with a profile named `Fabric 26.3` (Minecraft 26.3, Fabric Loader
   0.20.1), started once so that the app has installed it. Its mods and shader packs are the ones of
   `setup.json`, in those very versions: each has its page, its address and its SHA-512. Another version of
   Terralith, Tectonic, Towns and Towers or Dungeons and Taverns makes another land, and every camera is
   placed on this one. Their settings are the ones they come with, those of `setup.json` included.
5. **The world**: in that profile, *Create New World*: name `Trailer`, *Creative*, commands allowed, seed
   `-4571089696696897057`, everything else as it is. Leave it as soon as it has opened.
6. **The mod**: `./gradlew :26.3.x:jar --configure-on-demand` at the root of the repository.
7. `python trailer.py prepare`, then `python trailer.py game --memory 3500m`, left running.
8. **The land**, which Voxygen makes at 100 to 400 chunks a second. For each line, go there, wait until
   `voxygen status` says `0 left`, and go on. A new dimension is entered with Voxygen paused, or the game
   may crash as it makes its first chunks.

   ```
   python trailer.py run Scout do="gamemode spectator;gamerule advance_time false;weather clear 1000000;voxygen radius 128" x=-1200 y=200 z=500
   python trailer.py run Scout do="voxygen status"
   python trailer.py run Scout x=900 y=200 z=425                                  the sea east of the cow, for the longest shot
   python trailer.py run Scout do="voxygen pause;voxygen radius 30" dim=the_nether x=0 y=100 z=100 wait=5
   python trailer.py run Scout do="voxygen resume"
   python trailer.py run Scout do="voxygen pause" dim=the_end x=1100 y=160 z=0 wait=5
   python trailer.py run Scout do="voxygen radius 56;voxygen resume"
   python trailer.py run Survey dim=overworld out=<this checkout>/build/trailer/survey/overworld
   python trailer.py run Survey dim=the_end out=<this checkout>/build/trailer/survey/the_end
   ```
9. `python trailer.py stage overworld` and so on. The cast's places are in `cast.json`, worked out on the
   land once: they are the same everywhere.

Not needed elsewhere: nothing was built by hand in the first machine's world. The tool puts the gold and the
lights of the Nether and the camp by itself (`BUILT` in `scenes.py`).

## Where it stands

| Take | Pack | State |
|---|---|---|
| `piglins` | Complementary | filmed, good; stays on the first machine, film it again |
| `ghasts` | Complementary | light and moves are right, but the ghasts past 230 blocks were on the picture twice: `Film` now places the cast before the camera and has the copies made again (`Copies.renew`), **not tried yet** |
| `islands`, `endermen` | Complementary | framed without the game, never seen in it |
| `open_near`, `open_far`, `open_life` | Photon | framed without the game; the cast is not staged yet |
| `village`, `pillagers`, `lookout`, `horses`, `ride`, `daisy`, `players`, `camp`, `outro`, `button` | Photon | the same |
| `birds` | Photon | to frame in the game: flocks come by themselves (`Ambience.summon`) |
| `compat_voxy`, `compat_photon`, `compat_bsl`, `compat_complementary`, `compat_solas` | each its own | framed without the game |
| `compat_dh` | Photon | needs `game --far distanthorizons`, never tried; its land must first be made by Distant Horizons itself round (-1700, 450) |

The storyboard (105.6 s, 44 bars), the music, the sounds, the titles, the labels and the edit are written; the
edit ran from end to end on drafts, in English and French. Nobody has listened to the music yet.

## What is left, in order

1. In one game with Complementary: `stage the_nether`, `film ghasts --height 360`, and look at the far ghasts
   over time (`run Doubles type=ghast` lists every figure of a kind); then film it, and `piglins` right after
   `stage the_nether --only piglins`, since they walk away.
2. In the same game: `stage the_end`, look at `islands` and `endermen`. Voxy may draw its islands without the
   pack there ("undefined variable inIceCaves" in the log): `SULFUR_CAVE_FOG=false` is meant to cure it.
   The names of two endermen the mod guesses are in the scene's `marks`: they come from the seed.
3. One game per pack (each pack loaded again takes 1 to 1.5 GB that never comes back): Photon first, with
   `stage overworld` and all its takes, then Complementary, none, BSL, Solas, then Distant Horizons.
4. `open_far` has the mod off, so no far terrain depth for the wave that uncovers it: film its first 84 frames
   once more with the mod on and put the depth files in `<takes>/open_far.mp4.depth/`. Without them the wave
   goes over a flat land.
5. Look at pictures of every take, then `python edit.py --language en` and `--language fr`, and a 1080p one.
6. Bring in `develop` before the pull request (draft, into `develop`): it holds later fixes of far mobs, and
   the jar filmed with should have them.

## What was learnt the hard way

- Two games at once took all the memory of the first machine, and the user's own crashed. The guard is in
  `trailer.py` (`START_ABOVE`, `LEAVE_BELOW`, `user_games`): keep it.
- The first pictures of a pack were black until its clock was the film's (`Clock.computerNanos`). If one is
  black at a fresh start with Photon: `run Shaders`.
- Far copies follow the server's mob about five ticks late, and the server's word on the farthest comes every
  7.5 s: hence `Copies.jump` as a take starts.
- The game sends ghasts, cows, horses and villagers to 160 blocks, endermen, piglins and pillagers to 128;
  past that the mod's copies are what is filmed. It remembers 2000 mobs: stage fewer.
- Guessed mobs are never drawn in chunks the client holds: at a render distance of 12 they start 210 blocks away.
- After a crash the game's process may hang: end it by its own number, once its command line is seen to hold
  `lh.director.port`.
