#!/usr/bin/env python3
"""Import supplied 1.6 assets, overlay the MITE pack, and record byte provenance."""

from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import zipfile


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def resource_path(name: str) -> str:
    path = PurePosixPath(name)
    if (not name or path.is_absolute() or ".." in path.parts or "\\" in name
            or ":" in name or path.as_posix() != name):
        raise ValueError(f"Invalid resource path: {name}")
    return name


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-assets", required=True, type=Path)
    parser.add_argument("--resource-pack", required=True, type=Path)
    args = parser.parse_args()
    destination = Path(__file__).resolve().parents[1] / "src/main/resources"
    pending: dict[str, bytes] = {}
    records: dict[str, dict] = {}
    conflicts = []

    def add(name: str, data: bytes, source: str, source_path: str) -> None:
        name = resource_path(name)
        if name in pending and pending[name] != data:
            conflicts.append({"path": name, "base_sha256": digest(pending[name]),
                              "pack_sha256": digest(data), "winner": source})
        pending[name] = data
        records[name] = {"size": len(data), "sha256": digest(data),
                         "source": source, "source_path": source_path}

    base_files = {}
    if not args.base_assets.is_dir():
        raise ValueError("--base-assets must name an assets directory")
    for path in sorted(args.base_assets.rglob("*")):
        if path.is_file():
            relative = path.relative_to(args.base_assets).as_posix()
            data = path.read_bytes()
            base_files[relative] = digest(data)
            add("assets/" + relative, data, "assets", relative)
    with zipfile.ZipFile(args.resource_pack) as archive:
        pack_names = set()
        for entry in archive.infolist():
            if entry.is_dir():
                continue
            name = resource_path(entry.filename)
            if name in pack_names:
                raise ValueError(f"Duplicate pack entry: {name}")
            pack_names.add(name)
            if not name.startswith("assets/") and name not in {"pack.png", "pack.mcmeta"}:
                raise ValueError(f"Unexpected pack entry: {name}")
            add(name, archive.read(entry), "pack", name)

    aliases = {"copper_ingot": "ingots/copper"}
    aliases.update({f"{metal}_nugget": f"nuggets/{metal}"
                    for metal in ("copper", "silver", "mithril", "adamantium")})
    aliases.update({f"{material}_{kind}": f"shards/{material}"
                    for material, kind in (("flint", "fragment"), ("obsidian", "fragment"),
                                           ("emerald", "shard"), ("diamond", "shard"),
                                           ("quartz", "shard"))})
    for texture in aliases.values():
        source = f"assets/minecraft/textures/items/{texture}.png"
        add(f"assets/mitenewera/textures/items/{texture}.png", pending[source], "alias", source)

    manifest = {
        "schema": 1,
        "feature_id": "G05-01",
        "overlay_order": ["assets", "pack"],
        "sources": {
            "assets": {"name": "assets", "file_count": len(base_files),
                       "tree_sha256": digest(json.dumps(base_files, sort_keys=True,
                                                        separators=(",", ":")).encode())},
            "pack": {"name": args.resource_pack.name, "file_count": len(pack_names),
                     "sha256": digest(args.resource_pack.read_bytes())},
        },
        "item_textures": {name: "mitenewera:" + texture for name, texture in aliases.items()},
        "conflicts": sorted(conflicts, key=lambda entry: entry["path"]),
        "files": dict(sorted(records.items())),
    }
    pending["mitenewera-resource-import.json"] = (
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    # Preflight every destination before writing; never overwrite unrelated project resources.
    for name, data in pending.items():
        target = destination / name
        if target.exists() and (not target.is_file() or target.read_bytes() != data):
            raise ValueError(f"Existing resource differs; review before replacing: {name}")
    for name, data in pending.items():
        target = destination / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
    print(f"Imported {len(records)} resources; {len(conflicts)} pack overrides; "
          f"{len(aliases)} material texture aliases")


if __name__ == "__main__":
    main()
