"""The logos of the mods the film names, each from the mod's own file on this computer: none is in the
repository. A picture put in build/trailer/logos under a mod's name (Photon.png) goes before."""
from __future__ import annotations

import os
import subprocess
from functools import lru_cache
from pathlib import Path

from places import TAKES, WORK

GIVEN = WORK / "logos"
# How each file's name starts, and the picture inside it.
INSIDE = {
    "Voxy": ("voxy-", "assets/voxy/icon.png"), "Distant Horizons": ("distanthorizons-", "assets/distanthorizons/icon.png"),
    "Iris": ("iris-", "assets/iris/textures/gui/iris-logo.png"), "Sodium": ("sodium-", "sodium-icon.png"), "GeckoLib": ("geckolib-", "geckolib_icon.png"),
    "Useless Reptile": ("useless-reptile-", "assets/uselessreptile/icon.png"), "Entity Model Features": ("entity_model_features-", "icon.png"),
    "Entity Texture Features": ("entity_texture_features-", "icon.png"),
}
# A shader pack holds none: what it draws stands for it.
DRAWN = {"Photon": "compat_photon", "BSL": "compat_bsl", "Complementary": "compat_complementary", "Solas": "compat_solas"}


@lru_cache(None)
def jars() -> list[Path]:
    """The mods of the game that films, then those of the launcher's profiles, only read."""
    import trailer
    launcher = Path(os.environ.get("APPDATA", Path.home())) / "ModrinthApp" / "profiles"
    return [*trailer.RUN.glob("mods*/*.jar"), *sorted(launcher.glob("*/mods/*.jar"), key=lambda jar: -jar.stat().st_mtime)]


@lru_cache(None)
def logo_of(name: str) -> tuple[str, str]:
    """The file a logo is in and where in it; the second is empty for a picture, both where there is none."""
    for kind in ("png", "webp", "jpg"):
        if (GIVEN / f"{name}.{kind}").exists():
            return str(GIVEN / f"{name}.{kind}"), ""
    if name in INSIDE:
        start, inside = INSIDE[name]
        return next(((str(jar), inside) for jar in jars() if jar.name.lower().startswith(start)), ("", ""))
    return drawn(DRAWN[name]) if name in DRAWN else ("", "")


def drawn(take: str) -> tuple[str, str]:
    """A square of a take, as large as a pack's picture is in the game's menus."""
    film, made = TAKES / f"{take}.mp4", GIVEN / "made" / f"{take}.png"
    if not film.exists():
        return "", ""
    if not made.exists() or made.stat().st_mtime < film.stat().st_mtime:
        made.parent.mkdir(parents=True, exist_ok=True)
        # Not the first pictures of a pack, which are still coming to themselves.
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-ss", "0.6", "-i", str(film), "-frames:v", "1", "-vf",
                        "scale=in_color_matrix=bt709:in_range=tv:out_range=pc,format=rgb24,crop=ih*0.62:ih*0.62:iw*0.34:ih*0.1,scale=256:256:flags=area", str(made)], check=True)
    return str(made), ""
