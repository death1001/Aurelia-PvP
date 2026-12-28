#!/usr/bin/env python3
"""Launch an isolated Minecraft 1.20.1 Forge 47.4.10 client to visually verify VFX in-game.

Uses the instance's existing 1.20.1-Forge_47.4.10.json, libraries, natives, and assets,
boots into an isolated sandbox under tools/vfx/.work/vfx_client/ with minimal mods and
no shaders, and runs --quickPlaySingleplayer so automated showcase capture works cleanly.
"""

import argparse
import json
import os
import shutil
import subprocess
import sys
import time
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import vfx_sandbox as safety

ROOT = Path(__file__).resolve().parents[2]
MC_ROOT = ROOT.parents[1]  # .minecraft
VERSION_NAME = ROOT.name   # 1.20.1-Forge_47.4.10
VERSION_JSON = ROOT / f"{VERSION_NAME}.json"
VERSION_JAR = ROOT / f"{VERSION_NAME}.jar"
NATIVES_DIR = ROOT / f"{VERSION_NAME}-natives"
LIBS_DIR = MC_ROOT / "libraries"
ASSETS_DIR = MC_ROOT / "assets"
JAVA17 = Path(r"D:\我的世界\Java\java17\bin\java.exe")

MINIMAL_MOD_PREFIXES = (
    "aaa_particles-",
    "architectury-",
    "geckolib-",
    "classskills-",
    "puffish_skills-",
    "puffish_attributes-",
    "ftb-library-",
    "ftb-teams-",
    "cloth-config-",
    "epic-fight-",
    "photon-",
    "ldlib-",
    "kotlinforforge-",
    "embeddium-",
    "oculus-",
    "ImmediatelyFast-",
    "particle_core-",
    "entityculling-",
    "fzzy_config-",
)


def os_rule_matches(rules) -> bool:
    if not rules:
        return True
    allowed = False
    for rule in rules:
        action = rule.get("action", "allow")
        os_req = rule.get("os")
        feat_req = rule.get("features")
        if feat_req:
            continue
        match = True
        if os_req:
            if os_req.get("name") and os_req["name"] != "windows":
                match = False
            if os_req.get("arch") and os_req["arch"] == "x86":
                match = False
        if match:
            allowed = (action == "allow")
    return allowed


def maven_to_path(name: str) -> Path:
    parts = name.split(":")
    group, artifact, version = parts[0], parts[1], parts[2]
    classifier = f"-{parts[3]}" if len(parts) > 3 else ""
    ext = "jar"
    if "@" in version:
        version, ext = version.split("@", 1)
    if "@" in classifier:
        classifier, ext = classifier.split("@", 1)
    return LIBS_DIR / Path(*group.split(".")) / artifact / version / f"{artifact}-{version}{classifier}.{ext}"


def build_classpath(meta: dict) -> str:
    entries = []
    seen = set()
    for lib in meta.get("libraries", []):
        if not os_rule_matches(lib.get("rules")):
            continue
        downloads = lib.get("downloads", {})
        art = downloads.get("artifact")
        if art and art.get("path"):
            p = LIBS_DIR / art["path"]
        else:
            p = maven_to_path(lib["name"])
        if p.exists():
            s = str(p.resolve())
            if s not in seen:
                seen.add(s)
                entries.append(s)
    vjar = str(VERSION_JAR.resolve())
    if vjar not in seen and VERSION_JAR.exists():
        entries.append(vjar)
    return os.pathsep.join(entries)


def subst(token: str, mapping: dict[str, str]) -> str:
    for k, v in mapping.items():
        token = token.replace("${" + k + "}", v)
    return token


def detect_instance_graphics_mode() -> str:
    opts_path = ROOT / "options.txt"
    if opts_path.exists():
        for line in opts_path.read_text(encoding="utf-8", errors="ignore").splitlines():
            if line.startswith("graphicsMode:"):
                return line.split(":", 1)[1].strip() or "1"
    return "1"


