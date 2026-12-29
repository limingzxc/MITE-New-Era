"""Run isolated Forge development clients with an external input driver, never a gameplay switch.

Prepare the classpath with gradlew --no-configuration-cache -I scripts/survival/export.gradle
runClient runServer. The server uses the existing local EULA in the disposable dev-server directory.
Keep Gradle's host checks stopped while that server owns its properties file.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import sys
import time
import uuid


ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(__file__).resolve().parent
PORT = 25586
JDK = Path(os.environ.get("SURVIVAL_JDK8", ROOT / "build/tooling/jdks/jdk8u514-b01")) / "bin"
EXT = ".exe" if os.name == "nt" else ""


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def checked(path):
    """Only use physical local paths, including when the run root already exists."""
    for entry in [*reversed(path.parents), path]:
        if entry.exists() or entry.is_symlink():
            if entry.is_symlink() or getattr(entry.lstat(), "st_file_attributes", 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT:
                raise RuntimeError(f"Refusing redirected {entry}")
    if path.resolve() != path:
        raise RuntimeError(f"Not a physical path {path}")
    return path


def directory(path):
    path = checked(path)
    path.mkdir(parents=True, exist_ok=True)
    return path


def compile_driver(cp, stage):
    classes = directory(stage / "classes")
    files = [str(p) for p in sorted(SOURCE.glob("*.java"))]
    subprocess.run([str(JDK / ("javac" + EXT)), "-proc:none", "-encoding", "UTF-8", "-cp", cp,
                    "-d", str(classes), *files], check=True)
    output = stage / "route-input.jar"
    subprocess.run([str(JDK / ("jar" + EXT)), "cf", str(output), "-C", str(classes), "."], check=True)
    return output


def launch(role, run_id, actions):
    server = role == "server"
    task = "runServer" if server else "runClient"
    cp_info = json.loads((ROOT / "build" / ("early-launch-" + task + ".json")).read_text(encoding="utf-8"))
    stamp = time.strftime("%Y%m%d-%H%M%S") + "-" + str(os.getpid())
    stage = directory(ROOT / "build" / "survival" / run_id / role / stamp)
    game = directory(ROOT / "run" / ("host-tests-runServer" if server else f"survival-{run_id}-{role}"))
    # Acquire ownership before touching the client's options, input log, mods or server files.
    lock = checked(game / "survival-owner.lock")
    with lock.open("x") as marker:
        marker.write(stamp)
    try:
        return run_locked(role, run_id, actions, server, cp_info, task, stamp, stage, game)
    finally:
        lock.unlink()


def run_locked(role, run_id, actions, server, cp_info, task, stamp, stage, game):
    for root, children, files in os.walk(game):
        for entry in [*children, *files]:
            checked(Path(root) / entry)
    mods = directory(game / "mods")
    if any(p.name != "route-input.jar" or server for p in mods.iterdir()):
        raise RuntimeError("This isolated directory must have no unrelated mods")
    classpath = cp_info["cp"].split(os.pathsep)
    jar, = [Path(c) for c in classpath if Path(c).name.startswith("mitenewera-") and c.endswith("-dev.jar")]
    artifact = stage / jar.name
    shutil.copyfile(jar, artifact)
    cp = os.pathsep.join(str(artifact) if Path(c) == jar else c for c in classpath)
    args = [str(JDK / ("java" + EXT)), "-Xms256m", "-Xmx1280m", "-Dfile.encoding=UTF-8",
            "-Dfml.ignoreInvalidMinecraftCertificates=true", "-Djava.library.path=" + str(ROOT / "run/natives/lwjgl2"),
            "-cp", cp, cp_info["main"]]
    evidence = {"role": role, "run": run_id, "game": str(game), "build": jar.name, "sha256": digest(artifact),
                "session": stamp, "task": task, "driver": None, "main": cp_info["main"]}
    properties = game / "server.properties"
    if server:
        if "eula=true" not in (game / "eula.txt").read_text().splitlines():
            raise RuntimeError("Existing server has no accepted EULA")
        args += ["nogui"]
        original = properties.read_bytes()
        (stage / "server.properties.before").write_bytes(original)
        content = (f"server-ip=127.0.0.1\nserver-port={PORT}\nonline-mode=false\nlevel-name=survival-{run_id}\n"
                   "level-type=DEFAULT\ngenerate-structures=true\nspawn-animals=true\nspawn-monsters=true\n"
                   "spawn-npcs=true\ngamemode=0\nmax-players=2\nview-distance=6\nsnooper-enabled=false\n"
                   "enable-command-block=false\nenable-rcon=false\nenable-query=false\n")
    else:
        driver = compile_driver(cp, stage)
        shutil.copyfile(driver, mods / driver.name)
        evidence["driver"] = digest(driver)
        evidence["driver_source"] = {p.name: digest(p) for p in sorted(SOURCE.glob("*.java"))}
        name = {"solo": "EarlySolo", "a": "EarlyOak", "b": "EarlyBirch"}[role]
        args += ["--gameDir", str(game), "--username", name, "--uuid", str(uuid.uuid3(uuid.NAMESPACE_DNS, name))]
        (game / "route.txt").write_text("\n".join([role, str(PORT), str(stage)]) + "\n", encoding="utf8")
        (game / "actions.txt").write_text("\n".join(actions) + "\n", encoding="utf8")
        (game / "options.txt").write_text(
            "renderDistance:5\nmaxFps:35\nlang:zh_CN\npauseOnLostFocus:false\nclouds:false\n"
            "enableVsync:false\nviewBobbing:false\nfancyGraphics:false\nsnooperEnabled:false\n"
            "soundCategory_master:0.0\nsoundCategory_music:0.0\nguiScale:2\noverrideWidth:854\noverrideHeight:480\n",
            encoding="utf8")
    (stage / "launch.json").write_text(json.dumps(evidence, indent=2), encoding="utf8")
    print(stage, flush=True)
    try:
        if server:
            properties.write_text(content, encoding="ascii")
        with (stage / "console.log").open("wb") as out:
            child = subprocess.Popen(args, cwd=game, stdin=subprocess.PIPE, stdout=out, stderr=subprocess.STDOUT,
                                     creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            (stage / "pid.txt").write_text(str(child.pid))
            try:
                if server:
                    while child.poll() is None:
                        if (stage / "stop").exists():
                            child.stdin.write(b"stop\n")
                            child.stdin.flush()
                            break
                        time.sleep(1)
                code = child.wait()
            except BaseException:
                if child.poll() is None:
                    if server:
                        child.stdin.write(b"stop\n")
                        child.stdin.flush()
                    else:
                        (stage / "stop").touch()
                    child.wait()
                raise
        (stage / "exit.txt").write_text(str(code))
        if role == "solo" and code == 0 and (stage / "events.log").exists():
            from save_report import inspect_world
            if " DISCONNECT " in (stage / "events.log").read_text(encoding="utf8"):
                data = inspect_world(game / "saves" / "Route", True)
                (stage / "after.json").write_text(json.dumps(data, indent=2), encoding="utf8")
        return code
    finally:
        if server:
            try:
                (stage / "server.properties").write_bytes(properties.read_bytes())
            finally:
                properties.write_bytes(original)
        else:
            shutil.copyfile(checked(game / "actions.txt"), stage / "actions.txt")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("role", choices=["solo", "server", "a", "b"])
    parser.add_argument("run_id")
    parser.add_argument("actions", nargs="*")
    opt = parser.parse_args()
    if not opt.run_id.isalnum() or not opt.run_id.isascii() or len(opt.run_id) > 20:
        parser.error("Use a short ASCII alphanumeric run identifier")
    sys.exit(launch(opt.role, opt.run_id, opt.actions))
