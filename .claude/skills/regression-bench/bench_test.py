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

    def test_a_line_is_found_behind_the_game_version(self):
        def sodium(path):
            return [{**v, "version_number": n} for v, n in zip(modrinth(path), ["mc26.3-0.9.4-fabric", "mc26.3-0.9.2-fabric"])]

        with mock.patch.object(bench, "modrinth", sodium):
            self.assertEqual("mc26.3-0.9.2-fabric", self.version("sodium@0.9.2"))
            self.assertIsNone(self.version("sodium@26.3"))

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


class ModsThatFit(unittest.TestCase):
    """An old Voxy takes one or two versions of Sodium: its own profile gets one, the others keep theirs."""

    WANTS = {"voxy-0.2.21.jar": ["=0.9.3", ">=0.9.4- <=0.9.4"], "voxy-0.2.13.jar": ["=0.8.6", "=0.8.7"]}
    VERSIONS = {"voxy": ["0.2.21", "0.2.13"], "sodium": ["0.9.4", "0.8.7", "0.8.6"]}

    def setUp(self):
        def published(mod, game, loader):
            project, line = bench.named(mod)
            return [{"version_number": v, "version_type": "release", "files": [
                {"primary": True, "filename": f"{project}-{v}.jar", "url": f"https://example.com/{project}-{v}.jar"}]}
                for v in self.VERSIONS[project] if v.startswith(line)]

        def meta(jar):
            project, _, version = jar.stem.partition("-")
            return {"id": project, "version": version, "depends": {"sodium": self.WANTS[jar.name]} if jar.name in self.WANTS else {}}

        for name, stand_in in (("published", published), ("mod_meta", meta), ("fetched", lambda project, pin: Path(pin["file"]))):
            patch = mock.patch.object(bench, name, stand_in)
            patch.start()
            self.addCleanup(patch.stop)

    def played(self, pins, *mods):
        return [jar.name for jar in bench.fitting(list(mods), "1.21.11", "fabric", pins, False)]

    def test_an_old_voxy_takes_the_sodium_it_asks_for(self):
        self.assertEqual(["sodium-0.8.7.jar", "voxy-0.2.13.jar"], self.played({}, "sodium", "voxy@0.2.13"))

    def test_a_beta_is_not_the_version_it_comes_before(self):
        self.assertTrue(bench.satisfies("0.9.3+mc26.3", ["=0.9.3", ">=0.9.4- <=0.9.4"]))
        self.assertFalse(bench.satisfies("0.9.3-beta.3+mc26.3", ["=0.9.3", ">=0.9.4- <=0.9.4"]))
        self.assertTrue(bench.satisfies("0.9.4-beta.1+mc26.3", ["=0.9.3", ">=0.9.4- <=0.9.4"]))

    def test_the_other_profiles_keep_their_sodium(self):
        pins = {}
        self.played(pins, "sodium", "voxy@0.2.13")
        self.assertEqual(["sodium-0.9.4.jar"], self.played(pins, "sodium"))
        self.assertEqual(["sodium-0.9.4.jar", "voxy-0.2.21.jar"], self.played(pins, "sodium", "voxy"))
        # And the old one keeps its own from one run to the next.
        self.assertEqual("0.8.7", pins["1.21.11"]["sodium@fabric with voxy@0.2.13"]["version"])
        self.assertEqual(["sodium-0.8.7.jar", "voxy-0.2.13.jar"], self.played(pins, "sodium", "voxy@0.2.13"))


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

    def test_the_scenarios_not_played_before_a_hang_are_left_to_another_game(self):
        progress = self.after("regression starts", "regression done", "dhhill starts", "dhhill passed")
        self.assertTrue(progress.hung(1001 + bench.CLOSING))
        self.assertEqual(["guessedground"], progress.left())
        # The game plays them in an order of its own, whatever the order they were asked in.
        self.assertEqual(["regression", "guessedground"], self.after("dhhill starts", "dhhill passed").left())

    def test_a_failure_said_before_the_hang_is_a_failure(self):
        progress = self.after("dhhill starts", "dhhill failed: mobs show through Distant Horizons' hill")
        self.assertTrue(progress.failed and progress.ended())
        self.assertEqual(["regression", "guessedground"], progress.left())

    def test_every_scenario_done_ends_the_game(self):
        self.assertFalse(self.after("dhhill done", "guessedground done").ended())
        self.assertTrue(self.after("dhhill done", "guessedground done", "regression done").ended())

    def test_every_scenario_is_played_and_every_number_kept(self):
        plays = [("dhhill",), ("guessedground",), ("regression", "blinks")]
        with tempfile.TemporaryDirectory() as folder, mock.patch.object(bench, "CLOSING", -1), \
                mock.patch.object(bench, "stop_tree"), mock.patch.object(bench, "stray_games"), \
                mock.patch.object(bench, "scenarios_of", lambda src, more: ["regression", "blinks", *more]):
            asked = []

            def game(command, **more):
                asked.append(command[4].split("=")[1].split(","))
                played = plays[len(asked) - 1]
                lines = [f"LHTEST {name} stat {name}.mobs=300\n" for name in played if name == "regression"]
                for name in played:
                    lines += [f"LHTEST scenario {name} starts\n", f"LHTEST scenario {name} passed\n"]
                    lines += [f"LHTEST scenario {name} done\n"] if len(played) > 1 else []
                return mock.Mock(stdout=lines, returncode=0, pid=0, wait=lambda: 0,
                                 poll=mock.Mock(side_effect=[None, None, 0, 0] if len(played) == 1 else [0, 0]))

            with mock.patch.object(bench.subprocess, "Popen", game), mock.patch.object(bench.time, "sleep"):
                whole = bench.play(Path(folder), "26.1.x", {"scenarios": ["dhhill", "guessedground"], "mods": "", "pack": None,
                                                            "loader": None, "versions": {}}, Path(folder) / "out", False, "0.16.0", 60)
            self.assertEqual([["regression", "blinks", "dhhill", "guessedground"], ["regression", "blinks", "guessedground"],
                              ["regression", "blinks"]], asked)
            self.assertEqual((True, 3), (whole["ok"], whole["games"]))
            self.assertIn("regression.mobs", (Path(folder) / "out" / "stats.json").read_text("utf-8"))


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

    def test_voxy_is_played_without_a_shader_pack_and_in_older_versions(self):
        plain = [p for p in self.config["profiles"].values() if not bench.packs_of(p)
                 and any(bench.named(m)[0] == "voxy" for m in p["mods"])]
        lines = {bench.named(m)[1] for p in plain for m in p["mods"] if m.startswith("voxy")}
        self.assertLessEqual({"", "0.1", "0.2.5", "0.2.13", "0.2.16", "0.2.18", "0.2.20"}, lines)
        # No game test runs on 1.20.4, the only version of 0.1: `jars` takes its pictures.
        self.assertTrue(all("voxyhill" in p["scenarios"] for p in plain if p.get("nodes") != ["1.20.4"]))


if __name__ == "__main__":
    unittest.main()