def detect_instance_lang() -> str:
    opts_path = ROOT / "options.txt"
    if opts_path.exists():
        for line in opts_path.read_text(encoding="utf-8", errors="ignore").splitlines():
            if line.startswith("lang:"):
                return line.split(":", 1)[1].strip() or "zh_cn"
    return "en_us"


ACTIVE = None

def staging(path):
    p = safety.confined(ROOT, path)
    rel = p.relative_to(ROOT)
    parts = rel.parts
    if len(parts) >= 4 and parts[:3] == ("tools", "vfx", ".work"):
        return p
    if len(parts) >= 4 and parts[:2] == ("gpt_gemini工作区", "模组开发") and (parts[3] in ("qa", "run", "build")):
        return p
    raise ValueError(f"QA sandbox/output must be inside tools/vfx/.work or a module qa/run/build folder: {p}")


def selected_mods(args, mod_jar, extras):
    matches = {}
    for f in (ROOT / "mods").glob("*.jar"):
        if not getattr(args, "full_pack", False) and not any(f.name.startswith(p) for p in MINIMAL_MOD_PREFIXES):
            continue
        if any(f.name.lower().startswith(p.lower()) for p in getattr(args, "replace_prefix", [])):
            continue
        if not getattr(args, "full_pack", False) and "distanthorizons" in f.name.lower().replace("-", ""):
            continue
        matches[f.name.casefold()] = f
    for f in [*(extras or []), mod_jar]:
        f = Path(f).resolve(strict=True)
        if not f.is_file() or f.suffix.lower() != ".jar":
            raise ValueError(f"missing or invalid QA JAR: {f}")
        if not getattr(args, "full_pack", False) and "distanthorizons" in f.name.lower().replace("-", ""):
            raise ValueError("Distant Horizons is excluded in lightweight QA")
        matches[f.name.casefold()] = f
    return list(matches.values())


def template_path(args):
    value = getattr(args, "world_template", None)
    if not value:
        return None
    p = safety.confined(ROOT, Path(value).absolute())
    if not (p / "level.dat").is_file():
        raise ValueError(f"template requires level.dat: {p}")
    if ROOT / "saves" in p.parents and not getattr(args, "full_map", False):
        raise ValueError("formal-map copies require --full-map --reason; use the lightweight default instead")
    if not getattr(args, "reason", "").strip():
        raise ValueError("custom isolated test template requires --reason")
    safety.scan(p)
    safety.assert_template_closed(p)
    return p


