"""Where the trailer is made: build/trailer, which git leaves out. The takes and the parts of the edit weigh
several GB: they go to the folder that build/trailer/heavy.txt names, on another disk, when there is one."""
from __future__ import annotations

import shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
WORK = ROOT / "build" / "trailer"
_told = WORK / "heavy.txt"
HEAVY = Path(_told.read_text(encoding="utf-8").strip()) if _told.exists() else WORK
TAKES, PARTS, DRAFTS, STILLS = HEAVY / "takes", HEAVY / "parts", WORK / "drafts", WORK / "stills"
for _folder in (TAKES, PARTS, DRAFTS, STILLS):
    _folder.mkdir(parents=True, exist_ok=True)


def room(folder: Path) -> float:
    """The GB left on a folder's disk."""
    while not folder.exists():
        folder = folder.parent
    return shutil.disk_usage(folder).free / 2**30


def need(folder: Path, least: float) -> None:
    if room(folder) < least:
        raise SystemExit(f"{room(folder):.1f} GB left where {folder} is, {least} needed: make some room, or name a folder of another disk in {_told}")
