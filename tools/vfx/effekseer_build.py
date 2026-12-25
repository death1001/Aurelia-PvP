#!/usr/bin/env python3
"""Unified Effekseer 1.70e CLI wrapper (for AAA Particles 2.2.3 compatibility)."""

import argparse
import shutil
import subprocess
import sys
from pathlib import Path
from uuid import uuid4

from vfx_doctor import check_binary, ENV
from vfx_validate import validate


def build(args):
    export = args.command == "export"
    exe = Path(ENV["effekseer" if export else "effekseer_model_converter"])
    check_binary(exe)
    source = Path(args.input).resolve(strict=True)
    suffix = ".efkefc" if export else ".efkmodel"
    dest = Path(args.output).resolve() if args.output else source.with_suffix(suffix)
    if dest.suffix != suffix or dest == source:
        raise ValueError(f"expected a new {suffix} path")
    dest.parent.mkdir(parents=True, exist_ok=True)
    temp = dest.with_name("vfx_" + uuid4().hex + suffix)
    staged = source.with_name(temp.name) if export else temp
    cmd = [str(exe)]
    if export:
        cmd.extend(["-cui", "-in", str(source), "-o", str(staged)])
        if args.magnification is not None:
            cmd.extend(["-m", str(args.magnification)])
    else:
        cmd.extend([str(source), str(temp)])
        if args.scale is not None:
            cmd.extend(["-scale", str(args.scale)])
        if args.modelcount is not None:
            cmd.extend(["-modelcount", str(args.modelcount)])
    try:
        subprocess.run(cmd, check=True, timeout=120)
        if staged != temp:
            shutil.copyfile(staged, temp)
        result = validate(temp)
        temp.replace(dest)
        print("[OK]", dest.name, result)
    finally:
        temp.unlink(missing_ok=True)
        if staged != temp:
            staged.unlink(missing_ok=True)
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
    return build(args)


if __name__ == "__main__":
    sys.exit(main())
