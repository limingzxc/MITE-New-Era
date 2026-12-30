#!/usr/bin/env python3
"""Run two local Forge clients against an isolated obfuscated server, including a full restart.

Build the current jar, stage UniMixins with server-obf and prepare assets with client-obf.
Run gradlew --offline --no-configuration-cache -I scripts/pair_runtime.gradle pairRuntime
then python scripts/run_pair.py --timeout 240. Requires an existing test EULA acceptance.
Use --scenario cold-water for two wet players, one in a freezing biome, with one reconnect.
Use --scenario food-use for a cancelled meal, a second attempt and reconnect.
Use --scenario rowing-sync for forward, idle and reverse boat input, dismount and reconnect.
Use --scenario placement-sync for stone placement, zero-energy correction and reconnect.
Use --scenario stew-use for interrupted intake, single bowl return and reconnect.
Use --scenario seed-use for planting, interrupted and completed wheat seed intake, and reconnect.
Use --scenario copper-sync for copper mining, late completion, tool wear and a reconnect.
Use --scenario mining-sync to check a real digging start, cancellation, fee snapshots and a reconnect.
Use --scenario poison-sync to check a single poisoned player through a reconnect.
Use --scenario jump-sync for a separate one-round survival jump and reconnect check.
Use --scenario energy-sync for sprinting, depletion, direct requests, reconnect and recovery.
Use --scenario a02-durability for live high-damage chest clicks and S32 confirmations.
Use --scenario trial-grid for independent orders, forced close, mid-order disconnect, handoff and restart.
Use --scenario ghoul for rendering, AI melee, reconnect during slowness and a full restart.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import socket
import subprocess
import time
import uuid
from datetime import datetime, timezone
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZIP_DEFLATED, ZipFile

from verify_delivery import inspect_reports, sha256, source_version


ROLES = ("server", "A", "B")
CASES = {
    1: {"E06-01-login", "E06-01-kiln", "E06-01-reconnect", "E06-01-nether", "E06-01-respawn",
        "E03-03-drop", "B01-03-high", "E04-03-repair", "A03-01-snapshot-generation",
        "A03-01-queued-disconnect", "A03-01-retry-stop"},
    2: {"E06-01-restart", "E03-03-recover"},
}
SCENARIOS = {
    "ghoul": {1: {"G03-01-ghoul-pair"}, 2: {"G03-01-ghoul-restart"}},
    "default": CASES,
    "cold-water": {1: {"B07-03-pair-cold-water"}},
    "food-use": {1: {"B04-04-pair-food-use"}},
    "rowing-sync": {1: {"B06-08-pair-rowing-sync"}},
    "placement-sync": {1: {"B06-06-pair-placement-sync"}},
    "stew-use": {1: {"B04-08-pair-stew-use"}},
    "seed-use": {1: {"B04-06-pair-seed-use"}},
    "copper-sync": {1: {"C03-06-pair-copper-sync"}},
    "mining-sync": {1: {"C03-04-pair-mining-sync"}},
    "poison-sync": {1: {"B05-03-pair-poison-sync"}},
    "jump-sync": {1: {"B06-03-pair-jump-sync"}},
    "energy-sync": {1: {"B06-09-pair-energy-sync"}},
    "a02-durability": {
        1: {"A02-01-pair-transaction"},
        2: {"A02-01-pair-persistence-pickup"},
    },
    "trial-grid": {
        1: {"D06-01-pair-private-grids", "D06-01-pair-isolated-progress", "D06-01-pair-completion",
            "D06-02-pair-wood", "D06-03-pair-sticks", "D05-02-pair-logs", "D05-03-pair-planks",
            "D02-02-pair-forced-close", "D02-03-pair-disconnect", "D02-04-pair-handoff"},
        2: {"D06-01-pair-restart", "D06-02-pair-saved", "D06-03-pair-saved"},
    },
}


def write_json(path: Path, data: dict) -> None:
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def offline_id(name: str) -> uuid.UUID:
    return uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:" + name).encode()).digest(), version=3)


def prepare(root: Path, pair: Path, config: dict, port: int) -> dict:
    eula = root / "run/host-tests-runObfServer/eula.txt"
    if not eula.is_file() or not any(line == "eula=true" for line in eula.read_text(encoding="utf-8").splitlines()):
        raise ValueError(f"Missing existing test EULA acceptance in {eula}")
    jar = root / "build/libs" / config["jar"]
    mixins = list((root / "run/obfuscated/mods").glob("unimixins-*.jar"))
    if len(mixins) != 1 or not jar.is_file():
        raise ValueError("Need the current obfuscated jar and exactly one staged UniMixins jar")
    sources = {path: sha256(path) for path in (jar, mixins[0])}
    deployed = {}
    for role in ROLES:
        mods = pair / role / "mods"
        mods.mkdir(parents=True)
        for source, digest in sources.items():
            target = mods / source.name
            shutil.copyfile(source, target)
            deployed[target.relative_to(pair).as_posix()] = sha256(target)
            if deployed[target.relative_to(pair).as_posix()] != digest:
                raise ValueError(f"Deployment mismatch at {target}")
        if role != "server":
            (pair / role / "options.txt").write_text(
                "renderDistance:4\nmaxFps:45\nenableVsync:false\npauseOnLostFocus:false\nsoundCategory_master:0.0\n",
                encoding="ascii")
    shutil.copyfile(eula, pair / "server/eula.txt")
    (pair / "server/server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nmax-players=2\n"
        "level-name=pair-world\nlevel-type=FLAT\ngenerate-structures=false\nview-distance=4\n"
        "spawn-animals=false\nspawn-monsters=false\nspawn-npcs=false\nspawn-protection=0\n", encoding="ascii")
    return {"sources": {str(path): digest for path, digest in sources.items()}, "deployed": deployed}


def command(root: Path, pair: Path, config: dict, port: int, role: str, scenario: str = "default") -> list[str]:
    server = role == "server"
    task = config["runObfServer" if server else "runObfClient"]
    for name in [task["java"], *task["classpath"]]:
        if not Path(name).is_file():
            raise ValueError(f"Missing Forge runtime file {name}")
    props = {**task["properties"], "file.encoding": "UTF-8", "mitenewera.enableHostTests": "true",
             "mitenewera.enableProgressionBridge": "true",
             "mitenewera.trialFixtures": "true", "mitenewera.pairScenario": scenario,
             "mitenewera.enableFoodStatsBridge": "true" if scenario in (
                 "jump-sync", "energy-sync", "cold-water", "poison-sync", "copper-sync", "mining-sync",
                 "food-use", "seed-use", "stew-use", "placement-sync", "rowing-sync") else "false",
             "mitenewera.pairTest": role, "mitenewera.pairDir": str(pair), "mitenewera.pairPort": str(port)}
    if scenario == "ghoul":
        props["mitenewera.ghoulRole"] = props.pop("mitenewera.pairTest")
    args = ["nogui"]
    if not server:
        natives = root / "run/natives/lwjgl2"
        cached = Path(config["natives"])
        props["java.library.path"] = str(natives)
        if os.name == "nt" and not str(natives).isascii() and (cached / "OpenAL64.dll").is_file():
            props["org.lwjgl.librarypath"] = str(cached)
        name = "MNE" + role
        args = ["--tweakClass", "cpw.mods.fml.common.launcher.FMLTweaker", "--version", "1.7.10",
                "--gameDir", str(pair / role), "--assetsDir", config["assets"], "--assetIndex", "1.7.10",
                "--username", name, "--uuid", offline_id(name).hex, "--accessToken", "0",
                "--userProperties", "{}", "--width", "680", "--height", "420"]
    return [task["java"], "-Xms256m", "-Xmx1024m", *(f"-D{k}={v}" for k, v in props.items()),
            "-cp", os.pathsep.join(task["classpath"]), task["main"], *args]


def check_round(pair: Path, number: int, scenario: str = "default") -> dict:
    if not (pair / f"round{number}.ok").is_file() or any(pair.glob("*.fail")):
        raise ValueError(f"Round {number} did not complete successfully")
    expected = SCENARIOS[scenario][number]
    counts = inspect_reports([pair / f"pair{number}.xml"], expected)
    if counts["tests"] != len(expected):
        raise ValueError(f"Unexpected or duplicate tests for round {number}")
    return counts


def play(pair: Path, commands: dict, number: int, timeout: int, record: dict, scenario: str = "default") -> None:
    if (pair / f"round{number}.ok").exists() or (pair / f"pair{number}.xml").exists():
        raise ValueError("Refusing stale completion marker or report")
    deadline = time.monotonic() + timeout
    processes = {}

    def start(role: str) -> None:
        with (pair / f"{number}-{role}.log").open("xb") as log:
            processes[role] = subprocess.Popen(commands[role], cwd=pair / role, stdin=subprocess.DEVNULL,
                                                stdout=log, stderr=subprocess.STDOUT,
                                                creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        print(f"Round {number}: {role} pid={processes[role].pid}", flush=True)

    try:
        start("server")
        while time.monotonic() < deadline:
            failure = next(pair.glob("*.fail"), None)
            if failure:
                raise ValueError(f"Fixture failure in {failure}")
            codes = {role: process.poll() for role, process in processes.items()}
            if any(code not in (None, 0) for code in codes.values()):
                raise ValueError(f"Unexpected process exit: {codes}")
            if all(code == 0 for code in codes.values()):
                if len(codes) != len(ROLES):
                    raise ValueError("Server exited before clients started")
                record["tests"] = check_round(pair, number, scenario)
                return
            if len(codes) == 1 and b"Done (" in (pair / f"{number}-server.log").read_bytes():
                start("A")
            elif len(codes) == 2:
                # Stagger client startup; both players must still complete the scenario together.
                log = (pair / f"{number}-server.log").read_bytes()
                if b"MNEA[/127.0.0.1:" in log and b"] logged in with entity id " in log:
                    start("B")
            time.sleep(0.25)
        raise ValueError(f"Round {number} exceeded {timeout}s")
    finally:
        for process in processes.values():
            if process.poll() is None:
                process.kill()
        record["exit_codes"] = {role: process.wait(timeout=15) for role, process in processes.items()}


def save_failure_logs(pair: Path, record: dict) -> None:
    """A04-06. Keep FML diagnostics for the failed round only, including partial launches."""
    for role in record.get("exit_codes", {}):
        side = "server" if role == "server" else "client"
        log = pair / role / "logs" / f"fml-{side}-latest.log"
        try:
            if log.is_file():
                shutil.copyfile(log, pair / f"{record['number']}-{role}-fml.log")
        except OSError as error:
            record.setdefault("log_errors", {})[role] = str(error)


def snapshot(pair: Path, number: int) -> None:
    world = pair / "server/pair-world"
    with ZipFile(pair / f"round{number}.zip", "x", compression=ZIP_DEFLATED) as saved:
        for path in [world / "level.dat", world / "region/r.0.0.mca",
                     *(world / "playerdata" / f"{offline_id('MNE' + role)}.dat"
                                          for role in ("A", "B")), pair / "server/server.properties"]:
            saved.write(path, path.relative_to(pair))
        for role in ROLES:
            for path in (pair / role / "logs").glob("*.log"):
                saved.write(path, path.relative_to(pair))


def run(root: Path, timeout: int, scenario: str = "default", requested_port: int | None = None) -> dict:
    rounds = SCENARIOS[scenario]
    mode = "pair-obf" if scenario == "default" else f"pair-{scenario}-obf"
    now = datetime.now(timezone.utc)
    stamp = now.strftime("%Y%m%dT%H%M%S.%fZ")
    pair = root / "build/pair" / stamp
    evidence = root / "build/reports/delivery/runs" / f"{stamp}-{mode}"
    pair.mkdir(parents=True)
    evidence.mkdir(parents=True)
    print(f"Work directory: {pair}", flush=True)
    before = source_version(root)
    write_json(evidence / "behavior-version.json", before)
    result = {"mode": mode, "scenario": scenario, "started_utc": now.isoformat(), "behavior_sha256": before["sha256"],
              "cwd": str(pair), "evidence_directory": evidence.relative_to(root).as_posix(),
              "passed": False, "human_review": "not_reviewed", "rounds": []}
    try:
        if requested_port is not None and not 1 <= requested_port <= 65535:
            raise ValueError("Pair port must be in 1..65535")
        with socket.socket() as listener:
            listener.bind(("127.0.0.1", requested_port or 0))
            port = listener.getsockname()[1]
        config = json.loads((pair.parent / "runtime.json").read_text(encoding="utf-8"))
        result["deployment"] = prepare(root, pair, config, port)
        commands = {role: command(root, pair, config, port, role, scenario) for role in ROLES}
        write_json(pair / "commands.json", commands)
        for number in rounds:
            record = {"number": number}
            result["rounds"].append(record)
            play(pair, commands, number, timeout, record, scenario)
            snapshot(pair, number)
            for name, digest in result["deployment"]["deployed"].items():
                if sha256(pair / name) != digest:
                    raise ValueError(f"Deployment changed during round {number}: {name}")
        result["tests"] = inspect_reports([pair / f"pair{number}.xml" for number in rounds])
        result["passed"] = True
    except (OSError, ValueError, ElementTree.ParseError, subprocess.TimeoutExpired) as error:
        result["error"] = str(error)
        if result["rounds"]:
            save_failure_logs(pair, result["rounds"][-1])
    finally:
        result["source_unchanged"] = source_version(root) == before
        if not result["source_unchanged"]:
            result["passed"] = False
            result["source_error"] = "Source/tooling changed during the check"
        result["finished_utc"] = datetime.now(timezone.utc).isoformat()
        result["files"] = {}
        for path in pair.iterdir():
            if path.is_file():
                dest = evidence / path.name
                shutil.copyfile(path, dest)
                result["files"][path.name] = sha256(dest)
        write_json(evidence / "result.json", result)
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--scenario", choices=SCENARIOS, default="default")
    parser.add_argument("--timeout", type=int, default=240, help="seconds per round")
    parser.add_argument("--port", type=int, help="fixed loopback port for this isolated pair run")
    args = parser.parse_args()
    if args.timeout < 1:
        parser.error("timeout must be positive")
    outcome = run(Path(__file__).resolve().parents[1], args.timeout, args.scenario, args.port)
    print(json.dumps(outcome, indent=2))
    raise SystemExit(0 if outcome["passed"] else 1)
