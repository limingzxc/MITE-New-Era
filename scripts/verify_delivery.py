#!/usr/bin/env python3
"""Run bounded, version-bound checks and preserve their logs and fresh reports.

Examples: python scripts/verify_delivery.py unit
          python scripts/verify_delivery.py server-dev --timeout 300
Server modes require an existing eula.txt containing eula=true in their isolated
run directory. This tool never accepts terms or turns a missing report into a pass.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path
from xml.etree import ElementTree


MODES = {
    "unit": (["test", "build"], "build/test-results/test", None),
    "server-dev": (["-PtrialFixtures", "-PhostTests", "runServer"], "build/test-results/host", "TEST-runServer.xml"),
    "survival-server-dev": (["-PhostTests", "runServer"], "build/test-results/host", "TEST-runServer.xml"),
    "server-obf": (["-PtrialFixtures", "-PhostTests", "runObfServer"], "build/test-results/host", "TEST-runObfServer.xml"),
    "survival-server-obf": (["-PhostTests", "runObfServer"], "build/test-results/host", "TEST-runObfServer.xml"),
    "generation-dev": (["-PhostTests", "-PgenerationTests", "runServer"], "build/test-results/host", "TEST-runServer.xml"),
    "generation-obf": (["-PhostTests", "-PgenerationTests", "runObfServer"], "build/test-results/host", "TEST-runObfServer.xml"),
    "client-dev": (["-PtrialFixtures", "-PclientSmoke", "runClient"], "build/test-results/client", "TEST-runClient.xml"),
    "survival-client-dev": (["-PclientSmoke", "runClient"], "build/test-results/client", "TEST-runClient.xml"),
    "client-obf": (["-PtrialFixtures", "-PclientSmoke", "runObfClient"], "build/test-results/client", "TEST-runObfClient.xml"),
    "survival-client-obf": (["-PclientSmoke", "runObfClient"], "build/test-results/client", "TEST-runObfClient.xml"),
    "camp-obf": (["-PcopperCamp", "-PcampSmoke", "runObfClient"], "build/test-results/camp", "TEST-runObfClient.xml"),
    "mixin-failure": (["-PhostTests", "-PhostTestsFailure", "runServer"],
                      "build/test-results/host", "TEST-runServer.xml"),
}
GENERATION_IDS = {"G04-01-overworld-veins", "G04-02-tunnels", "G04-03-cavern"}
HOST_IDS = {"A01-live-startup-probe", "A02-01-item-adapter", "A03-player-state-host", "G04-generator-isolation",
            "B01-02-progression-bridge", "C01-02-vanilla-repair-guard", "C01-03-copper-material-items", "F01-world-clock-host",
            "F04-02-sleep-metabolism", "F04-03-sleep-path", "F05-04-delayed-blocks", "F05-07-farm-replay",
            "A03-02-real-player-clone", "B03-02-nutrition-persistence", "B03-03-nutrition-effects", "B05-02-player-effect-ticks", "B05-04-absorption",
            "B07-foodstats-metabolism-bridge", "C03-02-harvest-host-adapter", "C03-03-mining-costs",
            "A03-03-corrupt-player-state-load", "F08-02-biome-climate", "F03-04-spawn-sampling", "G03-01-ghoul-combat", "F02-08-farm-update", "F02-09-bucket-watering",
            "C02-01-furnace-output-pickup", "C01-04-gravel-material-items",
            "C01-05-gravel-item-metadata", "C04-02-gravel-drops", "C04-03-tall-grass-seeds", "C07-02-copper-wear", "C03-07-copper-instant-mining",
            "C03-08-ore-hardness", "C03-09-layered-hardness", "C07-03-ore-wear",
            "G01-01-materials", "G01-02-material-crafting", "G01-02-gravel-ingot", "D05-05-metal-bypass",
            "B06-02-movement-costs", "B06-03-server-jump-costs", "B06-05-placement-costs",
            "B06-07-rowing-costs",
            "B06-09-movement-energy",
            "B04-02-representative-food", "B04-03-cooked-beef", "B04-05-wheat-seeds", "B04-07-mushroom-stew",
            "C05-01-copper-ore", "C05-01-piston-origin", "C05-02-copper-ore-explosion",
            "D03-01-copper-kiln", "D03-02-batch-kiln", "D04-01-kiln-extraction", "D05-01-copper-bypass", "D05-02-wood-bypass", "D05-03-stick-bypass", "D06-01-trial-crafting", "D06-02-timed-planks", "D06-03-timed-sticks",
            "E02-01-isolated-combat", "E02-02-combat-costs", "E03-03-death-experience", "E04-03-trial-repair",
            "E04-04-copper-repair-adapter",
            "E04-07-copper-repair-claim", "E04-08-anvil-nbt"}


SURVIVAL_IDS = {"A01-live-startup-probe", "A02-01-item-adapter", "A03-player-state-host",
            "B01-02-progression-bridge", "C01-02-vanilla-repair-guard", "C01-03-copper-material-items", "F01-world-clock-host",
            "A03-02-real-player-clone", "B03-02-nutrition-persistence",
            "B07-foodstats-metabolism-bridge", "C03-02-harvest-host-adapter",
            "B06-10-ground-movement",
            "C04-02-gravel-harvest",
            "G03-COW-HIDE",
            "C05-01-ore-provenance",
            "G03-01-sheep-hunt",
            "A00-02-ordinary-world",
            "F06-14-early-deposits",
            "F01-02-rest-and-sleep",
            "E02-01-early-combat",
            "E03-01-respawn-awards",
            "B06-11-survival-labor",
            "F02-02-wheat-cycle",
            "C03-03-timed-harvest",
            "D03-02-survival-furnaces",
            "D06-01-first-pick",
            "D06-03-gather-to-pick",
            "D02-02-live-crafting",
            "A03-03-corrupt-player-state-load", "C02-01-furnace-output-pickup", "C01-04-gravel-material-items",
            "C01-05-gravel-item-metadata", "B06-09-empty-food-movement", "B04-09-ordinary-food-use"}


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def source_version(root: Path) -> dict:
    """Include new source/tests/tooling while excluding generated output and review prose."""
    selected = [root / name for name in (
        "build.gradle.kts", "settings.gradle.kts", "gradle.properties", "dependencies.gradle", "repositories.gradle",
        "gradlew", "gradlew.bat", "启动铜矿营地.cmd",
    )]
    for folder in ("src", "scripts", "gradle", ".github/workflows"):
        selected.extend(path for path in (root / folder).rglob("*")
                        if path.is_file() and "__pycache__" not in path.parts and path.suffix != ".pyc")
    files = {path.relative_to(root).as_posix(): sha256(path) for path in sorted(set(selected)) if path.is_file()}
    digest = hashlib.sha256(json.dumps(files, sort_keys=True, separators=(",", ":")).encode()).hexdigest()
    return {"sha256": digest, "files": files}


def inspect_reports(paths: list[Path], required_ids: set[str] | None = None) -> dict:
    if not paths:
        raise ValueError("No fresh XML reports were produced")
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    ids = set()
    for path in paths:
        tree = ElementTree.parse(path).getroot()
        if tree.tag != "testsuite":
            raise ValueError(f"Expected a testsuite report: {path}")
        cases = tree.findall("testcase")
        counters = {key: int(tree.attrib.get(key, "0")) for key in totals}
        if any(value < 0 for value in counters.values()):
            raise ValueError(f"Negative test report counter: {path}: {counters}")
        count = counters["tests"]
        if count <= 0 or count != len(cases):
            raise ValueError(f"Empty or inconsistent testcase count: {path}")
        if any(counters[key] for key in ("failures", "errors", "skipped")):
            raise ValueError(f"Required tests failed or were skipped: {path}: {counters}")
        for key in totals:
            totals[key] += counters[key]
        if any(case.find(tag) is not None for case in cases for tag in ("failure", "error", "skipped")):
            raise ValueError(f"Failed or skipped testcase: {path}")
        ids.update(case.attrib.get("name", "") for case in cases)
    if required_ids and not required_ids.issubset(ids):
        raise ValueError(f"Required test IDs are absent: {sorted(required_ids - ids)}")
    return totals


def expected_mixin_failure(returncode: int, log: str, reports: list[Path]) -> bool:
    return returncode != 0 and not reports and all(token in log for token in (
        "MixinMinecraftServer_A01RequiredFailureProbe", "mitenewera$missingRequiredTarget", "InvalidInjectionException",
    ))


def stop_process_tree(process: subprocess.Popen) -> dict:
    cleanup = {"tree_kill_succeeded": False, "root_stopped": False}
    try:
        if os.name == "nt":
            killed = subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                                    stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, check=False, timeout=10)
            cleanup["tree_kill_succeeded"] = killed.returncode == 0
        else:
            import signal
            os.killpg(process.pid, signal.SIGKILL)
            cleanup["tree_kill_succeeded"] = True
    except (OSError, subprocess.TimeoutExpired) as error:
        cleanup["tree_kill_error"] = str(error)
    try:
        process.wait(timeout=10)
        cleanup["root_stopped"] = True
    except subprocess.TimeoutExpired:
        try:
            process.kill()
            process.wait(timeout=5)
            cleanup["root_stopped"] = True
        except (OSError, subprocess.TimeoutExpired) as error:
            cleanup["root_kill_error"] = str(error)
    return cleanup


def run(root: Path, mode: str, timeout: int) -> dict:
    tasks, report_dir, single_report = MODES[mode]
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S.%fZ")
    evidence_dir = root / "build/reports/delivery/runs" / f"{stamp}-{mode}"
    evidence_dir.mkdir(parents=True)
    before = source_version(root)
    (evidence_dir / "behavior-version.json").write_text(json.dumps(before, indent=2) + "\n", encoding="utf-8")
    reports_folder = root / report_dir
    # Unlink only reports owned by this mode. A previous successful run cannot satisfy this run.
    previous = [reports_folder / single_report] if single_report else list(reports_folder.glob("*.xml"))
    for path in previous:
        path.unlink(missing_ok=True)
    wrapper = ["cmd.exe", "/d", "/c", "gradlew.bat"] if os.name == "nt" else ["./gradlew"]
    command = wrapper + ["--no-daemon", "--no-configuration-cache", "--console=plain", *tasks]
    started = datetime.now(timezone.utc).isoformat()
    result = {"mode": mode, "command": command, "cwd": str(root), "started_utc": started,
              "behavior_sha256": before["sha256"], "passed": False, "human_review": "not_reviewed"}
    log_file = evidence_dir / "run.log"
    try:
        if mode.startswith(("server-", "survival-server-", "generation-")) or mode == "mixin-failure":
            task = "runObfServer" if mode.endswith("-obf") else "runServer"
            eula = root / f"run/host-tests-{task}/eula.txt"
            if not eula.is_file() or "eula=true" not in eula.read_text(encoding="utf-8").splitlines():
                raise ValueError(f"Minecraft EULA acceptance is absent: {eula}")
        with log_file.open("wb") as log:
            process = subprocess.Popen(command, cwd=root, stdout=log, stderr=subprocess.STDOUT,
                                       start_new_session=os.name != "nt")
            try:
                result["exit_code"] = process.wait(timeout=timeout)
            except subprocess.TimeoutExpired:
                result["termination"] = stop_process_tree(process)
                result["exit_code"] = process.returncode
                raise ValueError(f"Check exceeded {timeout} seconds; see termination status")
        reports = ([reports_folder / single_report] if single_report else sorted(reports_folder.glob("*.xml")))
        reports = [path for path in reports if path.is_file()]
        if mode == "mixin-failure":
            if not expected_mixin_failure(result["exit_code"], log_file.read_text(encoding="utf-8", errors="replace"), reports):
                raise ValueError("Expected required-injection failure was not observed, or a normal report was produced")
        else:
            if result["exit_code"] != 0:
                raise ValueError(f"Gradle failed with exit {result['exit_code']}; see {log_file}")
            required = HOST_IDS if mode.startswith("server-") else {"A01-client-startup"} if mode.startswith(("client-", "survival-client-")) else None
            if mode.startswith("survival-server-"):
                required = SURVIVAL_IDS
            if mode == "camp-obf":
                required = {"C06-01-camp-roundtrip", "C06-02-camp-sticks"}
            if mode.startswith("generation-"):
                required = GENERATION_IDS
            result["tests"] = inspect_reports(reports, required)
        result["passed"] = True
    except (OSError, ValueError, ElementTree.ParseError) as error:
        result["error"] = str(error)
    finally:
        # Preserve even malformed/failing XML and partial reports left by a timeout.
        reports = [reports_folder / single_report] if single_report else sorted(reports_folder.glob("*.xml"))
        result["reports"] = []
        for path in reports:
            if path.is_file():
                destination = evidence_dir / path.name
                destination.write_bytes(path.read_bytes())
                result["reports"].append({"path": destination.relative_to(root).as_posix(), "sha256": sha256(destination)})
        after = source_version(root)
        result["source_unchanged"] = before == after
        if not result["source_unchanged"]:
            result["passed"] = False
            result["source_error"] = "Source/tooling changed during the check; rerun after changes stop"
        result["finished_utc"] = datetime.now(timezone.utc).isoformat()
        result["jar_snapshot_scope"] = "Available build files; may include older builds. This list does not prove runtime loading."
        result["jars"] = []
        for path in sorted((root / "build/libs").glob("*.jar")):
            destination = evidence_dir / "artifacts" / path.name
            destination.parent.mkdir(exist_ok=True)
            destination.write_bytes(path.read_bytes())
            result["jars"].append({"source": path.relative_to(root).as_posix(),
                                   "path": destination.relative_to(root).as_posix(), "sha256": sha256(destination)})
        if log_file.exists():
            result["log_sha256"] = sha256(log_file)
        result["evidence_directory"] = evidence_dir.relative_to(root).as_posix()
        (evidence_dir / "result.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
        manifest_file = root / "build/reports/delivery/run-manifest.json"
        manifest = json.loads(manifest_file.read_text(encoding="utf-8")) if manifest_file.exists() else {"runs": []}
        manifest["runs"].append(result)
        manifest_file.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=MODES)
    parser.add_argument("--timeout", type=int, default=600)
    args = parser.parse_args()
    if args.timeout < 1:
        parser.error("timeout must be positive")
    result = run(Path(__file__).resolve().parents[1], args.mode, args.timeout)
    print(json.dumps(result, indent=2))
    return 0 if result["passed"] else 1


if __name__ == "__main__":
    sys.exit(main())
