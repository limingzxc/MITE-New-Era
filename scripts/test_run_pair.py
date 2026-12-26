"""Launcher guard checks only. No game or player files are used."""

import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import run_pair


class PairLauncherTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def test_missing_or_declined_eula_cannot_be_replaced(self):
        eula = self.root / "run/host-tests-runObfServer/eula.txt"
        eula.parent.mkdir(parents=True)
        for content in (None, "eula=false"):
            if content:
                eula.write_text(content)
            with self.assertRaisesRegex(ValueError, "EULA"):
                run_pair.prepare(self.root, self.root / "pair", {}, 12345)
            self.assertEqual(content, eula.read_text() if eula.exists() else None)
            self.assertFalse((self.root / "pair").exists())

    def test_clients_launch_in_separate_directories_without_autoconnect_or_smoke(self):
        task = {"java": __file__, "main": "fixture", "properties": {}, "classpath": [__file__]}
        config = {"runObfClient": task, "natives": str(self.root), "assets": str(self.root)}
        for role in ("A", "B"):
            args = run_pair.command(self.root, self.root, config, 12345, role)
            self.assertEqual("MNE" + role, args[args.index("--username") + 1])
            self.assertEqual(str(self.root / role), args[args.index("--gameDir") + 1])
            self.assertIn("-Dmitenewera.pairTest=" + role, args)
            self.assertIn("-Dmitenewera.pairPort=12345", args)
            self.assertNotIn("--server", args)
            self.assertFalse(any("runHostTests" in arg or "runClientSmoke" in arg for arg in args))

    def test_failure_records_only_current_round_started_roles_and_hashes_diagnostics(self):
        runtime = self.root / "build/pair/runtime.json"
        runtime.parent.mkdir(parents=True)
        runtime.write_text("{}")

        def disconnect(pair, commands, number, timeout, record, scenario):
            for role, side in (("server", "server"), ("A", "client"), ("B", "client")):
                logs = pair / role / "logs"
                logs.mkdir(parents=True)
                (logs / f"fml-{side}-latest.log").write_text(role)
            record["exit_codes"] = {"server": 1, "A": 1}
            raise ValueError("fixture disconnected before B joined")

        with patch.object(run_pair, "prepare", return_value={}), patch.object(run_pair, "command", return_value=[]), \
                patch.object(run_pair, "play", side_effect=disconnect), patch.object(run_pair, "source_version",
                                                                                    return_value={"sha256": "test"}):
            result = run_pair.run(self.root, 30, "placement-sync")
        self.assertFalse(result["passed"])
        self.assertIn("disconnected", result["error"])
        self.assertNotIn("1-B-fml.log", result["files"])
        for role in ("server", "A"):
            name = f"1-{role}-fml.log"
            log = self.root / result["evidence_directory"] / name
            self.assertEqual(role, log.read_text())
            self.assertEqual(run_pair.sha256(log), result["files"][name])

    def test_missing_and_unreadable_fml_log_do_not_mask_failure(self):
        record = {"number": 2, "exit_codes": {"server": 0, "A": 1}}
        path = self.root / "A/logs/fml-client-latest.log"
        path.parent.mkdir(parents=True)
        path.touch()
        with patch.object(run_pair.shutil, "copyfile", side_effect=OSError("busy")):
            run_pair.save_failure_logs(self.root, record)
        self.assertEqual({"A": "busy"}, record["log_errors"])
        self.assertFalse((self.root / "2-server-fml.log").exists())

    def test_markers_do_not_override_missing_or_incorrect_cases(self):
        (self.root / "round2.ok").touch()
        report = self.root / "pair2.xml"
        case = '<testcase name="E06-01-restart"/>'
        recovery = '<testcase name="E03-03-recover"/>'
        with self.assertRaises(FileNotFoundError):
            run_pair.check_round(self.root, 2)
        for count, cases in [(1, case), (2, case.replace("restart", "login") + recovery), (2, case * 2),
                             (3, case * 2 + recovery)]:
            report.write_text(f'<testsuite tests="{count}">{cases}</testsuite>')
            with self.assertRaises(ValueError):
                run_pair.check_round(self.root, 2)
        report.write_text(f'<testsuite tests="2">{case}{recovery}</testsuite>')
        self.assertEqual(2, run_pair.check_round(self.root, 2)["tests"])
        (self.root / "B.fail").touch()
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 2)

    def test_default_first_round_requires_stale_snapshot_rejection(self):
        (self.root / "round1.ok").touch()
        cases = run_pair.CASES[1] - {"A03-01-snapshot-generation"}
        xml = "".join(f'<testcase name="{case}"/>' for case in cases)
        (self.root / "pair1.xml").write_text(f'<testsuite tests="{len(cases)}">{xml}</testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1)

    def test_first_round_requires_disconnect_and_retry_checks(self):
        (self.root / "round1.ok").touch()
        for missing in ("A03-01-queued-disconnect", "A03-01-retry-stop"):
            self.assertIn(missing, run_pair.CASES[1])
            cases = run_pair.CASES[1] - {missing}
            xml = "".join(f'<testcase name="{case}"/>' for case in cases)
            (self.root / "pair1.xml").write_text(f'<testsuite tests="{len(cases)}">{xml}</testsuite>')
            with self.assertRaises(ValueError):
                run_pair.check_round(self.root, 1)

    def test_first_round_requires_the_workbench_repair(self):
        (self.root / "round1.ok").touch()
        report = self.root / "pair1.xml"
        expected = run_pair.CASES[1]
        self.assertIn("E04-03-repair", expected)
        cases = "".join(f'<testcase name="{name}"/>' for name in expected if name != "E04-03-repair")
        report.write_text(f'<testsuite tests="{len(expected) - 1}">{cases}</testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1)
        cases += '<testcase name="E04-03-repair"/>'
        report.write_text(f'<testsuite tests="{len(expected)}">{cases}</testsuite>')
        self.assertEqual(len(expected), run_pair.check_round(self.root, 1)["tests"])

    def test_all_roles_require_the_progression_bridge(self):
        task = {"java": __file__, "main": "fixture", "properties": {"mitenewera.enableProgressionBridge": "false"},
                "classpath": [__file__]}
        config = {"runObfClient": task, "runObfServer": task, "natives": str(self.root), "assets": str(self.root)}
        for role in run_pair.ROLES:
            args = run_pair.command(self.root, self.root, config, 12345, role)
            switches = [arg for arg in args if arg.startswith("-Dmitenewera.enableProgressionBridge=")]
            self.assertEqual(["-Dmitenewera.enableProgressionBridge=true"], switches)

    def test_only_food_sessions_enable_food_bridge_on_all_sides(self):
        task = {"java": __file__, "main": "fixture", "properties": {"mitenewera.enableFoodStatsBridge": "true"},
                "classpath": [__file__]}
        config = {"runObfClient": task, "runObfServer": task, "natives": str(self.root), "assets": str(self.root)}
        for role in run_pair.ROLES:
            for scenario, enabled in (("default", "false"), ("jump-sync", "true"), ("cold-water", "true"),
                                      ("energy-sync", "true"),
                                      ("food-use", "true"), ("seed-use", "true"), ("stew-use", "true"),
                                      ("rowing-sync", "true"), ("placement-sync", "true"), ("mining-sync", "true"), ("copper-sync", "true"),
                                      ("poison-sync", "true"), ("a02-durability", "false"), ("trial-grid", "false")):
                args = run_pair.command(self.root, self.root, config, 12345, role, scenario)
                self.assertIn("-Dmitenewera.pairScenario=" + scenario, args)
                switches = [arg for arg in args if arg.startswith("-Dmitenewera.enableFoodStatsBridge=")]
                self.assertEqual(["-Dmitenewera.enableFoodStatsBridge=" + enabled], switches)

    def test_food_use_requires_its_own_report(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B04-04-pair-food-use"}}, run_pair.SCENARIOS["food-use"])
        report = self.root / "pair1.xml"
        report.write_text('<testsuite tests="1"><testcase name="B04-03-cooked-beef"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "food-use")
        report.write_text('<testsuite tests="1"><testcase name="B04-04-pair-food-use"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "food-use")["tests"])

    def test_seed_use_and_food_use_reports_cannot_substitute_for_each_other(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B04-06-pair-seed-use"}}, run_pair.SCENARIOS["seed-use"])
        report = self.root / "pair1.xml"
        for case, valid, wrong in (("B04-06-pair-seed-use", "seed-use", "food-use"),
                                   ("B04-04-pair-food-use", "food-use", "seed-use")):
            with self.subTest(case=case):
                report.write_text(f'<testsuite tests="1"><testcase name="{case}"/></testsuite>')
                self.assertEqual(1, run_pair.check_round(self.root, 1, valid)["tests"])
                with self.assertRaises(ValueError):
                    run_pair.check_round(self.root, 1, wrong)

    def test_stew_use_is_distinct_from_stackable_foods(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B04-08-pair-stew-use"}}, run_pair.SCENARIOS["stew-use"])
        report = self.root / "pair1.xml"
        for scenario in ("food-use", "seed-use", "stew-use"):
            case, = run_pair.SCENARIOS[scenario][1]
            report.write_text(f'<testsuite tests="1"><testcase name="{case}"/></testsuite>')
            for expected in ("food-use", "seed-use", "stew-use"):
                with self.subTest(scenario=scenario, expected=expected):
                    if scenario == expected:
                        self.assertEqual(1, run_pair.check_round(self.root, 1, expected)["tests"])
                    elif "stew-use" in (scenario, expected):
                        with self.assertRaises(ValueError):
                            run_pair.check_round(self.root, 1, expected)

    def test_energy_pair_port_never_falls_back_to_another_port(self):
        with patch.object(run_pair, "socket") as sockets, patch.object(run_pair, "source_version",
                                                                      return_value={"sha256": "test"}):
            listener = sockets.socket.return_value.__enter__.return_value
            listener.bind.side_effect = OSError("port busy")
            result = run_pair.run(self.root, 30, "energy-sync", 25971)
            listener.bind.assert_called_once_with(("127.0.0.1", 25971))
            self.assertFalse(result["passed"])
            self.assertIn("port busy", result["error"])
            result = run_pair.run(self.root, 30, "energy-sync", 65536)
            self.assertFalse(result["passed"])
            self.assertIn("1..65535", result["error"])

    def test_energy_sync_requires_both_clients_instead_of_a_host_or_jump_report(self):
        (self.root / "round1.ok").touch()
        report = self.root / "pair1.xml"
        for wrong in ("B06-09-movement-energy", "B06-03-pair-jump-sync"):
            report.write_text(f'<testsuite tests="1"><testcase name="{wrong}"/></testsuite>')
            with self.assertRaises(ValueError):
                run_pair.check_round(self.root, 1, "energy-sync")
        report.write_text('<testsuite tests="1"><testcase name="B06-09-pair-energy-sync"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "energy-sync")["tests"])

    def test_rowing_and_jump_require_distinct_reports(self):
        (self.root / "round1.ok").touch()
        report = self.root / "pair1.xml"
        for case, valid, wrong in (("B06-08-pair-rowing-sync", "rowing-sync", "jump-sync"),
                                   ("B06-03-pair-jump-sync", "jump-sync", "rowing-sync")):
            with self.subTest(case=case):
                report.write_text(f'<testsuite tests="1"><testcase name="{case}"/></testsuite>')
                self.assertEqual(1, run_pair.check_round(self.root, 1, valid)["tests"])
                with self.assertRaises(ValueError):
                    run_pair.check_round(self.root, 1, wrong)

    def test_placement_sync_rejects_host_and_mining_reports(self):
        (self.root / "round1.ok").touch()
        scenario = "placement-sync"
        case = "B06-06-pair-placement-sync"
        self.assertEqual({1: {case}}, run_pair.SCENARIOS[scenario])
        report = self.root / "pair1.xml"
        for name in ("B06-05-placement-costs", "C03-04-pair-mining-sync", case):
            with self.subTest(name=name):
                report.write_text(f'<testsuite tests="1"><testcase name="{name}"/></testsuite>')
                if name == case:
                    self.assertEqual(1, run_pair.check_round(self.root, 1, scenario)["tests"])
                else:
                    with self.assertRaises(ValueError):
                        run_pair.check_round(self.root, 1, scenario)

    def test_copper_and_bare_hand_mining_need_distinct_reports(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"C03-06-pair-copper-sync"}}, run_pair.SCENARIOS["copper-sync"])
        report = self.root / "pair1.xml"
        for case, valid, wrong in (("C03-06-pair-copper-sync", "copper-sync", "mining-sync"),
                                   ("C03-04-pair-mining-sync", "mining-sync", "copper-sync")):
            with self.subTest(case=case):
                report.write_text(f'<testsuite tests="1"><testcase name="{case}"/></testsuite>')
                self.assertEqual(1, run_pair.check_round(self.root, 1, valid)["tests"])
                with self.assertRaises(ValueError):
                    run_pair.check_round(self.root, 1, wrong)

    def test_mining_sync_requires_its_own_report(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"C03-04-pair-mining-sync"}}, run_pair.SCENARIOS["mining-sync"])
        report = self.root / "pair1.xml"
        report.write_text('<testsuite tests="1"><testcase name="B06-03-pair-jump-sync"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "mining-sync")
        report.write_text('<testsuite tests="1"><testcase name="C03-04-pair-mining-sync"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "mining-sync")["tests"])

    def test_poison_sync_requires_its_own_report(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B05-03-pair-poison-sync"}}, run_pair.SCENARIOS["poison-sync"])
        report = self.root / "pair1.xml"
        report.write_text('<testsuite tests="1"><testcase name="B07-03-pair-cold-water"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "poison-sync")
        report.write_text('<testsuite tests="1"><testcase name="B05-03-pair-poison-sync"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "poison-sync")["tests"])
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "cold-water")

    def test_cold_water_requires_its_own_report(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B07-03-pair-cold-water"}}, run_pair.SCENARIOS["cold-water"])
        report = self.root / "pair1.xml"
        report.write_text('<testsuite tests="1"><testcase name="B06-03-pair-jump-sync"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "cold-water")
        report.write_text('<testsuite tests="1"><testcase name="B07-03-pair-cold-water"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "cold-water")["tests"])
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "jump-sync")

    def test_jump_and_default_reports_cannot_substitute_for_each_other(self):
        (self.root / "round1.ok").touch()
        self.assertEqual({1: {"B06-03-pair-jump-sync"}}, run_pair.SCENARIOS["jump-sync"])
        for scenario, other in (("jump-sync", "default"), ("default", "jump-sync")):
            expected = run_pair.SCENARIOS[scenario][1]
            cases = "".join(f'<testcase name="{name}"/>' for name in expected)
            (self.root / "pair1.xml").write_text(f'<testsuite tests="{len(expected)}">{cases}</testsuite>')
            self.assertEqual(len(expected), run_pair.check_round(self.root, 1, scenario)["tests"])
            with self.assertRaises(ValueError):
                run_pair.check_round(self.root, 1, other)

    def test_a02_pair_reports_require_transaction_and_restart_pickup_checks(self):
        (self.root / "round1.ok").touch()
        self.assertEqual(
            {1: {"A02-01-pair-transaction"}, 2: {"A02-01-pair-persistence-pickup"}},
            run_pair.SCENARIOS["a02-durability"])
        report = self.root / "pair1.xml"
        report.write_text('<testsuite tests="1"><testcase name="A02-01-pair-transaction"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 1, "a02-durability")["tests"])
        report.write_text('<testsuite tests="1"><testcase name="B06-03-pair-jump-sync"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "a02-durability")
        (self.root / "round2.ok").touch()
        with self.assertRaises(FileNotFoundError):
            run_pair.check_round(self.root, 2, "a02-durability")
        report = self.root / "pair2.xml"
        report.write_text('<testsuite tests="1"><testcase name="A02-01-pair-persistence-pickup"/></testsuite>')
        self.assertEqual(1, run_pair.check_round(self.root, 2, "a02-durability")["tests"])
        report.write_text('<testsuite tests="1"><testcase name="A02-01-pair-transaction"/></testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 2, "a02-durability")

    def test_trial_grid_requires_disconnect_and_handoff_separately(self):
        (self.root / "round1.ok").touch()
        report = self.root / "pair1.xml"
        for missing in ("D02-03-pair-disconnect", "D02-04-pair-handoff"):
            with self.subTest(missing=missing):
                cases = run_pair.SCENARIOS["trial-grid"][1] - {missing}
                xml = "".join(f'<testcase name="{name}"/>' for name in cases)
                report.write_text(f'<testsuite tests="{len(cases)}">{xml}</testsuite>')
                with self.assertRaises(ValueError):
                    run_pair.check_round(self.root, 1, "trial-grid")

    def test_trial_grid_requires_forced_close_even_when_the_first_order_completed(self):
        (self.root / "round1.ok").touch()
        report = self.root / "pair1.xml"
        close = "D02-02-pair-forced-close"
        cases = run_pair.SCENARIOS["trial-grid"][1] - {close}
        self.assertIn("D06-01-pair-completion", cases)
        xml = "".join(f'<testcase name="{name}"/>' for name in cases)
        report.write_text(f'<testsuite tests="{len(cases)}">{xml}</testsuite>')
        with self.assertRaises(ValueError):
            run_pair.check_round(self.root, 1, "trial-grid")
        xml += f'<testcase name="{close}"/>'
        report.write_text(f'<testsuite tests="{len(cases) + 1}">{xml}</testsuite>')
        self.assertEqual(len(cases) + 1, run_pair.check_round(self.root, 1, "trial-grid")["tests"])

    def test_trial_grid_requires_private_grids_progress_completion_wood_then_restart(self):
        first = ("D06-01-pair-private-grids", "D06-01-pair-isolated-progress", "D06-01-pair-completion",
                 "D06-02-pair-wood", "D06-03-pair-sticks", "D05-02-pair-logs", "D05-03-pair-planks",
                 "D02-02-pair-forced-close", "D02-03-pair-disconnect", "D02-04-pair-handoff")
        restart = ("D06-01-pair-restart", "D06-02-pair-saved", "D06-03-pair-saved")
        self.assertEqual([1, 2], list(run_pair.SCENARIOS["trial-grid"]))
        for number, valid, wrong_round in ((1, first, restart), (2, restart, first)):
            (self.root / f"round{number}.ok").touch()
            report = self.root / f"pair{number}.xml"
            with self.assertRaises(FileNotFoundError):
                run_pair.check_round(self.root, number, "trial-grid")
            for invalid in (wrong_round, valid[:-1], valid[1:], valid + valid[:1], valid[:-1] + wrong_round[:1]):
                with self.subTest(number=number, cases=invalid), self.assertRaises(ValueError):
                    cases = "".join(f'<testcase name="{name}"/>' for name in invalid)
                    report.write_text(f'<testsuite tests="{len(invalid)}">{cases}</testsuite>')
                    run_pair.check_round(self.root, number, "trial-grid")
            cases = "".join(f'<testcase name="{name}"/>' for name in valid)
            report.write_text(f'<testsuite tests="{len(valid)}">{cases}</testsuite>')
            self.assertEqual(len(valid), run_pair.check_round(self.root, number, "trial-grid")["tests"])
            with self.assertRaises(ValueError):
                run_pair.check_round(self.root, number, "default")

    def test_trial_grid_waits_for_first_login_in_the_current_round(self):
        self.check_staggered_login("trial-grid")

    def test_default_waits_for_first_login_in_the_current_round(self):
        self.check_staggered_login("default")

    def test_durability_and_food_wait_for_current_login(self):
        for scenario in ("a02-durability", "food-use", "seed-use", "stew-use", "rowing-sync", "placement-sync", "mining-sync", "copper-sync", "jump-sync", "energy-sync", "cold-water", "poison-sync"):
            with self.subTest(scenario=scenario):
                self.check_staggered_login(scenario)

    def check_staggered_login(self, scenario):
        commands = {role: [role] for role in run_pair.ROLES}
        folder = self.root / scenario
        folder.mkdir()
        current = 2
        (folder / "1-server.log").write_bytes(b"MNEA[/127.0.0.1:10] logged in with entity id 1")
        roles = []

        def launch(args, stdout, **kwargs):
            roles.append(args[0])
            if args[0] == "server":
                stdout.write(b"Done (0.1s)!")
                stdout.flush()
            return Mock(poll=Mock(return_value=None), wait=Mock(return_value=-1))

        def advance(_):
            if roles == ["server", "A"]:
                with (folder / f"{current}-server.log").open("ab") as log:
                    log.write(b"MNEA[/127.0.0.1:11] logged in with entity id 0")

        with patch.object(run_pair.subprocess, "Popen", side_effect=launch), patch.object(
            run_pair.time, "monotonic", side_effect=[0, 1, 3]
        ), patch.object(run_pair.time, "sleep", side_effect=advance), self.assertRaisesRegex(ValueError, "exceeded"):
            run_pair.play(folder, commands, 2, 2, {}, scenario)
        self.assertEqual(["server", "A"], roles)
        roles.clear()
        current = 3
        with patch.object(run_pair.subprocess, "Popen", side_effect=launch), patch.object(
            run_pair.time, "monotonic", side_effect=[0, 1, 2, 3, 4]
        ), patch.object(run_pair.time, "sleep", side_effect=advance), self.assertRaisesRegex(ValueError, "exceeded"):
            run_pair.play(folder, commands, 3, 4, {}, scenario)
        self.assertEqual(["server", "A", "B"], roles)

    def test_timeout_kills_only_the_still_running_game_processes(self):
        server, a, b = [Mock(pid=i, poll=Mock(return_value=None), wait=Mock(return_value=-1))
                        for i in range(1, 4)]
        a.poll.return_value = 0
        a.wait.return_value = 0
        commands = {role: [role] for role in run_pair.ROLES}

        def launch(args, cwd, stdout, **kwargs):
            self.assertEqual(self.root / args[0], cwd)
            if args[0] == "server":
                stdout.write(b"Done (0.1s)! MNEA[/127.0.0.1:11] logged in with entity id 0")
                stdout.flush()
            return {"server": server, "A": a, "B": b}[args[0]]

        record = {}
        with patch.object(run_pair.subprocess, "Popen", side_effect=launch), patch.object(
            run_pair.time, "monotonic", side_effect=[0, 1, 1.5, 3]
        ), patch.object(run_pair.time, "sleep"), self.assertRaisesRegex(ValueError, "exceeded"):
            run_pair.play(self.root, commands, 1, 2, record, "jump-sync")
        server.kill.assert_called_once()
        a.kill.assert_not_called()
        b.kill.assert_called_once()
        self.assertEqual({"server": -1, "A": 0, "B": -1}, record["exit_codes"])
