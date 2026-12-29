"""Cross-check real localhost clients against read-only player saves for every selected round."""

import argparse
import json
import re
from pathlib import Path

from launch import checked, digest


PLAYERS = {"a": "EarlyOak", "b": "EarlyBirch"}
STATE = re.compile(r" hp=([\d.]+) xp=(-?\d+) S=(-?\d+) N=(\d+) inv=(.*?) cursor=- hot=\d+ screen=world players=(\d+)$")
STACK = re.compile(r"(\d+)=([a-z0-9_]+):(\d+)x(\d+)(?:/(\d+)#([0-4]))?")
TOOLS = {"flint_hatchet": 400, "flint_shovel": 400, "flint_axe": 1200, "flint_knife": 400,
         "copper_hoe": 3200, "copper_pickaxe": 4800}


def stack_state(key, damage, count, grade=None, maximum=None):
    require(count > 0 and damage >= 0, "Bad stack values")
    if key not in TOOLS:
        require(grade is None and maximum is None, "Unexpected graded stack")
        return [key, damage, count]
    require(count == 1 and type(grade) is int and 0 <= grade <= (4 if key.startswith("copper_") else 3),
            "Missing or invalid tool quality")
    capacity = TOOLS[key] * (2, 3, 4, 6, 8)[grade] // 4
    require(damage < capacity and (maximum is None or capacity == maximum), "Tool capacity mismatch")
    return [key, damage, count, grade, capacity]


def require(test, why):
    if not test:
        raise ValueError(why)


def state(line):
    match = STATE.search(line)
    require(match, "Missing authoritative client state or occupied cursor: " + line)
    hp, xp, satiation, nutrition, stacks, players = match.groups()
    inventory = {}
    for encoded in stacks.split():
        item = STACK.fullmatch(encoded)
        require(item, "Unknown stack " + encoded)
        slot, identity, damage, count, maximum, grade = item.groups()
        require(slot not in inventory and int(slot) < 36, "Invalid client inventory")
        inventory[slot] = stack_state(identity, int(damage), int(count), None if grade is None else int(grade),
                                      None if maximum is None else int(maximum))
    return dict(hp=float(hp), xp=int(xp), satiation=int(satiation), nutrition=int(nutrition),
                inventory=inventory), int(players)


def saved(data):
    inventory = {}
    for item in data["inventory"]:
        slot = str(item["slot"])
        require(slot not in inventory and 0 <= item["slot"] < 36 and item["count"] > 0, "Unexpected slot")
        domain, key = item["item"].split(":")
        tag = item["tag"]
        if key in TOOLS:
            require(domain == "mitenewera" and item["damage"] == 0 and
                    set(tag) <= {"MNERealDamage", "MNEQuality"}, "Unexpected tool data or aux")
            inventory[slot] = stack_state(key, tag.get("MNERealDamage", 0), item["count"], tag.get("MNEQuality"))
        else:
            require(domain in ("minecraft", "mitenewera") and not tag, "Unexpected tag or domain")
            inventory[slot] = stack_state(key, item["damage"], item["count"])
    require(data["game_type"] == 0, "Not survival")
    return dict(hp=data["hp"], xp=data["xp"], satiation=data["satiation"], nutrition=data["nutrition"],
                inventory=inventory)


def metadata(folder, role):
    manifest = json.loads(checked(folder / "launch.json").read_text())
    require(manifest["role"] == role and manifest["session"] == folder.name, "Wrong session")
    require(checked(folder / "exit.txt").read_text() == "0", "Missing clean exit " + str(folder))
    artifact = manifest["build"]
    require(Path(artifact).name == artifact and digest(checked(folder / artifact)) == manifest["sha256"],
            "Artifact differs from launch")
    if role == "server":
        require(manifest["driver"] is None, "Server had a client driver")
    else:
        require(manifest["driver"] == digest(checked(folder / "route-input.jar")), "Driver changed")
        require(manifest["driver_source"] and all(re.fullmatch(r"[a-f0-9]{64}", sha)
                                                  for sha in manifest["driver_source"].values()), "No source hash")
    return manifest


def client_round(folder, role, server, previous, current):
    manifest = metadata(folder, role)
    require(manifest["sha256"] == server["sha256"] and manifest["run"] == server["run"], "Mismatched build or run")
    lines = checked(folder / "events.log").read_text(encoding="utf8").splitlines()
    require(not any(re.search(r" (ERROR|FAIL|DIED) |Exception|AssertionError", line) for line in lines),
            "Input failed " + str(folder))
    name = "EarlySolo" if role == "solo" else PLAYERS[role]
    ready, = [line for line in lines if " READY " + name + " difficulty=HARD " in line]
    last, = [line for line in lines if " DISCONNECT " in line]
    first, _ = state(ready)
    final, _ = state(last)
    expected = 1 if role == "solo" else 2
    observed = [line for line in lines if " OBSERVE " in line and line.endswith(f" players={expected}")
                and " cursor=- " in line and " screen=world " in line]
    require(observed, "No shared online observation")
    require(first == previous, f"{name} rejoin mismatch: {first} != {previous}")
    require(final == current, f"{name} save mismatch: {final} != {current}")
    images = [line.split()[3] for line in lines if " IMAGE " in line]
    require(images and all(re.fullmatch(r"[0-9]+-[a-zA-Z0-9-]+\.png", name) and
                           checked(folder / "screenshots" / name).read_bytes().startswith(b"\x89PNG\r\n\x1a\n")
                           for name in images), "Missing images")
    return dict(session=folder.name, first=first, last=final, from_tick=int(ready.split()[1]),
                to_tick=int(last.split()[1]), observed=[int(line.split()[1]) for line in observed],
                driver_source=manifest["driver_source"], images=images)


