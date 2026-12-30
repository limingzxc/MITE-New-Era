"""Counterexamples for E06-02. No running client or save edits are needed."""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent / "survival"))
try:
    from check_pair import check_solo, digest, saved, state
    from save_report import Reader
finally:
    sys.path.pop(0)


class SurvivalReports(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name).resolve()
        self.ids = ["20261229-110000-1", "20261229-110010-2"]
        self.pick = dict(slot=8, item="mitenewera:copper_pickaxe", damage=0, count=1,
                         tag={"MNEQuality": 3, "MNERealDamage": 370})
        self.player = dict(hp=6, xp=0, satiation=6, nutrition=6, inventory=[self.pick], game_type=0)
        data = dict(world=dict(generatorName="default", GameType=0, MapFeatures=1, allowCommands=0, RandomSeed=12),
                    players=dict(EarlySolo=self.player))
        for i, session in enumerate(self.ids):
            path = self.root / "solo" / session
            (path / "screenshots").mkdir(parents=True)
            (path / "screenshots/001-guide.png").write_bytes(b"\x89PNG\r\n\x1a\n")
            (path / "after.json").write_text(json.dumps(data))
            (path / "exit.txt").write_text("0")
            for jar in ("test.jar", "route-input.jar"):
                (path / jar).write_bytes(b"fixture")
            manifest = dict(role="solo", run="test", build="test.jar", session=session,
                            sha256=digest(path / "test.jar"), driver=digest(path / "route-input.jar"),
                            driver_source={"RouteInput.java": "0"*64})
            (path / "launch.json").write_text(json.dumps(manifest))
            start = "REOPEN Route" if i else "CREATE random DEFAULT survival structures=true commands=false bonus=false seed=12"
            end = " cursor=- hot=8 screen=world players=1"
            before = " hp=6.0 xp=0 S=6 N=6 inv="
            after = before + "8=copper_pickaxe:370x1/7200#3"
            tick = 10 + 100*i
            lines = [f"0 - {start}", f"1 {tick} READY EarlySolo difficulty=HARD xyz=0,1,2{after if i else before}{end}",
                     f"2 {tick+1} OBSERVE xyz=0,1,2{after}{end}", f"3 {tick+2} IMAGE 001-guide.png",
                     f"4 {tick+3} DISCONNECT xyz=0,1,2{after}{end}"]
            (path / "events.log").write_text("\n".join(lines))
        self.last = path

    def test_graded_tool_reload(self):
        result = check_solo(self.root, self.ids)
        self.assertEqual(["copper_pickaxe", 370, 1, 3, 7200], result["rounds"][1]["first"]["inventory"]["8"])

    def test_aux_cannot_replace_real_wear(self):
        self.pick["damage"] = 370
        with self.assertRaises(ValueError):
            saved(self.player)

    def test_wrong_grade_and_capacity(self):
        with self.assertRaises(ValueError):
            state(" hp=6.0 xp=0 S=6 N=6 inv=8=copper_pickaxe:370x1/4800#3 cursor=- hot=8 screen=world players=1")

    def test_stale_build_or_missing_image(self):
        for name in ("test.jar", "screenshots/001-guide.png"):
            with self.subTest(name=name):
                file = self.last / name
                payload = file.read_bytes()
                file.write_bytes(b"stale")
                with self.assertRaises(ValueError):
                    check_solo(self.root, self.ids)
                file.write_bytes(payload)

    def test_incomplete_or_duplicate_rounds(self):
        for ids in (self.ids[:1], self.ids[:1]*2, self.ids[::-1]):
            with self.assertRaises(ValueError):
                check_solo(self.root, ids)

    def test_save_disagrees_with_client(self):
        file = self.last / "after.json"
        data = json.loads(file.read_text())
        data["players"]["EarlySolo"]["inventory"][0]["tag"]["MNERealDamage"] = 369
        file.write_text(json.dumps(data))
        with self.assertRaisesRegex(ValueError, "save mismatch"):
            check_solo(self.root, self.ids)

    def test_truncated_nbt(self):
        with self.assertRaisesRegex(ValueError, "Truncated"):
            Reader(b"\x0a\x00\x00\x03\x00\x01A\x00").root()
