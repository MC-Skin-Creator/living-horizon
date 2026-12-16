#!/usr/bin/env python3
"""Prints every Stonecutter target as a JSON list, for the release workflow's matrices.

The targets are the tables of stonecutter.properties.toml - one per node, named like
"1.21.11" or "26.1.x-forge" - so a version added there is built and published without
the workflow being touched. Each entry carries what publishing needs: the loader, the
game releases the jar is marked compatible with, and the Modrinth release type.

With --plugins, the server plugins' jars come after them (plugins/, outside Stonecutter's
nodes), for publish.yml: one jar for every game version the mod is built for, from the oldest
its api-version loads on. The build workflows build the plugins in jobs of their own.
"""
import json
import sys
import tomllib

LOADERS = ("neoforge", "quilt", "forge")

args = [arg for arg in sys.argv[1:] if not arg.startswith("--")]
with open(args[0] if args else "stonecutter.properties.toml", "rb") as f:
    config = tomllib.load(f)

targets = []
for node, table in config.items():
    if not node[:1].isdigit():
        continue
    loader = next((name for name in LOADERS if node.endswith("-" + name)), "fabric")
    mod = table.get("mod", {})
    targets.append({
        "node": node,
        "loader": loader,
        "releases": "\n".join(mod["mc_releases"]),
        # Beta unless a table says otherwise: the mod is below 1.0.0.
        "type": mod.get("release_type", "beta"),
    })

if "--plugins" in sys.argv:
    # The game versions the plugin loads on: every release of a node, from its api-version on.
    floor = tuple(int(part) for part in config["plugin"]["api_version"].split("."))
    releases = []
    for target in targets:
        for release in target["releases"].split("\n"):
            if tuple(int(part) for part in release.split(".")) >= floor and release not in releases:
                releases.append(release)
    targets.append({
        "node": "plugin-paper",
        "loader": "paper",
        "releases": "\n".join(releases),
        "type": config["mod"].get("release_type", "beta"),
    })

print(json.dumps(targets))