def check_solo(root, sessions):
    require(len(sessions) >= 2 and len(set(sessions)) == len(sessions), "Need distinct solo rounds")
    previous = dict(hp=6, xp=0, satiation=6, nutrition=6, inventory={})
    result = dict(rounds=[])
    for i, session in enumerate(sessions):
        require(re.fullmatch(r"[0-9]{8}-[0-9]{6}-[0-9]+", session), "Invalid session")
        folder = checked(root / "solo" / session)
        launch = metadata(folder, "solo")
        require(launch["run"] == result.setdefault("run", launch["run"]) and
                launch["sha256"] == result.setdefault("sha256", launch["sha256"]) and
                launch["driver_source"] == result.setdefault("driver_source", launch["driver_source"]),
                "Changed solo run, build, or driver")
        file = checked(folder / "after.json")
        data = json.loads(file.read_text(encoding="utf-8-sig"))
        world = data["world"]
        require(world["generatorName"] == "default" and world["GameType"] == 0 and world["MapFeatures"] == 1
                and world["allowCommands"] == 0, "Expected ordinary survival")
        seed = result.setdefault("seed", world["RandomSeed"])
        require(world["RandomSeed"] == seed, "World changed")
        events = checked(folder / "events.log").read_text(encoding="utf8").splitlines()
        marker = f" CREATE random DEFAULT survival structures=true commands=false bonus=false seed={seed}" if not i else " REOPEN Route"
        require(sum(line.endswith(marker) for line in events) == 1, "Missing create/reopen")
        current = saved(data["players"]["EarlySolo"])
        record = client_round(folder, "solo", launch, previous, current)
        require(record["from_tick"] < record["to_tick"] and (not i or
                record["from_tick"] >= result["rounds"][-1]["to_tick"]), "Out of order session")
        result["rounds"].append(dict(checkpoint=digest(file), **record))
        previous = current
    require(any(row["last"]["inventory"] for row in result["rounds"][:-1]), "No items to reload")
    return result


def check(root, server_id, rounds, start):
    require(len(rounds) >= 2, "Need at least two rounds to prove a rejoin")
    identifiers = [server_id, *[entry for pair in rounds for entry in pair]]
    require(len(set(identifiers)) == len(identifiers), "Repeated session")
    for part in identifiers:
        require(re.fullmatch(r"[0-9]{8}-[0-9]{6}-[0-9]+", part), "Invalid session")
    folder = checked(root / "server" / server_id)
    server = metadata(folder, "server")
    previous = {role: dict(hp=6, xp=0, satiation=6, nutrition=6, inventory={}) for role in PLAYERS}
    result = dict(run=server["run"], sha256=server["sha256"], server=server_id, rounds=[])
    sources = set()
    for i, pair in enumerate(rounds, start):
        file = checked(folder / f"after-{i}.json")
        data = json.loads(file.read_text(encoding="utf-8-sig"))
        world = data["world"]
        require(world["generatorName"] == "default" and world["GameType"] == 0 and world["MapFeatures"] == 1
                and world["allowCommands"] == 0, "Expected ordinary random survival save")
        require(world["RandomSeed"] == result.setdefault("seed", world["RandomSeed"]), "Changed worlds")
        clients = {}
        for (role, name), session in zip(PLAYERS.items(), pair):
            current = saved(data["players"][name])
            record = client_round(checked(root / role / session), role, server, previous[role], current)
            previous[role] = current
            clients[role] = record
            sources.add(json.dumps(record["driver_source"], sort_keys=True))
        lo = max(client["from_tick"] for client in clients.values())
        hi = min(client["to_tick"] for client in clients.values())
        require(lo < hi and all(any(lo <= t <= hi for t in c["observed"]) for c in clients.values()),
                "No shared online observation")
        require(not result["rounds"] or lo > result["rounds"][-1]["overlap"][1], "Out of order sessions")
        result["rounds"].append(dict(checkpoint=digest(file), overlap=[lo, hi], clients=clients))
    require(len(sources) == 1, "Driver source changed in the selected rounds")
    require(any(row["clients"]["a"]["last"]["inventory"] != row["clients"]["b"]["last"]["inventory"]
                for row in result["rounds"][:-1]), "Need distinguishable inventories before rejoin")
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("server", nargs="?")
    parser.add_argument("--round", action="append", nargs=2, metavar=("A", "B"))
    parser.add_argument("--solo", nargs="+")
    parser.add_argument("--start", type=int, default=1)
    args = parser.parse_args()
    if args.solo and not (args.server or args.round):
        summary = check_solo(args.root.absolute(), args.solo)
    elif args.server and args.round and not args.solo:
        summary = check(args.root.absolute(), args.server, args.round, args.start)
    else:
        parser.error("Use --solo SESSION ... or SERVER --round A B ...")
    print(json.dumps(summary, indent=2))
