"""Executable regression checks for the review archive's preservation contract."""

import hashlib
import json
import subprocess
import tempfile
import unittest
import zipfile
from pathlib import Path

import archive_review
import check_docs


class ReviewArchiveTest(unittest.TestCase):
    def test_document_checker_accepts_real_links_and_rejects_missing_targets_anchors_and_references(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "docs").mkdir()
            (root / "docs/目标.md").write_text("# 中文标题\n", encoding="utf-8")
            source = root / "README.md"
            source.write_text("[本地](docs/目标.md#中文标题)\n[引用][x]\n[x]: docs/目标.md\n", encoding="utf-8")
            self.assertTrue(check_docs.check(root, True)["passed"])
            for content in ("[x](missing.md)", "[x](docs/目标.md#missing)", "[x][undefined]"):
                with self.subTest(content=content):
                    source.write_text(content, encoding="utf-8")
                    self.assertFalse(check_docs.check(root, True)["passed"])

    def test_zero_failed_and_skipped_reports_never_pass(self):
        for payload in (b'<testsuite tests="0"/>',
                        *(f'<testsuite tests="1" {field}="1"><testcase name="case"/></testsuite>'.encode()
                          for field in ("failures", "errors", "skipped"))):
            with self.subTest(payload=payload):
                self.assertEqual("report_failed", archive_review.xml_result([payload])["status"])
        self.assertEqual("invalid_report", archive_review.xml_result([b"not xml"])["status"])

    def test_each_suite_rejects_negative_counts_and_cross_report_cancellation(self):
        good = b'<testsuite tests="1"><testcase name="good"/></testsuite>'
        for field in ("tests", "failures", "errors", "skipped"):
            attributes = f'{field}="-1"' if field == "tests" else f'tests="1" {field}="-1"'
            negative = f'<testsuite {attributes}><testcase name="negative"/></testsuite>'.encode()
            with self.subTest(field=field, kind="negative"):
                self.assertEqual("invalid_report", archive_review.xml_result([negative])["status"])
            for pair in ([good, negative], [negative, good]):
                with self.subTest(field=field, kind="negative_with_good", pair=pair):
                    self.assertEqual("invalid_report", archive_review.xml_result(pair)["status"])
            if field != "tests":
                positive = f'<testsuite tests="1" {field}="1"><testcase name="bad"/></testsuite>'.encode()
                for pair in ([positive, negative], [negative, positive]):
                    with self.subTest(field=field, kind="cancellation", pair=pair):
                        self.assertNotEqual("report_passed", archive_review.xml_result(pair)["status"])

    def test_suite_counts_must_be_integers_and_match_direct_testcases(self):
        invalid = (
            b'<testsuite tests="1"/>',
            b'<testsuite tests="2"><testcase name="only"/></testsuite>',
            b'<testsuite tests="0"><testcase name="undeclared"/></testsuite>',
            b'<testsuite><testcase name="no_declared_total"/></testsuite>',
            b'<testsuite tests="1"><wrapper><testcase name="nested"/></wrapper></testsuite>',
            b'<testsuite tests="1.0"><testcase name="case"/></testsuite>',
            b'<testsuite tests="one"><testcase name="case"/></testsuite>',
            b'<testsuite tests="1" failures="NaN"><testcase name="case"/></testsuite>',
        )
        for payload in invalid:
            with self.subTest(payload=payload):
                self.assertEqual("invalid_report", archive_review.xml_result([payload])["status"])

    def test_zero_case_suite_cannot_hide_inside_other_successful_reports(self):
        empty = b'<testsuite tests="0"/>'
        good = b'<testsuite tests="1"><testcase name="good"/></testsuite>'
        for payloads in ([empty, good], [good, empty], [b'<testsuites>' + good + empty + b'</testsuites>']):
            with self.subTest(payloads=payloads):
                self.assertEqual("report_failed", archive_review.xml_result(payloads)["status"])

    def test_result_children_cannot_hide_behind_zero_failure_counters(self):
        for result in ("failure", "error", "skipped"):
            payload = (f'<testsuite tests="1" failures="0" errors="0" skipped="0">'
                       f'<testcase name="hidden"><{result}/></testcase></testsuite>').encode()
            with self.subTest(result=result):
                self.assertEqual("report_failed", archive_review.xml_result([payload])["status"])

    def test_valid_reports_and_testsuites_wrapper_aggregate_each_case_once(self):
        first = b'<testsuite tests="1"><testcase name="first"/></testsuite>'
        second = (b'<testsuite tests="2" failures="0" errors="0" skipped="0">'
                  b'<testcase name="second"/><testcase name="third"/></testsuite>')
        expected = {"status": "report_passed", "tests": 3, "failures": 0, "errors": 0, "skipped": 0}
        self.assertEqual(expected, archive_review.xml_result([first, second]))
        self.assertEqual(expected, archive_review.xml_result([b'<testsuites>' + first + second + b'</testsuites>']))

    def test_testsuites_summary_counts_are_optional_but_validated_when_declared(self):
        first = (b'<testsuite tests="1" failures="0" errors="0" skipped="0">'
                 b'<testcase name="first"/></testsuite>')
        second = (b'<testsuite tests="1" failures="0" errors="0" skipped="0">'
                  b'<testcase name="second"/></testsuite>')
        suites = first + second
        expected = {"status": "report_passed", "tests": 2, "failures": 0, "errors": 0, "skipped": 0}
        self.assertEqual(expected, archive_review.xml_result([b'<testsuites>' + suites + b'</testsuites>']))
        self.assertEqual(
            expected,
            archive_review.xml_result([
                b'<testsuites tests="2" failures="0" errors="0" skipped="0">'
                + suites + b'</testsuites>'
            ]),
        )

        wrapper_totals = {"tests": 2, "failures": 0, "errors": 0, "skipped": 0}
        for field, total in wrapper_totals.items():
            for invalid in ("-1", "not-an-integer", str(total + 1)):
                payload = (f'<testsuites {field}="{invalid}">'.encode()
                           + suites + b'</testsuites>')
                with self.subTest(field=field, invalid=invalid):
                    self.assertEqual("invalid_report", archive_review.xml_result([payload])["status"])

    def test_unsupported_xml_roots_and_empty_wrappers_are_invalid(self):
        good = b'<testsuite tests="1"><testcase name="case"/></testsuite>'
        for payload in (b'<arbitrary>' + good + b'</arbitrary>', b'<testsuites/>', b'<testcase/>'):
            with self.subTest(payload=payload):
                self.assertEqual("invalid_report", archive_review.xml_result([payload])["status"])

    def test_archive_preserves_tracked_edits_new_files_deletions_and_evidence(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, stderr=subprocess.STDOUT)
            def write(name, content):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(content.encode("utf-8"))
            git("init", "--quiet")
            write(".gitignore", "build/\n*.ps1\n")
            write("src/edited.java", "before\n")
            write("src/deleted.java", "delete me\n")
            git("add", ".")
            git("-c", "user.name=Archive test", "-c", "user.email=archive-test@localhost", "commit", "--quiet", "-m", "fixture")
            write("src/edited.java", "after\n")
            (root / "src/deleted.java").unlink()
            write("src/new.java", "new source\n")
            write("scripts/ignored.ps1", "ignored source must be captured\n")
            write("build/libs/mod.jar", "fixture jar, not a runtime claim\n")
            for group in ("test", "host", "client"):
                write(f"build/test-results/{group}/TEST-{group}.xml",
                      '<testsuite tests="1" failures="0" errors="0" skipped="0"><testcase name="fixture"/></testsuite>')
            write("build/reports/docs/links.json", json.dumps({"passed": True, "documents": 1, "errors": []}))
            write("build/reports/delivery/run-manifest.json", '{"runs": []}')
            output, review = archive_review.archive(root, "fixture")
            self.assertEqual("complete_reports", review["evidence_status"])
            self.assertEqual("not_accepted", review["acceptance"])
            self.assertEqual("not_reviewed", review["human_review"])
            self.assertIn("src/deleted.java", review["deleted_tracked_files"])
            self.assertIn("scripts/ignored.ps1", review["untracked_files"])
            with zipfile.ZipFile(output / "source.zip") as snapshot:
                self.assertEqual(b"after\n", snapshot.read("src/edited.java"))
                self.assertEqual(b"new source\n", snapshot.read("src/new.java"))
                self.assertNotIn("src/deleted.java", snapshot.namelist())
                self.assertFalse(any(name.startswith("build/") for name in snapshot.namelist()))
            for line in (output / "SHA256SUMS").read_text().splitlines():
                checksum, name = line.split("  ", 1)
                self.assertEqual(checksum, hashlib.sha256((output / name).read_bytes()).hexdigest(), name)
            git("checkout", "--", "src/edited.java", "src/deleted.java")
            git("apply", "--check", str(output / "changes.patch"))
            git("apply", str(output / "changes.patch"))
            self.assertEqual("after\n", (root / "src/edited.java").read_text())
            self.assertFalse((root / "src/deleted.java").exists())
            with self.assertRaisesRegex(ValueError, "already exists"):
                archive_review.archive(root, "fixture")

    def test_archive_preserves_failed_xml_without_claiming_complete_evidence(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            def git(*args):
                return subprocess.check_output(["git", *args], cwd=root, stderr=subprocess.STDOUT)
            def write(name, content):
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_bytes(content)
            git("init", "--quiet")
            write(".gitignore", b"build/\n")
            write("src/fixture.java", b"fixture\n")
            git("add", ".")
            git("-c", "user.name=Archive test", "-c", "user.email=archive-test@localhost", "commit", "--quiet", "-m", "fixture")
            write("build/libs/mod.jar", b"fixture only\n")
            failed = (b'<testsuite tests="1" failures="0" errors="0" skipped="0">\r\n'
                      b'  <testcase name="hidden failure"><failure message="kept"/></testcase>\r\n</testsuite>\r\n')
            write("build/test-results/test/TEST-failed.xml", failed)
            good = b'<testsuite tests="1"><testcase name="fixture"/></testsuite>'
            for group in ("host", "client"):
                write(f"build/test-results/{group}/TEST-{group}.xml", good)
            write("build/reports/docs/links.json", json.dumps({"passed": True, "documents": 1, "errors": []}).encode())
            write("build/reports/delivery/run-manifest.json", b'{"runs": []}')
            output, review = archive_review.archive(root, "failed-xml")
            self.assertEqual("report_failed", review["evidence"]["junit"]["status"])
            self.assertEqual("missing_or_failed_reports", review["evidence_status"])
            self.assertEqual("not_reviewed", review["human_review"])
            self.assertEqual("not_accepted", review["acceptance"])
            archived_path = "evidence/build/test-results/test/TEST-failed.xml"
            self.assertEqual(failed, (output / archived_path).read_bytes())
            manifest = json.loads((output / "manifest.json").read_bytes())
            self.assertEqual(hashlib.sha256(failed).hexdigest(), manifest["files"][archived_path]["sha256"])

    def test_path_escape_and_excluded_source_are_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            for name in ("../escape", "/absolute", "C:/absolute", "src\\bad", "build/output"):
                with self.subTest(name=name), self.assertRaises(ValueError):
                    archive_review.safe_file(root, name)


if __name__ == "__main__":
    unittest.main()
