"""G03-01 launch and evidence contract. Does not launch a game."""
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase

import run_pair


class GhoulPairTest(TestCase):
    def test_ghoul_does_not_start_another_pair_fixture(self):
        task = {"java": __file__, "main": "unused", "properties": {}, "classpath": [__file__]}
        config = {"runObfClient": task, "runObfServer": task, "natives": ".", "assets": "."}
        for role in run_pair.ROLES:
            args = run_pair.command(Path("."), Path("example"), config, 26432, role, "ghoul")
            self.assertIn("-Dmitenewera.ghoulRole=" + role, args)
            self.assertIn("-Dmitenewera.pairScenario=ghoul", args)
            self.assertFalse(any(arg.startswith("-Dmitenewera.pairTest=") for arg in args))

    def test_restart_needs_its_own_observations(self):
        with TemporaryDirectory() as tmp:
            pair = Path(tmp)
            (pair / "round2.ok").touch()
            report = pair / "pair2.xml"
            xml = '<testsuite tests="1"><testcase name="G03-01-ghoul-{}"/></testsuite>'
            report.write_text(xml.format("pair"))
            with self.assertRaises(ValueError):
                run_pair.check_round(pair, 2, "ghoul")
            report.write_text(xml.format("restart"))
            self.assertEqual(1, run_pair.check_round(pair, 2, "ghoul")["tests"])
