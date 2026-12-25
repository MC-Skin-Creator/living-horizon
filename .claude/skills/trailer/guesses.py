"""The mobs the mod guesses on land nobody has walked, read from the file it keeps them in: to frame a shot on
them without the game. They come from the world's seed, and so are the same on every computer."""
from __future__ import annotations

import gzip
import hashlib
import struct
import uuid
from pathlib import Path


def read(file: Path) -> tuple[int, list[dict]]:
    """The world's seed, and each mob: where it stands, its chunk and its place in the draw of that chunk."""
    data, at = gzip.decompress(file.read_bytes()), 0

    def take(form: str):
        nonlocal at
        value = struct.unpack_from(">" + form, data, at)
        at += struct.calcsize(">" + form)
        return value[0] if len(value) == 1 else value

    def varint() -> int:
        nonlocal at
        value = shift = 0
        while True:
            part = data[at]
            at += 1
            value |= (part & 127) << shift
            shift += 7
            if not part & 128:
                return value

    # A number and a version, the world; the dimension's name; the seed; the regions already drawn, a mask each.
    take("iiq")
    name = take("H")
    at += name
    seed, regions = take("qi")
    at += regions * 17 * 8
    mobs = []
    for _ in range(take("i")):
        cz, cx = take("ii")
        for _ in range(varint()):
            place, x, z, y = varint(), take("H") / 256, take("H") / 256, take("h")
            kind = varint()
            varint()
            mobs.append({"at": (cx * 16 + x, y, cz * 16 + z), "kind": kind >> 1, "baby": bool(kind & 1), "chunk": (cx, cz), "place": place})
    if at != len(data):
        raise ValueError(f"{file} is not laid out as this reads it: see Foresight.write")
    return seed, mobs


def identity(seed: int, mob: dict, dimension: str) -> str:
    """The id the mod draws it under: what a scene's `marks` name one by (`copy`)."""
    drawn = uuid.UUID(bytes=hashlib.md5(struct.pack(">qii", seed, *mob["chunk"]) + f"minecraft:{dimension}".encode()).digest(), version=3).int
    return str(uuid.UUID(int=drawn & ~0xFFFF | mob["place"] & 0xFFFF))
