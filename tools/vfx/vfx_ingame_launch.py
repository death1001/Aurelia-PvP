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
from pathlib import Path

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


def prepare_sandbox(sandbox: Path, mod_jar: Path, world_name: str, graphics_mode: str | None = None, extra_mods: list[Path] | None = None):
    sandbox.mkdir(parents=True, exist_ok=True)
    mods_dir = sandbox / "mods"
    if mods_dir.exists():
        shutil.rmtree(mods_dir)
    mods_dir.mkdir(parents=True, exist_ok=True)

    src_mods = ROOT / "mods"
    copied = []
    for f in src_mods.glob("*.jar"):
        if any(f.name.startswith(pref) for pref in MINIMAL_MOD_PREFIXES):
            shutil.copy2(f, mods_dir / f.name)
            copied.append(f.name)
    for extra in (extra_mods or []):
        extra_path = extra.resolve()
        if extra_path.is_file():
            shutil.copy2(extra_path, mods_dir / extra_path.name)
            copied.append(extra_path.name)
    shutil.copy2(mod_jar, mods_dir / mod_jar.name)
    copied.append(mod_jar.name)
    print(f"[INFO] Sandbox mods ({len(copied)}): {', '.join(sorted(copied))}")

    # Copy real instance rendering configs (shaders remain disabled per no-shader baseline)
    cfg_dir = sandbox / "config"
    cfg_dir.mkdir(parents=True, exist_ok=True)
    for fn in ("oculus.properties", "embeddium-options.json", "immediatelyfast.json", "aaa_particles-client.toml"):
        src_cfg = ROOT / "config" / fn
        if src_cfg.exists():
            shutil.copy2(src_cfg, cfg_dir / fn)

    gmode = graphics_mode if graphics_mode is not None else detect_instance_graphics_mode()
    lang = detect_instance_lang()
    print(f"[INFO] Sandbox graphicsMode={gmode}, lang={lang} (matching real instance options.txt)")

    # Clean options.txt: no pause on focus loss, no fullscreen, muted audio, match real graphicsMode & lang
    opts = sandbox / "options.txt"
    opts.write_text(
        "\n".join([
            "version:3465",
            "fullscreen:false",
            "pauseOnLostFocus:false",
            "renderDistance:8",
            "simulationDistance:6",
            f"graphicsMode:{gmode}",
            f"lang:{lang}",
            "guiScale:2",
            "gamma:0.5",
            "fov:0.0",
            "particles:0",
            "soundCategory_master:0.0",
            "narrator:0",
            "tutorialStep:none",
            "skipMultiplayerWarning:true",
            "onboardAccessibility:false",
        ]) + "\n",
        encoding="utf-8",
    )

    if mod_jar.name.startswith("crescentbow-"):
        for key in ("lang", "guiScale", "gamma", "fov", "particles", "renderDistance", "simulationDistance"):
            source = (ROOT / "options.txt").read_text(encoding="utf-8").splitlines()
            value = next((line for line in source if line.startswith(key + ":")), None)
            if value:
                lines = [line for line in opts.read_text().splitlines() if not line.startswith(key + ":")]
                opts.write_text("\n".join(lines + [value]) + "\n", encoding="utf-8")
        for name in ("entityculling.json", "particle_core_config.toml", "particle_core_disabled_optimizations_v2.json",
                     "epicfight-client.toml", "classskills-client.toml", "embeddium-mixins.properties"):
            if (ROOT / "config" / name).is_file():
                shutil.copy2(ROOT / "config" / name, cfg_dir / name)

    # Copy clean test world into sandbox saves/<world_name>
    saves_dir = sandbox / "saves" / world_name
    if saves_dir.exists():
        shutil.rmtree(saves_dir)
    src_world = ROOT / "saves" / "test"
    if not src_world.is_dir():
        raise SystemExit(f"Missing template save world: {src_world}")
    shutil.copytree(src_world, saves_dir)
    print(f"[INFO] Prepared fresh test world -> {saves_dir}")


def cleanup_sandbox_world(sandbox: Path, world_name: str):
    saves_dir = sandbox / "saves" / world_name
    if saves_dir.exists():
        shutil.rmtree(saves_dir, ignore_errors=True)
        print(f"[INFO] Cleaned temporary sandbox world -> {saves_dir}")
    saves_root = sandbox / "saves"
    if saves_root.is_dir():
        try:
            next(saves_root.iterdir())
        except StopIteration:
            saves_root.rmdir()
    mods_dir = sandbox / "mods"
    if mods_dir.exists():
        shutil.rmtree(mods_dir, ignore_errors=True)
        print(f"[INFO] Cleaned temporary sandbox mods -> {mods_dir}")


