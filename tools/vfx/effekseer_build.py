#!/usr/bin/env python3
"""Unified Effekseer 1.70e CLI wrapper (for AAA Particles 2.2.3 compatibility)."""

import argparse
import json
import subprocess
import sys
from pathlib import Path

ENV_FILE = Path(__file__).with_name("vfx_env.json")


def load_env() -> dict:
    with ENV_FILE.open("r", encoding="utf-8") as f:
        return json.load(f)


def cmd_export(args: argparse.Namespace, env: dict) -> int:
    exe = Path(env["effekseer"])
    if not exe.is_file():
        print(f"[ERROR] Effekseer executable not found: {exe}", file=sys.stderr)
        return 2

    in_path = Path(args.input).resolve()
    out_path = Path(args.output).resolve()
    if not in_path.is_file():
        print(f"[ERROR] Input file not found: {in_path}", file=sys.stderr)
        return 2
    out_path.parent.mkdir(parents=True, exist_ok=True)

    cmd = [str(exe), "-cui", "-in", str(in_path), "-o", str(out_path)]
    if args.magnification is not None:
        cmd.extend(["-m", str(args.magnification)])

    proc = subprocess.run(cmd, capture_output=True, text=True, errors="replace")
    if proc.returncode != 0:
        print(f"[ERROR] Effekseer exited with code {proc.returncode}", file=sys.stderr)
        if proc.stdout:
            print(proc.stdout, file=sys.stderr)
        if proc.stderr:
            print(proc.stderr, file=sys.stderr)
        return proc.returncode

    if not out_path.is_file() or out_path.stat().st_size == 0:
        print(f"[ERROR] Output file missing or empty: {out_path}", file=sys.stderr)
        return 3

    header = out_path.read_bytes()[:4]
    if out_path.suffix.lower() == ".efkefc" and header != b"EFKE":
        print(f"[ERROR] Unexpected .efkefc header {header!r} (expected b'EFKE')", file=sys.stderr)
        return 4

    print(f"[OK] Exported {out_path} ({out_path.stat().st_size} bytes, header={header.decode('ascii', 'ignore')})")
    return 0


def cmd_fbx2model(args: argparse.Namespace, env: dict) -> int:
    conv = Path(env["effekseer_model_converter"])
    if not conv.is_file():
        print(f"[ERROR] Converter not found: {conv}", file=sys.stderr)
        return 2

    in_path = Path(args.input).resolve()
    out_path = Path(args.output).resolve() if args.output else in_path.with_suffix(".efkmodel")
    if not in_path.is_file():
        print(f"[ERROR] Input FBX not found: {in_path}", file=sys.stderr)
        return 2
    out_path.parent.mkdir(parents=True, exist_ok=True)

    cmd = [str(conv), str(in_path), str(out_path)]
    if args.scale is not None:
        cmd.extend(["-scale", str(args.scale)])
    if args.modelcount is not None:
        cmd.extend(["-modelcount", str(args.modelcount)])

    proc = subprocess.run(cmd, capture_output=True, text=True, errors="replace")
    if proc.returncode != 0:
        print(f"[ERROR] fbxToEffekseerModelConverter exited with code {proc.returncode}", file=sys.stderr)
        if proc.stdout:
            print(proc.stdout, file=sys.stderr)
        if proc.stderr:
            print(proc.stderr, file=sys.stderr)
        return proc.returncode

    if not out_path.is_file() or out_path.stat().st_size == 0:
        print(f"[ERROR] Output .efkmodel missing or empty: {out_path}", file=sys.stderr)
        return 3

    print(f"[OK] Converted {out_path} ({out_path.stat().st_size} bytes)")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Effekseer 1.70e build & conversion helper.")
    sub = parser.add_subparsers(dest="command", required=True)

    p_exp = sub.add_parser("export", help="Convert/compile .efkproj or .efkefc to .efkefc")
    p_exp.add_argument("input", help="Input .efkproj or .efkefc path")
    p_exp.add_argument("output", help="Output .efkefc path")
    p_exp.add_argument("-m", "--magnification", type=float, default=None, help="Optional export scale")

    p_fbx = sub.add_parser("fbx2model", help="Convert .fbx mesh to .efkmodel")
    p_fbx.add_argument("input", help="Input .fbx path")
    p_fbx.add_argument("output", nargs="?", default=None, help="Output .efkmodel path")
    p_fbx.add_argument("--scale", type=float, default=None, help="Scale multiplier (e.g. 0.5)")
    p_fbx.add_argument("--modelcount", type=int, default=None, help="Max render count")

    args = parser.parse_args()
    env = load_env()
    if args.command == "export":
        return cmd_export(args, env)
    if args.command == "fbx2model":
        return cmd_fbx2model(args, env)
    return 1


if __name__ == "__main__":
    sys.exit(main())
