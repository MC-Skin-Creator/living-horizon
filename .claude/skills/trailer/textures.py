"""Fits a resource pack made for an older game to the film's: python textures.py PACK.zip OUT.zip

The game puts aside the overlays of a pack that does not know its version, and looks for many mobs' textures
under new names: such a pack would dress half the cast. Its overlays are folded in, in their order, and each
texture goes where the film's game keeps the very same picture of its own. What the two games do not share (the
young of 26.x, beds, signs) stays the game's. The result is for this computer's film only: a pack is its author's.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
import sys
import zipfile
from collections import defaultdict
from pathlib import Path

VERSIONS = Path(os.environ.get("APPDATA", "")) / "ModrinthApp" / "meta" / "versions"
TEXTURES = "assets/minecraft/textures/"
SUN = f"{TEXTURES}environment/celestial/sun.png"
# Names a pack kept from before the versions it says it is for.
KEPT = {f"{TEXTURES}entity/villager/profession/stonemason.png": f"{TEXTURES}entity/villager/profession/mason.png"}


def game_jar(version: str) -> Path:
    """A copy of a version of the game, with its pictures: a launcher's, or the one the mod is built on."""
    for jar in (*(folder / f"{folder.name}.jar" for folder in sorted(VERSIONS.glob(f"{version}-*"))), VERSIONS.parents[2] / ".minecraft" / "versions" / version / f"{version}.jar",
                Path.home() / ".gradle" / "caches" / "fabric-loom" / version / "minecraft-client.jar"):
        if jar.exists():
            return jar
    raise SystemExit(f"no launcher here has installed Minecraft {version}: its pictures say where the pack's go")


def pictures(jar: zipfile.ZipFile) -> dict[str, str]:
    return {name: hashlib.md5(jar.read(name)).hexdigest() for name in jar.namelist() if name.startswith(TEXTURES) and name.endswith(".png")}


def moves(old: zipfile.ZipFile, new: zipfile.ZipFile) -> dict[str, list[str]]:
    """Where the newer game keeps each picture that it took elsewhere, unchanged."""
    there, places = pictures(new), defaultdict(list)
    for name, picture in there.items():
        places[picture].append(name)
    return {name: places[picture] for name, picture in pictures(old).items() if name not in there and picture in places}


def sun() -> bytes:
    """A plain square, drawn here: a shader pack burns the rim of the resource pack's own to a frame of pure yellow."""
    from PIL import Image

    square, png = Image.new("RGB", (32, 32)), io.BytesIO()
    square.paste((255, 250, 225), (12, 12, 20, 20))
    square.save(png, "PNG")
    return png.getvalue()


def fit(pack: Path, out: Path, made_for: str = "1.21.11", film: str = "26.3") -> dict[str, int]:
    source = zipfile.ZipFile(pack)
    old, new = (zipfile.ZipFile(game_jar(version)) for version in (made_for, film))
    entries = json.loads(source.read("pack.mcmeta").decode("utf-8-sig")).get("overlays", {}).get("entries", [])
    files: dict[str, str] = {}
    for layer in ("", *(entry["directory"] + "/" for entry in entries)):
        files.update({name[len(layer):]: name for name in source.namelist() if name.startswith(layer + "assets/") and not name.endswith("/")})
    known, moved, count = set(new.namelist()), {**moves(old, new), **{name: [to] for name, to in KEPT.items()}}, {"kept": 0, "moved": 0, "left": 0}
    number = json.loads(new.read("version.json"))["pack_version"]
    major, minor = number["resource_major"], number["resource_minor"]
    written: dict[str, bytes] = {}
    for name, inside in files.items():
        picture = name.removesuffix(".mcmeta")
        if picture in known or not name.startswith(TEXTURES):
            written[name], kind = source.read(inside), "kept"
        elif picture in moved:
            kind = "moved"
            for to in moved[picture]:
                # The pack's own picture for the new place, if it has one, is the better one.
                if to not in files:
                    written[to + name[len(picture):]] = source.read(inside)
        else:
            kind = "left"
        count[kind] += 1
    written[SUN] = sun()
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as made:
        made.writestr("pack.mcmeta", json.dumps({"pack": {"description": pack.stem, "min_format": [major, 0], "max_format": [major, minor]}}))
        for name, data in written.items():
            made.writestr(name, data)
    return count


if __name__ == "__main__":
    print(fit(Path(sys.argv[1]), Path(sys.argv[2])))
