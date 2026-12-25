#!/usr/bin/env python3
"""Unified headless Blender runner for MC VFX asset generation."""

import argparse
import json
import subprocess
import sys
from pathlib import Path

ENV_FILE = Path(__file__).with_name("vfx_env.json")


def load_env() -> dict:
    with ENV_FILE.open("r", encoding="utf-8") as f:
        return json.load(f)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run Blender headlessly with a Python script or expression.")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--script", "-s", help="Path to Blender Python script (.py)")
    group.add_argument("--expr", "-e", help="Inline Python expression to run inside Blender")
    parser.add_argument("--blend", "-b", help="Optional .blend file to open before running")
    parser.add_argument("script_args", nargs=argparse.REMAINDER, help="Extra arguments forwarded after '--'")
    args = parser.parse_args()

    env = load_env()
    blender = Path(env["blender"])
    if not blender.is_file():
        print(f"[ERROR] Blender executable not found: {blender}", file=sys.stderr)
        return 2

    cmd = [str(blender), "--background", "--python-exit-code", "1"]
    if args.blend:
        cmd.append(str(Path(args.blend).resolve()))
    if args.script:
        script_path = Path(args.script).resolve()
        if not script_path.is_file():
            print(f"[ERROR] Script not found: {script_path}", file=sys.stderr)
            return 2
        cmd.extend(["--python", str(script_path)])
    else:
        cmd.extend(["--python-expr", args.expr])

    extra = list(args.script_args)
    if extra and extra[0] == "--":
        extra = extra[1:]
    if extra:
        cmd.append("--")
        cmd.extend(extra)

    proc = subprocess.run(cmd)
    return proc.returncode


if __name__ == "__main__":
    sys.exit(main())