def prepare_sandbox(sandbox: Path, mod_jar: Path, world_name: str, graphics_mode: str | None = None, extra_mods: list[Path] | None = None):
    # Called only after ownership and disk preflight by run_once.
    args = ACTIVE
    if args is None or not (sandbox / safety.MARKER).is_file():
        raise RuntimeError("prepare_sandbox must be called through central run_once")
    mods_dir = sandbox / "mods"
    mods_dir.mkdir(exist_ok=False)
    copied = []
    for f in selected_mods(args, mod_jar, extra_mods):
        shutil.copy2(f, mods_dir / f.name)
        copied.append(f.name)
    print(f"[INFO] {'FULL PACK' if getattr(args,'full_pack',False) else 'LIGHTWEIGHT'} sandbox mods ({len(copied)}): {', '.join(sorted(copied))}")

    cfg_dir = sandbox / "config"
    cfg_dir.mkdir(exist_ok=False)
    for fn in ("oculus.properties", "embeddium-options.json", "immediatelyfast.json", "aaa_particles-client.toml",
               "entityculling.json", "particle_core_config.toml", "particle_core_disabled_optimizations_v2.json",
               "epicfight-client.toml", "classskills-client.toml", "embeddium-mixins.properties"):
        src = ROOT / "config" / fn
        if src.is_file():
            shutil.copy2(src, cfg_dir / fn)
    prop = cfg_dir / "oculus.properties"
    lines = [x for x in (prop.read_text("utf8") if prop.exists() else "").splitlines()
             if not x.startswith(("enableShaders=", "shaderPack="))]
    prop.write_text("\n".join(lines + ["enableShaders=false"]) + "\n", encoding="utf8")
    gmode = graphics_mode if graphics_mode is not None else "1"
    lang = detect_instance_lang()
    render = getattr(args, "render_distance", 4)
    simulation = 5
    opts = sandbox / "options.txt"
    opts.write_text("\n".join([
        "version:3465", "fullscreen:false", "pauseOnLostFocus:false",
        f"renderDistance:{render}", f"simulationDistance:{simulation}",
        f"graphicsMode:{gmode}", f"lang:{lang}", "guiScale:2", "gamma:0.5", "fov:0.0",
        "particles:0", "soundCategory_master:0.0", "narrator:0", "tutorialStep:none",
        "skipMultiplayerWarning:true", "onboardAccessibility:false", "maxFps:120",
    ]) + "\n", encoding="utf-8")
    if mod_jar.name.startswith(("crescentbow-", "malga-")):
        source = (ROOT / "options.txt").read_text(encoding="utf-8").splitlines()
        for key in ("lang", "guiScale", "gamma", "fov", "particles"):
            value = next((line for line in source if line.startswith(key + ":")), None)
            if value:
                lines = [line for line in opts.read_text().splitlines() if not line.startswith(key + ":")]
                opts.write_text("\n".join(lines + [value]) + "\n", encoding="utf-8")

    saves_dir = sandbox / "saves" / world_name
    src_world = template_path(args)
    if src_world:
        shutil.copytree(src_world, saves_dir, ignore=shutil.ignore_patterns(
            "DistantHorizons*", "session.lock", "playerdata", "level.dat_old", "stats", "advancements"))
        print(f"[INFO] Explicit custom template copied: {src_world}; reason: {args.reason}")
    else:
        safety.make_flat_world(saves_dir, world_name)
        print("[INFO] New deterministic flat QA world, seed=20261228, Y=80; zero formal-world copies")
    print(f"[INFO] graphicsMode={gmode}, renderDistance={render}, simulationDistance={simulation}")


def pngs(out):
    return sorted((p for p in out.rglob("*.png") if p.is_file()), key=lambda p: (p.stat().st_mtime_ns, str(p)))


def cap_captures(out, count_limit, bytes_limit):
    """Only fresh-run PNGs inside evidence folder may be discarded on overshoot."""
    retained=[]; dropped=[]; size=0
    for path in pngs(out):
        length=path.stat().st_size
        if len(retained)>=count_limit or size+length>bytes_limit:
            safety.confined(out,path).unlink()
            dropped.append(str(path.relative_to(out)))
        else:
            retained.append(path); size+=length
    return retained, dropped, size


def normalize_args(args):
    defaults = {"full_pack": False, "full_map": False, "world_template": None, "reason": "",
                "replace_prefix": [], "floor_gib": safety.DEFAULT_FLOOR_GIB,
                "scratch_mib": safety.DEFAULT_SCRATCH_MIB, "max_screenshots": safety.DEFAULT_CAPTURE_COUNT,
                "evidence_mib": safety.DEFAULT_EVIDENCE_MIB, "render_distance": 4,
                "sequence": False, "projected_extra_mib": 0, "keep_sandbox_saves": False}
    for k,v in defaults.items():
        if not hasattr(args,k):
            setattr(args,k,v)
    if args.keep_sandbox_saves:
        print("[WARN] --keep-sandbox-saves is retired; disposable runtime will be cleaned. Preserve evidence only.")
    if args.full_pack or args.full_map or args.sequence or args.projected_extra_mib:
        if not args.reason.strip():
            raise ValueError("full-pack/full-map/sequence/additional-copy mode needs --reason")
    if not args.sequence and args.max_screenshots > 192:
        raise ValueError("more than 192 captures needs --sequence --reason")
    if not (1 <= args.max_screenshots <= 1500 and 8 <= args.evidence_mib <= 768
            and 10 <= args.floor_gib <= 100 and 256 <= args.scratch_mib <= 8192
            and 2 <= args.render_distance <= 12 and 0 <= args.projected_extra_mib <= 4096):
        raise ValueError("unsafe QA budget or distance; see --help")
    if not args.world or args.world in (".","..") or not all(c.isalnum() or c in "_-" for c in args.world):
        raise ValueError("world name must be a short safe component")
    if len(args.world) > 64:
        raise ValueError("world name too long")
    for flag in args.extra_jvm:
        if any(x in flag.lower() for x in ("-javaagent", "-agentlib", "-xbootclasspath", "taotie.vfx.capture",
                                          "game_directory", "-duser.dir")):
            raise ValueError("unsafe JVM override")
    return args


