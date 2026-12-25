#!/usr/bin/env python3
"""Lossless Photon (.fx NBT) <-> JSON converter using nbtlib."""

import argparse
import json
import sys
from uuid import uuid4
from pathlib import Path

import nbtlib
from nbtlib import tag as T

TAG_TO_TYPE = {
    T.Byte: "byte",
    T.Short: "short",
    T.Int: "int",
    T.Long: "long",
    T.Float: "float",
    T.Double: "double",
    T.String: "string",
    T.ByteArray: "byte_array",
    T.IntArray: "int_array",
    T.LongArray: "long_array",
}

TYPE_TO_TAG = {v: k for k, v in TAG_TO_TYPE.items()}


def nbt_to_typed(node):
    if isinstance(node, T.Compound):
        return {"__nbt__": "compound", "value": {k: nbt_to_typed(v) for k, v in node.items()}}
    if isinstance(node, T.List):
        sub = TAG_TO_TYPE.get(node.subtype, "compound" if node.subtype is T.Compound else "list" if node.subtype is T.List else "end")
        return {"__nbt__": "list", "subtype": sub, "value": [nbt_to_typed(x) for x in node]}
    for cls, name in TAG_TO_TYPE.items():
        if isinstance(node, cls):
            if cls in (T.ByteArray, T.IntArray, T.LongArray):
                return {"__nbt__": name, "value": [int(x) for x in node]}
            if cls in (T.Float, T.Double):
                return {"__nbt__": name, "value": float(node)}
            if cls is T.String:
                return {"__nbt__": name, "value": str(node)}
            return {"__nbt__": name, "value": int(node)}
    raise TypeError(f"Unsupported NBT type: {type(node)}")


def typed_to_nbt(obj):
    kind = obj["__nbt__"]
    val = obj["value"]
    if kind == "compound":
        return T.Compound({k: typed_to_nbt(v) for k, v in val.items()})
    if kind == "list":
        sub = obj.get("subtype", "end")
        items = [typed_to_nbt(x) for x in val]
        if sub == "compound":
            return T.List[T.Compound](items)
        if sub == "list":
            return T.List[T.List](items)
        if sub in TYPE_TO_TAG:
            return T.List[TYPE_TO_TAG[sub]](items)
        return T.List(items)
    if kind in TYPE_TO_TAG:
        return TYPE_TO_TAG[kind](val)
    raise ValueError(f"Unknown NBT kind: {kind}")


def cmd_unpack(args: argparse.Namespace) -> int:
    in_path = Path(args.input).resolve()
    out_path = Path(args.output).resolve() if args.output else in_path.with_suffix(".fx.json")
    nbt_file = nbtlib.load(str(in_path))
    payload = {
        "gzipped": bool(nbt_file.gzipped),
        "root_name": nbt_file.root_name,
        "root": nbt_to_typed(nbt_file),
    }
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"[OK] Unpacked {in_path.name} -> {out_path} (gzipped={payload['gzipped']})")
    return 0


def cmd_pack(args: argparse.Namespace) -> int:
    in_path = Path(args.input).resolve()
    out_path = Path(args.output).resolve() if args.output else in_path.with_suffix(".fx")
    payload = json.loads(in_path.read_text(encoding="utf-8"))
    root = typed_to_nbt(payload["root"])
    nbt_file = nbtlib.File(root, root_name=payload.get("root_name", ""), gzipped=payload.get("gzipped", True))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    temp = out_path.with_name(uuid4().hex + ".fx")
    try:
        nbt_file.save(str(temp))
        loaded = nbtlib.load(str(temp))
        if (loaded.root_name != nbt_file.root_name or loaded.gzipped != nbt_file.gzipped
                or nbt_to_typed(loaded) != payload["root"] or not loaded):
            raise ValueError("Photon round trip changed NBT data")
        temp.replace(out_path)
    finally:
        temp.unlink(missing_ok=True)
    print(f"[OK] Packed {in_path.name} -> {out_path} ({out_path.stat().st_size} bytes)")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Convert Photon .fx (NBT) <-> editable typed JSON.")
    sub = parser.add_subparsers(dest="command", required=True)

    p_u = sub.add_parser("unpack", help="Unpack .fx NBT file to typed JSON")
    p_u.add_argument("input", help="Input .fx file")
    p_u.add_argument("output", nargs="?", default=None, help="Output .json file")

    p_p = sub.add_parser("pack", help="Pack typed JSON back to .fx NBT file")
    p_p.add_argument("input", help="Input .json file")
    p_p.add_argument("output", nargs="?", default=None, help="Output .fx file")

    args = parser.parse_args()
    if args.command == "unpack":
        return cmd_unpack(args)
    if args.command == "pack":
        return cmd_pack(args)
    return 1


if __name__ == "__main__":
    sys.exit(main())
