#!/usr/bin/env python3
"""python3 .claude/skills/far-terrain-mod/jars_test.py: which jars jars.py asks Modrinth for, without the network."""
import unittest

import jars


def version(number, games, loaders=("fabric",), files=None):
    return {"version_number": number, "game_versions": list(games), "loaders": list(loaders),
            "files": files if files is not None else [{"url": f"https://cdn/{number}.jar", "primary": True}]}


class JarsTest(unittest.TestCase):
    def test_reads_the_mods_own_number(self):
        self.assertEqual("3.2.0", jars.number("3.2.0-b-1.21.11"))
        self.assertEqual("0.2.21", jars.number("0.2.21-beta"))
        self.assertIsNone(jars.number("nightly"))

    def test_takes_the_newest_build_of_each_version_for_each_game(self):
        found = jars.wanted([version("3.5.0-b", ["1.21.11", "26.1.2"]), version("3.5.0-a", ["1.21.11"]),
                             version("3.4.1", ["1.21.11"])], ["1.21.11", "26.1.2"])
        self.assertEqual({"3.5.0__1.21.11.jar": "https://cdn/3.5.0-b.jar", "3.5.0__26.1.2.jar": "https://cdn/3.5.0-b.jar",
                          "3.4.1__1.21.11.jar": "https://cdn/3.4.1.jar"}, found)

    def test_leaves_out_other_loaders_and_games_and_a_version_with_no_file(self):
        self.assertEqual({}, jars.wanted([version("3.5.0", ["1.21.11"], ["neoforge"]), version("3.4.1", ["1.20.1"]),
                                          version("3.4.0", ["1.21.11"], files=[])], ["1.21.11"]))

    def test_takes_the_primary_file(self):
        files = [{"url": "https://cdn/sources.jar"}, {"url": "https://cdn/mod.jar", "primary": True}]
        self.assertEqual({"3.5.0__1.21.11.jar": "https://cdn/mod.jar"},
                         jars.wanted([version("3.5.0", ["1.21.11"], files=files)], ["1.21.11"]))


if __name__ == "__main__":
    unittest.main()