def run_once(args, out_dir: Path, graphics_mode: str | None) -> int:
    global ACTIVE
    args = normalize_args(args)
    out_dir = staging(Path(out_dir).absolute())
    sandbox = staging(Path(args.sandbox).absolute()) if args.sandbox else ROOT / "tools/vfx/.work/vfx_client_v2/runs" / ("qa-" + uuid.uuid4().hex)
    if out_dir != sandbox and sandbox in out_dir.parents:
        if out_dir.relative_to(sandbox).parts[0] in safety.RUNTIME_DIRS:
            raise ValueError("capture output may not live inside disposable runtime subdir")
    if out_dir.exists():
        safety.scan(out_dir)
    if out_dir.exists() and any(out_dir.iterdir()):
        raise RuntimeError(f"evidence output is not fresh: {out_dir}; choose a new --out")
    # Projected size includes explicit template, dependencies, generated world reserve, evidence and wrapper additions.
    mods = selected_mods(args, args.mod_jar.resolve(), args.extra_mod)
    template = template_path(args)
    projected = sum(f.stat().st_size for f in mods) + (safety.scan(template) if template else 0)
    projected += (192 + args.evidence_mib + args.projected_extra_mib) * safety.MIB
    lock_dir = safety.confined(ROOT, ROOT / "tools/vfx/.work/vfx_client_v2")
    out_dir.mkdir(parents=True, exist_ok=True)
    rc = 1
    status = "failed"
    proc = None
    free_before = safety.budget(ROOT, projected, args.floor_gib, args.scratch_mib)
    with safety.client_lock(lock_dir):
        if safety.minecraft_clients():
            raise RuntimeError("Minecraft client already running; do not close or interfere with another agent/user")
        safety.budget(ROOT, projected, args.floor_gib, args.scratch_mib)
        for old in safety.scavenge(ROOT, lock_dir / "runs"):
            print("[INFO] Recovered stale owned test runtime: " + old)
        safety.prepare_owned(ROOT, sandbox, out_dir)
        ACTIVE = args
        try:
            prepare_sandbox(sandbox, args.mod_jar.resolve(), args.world, graphics_mode, args.extra_mod)
            # Legacy wrappers can append files during prepare; recheck before starting Java.
            runtime = safety.scan(sandbox)
            safety.budget(ROOT, runtime + args.evidence_mib*safety.MIB, args.floor_gib, args.scratch_mib)
            if not args.full_pack:
                installed = [p.name for p in (sandbox/"mods").glob("*.jar")]
                if len(installed) > 45 or any("distanthorizons" in x.lower().replace("-", "") for x in installed):
                    raise RuntimeError("lightweight wrapper added full pack/heavy mods; migrate to explicit --full-pack --reason")
            meta = json.loads(VERSION_JSON.read_text(encoding="utf-8"))
            mapping = {
                "natives_directory": str(NATIVES_DIR.resolve()), "launcher_name": "AureliaVfxRunner",
                "launcher_version": "2.0", "classpath": build_classpath(meta),
                "version_name": VERSION_NAME, "library_directory": str(LIBS_DIR.resolve()),
                "classpath_separator": os.pathsep, "auth_player_name": "VfxTester", "game_directory": str(sandbox),
                "assets_root": str(ASSETS_DIR.resolve()), "assets_index_name": meta.get("assetIndex", {}).get("id","5"),
                "auth_uuid": "00000000-0000-3000-8000-000000000001", "auth_access_token":"0",
                "clientid":"0", "auth_xuid":"0", "user_type":"legacy", "version_type":"release",
                "resolution_width":str(args.width), "resolution_height":str(args.height),
                "quickPlaySingleplayer":args.world,
            }
            cmd = [str(JAVA17), "-Xms1G","-Xmx4G","-XX:+UseG1GC","-Dfile.encoding=UTF-8",
                   f"-Dtaotie.vfx.capture={out_dir}"] + args.extra_jvm
            for item in meta.get("arguments",{}).get("jvm",[]):
                if isinstance(item,str):
                    cmd.append(subst(item,mapping))
                elif isinstance(item,dict) and os_rule_matches(item.get("rules")):
                    val=item["value"]
                    cmd.extend(subst(x,mapping) for x in (val if isinstance(val,list) else [val]))
            cmd.append(meta["mainClass"])
            for item in meta.get("arguments",{}).get("game",[]):
                if isinstance(item,str):
                    cmd.append(subst(item,mapping))
            cmd += ["--width",str(args.width),"--height",str(args.height),"--quickPlaySingleplayer",args.world]
            log_path = out_dir/"client_launch.log"
            print(f"[INFO] Launching isolated client: {sandbox}; timeout={args.timeout}s; evidence={out_dir}",flush=True)
            started = time.monotonic()
            with log_path.open("w",encoding="utf8",errors="replace") as lf:
                proc = subprocess.Popen(cmd,cwd=str(sandbox),stdout=lf,stderr=subprocess.STDOUT)
                while proc.poll() is None:
                    if time.monotonic()-started >= args.timeout:
                        status="timeout"; rc=124; break
                    shots=pngs(out_dir)
                    shot_bytes=sum(p.stat().st_size for p in shots)
                    if (len(shots)>args.max_screenshots or shot_bytes>args.evidence_mib*safety.MIB
                        or safety.scan(sandbox) + (0 if out_dir == sandbox or sandbox in out_dir.parents else safety.scan(out_dir)) > args.scratch_mib*safety.MIB
                        or shutil.disk_usage(ROOT).free < args.floor_gib*safety.GIB):
                        status="budget-exceeded"; rc=125; break
                    time.sleep(1)
                else:
                    rc=proc.returncode
                    status="exited"
            if proc.poll() is None:
                proc.kill()
                proc.wait()
                print(f"[ERROR] Client stopped: {status}; only the launcher-owned JVM was terminated",flush=True)
            shots=pngs(out_dir)
            # Enforce cap even if a rapid burst finishes between monitor polls.
            retained,dropped,size=cap_captures(out_dir,args.max_screenshots,args.evidence_mib*safety.MIB)
            if safety.scan(sandbox)+(0 if out_dir == sandbox or sandbox in out_dir.parents else safety.scan(out_dir))>args.scratch_mib*safety.MIB:
                status="budget-exceeded";rc=125
            if dropped:
                status="budget-exceeded"; rc=125
                (out_dir/"capture_budget_dropped.json").write_text(json.dumps(dropped,indent=2),encoding="utf8")
            print(f"[INFO] Client rc={rc}; retained {len(retained)} PNGs, {size/safety.MIB:.2f} MiB")
            # Preserve existing callers expecting an automatic screenshot-driven exit; no screenshot is not evidence.
            return rc if rc else (0 if retained else 1)
        finally:
            ACTIVE=None
            if proc is not None and proc.poll() is None:
                proc.kill()
                proc.wait()
            cleanup_error=None
            peak=0
            try:
                peak=safety.scan(sandbox)
                safety.clean_owned(ROOT,sandbox)
            except (OSError,RuntimeError,ValueError) as ex:
                cleanup_error=str(ex)
                status="cleanup-refused"
            free_after=shutil.disk_usage(ROOT).free
            report={"status":status,"client_rc":rc,"mode":"full-pack" if args.full_pack else "lightweight",
                    "world_template":str(template) if template else "generated-flat-seed-20261228",
                    "reason":args.reason,"free_before_bytes":free_before,"free_after_bytes":free_after,
                    "removed_runtime_approx_bytes":peak,"retained_output_bytes":safety.scan(out_dir),
                    "retained_screenshots":len(pngs(out_dir)),
                    "scratch_cap_mib":args.scratch_mib,"free_floor_gib":args.floor_gib,
                    "evidence_cap_mib":args.evidence_mib,"capture_cap":args.max_screenshots,
                    "sandbox":str(sandbox),"ownership_marker_removed":not (sandbox/safety.MARKER).exists(),"cleanup_error":cleanup_error}
            (out_dir/"disk_postflight.json").write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding="utf8")
            print("[QA DISK] "+json.dumps(report,ensure_ascii=False),flush=True)
            if cleanup_error:
                raise RuntimeError("Safe cleanup refused: "+cleanup_error)


