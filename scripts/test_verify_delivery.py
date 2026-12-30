"""Regression checks for evidence validation; fake XML is never runtime evidence."""

import tempfile
import unittest
import subprocess
import re
from pathlib import Path
from unittest.mock import Mock, patch

import verify_delivery


class DeliveryVerificationTest(unittest.TestCase):
    def test_timeout_cleanup_is_bounded_and_records_a_failed_tree_kill(self):
        process = Mock(pid=123)
        process.wait.side_effect = [subprocess.TimeoutExpired("fixture", 10), 0]
        with patch.object(verify_delivery.os, "name", "nt"), patch.object(
            verify_delivery.subprocess, "run", side_effect=subprocess.TimeoutExpired("taskkill", 10)
        ) as taskkill:
            result = verify_delivery.stop_process_tree(process)
        self.assertFalse(result["tree_kill_succeeded"])
        self.assertTrue(result["root_stopped"])
        self.assertEqual(10, taskkill.call_args.kwargs["timeout"])
        self.assertEqual([10, 5], [call.kwargs["timeout"] for call in process.wait.call_args_list])
        process.kill.assert_called_once()

    def test_timeout_preserves_partial_xml_and_records_failure(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            report_dir = root / "build/test-results/test"
            report_dir.mkdir(parents=True)

            def timed_out(*args, **kwargs):
                (report_dir / "TEST-partial.xml").write_text("<partial")
                return Mock(wait=Mock(side_effect=subprocess.TimeoutExpired("fixture", 1)), returncode=-1)

            with patch.object(verify_delivery.subprocess, "Popen", side_effect=timed_out), patch.object(
                verify_delivery, "stop_process_tree", return_value={"tree_kill_succeeded": True, "root_stopped": True}
            ):
                result = verify_delivery.run(root, "unit", 1)
            self.assertFalse(result["passed"])
            self.assertTrue(result["termination"]["root_stopped"])
            self.assertEqual("<partial", (root / result["reports"][0]["path"]).read_text())

    def test_failed_xml_is_preserved_and_stale_success_cannot_satisfy_the_next_run(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            report_dir = root / "build/test-results/test"
            report_dir.mkdir(parents=True)
            live_report = report_dir / "TEST-fixture.xml"
            live_report.write_text('<testsuite tests="1"><testcase name="old-success"/></testsuite>')

            def failed_process(*args, **kwargs):
                self.assertFalse(live_report.exists(), "stale report must be removed before starting")
                live_report.write_text('<testsuite tests="1" failures="1"><testcase name="failed"><failure/></testcase></testsuite>')
                return Mock(wait=Mock(return_value=1))

            with patch.object(verify_delivery.subprocess, "Popen", side_effect=failed_process):
                failed = verify_delivery.run(root, "unit", 1)
            self.assertFalse(failed["passed"])
            preserved = root / failed["reports"][0]["path"]
            self.assertIn("failed", preserved.read_text())
            with patch.object(verify_delivery.subprocess, "Popen", return_value=Mock(wait=Mock(return_value=0))):
                missing = verify_delivery.run(root, "unit", 1)
            self.assertFalse(missing["passed"])
            self.assertIn("No fresh XML", missing["error"])
            self.assertTrue(preserved.is_file())

    def test_missing_empty_failed_skipped_and_inconsistent_suites_are_rejected(self):
        with self.assertRaises(ValueError):
            verify_delivery.inspect_reports([])
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "report.xml"
            for data in (
                '<testsuite tests="0"/>',
                '<testsuite tests="2"><testcase name="x"/></testsuite>',
                '<testsuite tests="1" failures="1"><testcase name="x"/></testsuite>',
                '<testsuite tests="1"><testcase name="x"><skipped/></testcase></testsuite>',
                '<testsuite tests="1"><testcase name="x"><failure/></testcase></testsuite>',
            ):
                with self.subTest(data=data), self.assertRaises(ValueError):
                    path.write_text(data)
                    verify_delivery.inspect_reports([path])

    def test_required_host_ids_must_be_present(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "report.xml"
            path.write_text('<testsuite tests="1"><testcase name="x"/></testsuite>')
            self.assertEqual(1, verify_delivery.inspect_reports([path], {"x"})["tests"])
            with self.assertRaises(ValueError):
                verify_delivery.inspect_reports([path], {"x", "missing"})

    def test_failed_report_counters_cannot_cancel_across_reports(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            positive = root / "positive.xml"
            negative = root / "negative.xml"
            for counter in ("failures", "errors", "skipped"):
                positive.write_text(
                    f'<testsuite tests="1" {counter}="1"><testcase name="positive"/></testsuite>'
                )
                negative.write_text(
                    f'<testsuite tests="1" {counter}="-1"><testcase name="negative"/></testsuite>'
                )
                for reports in ([positive, negative], [negative, positive]):
                    with self.subTest(counter=counter, first=reports[0].stem), self.assertRaises(ValueError):
                        verify_delivery.inspect_reports(reports)
            for path in (positive, negative):
                path.write_text(f'<testsuite tests="1"><testcase name="{path.stem}"/></testsuite>')
            self.assertEqual(
                {"tests": 2, "failures": 0, "errors": 0, "skipped": 0},
                verify_delivery.inspect_reports([positive, negative], {"positive", "negative"}),
            )

    def test_direct_gradle_host_gate_requires_the_same_checks_as_delivery_verifier(self):
        build = (Path(__file__).resolve().parents[1] / "build.gradle.kts").read_text(encoding="utf-8")
        gate = re.search(
            r"val required = if \(!trialFixtures\) setOf\((.*?)\) else setOf\((.*?)\)\s+check\(ids.containsAll\(required\)\)",
            build, re.DOTALL)
        self.assertIsNotNone(gate, "Direct Gradle host tasks must enforce required checks")
        for entries, expected in zip(gate.groups(), (verify_delivery.SURVIVAL_IDS, verify_delivery.HOST_IDS)):
            self.assertSetEqual(set(re.findall(r'"([^"\n]+)"', entries)), expected)

    def test_unrelated_failure_and_stale_normal_report_do_not_pass_the_failure_drill(self):
        markers = "MixinMinecraftServer_A01RequiredFailureProbe mitenewera$missingRequiredTarget InvalidInjectionException"
        self.assertTrue(verify_delivery.expected_mixin_failure(1, markers, []))
        for code, log, reports in ((0, markers, []), (1, "EULA not accepted!", []),
                                   (1, markers, [Path("stale.xml")])):
            self.assertFalse(verify_delivery.expected_mixin_failure(code, log, reports))

    def test_new_source_and_tooling_changes_alter_version_but_generated_reports_do_not(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "src").mkdir()
            source = root / "src/Rule.java"
            source.write_text("first")
            before = verify_delivery.source_version(root)
            (root / "build").mkdir()
            (root / "build/log.txt").write_text("generated")
            self.assertEqual(before, verify_delivery.source_version(root))
            source.write_text("second")
            self.assertNotEqual(before, verify_delivery.source_version(root))
            (root / "scripts").mkdir()
            (root / "scripts/new.py").write_text("tooling")
            self.assertIn("scripts/new.py", verify_delivery.source_version(root)["files"])


if __name__ == "__main__":
    unittest.main()
