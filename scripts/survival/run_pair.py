"""Run two ordinary clients against a fresh local server and compare per-round save evidence."""

import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import time

from check_pair import check
from launch import ROOT, SOURCE, checked, directory
from save_report import inspect_world


def start(role, run, actions):
    child = subprocess.Popen([sys.executable, "-B", str(SOURCE / "launch.py"), role, run, *actions],
                             cwd=ROOT, stdout=subprocess.PIPE, text=True,
                             creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    line = child.stdout.readline().strip()
    if not line:
        raise RuntimeError(f"{role} launch failed ({child.wait()})")
    stage = checked(Path(line))
    print(role, stage.name, flush=True)
    return child, stage


def stop(pair):
    child, stage = pair
    if child.poll() is None:
        checked(stage / "stop").touch()
    if child.wait(timeout=120):
        raise RuntimeError(f"Unclean exit in {stage}")


def run_pair(run):
    if not run.isascii() or not run.isalnum() or len(run) > 20:
        raise ValueError("Use a short ASCII alphanumeric id")
    root = checked(ROOT / "build/survival" / run)
    world = checked(ROOT / "run/host-tests-runServer" / ("survival-" + run))
    if root.exists() or world.exists():
        raise ValueError("Start a new pair in an unused run")
    directory(root)
    server = start("server", run, [])
    process, folder = server
    rounds = []
    try:
        deadline = time.monotonic() + 180
        while process.poll() is None and time.monotonic() < deadline:
            log = folder / "console.log"
            if log.exists() and "Done (" in log.read_text(encoding="utf8", errors="replace"):
                break
            time.sleep(1)
        else:
            raise RuntimeError("Dedicated server did not become ready")
        for number in (1, 2):
            clients = []
            try:
                for role in ("a", "b"):
                    actions = ["wait 110", "info", "shot together"]
                    if number == 1:
                        actions += ["inventory", "shot guide", "close"]
                        if role == "a":
                            actions += ["harvest tallgrass 260", "collect 5 65", "harvest leaves 145", "collect 5 55"]
                        else:
                            actions += ["harvest grass 300", "collect 5 75"]
                    actions += ["info", "shot inventory-state", "wait 160", "info", "quit"]
                    clients.append(start(role, run, actions))
                for client, stage in clients:
                    if client.wait(timeout=200):
                        raise RuntimeError("Client failed " + str(stage))
            finally:
                for client in clients:
                    stop(client)
            rounds.append([stage.name for _, stage in clients])
            # Wait for both disconnects so that the next round reads the new player files.
            for attempt in range(30):
                text = (folder / "console.log").read_text(encoding="utf8", errors="replace")
                if all(text.count(name + " lost connection") >= number for name in ["EarlyOak", "EarlyBirch"]):
                    break
                time.sleep(1)
            data = inspect_world(world, False)
            (folder / f"after-{number}.json").write_text(json.dumps(data, indent=2), encoding="utf8")
            (root / "sessions.json").write_text(json.dumps(rounds), encoding="utf8")
    finally:
        stop(server)
    summary = check(root, folder.name, rounds, 1)
    (root / "double-client-report.json").write_text(json.dumps(summary, indent=2), encoding="utf8")
    print(f"Verified two rounds of two clients on {summary['sha256']}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_id")
    run_pair(parser.parse_args().run_id)
