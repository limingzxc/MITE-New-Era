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
        for values in ('tests="0"', 'tests="1" failures="1"', 'tests="1" errors="1"', 'tests="1" skipped="1"'):
            with self.subTest(values=values):
                self.assertEqual("report_failed", archive_review.xml_result([f"<testsuite {values}/>".encode()])["status"])
        self.assertEqual("invalid_report", archive_review.xml_result([b"not xml"])["status"])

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
                write(f"build/test-results/{group}/TEST-{group}.xml", '<testsuite tests="1" failures="0" errors="0" skipped="0"/>')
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

    def test_path_escape_and_excluded_source_are_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary).resolve()
            for name in ("../escape", "/absolute", "C:/absolute", "src\\bad", "build/output"):
                with self.subTest(name=name), self.assertRaises(ValueError):
                    archive_review.safe_file(root, name)


if __name__ == "__main__":
    unittest.main()
