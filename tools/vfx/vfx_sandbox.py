"""Disk-safe shared Forge QA isolation, quotas and flat world generation."""
import contextlib
import json
import os
import shutil
import stat
import subprocess
import time
from pathlib import Path

MIB = 1024 ** 2
GIB = 1024 ** 3
MARKER = ".aurelia-qa-owned.json"
RUNTIME_DIRS = ("mods", "config", "defaultconfigs", "saves", "logs",
                "local", "resourcepacks", "shaderpacks", "ldlib", ".mixin.out",
                "crash-reports", "kubejs", "screenshots", "tacz", "modernfix")
DEFAULT_FLOOR_GIB = 20
DEFAULT_SCRATCH_MIB = 1536
DEFAULT_CAPTURE_COUNT = 96
DEFAULT_EVIDENCE_MIB = 128

def is_link(p):
    s = p.lstat()
    return stat.S_ISLNK(s.st_mode) or bool(getattr(s, "st_file_attributes", 0) &
                                          getattr(stat, "FILE_ATTRIBUTE_REPARSE_POINT", 1024))

def confined(root, path, *, allow_root=False):
    root = Path(root).absolute()
    p = Path(os.path.abspath(path))
    if p == root and not allow_root:
        raise ValueError("root itself is not a cleanup target")
    if p != root and root not in p.parents:
        raise ValueError(f"path outside allowed root: {p}")
    for anc in (p, *p.parents):
        if anc.exists() and is_link(anc):
            raise ValueError(f"symlink/junction rejected: {anc}")
        if anc == root:
            break
    return p

def scan(root):
    """Size without following reparse points or treating a link as safe."""
    root = Path(root)
    if not root.exists():
        return 0
    if is_link(root):
        raise ValueError(f"reparse point: {root}")
    total = 0
    for parent, dirs, files in os.walk(root, followlinks=False):
        for name in dirs + files:
            p = Path(parent) / name
            if is_link(p):
                raise ValueError(f"reparse point: {p}")
            if p.is_file():
                total += p.stat().st_size
    return total

def budget(root, projected, floor_gib, scratch_mib):
    free = shutil.disk_usage(root).free
    if projected > scratch_mib * MIB:
        raise RuntimeError(f"projected {projected/MIB:.1f} MiB exceeds scratch cap {scratch_mib} MiB")
    if free - projected < floor_gib * GIB:
        raise RuntimeError(f"QA needs {projected/MIB:.1f} MiB, floor {floor_gib} GiB, free {free/GIB:.2f} GiB")
    return free

