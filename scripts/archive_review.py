#!/usr/bin/env python3
"""Archive a reviewable working tree and its existing build evidence.

Usage: python scripts/archive_review.py BATCH
The script never builds, tests, commits, or marks human approval. Existing batch
directories are rejected. Missing/failed evidence is recorded and returns 2.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import stat
import subprocess
import sys
import zipfile
from datetime import datetime, timezone
from pathlib import Path, PurePosixPath
from xml.etree import ElementTree


EXCLUDED_PARTS = {"build", ".gradle", "run", ".git", "__pycache__"}
RESERVED_BATCHES = {"CON", "PRN", "AUX", "NUL"} | {
    f"{prefix}{number}" for prefix in ("COM", "LPT") for number in range(1, 10)
}


def git(root: Path, *arguments: str) -> bytes:
    result = subprocess.run(
        ["git", "-c", "core.quotepath=false", *arguments], cwd=root,
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=False,
    )
    if result.returncode:
        raise RuntimeError(result.stderr.decode("utf-8", "replace").strip())
    return result.stdout


def names(data: bytes) -> list[str]:
    return [entry.decode("utf-8") for entry in data.split(b"\0") if entry]


def excluded(name: str) -> bool:
    path = PurePosixPath(name)
    return bool(EXCLUDED_PARTS.intersection(path.parts)) or path.suffix in {".pyc", ".pyo"}


def safe_file(root: Path, name: str, *, allow_build: bool = False) -> Path:
    relative = PurePosixPath(name)
    if (relative.is_absolute() or not relative.parts or ".." in relative.parts
            or "\\" in name or ":" in name or any(ord(char) < 32 for char in name)):
        raise ValueError(f"Unsafe archive path: {name!r}")
    if not allow_build and excluded(name):
        raise ValueError(f"Excluded source path: {name}")
    current = root
    for part in relative.parts:
        current = current / part
        if current.is_symlink():
            raise ValueError(f"Symlinks are not archived: {name}")
    resolved = current.resolve()
    if not resolved.is_relative_to(root) or resolved == root:
        raise ValueError(f"Path escapes the repository: {name}")
    return resolved


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def json_bytes(value: object) -> bytes:
    return (json.dumps(value, ensure_ascii=False, indent=2) + "\n").encode("utf-8")


def read_stable(path: Path) -> tuple[bytes, dict]:
    before = path.stat()
    if not stat.S_ISREG(before.st_mode):
        raise ValueError(f"Only regular files can be archived: {path}")
    content = path.read_bytes()
    after = path.stat()
    if (before.st_size, before.st_mtime_ns) != (after.st_size, after.st_mtime_ns):
        raise RuntimeError(f"File changed while being archived: {path}")
    return content, {
        "size": len(content), "sha256": digest(content), "mtime_ns": after.st_mtime_ns,
        "executable": bool(after.st_mode & stat.S_IXUSR),
    }


def xml_result(payloads: list[bytes]) -> dict:
    """Validate every flat JUnit suite; totals cannot mask an empty or failed suite."""
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    failed = False
    try:
        for data in payloads:
            tree = ElementTree.fromstring(data)
            if tree.tag == "testsuite":
                suites = [tree]
            elif tree.tag == "testsuites":
                suites = list(tree)
                if any(suite.tag != "testsuite" for suite in suites):
                    raise ValueError("testsuites must contain direct testsuite elements")
            else:
                raise ValueError(f"Unsupported report root: {tree.tag}")
            if not suites:
                raise ValueError("No testsuite elements")
            report_totals = {field: 0 for field in totals}
            for suite in suites:
                if "tests" not in suite.attrib:
                    raise ValueError("testsuite must declare its tests count")
                counts = {field: int(suite.attrib.get(field, "0")) for field in totals}
                if any(count < 0 for count in counts.values()):
                    raise ValueError("testsuite counts must be nonnegative")
                if any(element is not suite and element.tag == "testsuite" for element in suite.iter()):
                    raise ValueError("Nested testsuite elements are unsupported")
                if counts["tests"] != len(suite.findall("testcase")):
                    raise ValueError("testsuite tests count differs from its direct testcase count")
                if (counts["tests"] == 0 or any(counts[field] for field in ("failures", "errors", "skipped"))
                        or any(element.tag in {"failure", "error", "skipped"} for element in suite.iter())):
                    failed = True
                for field, count in counts.items():
                    report_totals[field] += count
                    totals[field] += count
            if tree.tag == "testsuites":
                for field in totals:
                    if field in tree.attrib:
                        summary = int(tree.attrib[field])
                        if summary < 0:
                            raise ValueError("testsuites summary counts must be nonnegative")
                        if summary != report_totals[field]:
                            raise ValueError(f"testsuites summary {field} differs from direct suite totals")
        passed = totals["tests"] > 0 and not failed
        return {"status": "report_passed" if passed else "report_failed", **totals}
    except (ElementTree.ParseError, ValueError) as error:
        return {"status": "invalid_report", "error": str(error)}


def archive(root: Path, batch: str) -> tuple[Path, dict]:
    root = root.resolve()
    actual_root = Path(git(root, "rev-parse", "--show-toplevel").decode("utf-8").strip()).resolve()
    if root != actual_root:
        raise ValueError("--root must be the repository root")
    if git(root, "ls-files", "--unmerged", "-z"):
        raise ValueError("Resolve unmerged Git entries before archiving")
    base = git(root, "rev-parse", "HEAD").decode("ascii").strip()
    status_before = git(root, "status", "--porcelain=v1", "-z", "--untracked-files=all")
    patch = git(root, "diff", "--binary", "--full-index", "--no-ext-diff", "--no-renames", "HEAD", "--")
    changed = names(git(root, "diff", "--name-only", "--no-renames", "-z", "HEAD", "--"))
    tracked = set(names(git(root, "ls-files", "-z")))
    # Include removed index entries in the deletion record and the base file set.
    tracked.update(names(git(root, "ls-tree", "-r", "--name-only", "-z", "HEAD")))
    untracked = set(names(git(root, "ls-files", "--others", "--exclude-standard", "-z")))
    # Include ignored source/doc/script files too (e.g. a *.ps1 script), never build output.
    untracked.update(names(git(root, "ls-files", "--others", "-z", "--", "src", "docs", "scripts", ".github")))
    skipped = sorted(name for name in untracked if excluded(name))
    untracked = sorted(name for name in untracked if not excluded(name))
    forbidden_changes = [name for name in changed if excluded(name)]
    if forbidden_changes:
        raise ValueError(f"Tracked changes under excluded directories cannot be silently omitted: {forbidden_changes}")
    source_names = sorted(set(name for name in tracked if not excluded(name)) | set(untracked))
    source_signature_before = {
        name: digest(safe_file(root, name).read_bytes())
        for name in source_names if safe_file(root, name).is_file()
    }
    if any(entry.startswith(b"160000 ") for entry in git(root, "ls-files", "--stage", "-z").split(b"\0")):
        raise ValueError("Submodules need a separate revision-bound archive; refusing an incomplete snapshot")

    output = safe_file(root, f"build/review/{batch}", allow_build=True)
    if output.exists():
        raise ValueError(f"Batch already exists; choose a new batch name: {output}")
    output.mkdir(parents=True, exist_ok=False)
    package_files: dict[str, dict] = {}
    source_files: dict[str, dict] = {}

    def write(name: str, data: bytes) -> None:
        target = safe_file(output, name, allow_build=True)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        package_files[name] = {"size": len(data), "sha256": digest(data)}

    write("base-commit.txt", (base + "\n").encode("ascii"))
    write("git-status.porcelain-z", status_before)
    write("git-status.txt", git(root, "status", "--short", "--untracked-files=all"))
    write("changes.patch", patch)
    write("untracked-files.json", json_bytes(untracked))
    write("tracked-changes.json", json_bytes(changed))
    deleted = []
    with zipfile.ZipFile(output / "source.zip", "w", compression=zipfile.ZIP_DEFLATED) as snapshot:
        for name in source_names:
            path = safe_file(root, name)
            if not path.exists():
                if name in untracked:
                    raise RuntimeError(f"Untracked file disappeared during archive: {name}")
                deleted.append(name)
                continue
            content, metadata = read_stable(path)
            metadata["kind"] = "untracked" if name in untracked else "tracked"
            source_files[name] = metadata
            entry = zipfile.ZipInfo(name)
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.external_attr = (0o100755 if metadata["executable"] else 0o100644) << 16
            snapshot.writestr(entry, content)
            if name in untracked:
                write("untracked/" + name, content)
    snapshot_content, snapshot_metadata = read_stable(output / "source.zip")
    package_files["source.zip"] = {key: snapshot_metadata[key] for key in ("size", "sha256")}
    del snapshot_content
    write("source-files.json", json_bytes({"files": source_files, "deleted_tracked_files": deleted}))

    evidence: dict[str, dict] = {}
    captured_evidence: dict[str, dict] = {}

    def collect(group: str, patterns: list[str], required_pattern: str) -> list[bytes]:
        paths = sorted(set(path for pattern in patterns for path in root.glob(pattern) if path.is_file()))
        required = set(path for path in root.glob(required_pattern) if path.is_file())
        records, payloads = [], []
        for path in paths:
            name = path.relative_to(root).as_posix()
            path = safe_file(root, name, allow_build=True)
            if path.is_relative_to(output):
                raise ValueError("Archive cannot include itself as build evidence")
            data, metadata = read_stable(path)
            captured_evidence[name] = metadata
            write("evidence/" + name, data)
            records.append({"source": name, **metadata})
            if path in required:
                payloads.append(data)
        evidence[group] = {"status": "present" if payloads else "missing", "files": records,
                           "required_pattern": required_pattern}
        return payloads

    collect("jar", ["build/libs/*.jar"], "build/libs/*.jar")
    runtime_jars = [record["source"] for record in evidence["jar"]["files"]
                    if not re.search(r"-(?:sources|javadoc|dev)(?:-[^/]*)?\.jar$", record["source"])]
    evidence["jar"]["runtime_candidates"] = runtime_jars
    if not runtime_jars:
        evidence["jar"]["status"] = "missing"
    junit = collect("junit", ["build/test-results/test/*.xml", "build/reports/tests/test/**/*"],
                    "build/test-results/test/*.xml")
    host = collect("host", ["build/test-results/host/*.xml"], "build/test-results/host/*.xml")
    client = collect("client", ["build/test-results/client/*.xml"], "build/test-results/client/*.xml")
    collect("execution", ["build/reports/delivery/**/*"], "build/reports/delivery/run-manifest.json")
    docs = collect("docs", ["build/reports/docs/**/*"], "build/reports/docs/links.json")
    if junit:
        evidence["junit"].update(xml_result(junit))
    if host:
        evidence["host"].update(xml_result(host))
    if client:
        evidence["client"].update(xml_result(client))
    if docs:
        try:
            report = json.loads(docs[0])
            passed = report.get("passed") is True and report.get("documents", 0) > 0 and not report.get("errors")
            evidence["docs"].update({"status": "report_passed" if passed else "report_failed",
                                     "documents": report.get("documents"), "errors": report.get("errors")})
        except (ValueError, TypeError) as error:
            evidence["docs"].update({"status": "invalid_report", "error": str(error)})

    consistency_errors = []
    if git(root, "rev-parse", "HEAD").decode("ascii").strip() != base:
        consistency_errors.append("HEAD changed while archiving")
    if git(root, "status", "--porcelain=v1", "-z", "--untracked-files=all") != status_before:
        consistency_errors.append("Git status changed while archiving")
    if git(root, "diff", "--binary", "--full-index", "--no-ext-diff", "--no-renames", "HEAD", "--") != patch:
        consistency_errors.append("Tracked patch changed while archiving")
    for name, metadata in {**source_files, **captured_evidence}.items():
        path = safe_file(root, name, allow_build=name in captured_evidence)
        if not path.is_file() or digest(path.read_bytes()) != metadata["sha256"]:
            consistency_errors.append(f"Captured file changed while archiving: {name}")
    captured_signature = {name: metadata["sha256"] for name, metadata in source_files.items()}
    if captured_signature != source_signature_before:
        consistency_errors.append("Source snapshot differs from the files present when patch capture began")

    review = {
        "schema_version": 1, "batch": batch, "created_utc": datetime.now(timezone.utc).isoformat(),
        "base_commit": base, "base_required_for_patch_restore": True,
        "source_snapshot": {"path": "source.zip", **package_files["source.zip"]},
        "tracked_patch": {"path": "changes.patch", **package_files["changes.patch"]},
        "untracked_files": untracked, "deleted_tracked_files": deleted,
        "excluded_directories": sorted(EXCLUDED_PARTS), "excluded_untracked_generated_files": skipped,
        "all_tracked_changes_captured": not consistency_errors,
        "all_untracked_source_docs_scripts_captured": not consistency_errors,
        "consistency_errors": consistency_errors, "evidence": evidence,
        "evidence_status": "complete_reports" if all(
            evidence[group]["status"] == ("present" if group in {"jar", "execution"} else "report_passed")
            for group in ("jar", "junit", "host", "client", "execution", "docs")
        ) else "missing_or_failed_reports",
        "test_execution": "not performed by archive script; existing reports are copied without inventing results",
        "report_revision_binding": "not independently proven by archive; compare recorded run/version evidence",
        "human_review": "not_reviewed", "acceptance": "not_accepted",
    }
    write("review.json", json_bytes(review))
    guide = f"""# Review archive {batch}

