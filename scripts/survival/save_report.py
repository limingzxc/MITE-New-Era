"""Read-only evidence from isolated, locally produced Forge level and player saves."""

import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path
import struct
import uuid

from launch import ROOT, checked


class Reader:
    """NBT reader for the local save tags used by 1.7.10. Does not serialize to the game."""

    def __init__(self, data):
        self.stream = io.BytesIO(data)

    def take(self, n):
        if n < 0 or n > 64 * 1024 * 1024:
            raise ValueError("Invalid byte count")
        data = self.stream.read(n)
        if len(data) != n:
            raise ValueError("Truncated NBT")
        return data

    def number(self, fmt):
        return struct.unpack(">" + fmt, self.take(struct.calcsize(">" + fmt)))[0]

    def string(self):
        return self.take(self.number("H")).decode("utf-8", errors="replace")

    def value(self, kind, depth=0):
        if depth >= 128:
            raise ValueError("Excessive nesting")
        if 1 <= kind <= 6:
            return self.number("bhiqfd"[kind - 1])
        if kind == 7:
            return self.take(self.number("i"))
        if kind == 8:
            return self.string()
        if kind == 9:
            elem, n = self.number("B"), self.number("i")
            if not 0 <= n <= 2000000:
                raise ValueError("Invalid list length")
            return [self.value(elem, depth + 1) for _ in range(n)]
        if kind == 10:
            result = {}
            while True:
                tag = self.number("B")
                if not tag:
                    return result
                name = self.string()
                if name in result:
                    raise ValueError("Duplicate NBT key")
                result[name] = self.value(tag, depth + 1)
        if kind == 11:
            return self.take(4 * self.number("i"))
        raise ValueError("Unknown NBT type " + str(kind))

    def root(self):
        if self.number("B") != 10:
            raise ValueError("Expected compound")
        self.string()
        result = self.value(10)
        if self.stream.read(1):
            raise ValueError("Trailing data")
        return result


def read_file(path):
    data = checked(path).read_bytes()
    with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
        unpacked = stream.read(64 * 1024 * 1024 + 1)
    if len(unpacked) > 64 * 1024 * 1024:
        raise ValueError("Unexpected save size")
    return hashlib.sha256(data).hexdigest(), Reader(unpacked).root()


def offline_id(user):
    # Java UUID.nameUUIDFromBytes("OfflinePlayer:" + name), for the local loopback server only.
    return str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:" + user).encode()).digest(), version=3))


def inspect_player(data, registry):
    state = data["mitenewera.player_state"]
    inventory = []
    for stack in data["Inventory"]:
        identity = registry.get(stack["id"], str(stack["id"]))
        inventory.append(dict(slot=stack["Slot"], item=identity, count=stack["Count"], damage=stack["Damage"],
                              tag=stack.get("tag", {})))
    return dict(pos=data["Pos"], hp=data["HealF"] if "HealF" in data else data["Health"],
                xp=state["rawXp"], satiation=state["satiation"], nutrition=state["nutrition"],
                state=state, inventory=inventory, game_type=data["playerGameType"])


def inspect_world(folder, solo):
    summary, level = read_file(folder / "level.dat")
    data = level["Data"]
    registry = {}
    for item in level["FML"]["ItemData"]:
        key = item["K"]
        if key and ord(key[0]) < 3:
            key = key[1:]
        registry[item["V"]] = key
    world = {key: data.get(key) for key in ["RandomSeed", "generatorName", "GameType", "MapFeatures",
                                          "allowCommands", "Time", "DayTime", "SpawnX", "SpawnY", "SpawnZ"]}
    players = {}
    if solo:
        players["EarlySolo"] = inspect_player(data["Player"], registry)
    else:
        for username in ["EarlyOak", "EarlyBirch"]:
            player = folder / "playerdata" / (offline_id(username) + ".dat")
            digest, tag = read_file(player)
            players[username] = dict(sha256=digest, **inspect_player(tag, registry))
    return dict(level_sha256=summary, world=world, players=players)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("role", choices=["solo", "server"])
    parser.add_argument("run_id")
    args = parser.parse_args()
    if not args.run_id.isalnum() or not args.run_id.isascii() or len(args.run_id) > 20:
        parser.error("Use a short ASCII alphanumeric run identifier")
    single = args.role == "solo"
    base = ROOT / "run"
    root = base / f"survival-{args.run_id}-solo" / "saves" / "Route" if single else (
        base / "host-tests-runServer" / f"survival-{args.run_id}")
    print(json.dumps(inspect_world(root, single), indent=2, ensure_ascii=True))