def main() -> int:
    parser = argparse.ArgumentParser(description="Disk-safe isolated Forge visual QA; shared immutable assets/libraries and one owned disposable client.")
    parser.add_argument("--mod-jar",type=Path,required=True)
    parser.add_argument("--out",type=Path,required=True)
    parser.add_argument("--sandbox",type=Path,default=None,help="Fresh private QA sandbox; default automatically allocated")
    parser.add_argument("--world",default="vfx_stage")
    parser.add_argument("--world-template",type=Path,help="Explicit isolated test world template; requires reason")
    parser.add_argument("--full-map",action="store_true",help="Allow selected copy from formal saves only with reason")
    parser.add_argument("--full-pack",action="store_true",help="Explicit full mod compatibility test only")
    parser.add_argument("--replace-prefix",action="append",default=[],help="Exclude old installed release when injecting QA replacement")
    parser.add_argument("--reason",default="")
    parser.add_argument("--width",type=int,default=1280)
    parser.add_argument("--height",type=int,default=720)
    parser.add_argument("--timeout",type=int,default=150)
    parser.add_argument("--graphics-mode",default=None)
    parser.add_argument("--dual-graphics",action="store_true")
    parser.add_argument("--extra-jvm",action="append",default=[])
    parser.add_argument("--extra-mod",type=Path,action="append",default=[])
    parser.add_argument("--keep-sandbox-saves",action="store_true",help="Deprecated; ignored for disk safety")
    parser.add_argument("--floor-gib",type=int,default=safety.DEFAULT_FLOOR_GIB)
    parser.add_argument("--scratch-mib",type=int,default=safety.DEFAULT_SCRATCH_MIB)
    parser.add_argument("--max-screenshots",type=int,default=safety.DEFAULT_CAPTURE_COUNT)
    parser.add_argument("--evidence-mib",type=int,default=safety.DEFAULT_EVIDENCE_MIB)
    parser.add_argument("--sequence",action="store_true",help="Explicit bounded frame-sequence QA; requires reason")
    parser.add_argument("--render-distance",type=int,default=4)
    parser.add_argument("--projected-extra-mib",type=int,default=0,help="Budget additional files created by a custom prepare hook")
    args=parser.parse_args()
    try:
        if args.dual_graphics:
            for mode,sub in (("1","g1_fancy"),("2","g2_fabulous")):
                if args.sandbox:
                    original=args.sandbox
                    args.sandbox=original/sub
                rc=run_once(args,args.out/sub,mode)
                if args.sandbox:
                    args.sandbox=original
                if rc:
                    return rc
            return 0
        return run_once(args,args.out,args.graphics_mode)
    except (RuntimeError,ValueError,OSError) as ex:
        print(f"[QA REFUSED] {ex}",file=sys.stderr)
        return 2

if __name__ == "__main__":
    sys.exit(main())