Base commit: `{base}`. Human review: **not performed**.

`review.json` records missing/failed reports explicitly. This archive script did
not run tests, establish that old reports came from this tree, or accept features.
`source-files.json` hashes every captured source file. `manifest.json` hashes
every package payload; its own hash is in `SHA256SUMS` (no circular self-hash).

Restore the changes in a fresh checkout whose HEAD is the base commit:

1. Verify SHA256SUMS and manifest.json before using the files.
2. Run `git checkout --detach {base}` in a separate clean checkout.
3. Run `git apply --check /path/to/changes.patch`, then `git apply /path/to/changes.patch`.
4. Copy the CONTENTS of `untracked/` into that checkout, preserving relative paths.
5. Compare every file against `source-files.json`; deleted files must remain absent.

An empty changes.patch means no tracked differences and needs no git apply.
The complete current source tree is also in source.zip. Extract it only into a
new empty directory; source ZIP paths are relative and exclude build/.gradle/run/.git.
Patch restoration requires the base commit to be available in the repository.
Runtime libraries/toolchains are not bundled; build commands and environments
remain in the acceptance records. Copied evidence is under `evidence/`.
"""
    write("RESTORE.md", guide.encode("utf-8"))
    write("manifest.json", json_bytes({"algorithm": "sha256", "files": package_files.copy(),
                                      "excludes": ["manifest.json (hashed in SHA256SUMS)", "SHA256SUMS (no self-hash)"]}))
    checksums = "".join(f"{metadata['sha256']}  {name}\n" for name, metadata in sorted(package_files.items()))
    (output / "SHA256SUMS").write_text(checksums, encoding="utf-8")
    return output, review


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("batch", help="new batch name: ASCII letters, numbers, dot, underscore, hyphen")
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    args = parser.parse_args()
    if (not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._-]{0,79}", args.batch)
            or args.batch.endswith(".") or args.batch.split(".")[0].upper() in RESERVED_BATCHES):
        parser.error("unsafe batch name; use 1..80 ASCII characters and avoid Windows device names")
    try:
        output, review = archive(args.root, args.batch)
    except (OSError, RuntimeError, ValueError, UnicodeError) as error:
        print(f"ARCHIVE ERROR: {error}", file=sys.stderr)
        return 1
    print(f"ARCHIVED: {output}")
    print(f"Source consistency: {'complete' if not review['consistency_errors'] else 'FAILED'}; "
          f"evidence: {review['evidence_status']}; human review: not performed")
    for group, evidence in review["evidence"].items():
        print(f"  {group}: {evidence['status']}")
    if review["consistency_errors"]:
        return 1
    return 0 if review["evidence_status"] == "complete_reports" else 2


if __name__ == "__main__":
    sys.exit(main())