def run_once(args, out_dir: Path, graphics_mode: str | None) -> int:
    out_dir.mkdir(parents=True, exist_ok=True)
    sandbox = args.sandbox.resolve()
    prepare_sandbox(sandbox, args.mod_jar.resolve(), args.world, graphics_mode, args.extra_mod)

    try:
        meta = json.loads(VERSION_JSON.read_text(encoding="utf-8"))
        cp = build_classpath(meta)

        mapping = {
            "natives_directory": str(NATIVES_DIR.resolve()),
            "launcher_name": "AureliaVfxRunner",
            "launcher_version": "1.0",
            "classpath": cp,
            "version_name": VERSION_NAME,
            "library_directory": str(LIBS_DIR.resolve()),
            "classpath_separator": os.pathsep,
            "auth_player_name": "VfxTester",
            "game_directory": str(sandbox),
            "assets_root": str(ASSETS_DIR.resolve()),
            "assets_index_name": meta.get("assetIndex", {}).get("id", "5"),
            "auth_uuid": "00000000-0000-3000-8000-000000000001",
            "auth_access_token": "0",
            "clientid": "0",
            "auth_xuid": "0",
            "user_type": "legacy",
            "version_type": "release",
            "resolution_width": str(args.width),
            "resolution_height": str(args.height),
            "quickPlaySingleplayer": args.world,
        }

        cmd = [
            str(JAVA17),
            "-Xms2G",
            "-Xmx4G",
            "-XX:+UseG1GC",
            "-Dfile.encoding=UTF-8",
            f"-Dtaotie.vfx.capture={out_dir}",
        ] + args.extra_jvm

        for item in meta.get("arguments", {}).get("jvm", []):
            if isinstance(item, str):
                cmd.append(subst(item, mapping))
            elif isinstance(item, dict) and os_rule_matches(item.get("rules")):
                val = item["value"]
                for v in (val if isinstance(val, list) else [val]):
                    cmd.append(subst(v, mapping))

        cmd.append(meta["mainClass"])

        for item in meta.get("arguments", {}).get("game", []):
            if isinstance(item, str):
                cmd.append(subst(item, mapping))

        cmd.extend([
            "--width", str(args.width),
            "--height", str(args.height),
            "--quickPlaySingleplayer", args.world,
        ])

        log_path = out_dir / "client_launch.log"
        print(f"[INFO] Launching Forge client (timeout={args.timeout}s), log -> {log_path}")
        with open(log_path, "w", encoding="utf-8", errors="replace") as lf:
            proc = subprocess.Popen(cmd, cwd=str(sandbox), stdout=lf, stderr=subprocess.STDOUT)
            try:
                rc = proc.wait(timeout=args.timeout)
            except subprocess.TimeoutExpired:
                proc.kill()
                proc.wait()
                print(f"[ERROR] Timed out after {args.timeout}s! Check {log_path}")
                return 124

        pngs = sorted(list(out_dir.glob("*.png")) + list((out_dir / "screenshots").glob("*.png")))
        print(f"[INFO] Client exited with code {rc}; captured {len(pngs)} screenshots:")
        for p in pngs:
            print(f"  - {p.relative_to(out_dir)} ({p.stat().st_size} bytes)")
        return 0 if pngs else (rc or 1)
    finally:
        if not args.keep_sandbox_saves:
            cleanup_sandbox_world(sandbox, args.world)


def main() -> int:
    parser = argparse.ArgumentParser(description="Launch isolated MC 1.20.1 Forge client for VFX capture.")
    parser.add_argument("--mod-jar", type=Path, required=True, help="Path to showcase/QA mod JAR")
    parser.add_argument("--out", type=Path, required=True, help="Directory where screenshots are saved")
    parser.add_argument("--sandbox", type=Path, default=ROOT / "tools/vfx/.work/vfx_client")
    parser.add_argument("--world", default="vfx_stage")
    parser.add_argument("--width", type=int, default=1280)
    parser.add_argument("--height", type=int, default=720)
    parser.add_argument("--timeout", type=int, default=150)
    parser.add_argument("--graphics-mode", default=None, help="Override graphicsMode (default: match instance options.txt)")
    parser.add_argument("--dual-graphics", action="store_true",
                        help="Run back-to-back verification in BOTH graphicsMode=1 (Fancy) and graphicsMode=2 (Fabulous)")
    parser.add_argument("--extra-jvm", action="append", default=[])
    parser.add_argument("--extra-mod", type=Path, action="append", default=[],
                        help="Optional additional mod JAR(s) to copy into sandbox mods/")
    parser.add_argument("--keep-sandbox-saves", action="store_true",
                        help="Keep temporary sandbox saves/<world> and mods/ copies after exit (default: auto-clean)")
    args = parser.parse_args()

    out_root = args.out.resolve()
    if args.dual_graphics:
        for mode, sub in (("1", "g1_fancy"), ("2", "g2_fabulous")):
            print(f"\n=== [DUAL-GRAPHICS] Running graphicsMode={mode} ({sub}) ===")
            rc = run_once(args, out_root / sub, mode)
            if rc != 0:
                print(f"[ERROR] graphicsMode={mode} failed with code {rc}")
                return rc
        return 0

    return run_once(args, out_root, args.graphics_mode)


if __name__ == "__main__":
    sys.exit(main())
