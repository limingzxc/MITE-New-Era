#!/usr/bin/env python3
"""Check local Markdown links in root documents and project-authored docs.

Runs without third-party packages. Reference snapshots are immutable input and
are excluded as source documents, while links *to* those files are checked.
Generated reports are optional; missing build reports are not silently ignored.
"""

from __future__ import annotations

import argparse
import html
import json
import re
import sys
import unicodedata
from pathlib import Path
from urllib.parse import unquote, urlsplit


def prose_only(markdown: str) -> str:
    """Mask comments and code while preserving offsets for error line numbers."""
    masked = re.sub(r"<!--.*?-->", lambda m: re.sub(r"[^\n]", " ", m[0]), markdown, flags=re.S)
    lines = masked.splitlines(keepends=True)
    fence: str | None = None
    for index, line in enumerate(lines):
        opening = re.match(r" {0,3}(`{3,}|~{3,})", line)
        if fence is not None:
            lines[index] = re.sub(r"[^\n]", " ", line)
            if re.match(r" {0,3}" + re.escape(fence[0]) + "{" + str(len(fence)) + r",}\s*$", line):
                fence = None
        elif opening:
            fence = opening[1]
            lines[index] = re.sub(r"[^\n]", " ", line)
    return re.sub(r"(`+)(.+?)\1", lambda m: " " * len(m[0]), "".join(lines))


def destination(value: str) -> str:
    value = value.lstrip()
    if value.startswith("<"):
        end = value.find(">")
        return value[1:end] if end >= 0 else ""
    match = re.match(r"(?:\\.|[^\s])+", value)
    return match[0] if match else ""


def markdown_links(markdown: str):
    """Yield (target, source offset) for inline and defined reference links."""
    prose = prose_only(markdown)
    definitions: dict[str, str] = {}
    for match in re.finditer(r"(?m)^ {0,3}\[([^\]\n]+)\]:\s*(.+)$", prose):
        definitions[" ".join(match[1].casefold().split())] = destination(match[2])
        yield destination(match[2]), match.start()

    for match in re.finditer(r"!?\[[^\]\n]*\]\(", prose):
        start = match.end()
        depth = 1
        escaped = False
        in_angle = False
        for end in range(start, len(prose)):
            char = prose[end]
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == "<":
                in_angle = True
            elif char == ">":
                in_angle = False
            elif not in_angle and char == "(":
                depth += 1
            elif not in_angle and char == ")":
                depth -= 1
                if depth == 0:
                    yield destination(prose[start:end]), match.start()
                    break

    for match in re.finditer(r"!?\[([^\]\n]+)\]\[([^\]\n]*)\]", prose):
        label = " ".join((match[2] or match[1]).casefold().split())
        if label in definitions:
            # The definition target was checked above; count each use as well.
            yield definitions[label], match.start()
        else:
            yield "!undefined-reference:" + label, match.start()


def heading_anchors(markdown: str) -> set[str]:
    """GitHub-style anchors for ATX/Setext headings, plus explicit HTML ids."""
    anchors = set(re.findall(r"\b(?:id|name)=[\"']([^\"']+)[\"']", markdown))
    prose = prose_only(markdown)
    # Re-read heading text from the original so inline-code words retain anchors.
    original_lines = markdown.splitlines()
    counts: dict[str, int] = {}
    for index, line in enumerate(prose.splitlines()):
        match = re.match(r"^ {0,3}#{1,6}\s+(.+?)(?:\s+#+)?\s*$", line)
        if match:
            text = re.sub(r"^ {0,3}#{1,6}\s+|\s+#+\s*$", "", original_lines[index])
        elif index > 0 and re.match(r"^ {0,3}(?:=+|-+)\s*$", line):
            text = original_lines[index - 1].strip()
        else:
            continue
        text = html.unescape(re.sub(r"<[^>]*>", "", text)).lower()
        text = re.sub(r"\[([^\]]+)\]\([^)]*\)", r"\1", text)
        slug = "".join(
            char for char in text
            if char in " _-" or unicodedata.category(char)[0] in "LMN"
        ).replace(" ", "-")
        duplicate = counts.get(slug, 0)
        counts[slug] = duplicate + 1
        anchors.add(slug if duplicate == 0 else f"{slug}-{duplicate}")
    return anchors


def check(root: Path, check_anchors: bool) -> dict:
    snapshot = root / "docs/reference/mite-r196-2026-12-11"
    sources = sorted(set(root.glob("*.md")) | set((root / "docs").rglob("*.md")))
    sources = [source for source in sources if not source.is_relative_to(snapshot)]
    errors = []
    local_count = 0
    external_count = 0
    anchor_count = 0
    for source in sources:
        markdown = source.read_text(encoding="utf-8-sig")
        for target, offset in markdown_links(markdown):
            line = markdown.count("\n", 0, offset) + 1
            error = None
            if target.startswith("!undefined-reference:"):
                error = "undefined reference link"
            elif not target:
                error = "empty or malformed link destination"
            else:
                target = re.sub(r"\\([\\`*_{}\[\]()#+.!<> -])", r"\1", html.unescape(target))
                uri = urlsplit(target)
                if uri.scheme or uri.netloc:
                    external_count += 1
                    continue
                local_count += 1
                linked_path = unquote(uri.path).replace("\\", "/")
                resolved = source if not linked_path else (
                    (root if linked_path.startswith("/") else source.parent) / linked_path.lstrip("/")
                ).resolve()
                if not resolved.exists():
                    error = "local target does not exist"
                elif check_anchors and uri.fragment:
                    anchor_count += 1
                    if resolved.suffix.lower() != ".md" or not resolved.is_file():
                        error = "fragment target is not a Markdown document"
                    elif unquote(uri.fragment) not in heading_anchors(resolved.read_text(encoding="utf-8-sig")):
                        error = "Markdown heading/id anchor does not exist"
            if error:
                errors.append({"source": source.relative_to(root).as_posix(), "line": line, "target": target, "error": error})
    return {
        "scope": "root *.md and docs/**/*.md; excludes immutable docs/reference/mite-r196-2026-12-11 snapshot",
        "anchor_check": check_anchors,
        "source_files": [source.relative_to(root).as_posix() for source in sources],
        "documents": len(sources),
        "local_links": local_count,
        "external_links_not_fetched": external_count,
        "anchors_checked": anchor_count,
        "errors": errors,
        "passed": not errors and bool(sources),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--check-anchors", action="store_true", help="also validate Markdown heading/id fragments")
    parser.add_argument("--report", type=Path, help="write a JSON evidence report")
    args = parser.parse_args()
    report = check(args.root.resolve(), args.check_anchors)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    for error in report["errors"]:
        print(f"{error['source']}:{error['line']}: {error['error']}: {error['target']}")
    print(f"{'PASS' if report['passed'] else 'FAIL'}: {report['documents']} documents, "
          f"{report['local_links']} local links, {report['anchors_checked']} anchors, "
          f"{len(report['errors'])} errors; {report['external_links_not_fetched']} external links not fetched")
    return 0 if report["passed"] else 1


if __name__ == "__main__":
    sys.exit(main())
