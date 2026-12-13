---
name: shader-bench
description: Check Living Horizon under the best known shader packs on the test machine (Minecraft 26.3, Fabric, Sodium, Iris) - one game, the packs turned on one after the other, and for each the distant mobs against the game's own drawing, the simplified images, the depth view, what hides behind a hill, night, the log and the frame rate, in a report. Use when the user asks for a shader benchmark, whether a shader pack works with the mod, or after a change to rendering, impostors or the depth code that a pack may read.
---

# The shader bench

The companion of `regression-bench`, whose engine it uses (`jars.py`: the installed game, the
scene's world, the agent inside the game) and whose home folder it shares (`LH_BENCH_HOME`). That
one compares builds; this one compares **shader packs**, with one build, in **one game**: without
shaders first, then each pack in turn. A pack that ends the game is set down as such, and the
others go on in a new one.

```
python shader_bench.py run                          # the newest develop pre-release, every pack
python shader_bench.py run --packs photon-shader,bsl-shaders --fps 0
python shader_bench.py run --jar <a jar built here>
python shader_bench.py run --far voxy               # with a far terrain mod, or dh
python shader_bench.py report <run>                 # numbers and sheets again, from the pictures
```

Run it with the regression bench's Python (`LH_BENCH_HOME/venv/Scripts/python.exe`). Play only what
the user asked for: a far terrain mod, other packs or another build are proposed, never added.

**The user never touches the game, nor the game the user.** It opens on a Windows desktop of its
own (`desktop.py`), where no mouse nor key reaches it: nothing shows on screen while it runs. The
keys go through the agent, so it needs 26.3 or later. Each picture also checks that the camera
looks where it was put, and is taken again if it does not.

## The packs

`packs.toml`: the most downloaded on Modrinth that name 26.3, and Rethinking Voxels, which does
not but is too well known to leave out. Their versions are pinned in `LH_BENCH_HOME/shader-pins.json`,
apart from the regression bench's; `--update` takes the newest. Each is played with its own defaults.

## The scene

`scene.py`. The render distance is 10 and Entity Distance 50 %: the game stops drawing most mobs
about 40 blocks away and the mod takes over, on the game's own ground.

| View | What it is for |
|---|---|
| `studio` | eleven kinds side by side and a player who logged off, 60 blocks away: translucent (slime, allay), glowing eyes, enchanted armour, a charged creeper. The iron golem is tall enough for the game to draw it: a reference beside the others |
| `spot` | the rows as a player sees them; the frame rate, mod off then on |
| `far` | copies the server no longer sends |
| `mountain` | a crowd of golems right behind a mountain, none to be seen |
| `studio-night` | the studio at midnight |

In each, `off` (the mod off), `models`, `simplified` (octahedral, the default), `depth` (the depth
view, after the entities). In the studio also `game`: the mod off and Entity Distance at 500 %, so
the same mobs at the same place **drawn by the game itself under the same pack**. That is what the mod's are
judged against, not the picture without shaders.

## Read a result

`LH_BENCH_HOME/shader-results/<run>/`: `report.html`, `summary.json`, the pictures per pack, the
log while each pack was on, `_review/_<view>.jpg` (a line per pack), `_review/<pack>.jpg`.

- `seen`: of the mobs' pixels, the share that changed from the mod off. Compare it with the `none` line.
- `error`: how far from the game's own drawing, 0 to 255; `light`: their brightness against it (1 the same).
- `elsewhere`: the ground changed away from the mobs. Their shadows count; more than that is the mod
  changing the pack's picture, which it never may (CLAUDE.md).
- `depth changed`: the depth view against the one without shaders. `spread` near 0: a flat view, broken.

What the `none` line shows too is the mod's, not a pack's. On 2026-12-13 that was so of the
simplified images: enchanted armour too pale, a charged creeper's aura faint, thin arms coming apart.

Frame rates need a quiet machine: compare `off` with the same pack's in another run first. Far
lower there, something else was using the machine, and the run says nothing of the mod's cost.

The numbers point, **the pictures decide**: look at every view's sheet before giving a verdict on a
pack. Water, clouds, grain and leaves move by themselves. A pack that draws something wrong in
`game` too is the pack's, not ours.

Report in the user's language: a verdict per pack with what is wrong in it, then the sheets
(`SendUserFile`, display `render`). Say what was not covered: without `--far`, no far terrain depth.
