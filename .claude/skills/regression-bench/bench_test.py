#!/usr/bin/env python3
"""Checks what the bench plays, without the network nor the game: `python3 bench_test.py`."""

import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bench  # noqa: E402

NEWEST_FIRST = ["3.5.0-1.21.4", "3.4.1-1.21.4", "3.4.0-1.21.4", "3.2.0-b-1.21.4", "2.4.5-b-1.21.4", "2.3.6-b-1.21.4"]


def modrinth(path):
    return [{"version_number": v, "version_type": "beta" if "-b-" in v else "release",
             "files": [{"primary": True, "filename": f"{v}.jar", "url": f"https://example.com/{v}.jar"}]}
            for v in NEWEST_FIRST]


class OlderVersions(unittest.TestCase):
    def setUp(self):
        patch = mock.patch.object(bench, "modrinth", modrinth)
        patch.start()
        self.addCleanup(patch.stop)

    def version(self, mod, pins=None):
        pin = bench.resolve(mod, "1.21.4", "fabric", {} if pins is None else pins, False)
        return pin and pin["version"]

    def test_a_line_takes_its_newest_version(self):
        self.assertEqual("3.5.0-1.21.4", self.version("distanthorizons"))
        self.assertEqual("3.4.1-1.21.4", self.version("distanthorizons@3.4"))
        self.assertEqual("2.4.5-b-1.21.4", self.version("distanthorizons@2.4"))
        self.assertEqual("3.4.0-1.21.4", self.version("distanthorizons@3.4.0"))

    def test_a_line_is_never_another_one(self):
        self.assertIsNone(self.version("distanthorizons@3.1"))
        self.assertIsNone(self.version("distanthorizons@2.35"))
        self.assertIsNone(self.version("distanthorizons@3.4.10"))

    def test_lines_are_pinned_apart(self):
        pins = {}
        self.version("distanthorizons@2.4", pins)
        self.version("distanthorizons", pins)
        self.assertEqual("2.4.5-b-1.21.4", self.version("distanthorizons@2.4", pins))
        self.assertEqual("3.5.0-1.21.4", self.version("distanthorizons", pins))

    def test_a_profile_keeps_to_its_nodes_unless_asked(self):
        old = {"nodes": ["1.21.4"]}
        self.assertTrue(bench.plays(old, "1.21.4", False))
        self.assertFalse(bench.plays(old, "26.3.x", False))
        self.assertTrue(bench.plays(old, "26.3.x", True))
        self.assertTrue(bench.plays({}, "26.3.x", False))


class Settings(unittest.TestCase):
    def setUp(self):
        with tempfile.TemporaryDirectory() as home, mock.patch.object(bench, "HOME", Path(home)):
            self.config = bench.settings()
        self.tables = bench.nodes_of(bench.REPO)

    def test_profiles_name_nodes_and_scenarios_that_exist(self):
        for name, profile in self.config["profiles"].items():
            for node in profile.get("nodes", []):
                self.assertIn(node, self.tables, name)
            asked = profile.get("scenarios", [])
            self.assertEqual(["regression", "blinks", *asked], bench.scenarios_of(bench.REPO, asked), name)

    def test_distant_horizons_is_played_without_a_shader_pack_and_in_older_versions(self):
        plain = [p for p in self.config["profiles"].values() if not bench.packs_of(p)
                 and any(bench.named(m)[0] == "distanthorizons" for m in p["mods"])]
        lines = {bench.named(m)[1] for p in plain for m in p["mods"] if m.startswith("distanthorizons")}
        self.assertLessEqual({"", "2.3", "2.4", "3.2", "3.4"}, lines)
        self.assertTrue(all("dhhill" in p["scenarios"] for p in plain))


if __name__ == "__main__":
    unittest.main()
