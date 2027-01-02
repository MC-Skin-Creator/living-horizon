"""The pictures for the mod's pages (Modrinth, CurseForge, Nexus Mods, its site): of each feature a GIF, a small video
and a still, then the same view without the mod and with it.

    python pages.py                    all of them, into build/trailer/pages
    python pages.py birds versus-birds those
    python pages.py --gifs birds       its GIF alone, after a change to what it keeps or how fast it goes
    python pages.py --videos birds     its video alone
    python pages.py --list             what there is, and the words to put beside each
    python pages.py --zip              puts them in archives light enough to be sent

They come from the film's takes, and from some of their own where the film hides an easter egg (storyboard.PLAIN_TAKES):
the mod's pages give none away. A GIF weighs less than 5 MB, which is what Modrinth's gallery takes, and a still less
than one, for a description. A video keeps its sharpness first: one of five seconds stays under 10 MB, as GitHub and
Discord ask.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import subprocess
import time
import zipfile
from dataclasses import dataclass, field, replace

import cv2
import numpy as np

import scenes
import storyboard as story
import words
from edit import Cutter
from places import HERE, WORK
from storyboard import BEAT, FPS, Label, Text, en_fr
from trailer import JDK

OUT = WORK / "pages"
MIB = 1 << 20
HEAVIEST = {"gif": 4.7 * MIB, "mp4": 19 * MIB, "jpg": 0.98 * MIB}
SHARP = 14500  # kbit/s: at half of that, the grass of a flight over the plain goes soft
WIDEST, STEPS = 800, (3, 4, 5)  # a GIF at its best, and one frame in how many of the film's: 20 a second, 15, 12


@dataclass
class Clip:
    """One feature: a piece of the film, or several end to end."""
    name: str
    says: str  # what to write beside it on the page
    pieces: list[tuple[str, int, int]]  # shot, its first frame, the one after its last
    still: tuple[str, int]  # shot, frame
    gif: tuple[int, int] | None = None  # the frames of the clip that the GIF keeps
    fast: float = 1  # how many times faster the GIF goes
    calm: int | None = None  # the frame from which it goes at its own speed all the same: there is something to read
    texts: list[Text] | None = None  # in place of the film's own
    labels: list[Label] | None = None
    keeps: tuple[str, ...] = ()  # what else of the film's words it keeps


@dataclass
class Versus:
    """The same view and the same seconds, without the mod then with it: a line goes across, and back."""
    name: str
    says: str
    scene: str
    labels: list[Label] = field(default_factory=list)


def low(en: str, start: float, end: float) -> Text:
    return Text(en_fr(en, en), start, end)


CLIPS = [
    Clip("distance-comes-alive", "Mobs past your simulation distance, on the blocks rendered by Voxy or Distant Horizons.",
         [("opening", 700, 1340)], ("opening", 1290), (150, 490), 1.8,  # the GIF starts once the first words are gone
         texts=[low("Blocks far away, *but no mobs.*", 19.6, 23.6), low("With Living Horizon, *mobs as far as you want.*", 25.5, 37.1)]),
    Clip("village-1500-blocks", "A village and its villagers, 1,500 blocks away.",
         [("village", 24, 420)], ("village", 330), (0, 340), 1.25),
    Clip("pillager-patrol", "See a pillager patrol before it sees you.", [("pillagers", 10, 284)], ("pillagers", 170)),
    Clip("wild-horses-spyglass", "A wild horse, found with a spyglass 345 blocks away.", [("spyglass", 36, 144), ("horses", 24, 142)], ("spyglass", 120)),
    Clip("distance-is-yours", "You choose the mob render distance: 3,000 blocks, more, or no limit.",
         [("daisy", 0, 676)], ("daisy", 12), None, 2.2, 470, keeps=("texts", "sliders", "counter")),
    Clip("nether-ghasts", "Ghasts in the Nether, beyond the simulation distance.", [("ghasts", 0, 284)], ("ghasts", 210),
         texts=[low("Ghasts *beyond the simulation distance.*", 0.6, 7.6)], labels=[Label("ghast", en_fr("Ghast", "Ghast"), 1.4, 7.7)]),
    Clip("nether-piglins", "Piglins on the other side of the lava.", [("piglins", 10, 284)], ("piglins", 236)),
    Clip("endermen-islands", "Endermen on the far islands of the End: a guess, not where they really are.",
         [("endermen", 190, 712)], ("endermen", 352), None, 1.9),
    Clip("distant-players", "Your friends rendered at any distance, if the server has the mod too.",
         [("players", 14, 712)], ("players", 318), None, 2.4, keeps=("small",)),
    Clip("offline-players", "Players who logged off stay where they left: they walk, sit and sleep.", [("camp", 6, 284)], ("camp", 170)),
    Clip("birds", "Flocks of birds in the sky.", [("birds", 40, 428)], ("birds", 262), (0, 300)),
    Clip("works-with", "Works with Voxy, Distant Horizons and shader packs.", [("compat", 0, 352)], ("compat", 180), None, 1.4, keeps=("names", "chips")),
]
VERSUS = [
    Versus("versus-valley", "The same valley, without Living Horizon and with it.", "opening"),
    Versus("versus-village", "A village and its villagers 1,500 blocks away, without Living Horizon and with it.", "village"),
    Versus("versus-pillagers", "A pillager patrol 250 blocks away, without Living Horizon and with it.", "pillagers"),
    Versus("versus-ghasts", "The Nether, without Living Horizon and with it.", "ghasts"),
    Versus("versus-endermen", "An island of the End, without Living Horizon and with it.", "endermen"),
    Versus("versus-offline-players", "A camp whose players logged off, without Living Horizon and with it.", "camp"),
    Versus("versus-birds", "The sky, without Living Horizon and with it.", "birds"),
]


# --- What is shown ------------------------------------------------------------------------------


def plain(take: str) -> str:
    """The take that stands for one of the film's: the same, or its own where the film's hides an easter egg."""
    take = story.PLAIN_TAKES.get(take, take)
    film = story.TAKES[take]
    assert not {**scenes.SCENES[film.scene].args, **film.args}.get("eggs"), f"{take} hides an easter egg: give the pages a take of their own"
    return take


class Film:
    """A clip, frame by frame; what is written on it is written at the size it is asked for."""

    def __init__(self, clip: Clip, height: int):
        self.clip, self.height, self.cutters, self.writers = clip, height, {}, {}
        self.frames = [(shot, f) for shot, first, last in clip.pieces for f in range(first, last)]

    def shot(self, name: str) -> story.Shot:
        shot, clip = next(s for s in story.SHOTS if s.name == name), self.clip
        extras = {k: v for k, v in shot.extras.items() if k in ("cuts", "follows", "spyglass") + clip.keeps}
        texts = clip.texts if clip.texts is not None else [t for t in shot.texts if t.where != "high" or "texts" in clip.keeps or name == "spyglass"]
        return replace(shot, takes=[(start, plain(take)) for start, take in shot.takes], texts=texts, labels=shot.labels if clip.labels is None else clip.labels, extras=extras,
                       small=shot.small if "small" in clip.keeps else [], sliders=shot.sliders if "sliders" in clip.keeps else [])

    def picture(self, i: int) -> tuple[str, int, str, np.ndarray]:
        """Frame i before the words: asked for in order."""
        shot, f = self.frames[i]
        if shot not in self.cutters:
            for old in self.cutters.values():
                old.close()
            self.cutters = {shot: Cutter(self.shot(shot), ("en",), self.height, 1, True)}
        take, frame = self.cutters[shot].drawn(f)
        return shot, f, take, frame

    def write(self, frame: np.ndarray, shot: str, f: int, take: str) -> np.ndarray:
        tall = frame.shape[0]
        if (shot, tall) not in self.writers:
            self.writers[shot, tall] = Cutter(self.shot(shot), ("en",), tall, 1)
        frame = np.ascontiguousarray(frame)
        self.writers[shot, tall].written(frame, "en", take, f)
        return frame

    def close(self) -> None:
        for one in self.cutters.values():
            one.close()


class Comparison:
    """A view held, without the mod on the left of a line and with it on its right."""

    def __init__(self, versus: Versus, height: int):
        self.versus, self.height = versus, height
        self.frames = list(range(story.TAKES[f"{versus.scene}_with"].frames))
        self.cutters = {side: Cutter(story.Shot(f"{versus.scene}_{side}", story.TAKES[f"{versus.scene}_{side}"].start, len(self.frames),
                                                [(0, f"{versus.scene}_{side}")]), ("en",), height, 1, True) for side in ("without", "with")}

    def line(self, i: int) -> float:
        """Where the line is at frame i, 0 the left edge: it opens the picture to the mod, waits, and gives it back."""
        t = i / len(self.frames)
        def smooth(a: float, b: float) -> float:
            u = min(1.0, max(0.0, (t - a) / (b - a)))
            return u * u * (3 - 2 * u)
        return 1 - smooth(0.12, 0.38) + smooth(0.74, 0.98)

    def side(self, side: str, i: int) -> np.ndarray:
        take = f"{self.versus.scene}_{side}"
        return self.cutters[side].picture(take, i + story.TAKES[take].start)

    def picture(self, i: int) -> tuple[str, int, str, np.ndarray]:
        without, having = self.side("without", i), self.side("with", i)
        x = round(self.line(i) * without.shape[1])
        frame = having.copy()
        frame[:, :x] = without[:, :x]
        return self.versus.scene, i, "", frame

    def write(self, frame: np.ndarray, shot: str, i: int, take: str) -> np.ndarray:
        return divided(np.ascontiguousarray(frame), self.line(i))

    def close(self) -> None:
        for one in self.cutters.values():
            one.close()


def divided(frame: np.ndarray, at: float) -> np.ndarray:
    """The line between the two sides, and what each is: a plate leaves with its side."""
    h, w = frame.shape[:2]
    x, pixel = at * w, words.dots(words.NAMED + 1, h)
    if 0.002 < at < 0.998:
        words.box(frame, x - pixel, 0, x + pixel, h, words.WHITE, 0.95)
    for said, left in (("Without Living Horizon", True), ("With Living Horizon", False)):
        long, edge = words.width(said, pixel), 4 * pixel
        a = 5 * pixel if left else w - 5 * pixel - long - 2 * edge
        b, top = a + long + 2 * edge, 5 * pixel
        # It goes as the line comes over it.
        seen = np.clip((x - b) / (6 * pixel), 0, 1) if left else np.clip((a - x) / (6 * pixel), 0, 1)
        if seen > 0:
            words.box(frame, a, top, b, top + 7 * pixel + 2 * edge, (6, 6, 12), 0.6 * seen)
            words.text(said, pixel, words.WHITE if left else words.GOLD, False).onto(frame, a + edge, top + edge + 7 * pixel, float(seen))
    return frame


# --- The files ----------------------------------------------------------------------------------


def gif(frames: list[np.ndarray], fps: float, file) -> tuple[bool, str]:
    """Gif.java's: whether it is light enough, and how far its colours may be from the picture's."""
    h, w = frames[0].shape[:2]
    made = subprocess.run([str(JDK / "bin" / "java.exe"), "-Xmx3g", str(HERE / "Gif.java"), str(w), str(h), str(round(100 / fps)), str(round(HEAVIEST["gif"])), str(file)],
                          input=b"".join(f.tobytes() for f in frames), capture_output=True)
    if made.returncode not in (0, 3):
        raise SystemExit(f"{file} could not be written: {made.stderr.decode(errors='replace')[-600:]}")
    return made.returncode == 0, made.stdout.decode().split()[0]


def packed(shot: str, f: int, take: str, frame: np.ndarray) -> tuple:
    """A frame to be used again: whole, those of one clip would take over a GB."""
    return shot, f, take, cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, 99, cv2.IMWRITE_JPEG_SAMPLING_FACTOR, cv2.IMWRITE_JPEG_SAMPLING_FACTOR_444])[1]


def video(film, file, sampled: set[int], quality: int = 18) -> dict[int, tuple]:
    """At the best quality that weighs no more than it may. Gives back the frames sampled, before their words."""
    rate = min(SHARP, HEAVIEST["mp4"] * 8 / 1000 / (len(film.frames) / FPS) * 0.94)
    out = subprocess.Popen(
        ["ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{film.height * 16 // 9}x{film.height}", "-r", str(FPS), "-i", "-", "-an", "-threads", "6",
         "-vf", "scale=out_color_matrix=bt709:out_range=tv:flags=accurate_rnd+full_chroma_int,format=yuv420p", "-c:v", "libx264", "-preset", "medium", "-crf", str(quality),
         "-maxrate", f"{rate:.0f}k", "-bufsize", f"{rate:.0f}k", "-aq-mode", "3", "-profile:v", "high", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709",
         "-color_range", "tv", "-movflags", "+faststart", str(file)], stdin=subprocess.PIPE)
    kept = {}
    for i in range(len(film.frames)):
        shot, f, take, frame = film.picture(i)
        if i in sampled:
            kept[i] = packed(shot, f, take, frame)
        out.stdin.write(film.write(frame, shot, f, take).tobytes())
    out.stdin.close()
    if out.wait():
        raise SystemExit(f"{file} could not be written")
    return kept


def still(frame: np.ndarray, file) -> None:
    for quality in range(95, 60, -3):
        done, data = cv2.imencode(".jpg", cv2.cvtColor(frame, cv2.COLOR_RGB2BGR), [cv2.IMWRITE_JPEG_QUALITY, quality, cv2.IMWRITE_JPEG_SAMPLING_FACTOR, cv2.IMWRITE_JPEG_SAMPLING_FACTOR_444])
        if len(data) <= HEAVIEST["jpg"]:
            break
    file.write_bytes(data.tobytes())


def compared(one: Versus) -> None:
    """Its stills: each side whole, and the two halves."""
    film = Comparison(one, 1080)
    for side in ("without", "with"):
        still(film.side(side, 90), OUT / f"{one.name}-{side}.jpg")
    both = np.concatenate([film.side("without", 91)[:, :960], film.side("with", 91)[:, 960:]], 1)
    still(divided(np.ascontiguousarray(both), 0.5), OUT / f"{one.name}-split.jpg")
    film.close()


def asked(step: int, first: int, last: int, fast: float, calm: int | None) -> list[int]:
    """The frames of a clip that its GIF keeps."""
    out, i = [], float(first)
    while i < last:
        out.append(int(i))
        i += step * (fast if calm is None or i < calm else 1)
    return out


def moving(film, kept: dict[int, tuple], pace: tuple, file) -> str:
    """The GIF: as large and as smooth as it may be. The weight of one tried tells how large the next can be."""
    wide, step = WIDEST, STEPS[0]
    for _ in range(4):
        frames = []
        for i in asked(step, *pace):
            shot, f, take, data = kept[i]
            frame = cv2.resize(cv2.imdecode(data, cv2.IMREAD_COLOR), (wide, wide * 9 // 16), interpolation=cv2.INTER_AREA)
            frames.append(film.write(frame, shot, f, take))
        light, far = gif(frames, FPS / step, file)
        if light:
            break
        per = file.stat().st_size / len(frames) / wide ** 2
        for step in [s for s in STEPS if s >= step]:
            most = 0.97 * HEAVIEST["gif"] / per / len(asked(step, *pace))
            if most >= (720 if step == STEPS[0] else 600) ** 2:  # from 720 on, a label's letters are twice as large
                break
        wide = min(wide - 16, int(most ** 0.5) // 16 * 16)
    return f"{wide}x{wide * 9 // 16}, {FPS / step:.0f} fps, {len(frames)} frames, colours {far} off, {file.stat().st_size / MIB:.1f} MB"


def make(name: str, alone: str = "") -> str:
    began = time.time()
    cv2.setNumThreads(2)
    one = next(c for c in (*CLIPS, *VERSUS) if c.name == name)
    OUT.mkdir(parents=True, exist_ok=True)
    if isinstance(one, Versus):
        if not alone:
            compared(one)
        film = Comparison(one, 1080)
        pace = 0, len(film.frames), 1, None
    else:
        if not alone:
            shot, f = one.still
            film = Film(replace(one, pieces=[(shot, f, f + 1)]), 1440)
            still(cv2.resize(film.picture(0)[3], (1920, 1080), interpolation=cv2.INTER_AREA), OUT / f"{name}.jpg")
            film.close()
        film = Film(one, 1080)
        pace = *(one.gif or (0, len(film.frames))), one.fast, one.calm
    sampled = {i for step in STEPS for i in asked(step, *pace)} if alone != "mp4" else set()
    kept = {i: packed(*film.picture(i)) for i in sorted(sampled)} if alone == "gif" else video(film, OUT / f"{name}.mp4", sampled)
    told = f"gif {moving(film, kept, pace, OUT / f'{name}.gif')}; " if kept else ""
    film.close()
    return f"{name}: {told}mp4 {(OUT / f'{name}.mp4').stat().st_size / MIB:.1f} MB, {len(film.frames) / FPS:.1f} s; {time.time() - began:.0f} s"


def ready(one: Clip | Versus) -> bool:
    """Whether its takes are filmed."""
    from places import TAKES
    if isinstance(one, Versus):
        takes = [f"{one.scene}_with", f"{one.scene}_without"]
    else:
        takes = [plain(take) for name, _, _ in one.pieces for shot in story.SHOTS if shot.name == name for _, take in shot.takes if take != "open_near"]
    return all((TAKES / f"{take}.mp4").exists() for take in takes)


def archives(most: float = 29 * MIB) -> None:
    """The features, and the comparisons: in as many archives as it takes for each to be light enough to be sent, with
    the words to put beside what it holds."""
    for old in OUT.glob("living-horizon-*.zip"):
        old.unlink()
    for of, ones in (("features", CLIPS), ("comparisons", VERSUS)):
        for kind, ending in (("gifs", ".gif"), ("videos", ".mp4"), ("images", ".jpg")):
            parts = [[]]
            for one in ones:
                for file in sorted(OUT.glob(f"{one.name}*{ending}")):
                    if parts[-1] and sum(f.stat().st_size for _, f in parts[-1]) + file.stat().st_size > most:
                        parts.append([])
                    parts[-1].append((one, file))
            for n, part in enumerate(parts, 1):
                if not part:
                    continue
                out = OUT / f"living-horizon-{of}-{kind}{f'-{n}' if len(parts) > 1 else ''}.zip"
                with zipfile.ZipFile(out, "w", zipfile.ZIP_STORED) as archive:
                    for _, file in part:
                        archive.write(file, file.name)
                    archive.writestr("captions.txt", "".join(f"{file.name}: {one.says}\n" for one, file in part))
                print(f"{out.name}: {out.stat().st_size / MIB:.1f} MB, {', '.join(file.stem for _, file in part)}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("names", nargs="*")
    parser.add_argument("--jobs", type=int, default=2)
    parser.add_argument("--gifs", dest="alone", action="store_const", const="gif", default="", help="the GIFs alone")
    parser.add_argument("--videos", dest="alone", action="store_const", const="mp4", help="the videos alone")
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--zip", action="store_true")
    args = parser.parse_args()
    story.check()
    every = {one.name: one for one in (*CLIPS, *VERSUS)}
    if args.list:
        for name, one in every.items():
            print(f"{'  ' if ready(one) else '- '}{name}: {one.says}")
        return 0
    if args.zip:
        archives()
        return 0
    wanted = args.names or [name for name, one in every.items() if ready(one)]
    with concurrent.futures.ProcessPoolExecutor(args.jobs) as pool:
        for told in pool.map(make, wanted, [args.alone] * len(wanted)):
            print(told, flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
