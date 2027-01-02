"""The logos of the mods the film names, each from the mod's own file on this computer: none is in the
repository. A picture put in build/trailer/logos under a mod's name (Photon.png) goes before: a shader pack
holds none, and has a little sun without one (words.py)."""
from __future__ import annotations

import os
from functools import lru_cache
from pathlib import Path

from places import WORK

GIVEN = WORK / "logos"
# How each file's name starts, and the picture inside it.
INSIDE = {
    "Voxy": ("voxy-", "assets/voxy/icon.png"), "Distant Horizons": ("distanthorizons-", "assets/distanthorizons/icon.png"),
    "Iris": ("iris-", "assets/iris/textures/gui/iris-logo.png"), "Sodium": ("sodium-", "sodium-icon.png"), "GeckoLib": ("geckolib-", "geckolib_icon.png"),
    "Useless Reptile": ("useless-reptile-", "assets/uselessreptile/icon.png"), "Entity Model Features": ("entity_model_features-", "icon.png"),
    "Entity Texture Features": ("entity_texture_features-", "icon.png"),
}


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
    return "", ""
