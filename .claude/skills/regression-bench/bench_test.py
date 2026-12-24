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


class HangingGames(unittest.TestCase):
    """With Distant Horizons the game may hang for good as a test world closes."""

    def after(self, *lines: str) -> bench.Progress:
        progress = bench.Progress(["regression", "dhhill", "guessedground"])
        for line in lines:
            progress.read(f"[10:00:00] [Test thread/INFO] (Minecraft) [STDOUT]: LHTEST scenario {line}\n", 1000)
        return progress

    def test_a_world_that_closes_is_waited_for(self):
        progress = self.after("regression done", "dhhill starts", "dhhill passed")
        self.assertFalse(progress.hung(1000 + bench.CLOSING))
        self.assertFalse(self.after("dhhill passed", "dhhill done", "guessedground starts").hung(9000))

    def test_the_scenarios_after_a_hang_are_left_to_another_game(self):
        progress = self.after("regression done", "dhhill passed")
        self.assertTrue(progress.hung(1001 + bench.CLOSING))
        self.assertEqual(["guessedground"], progress.left())
        self.assertEqual([], self.after("guessedground passed").left())

    def test_a_failure_said_before_the_hang_is_a_failure(self):
        progress = self.after("dhhill failed: mobs show through Distant Horizons' hill")
        self.assertTrue(progress.failed and progress.ended())
        self.assertEqual([], progress.left())

    def test_the_last_scenario_done_ends_the_game(self):
        self.assertFalse(self.after("regression done", "dhhill done").ended())
        self.assertTrue(self.after("guessedground passed", "guessedground done").ended())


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