@contextlib.contextmanager
def client_lock(work):
    """OS advisory lock: released by OS even if launcher exits unexpectedly."""
    work = Path(work)
    work.mkdir(parents=True, exist_ok=True)
    p = confined(work, work / "client.lock")
    with p.open("a+b") as f:
        if not p.stat().st_size:
            f.write(b"1")
            f.flush()
        f.seek(0)
        if os.name == "nt":
            import msvcrt
            try:
                msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
            except OSError as ex:
                raise RuntimeError("another QA client holds the central lock; retry after it exits") from ex
        else:
            import fcntl
            try:
                fcntl.flock(f.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError as ex:
                raise RuntimeError("another QA client holds the central lock") from ex
        try:
            yield
        finally:
            f.seek(0)
            if os.name == "nt":
                msvcrt.locking(f.fileno(), msvcrt.LK_UNLCK, 1)
            else:
                fcntl.flock(f.fileno(), fcntl.LOCK_UN)

def minecraft_clients():
    """Fail closed when we cannot inspect Windows Java processes."""
    if os.name != "nt":
        return []
    cmd = ("Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | "
           "Where-Object { $_.CommandLine -match 'forgeclient|net.minecraft.client.main.Main|--gameDir|--quickPlaySingleplayer' } | "
           "Select-Object ProcessId | ConvertTo-Json -Compress")
    p = subprocess.run(["powershell.exe", "-NoProfile", "-NonInteractive", "-Command", cmd],
                       capture_output=True, text=True, timeout=20, check=True)
    return json.loads(p.stdout or "[]") if p.stdout.strip() else []

def prepare_owned(root, sandbox, out):
    sandbox = confined(root, sandbox)
    out = confined(root, out)
    # Existing outputs may be in the exact sandbox (training wrapper); never remove them.
    if (sandbox / MARKER).exists():
        raise RuntimeError(f"previous QA instance needs inspection; choose a fresh --sandbox: {sandbox}")
    for name in RUNTIME_DIRS + ("options.txt", "usercache.json", "usernamecache.json", "EffekseerNativeForJava.dll", "rhino.local.properties"):
        p = sandbox / name
        if p.exists():
            raise RuntimeError(f"existing runtime state at {p}; choose a fresh --sandbox; nothing deleted")
    if sandbox.exists():
        expected = out.relative_to(sandbox).parts[0] if sandbox in out.parents else None
        if any(x.name != expected or not x.is_dir() for x in sandbox.iterdir()):
            raise RuntimeError(f"nonempty runtime root; choose a fresh --sandbox: {sandbox}")
        if expected is not None and scan(sandbox) != 0:
            raise RuntimeError("runtime contains pre-existing evidence or files")
    sandbox.mkdir(parents=True, exist_ok=True)
    marker = sandbox / MARKER
    marker.write_text(json.dumps({"owner": "aurelia-vfx-launcher-v2", "pid": os.getpid(),
                                  "sandbox": str(sandbox), "out": str(out),
                                  "created": time.time()}, indent=2), encoding="utf-8")
    return sandbox

def clean_owned(root, sandbox, *, stale=False):
    """Clean only runtime files newly owned by this invocation; keep evidence/out."""
    sandbox = confined(root, sandbox)
    marker = sandbox / MARKER
    if not marker.is_file() or is_link(marker):
        raise RuntimeError("missing ownership marker; refuse cleanup")
    meta = json.loads(marker.read_text(encoding="utf-8"))
    if (meta.get("owner") != "aurelia-vfx-launcher-v2" or meta.get("sandbox") != str(sandbox)
            or (not stale and meta.get("pid") != os.getpid())):
        raise RuntimeError("ownership mismatch; refuse cleanup")
    out = Path(meta["out"])
    for name in RUNTIME_DIRS + ("options.txt", "usercache.json", "usernamecache.json",
                                "EffekseerNativeForJava.dll", "rhino.local.properties"):
        p = confined(sandbox, sandbox / name)
        if p == out or p in out.parents:
            continue
        if name == "screenshots" and sandbox == out:
            continue
        if p.is_dir():
            scan(p)  # validate descendants before recursive removal
            shutil.rmtree(p)
        elif p.exists():
            p.unlink()
    marker.unlink()
    try:
        sandbox.rmdir()
    except OSError:
        pass

def make_flat_world(dst, name, seed=20261228):
    """Create a tiny fresh 1.20.1 flat world with no original world or region copies."""
    import nbtlib as n
    from nbtlib import Compound as C, Int, Long, Byte, String, List, Double, Float
    def dim(kind, generator):
        return C({"type": String("minecraft:" + kind), "generator": generator})
    def noise(kind, preset=None):
        biome = (C({"type": String("minecraft:multi_noise"), "preset": String("minecraft:" + preset)})
                 if preset else C({"type": String("minecraft:the_end")}))
        return C({"type": String("minecraft:noise"), "settings": String("minecraft:" + kind),
                  "biome_source": biome})
    # Overworld starts at Y=-64. 144 layers -> ground at Y=79, spawn Y=80.
    layers = List[C]([C({"height": Int(1), "block": String("minecraft:bedrock")}),
                      C({"height": Int(142), "block": String("minecraft:stone")}),
                      C({"height": Int(1), "block": String("minecraft:smooth_stone")})])
    flat = C({"type": String("minecraft:flat"),
              "settings": C({"biome": String("minecraft:plains"), "features": Byte(0),
                             "lakes": Byte(0), "layers": layers,
                             "structure_overrides": List[String]([])})})
    data = C({"DataVersion": Int(3465), "version": Int(19133),
              "Version": C({"Id": Int(3465), "Name": String("1.20.1"),
                            "Series": String("main"), "Snapshot": Byte(0)}),
              "LevelName": String(name), "GameType": Int(0), "hardcore": Byte(0),
              "initialized": Byte(1), "allowCommands": Byte(1), "Difficulty": Byte(2),
              "SpawnX": Int(0), "SpawnY": Int(80), "SpawnZ": Int(0),
              "SpawnAngle": Float(0), "Time": Long(0), "DayTime": Long(6000),
              "LastPlayed": Long(int(time.time()*1000)),
              "confirmedExperimentalSettings": Byte(1), "WasModded": Byte(1),
              "WorldGenSettings": C({"seed": Long(seed), "bonus_chest": Byte(0),
                                     "generate_features": Byte(0),
                                     "dimensions": C({"minecraft:overworld": dim("overworld", flat),
                                                       "minecraft:the_nether": dim("the_nether", noise("nether", "nether")),
                                                       "minecraft:the_end": dim("the_end", noise("end"))})}),
              "DataPacks": C({"Enabled": List[String]([String("vanilla")]),
                              "Disabled": List[String]([])}),
              "GameRules": C({"doMobSpawning": String("false"), "doDaylightCycle": String("false"),
                              "doWeatherCycle": String("false"), "keepInventory": String("true"),
                              "doFireTick": String("false"), "spawnRadius": String("0")})})
    dst.mkdir(parents=True, exist_ok=False)
    n.File({"Data": data}, gzipped=True).save(dst / "level.dat")

def process_exists(pid):
    if not isinstance(pid,int) or pid <= 0:
        return True
    if os.name == "nt":
        result=subprocess.run(["powershell.exe","-NoProfile","-NonInteractive","-Command",
                               f"if (Get-Process -Id {pid} -ErrorAction SilentlyContinue) {{ exit 0 }} else {{ exit 1 }}"],
                              timeout=15)
        if result.returncode not in (0,1):
            raise RuntimeError("could not inspect stale launcher process")
        return result.returncode == 0
    try:
        os.kill(pid,0)
    except ProcessLookupError:
        return False
    except PermissionError:
        return True
    return True

def scavenge(root, runs, *, clients_active=False, now=None):
    """Only default v2 runs bearing authenticated-by-location ownership metadata.
    Never scavenge a process that may still be alive, nor an output directory.
    Caller holds the central cross-process client lock.
    """
    now = time.time() if now is None else now
    runs = confined(root,runs)
    if clients_active or not runs.exists():
        return []
    cleared=[]
    for sandbox in runs.iterdir():
        if not sandbox.is_dir() or not sandbox.name.startswith("qa-") or is_link(sandbox):
            continue
        marker=sandbox/MARKER
        if not marker.is_file() or is_link(marker):
            continue
        try:
            meta=json.loads(marker.read_text("utf8"))
            if (meta.get("owner")!="aurelia-vfx-launcher-v2" or meta.get("sandbox")!=str(sandbox)
                or now-float(meta["created"])<24*60*60 or process_exists(meta["pid"])):
                continue
            out=confined(root,meta["out"])
            if out==sandbox or sandbox in out.parents:
                continue
            clean_owned(root,sandbox,stale=True)
            cleared.append(str(sandbox))
        except (ValueError,RuntimeError,OSError,KeyError,TypeError):
            # Unverifiable directories are left for explicit review, never guessed.
            continue
    return cleared

def assert_template_closed(path):
    """A Java world holding session.lock is never copied."""
    lock = Path(path) / "session.lock"
    if not lock.exists():
        return
    if is_link(lock):
        raise ValueError(f"template lock is reparse point: {lock}")
    with lock.open("r+b") as f:
        if os.name == "nt":
            import msvcrt
            f.seek(0)
            try:
                msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
            except OSError as ex:
                raise RuntimeError(f"template appears open, close the isolated game/server: {path}") from ex
            finally:
                # Failed acquisition must not be unlocked.
                pass
            f.seek(0)
            msvcrt.locking(f.fileno(),msvcrt.LK_UNLCK,1)
        else:
            import fcntl
            try:
                fcntl.flock(f.fileno(),fcntl.LOCK_EX|fcntl.LOCK_NB)
            except OSError as ex:
                raise RuntimeError(f"template appears open: {path}") from ex
            fcntl.flock(f.fileno(),fcntl.LOCK_UN)
