#!/usr/bin/env python3
"""Download every version a mod published on Modrinth, one jar each, to link the mod's code against them.

    python3 -I .claude/skills/far-terrain-mod/jars.py distanthorizons 1.21.1 1.21.11 26.1.2
    ./gradlew :1.21.11:test --tests '*DistantHorizonsJarsTest'

The jars go to build/mod-jars/<slug>/<version>__<minecraft>.jar, where src/test's ModJars finds them. One
already there is kept. They are never committed, and never run: only read by the tests.
"""
import concurrent.futures
import json
import pathlib
import re
import sys
import urllib.request

AGENT = {"User-Agent": "mod-compatibility-check"}


def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=AGENT), timeout=90) as answer:
        return answer.read()


def number(version):
    """The mod's own number, without the game's: 3.2.0 of 3.2.0-b-1.21.11, 0.2.21 of 0.2.21-beta."""
    found = re.search(r"\d+(\.\d+)+", version)
    return found.group(0) if found else None


def wanted(versions, games, loader="fabric"):
    """(file name, address) of the newest build of each version for each game asked for."""
    jars = {}
    for version in versions:  # newest first
        name = number(version["version_number"])
        if name is None or loader not in version["loaders"] or not version["files"]:
            continue
        file = next((f for f in version["files"] if f.get("primary")), version["files"][0])
        for game in games:
            if game in version["game_versions"]:
                jars.setdefault(f"{name}__{game}.jar", file["url"])
    return jars


def main(slug, games):
    folder = pathlib.Path(__file__).resolve().parents[3] / "build" / "mod-jars" / slug
    folder.mkdir(parents=True, exist_ok=True)
    jars = wanted(json.loads(get(f"https://api.modrinth.com/v2/project/{slug}/version")), games)
    missing = {name: url for name, url in jars.items() if not (folder / name).exists()}

    def fetch(item):
        name, url = item
        part = folder / (name + ".part")
        part.write_bytes(get(url))
        part.rename(folder / name)

    with concurrent.futures.ThreadPoolExecutor(6) as pool:
        list(pool.map(fetch, missing.items()))
    print(f"{len(jars)} jars in {folder}, {len(missing)} downloaded")


if __name__ == "__main__":
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2:])
