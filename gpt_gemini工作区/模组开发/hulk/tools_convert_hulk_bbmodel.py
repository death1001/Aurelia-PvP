# -*- coding: utf-8 -*-
"""
将 Blockbench 5.0 free 格式的浩克模型（hulk.bbmodel）无损转换为 GeckoLib 4.8.6 资源：
  - assets/hulk/geo/entity/hulk.geo.json
  - assets/hulk/animations/entity/hulk.animation.json
  - assets/hulk/textures/entity/hulk.png

坐标与符号规则已逐项核对 GeckoLib 4.8.6 BakedModelFactory / BakedAnimationsAdapter / RenderUtils 字节码：
  - Bone pivot:      [-ox, oy, oz]
  - Bone rotation:   [-rx, -ry, rz]
  - Cube origin:     [-to_x, from_y, from_z]
  - Cube size:       [to_x - from_x, to_y - from_y, to_z - from_z]
  - Cube pivot:      [-cx, cy, cz]
  - Cube rotation:   [-crx, -cry, crz]
  - Face UV:         east <-> west 镜像交换；up/down 按 Bedrock 约定交换起止点；保留 uv_rotation
  - Anim rotation:   [-rx, -ry, rz]
  - Anim position:   [-px, py, pz]
  - Anim scale:      [sx, sy, sz]
"""
import base64
import json
import pathlib
import sys

BASE = pathlib.Path(__file__).resolve().parent
DEFAULT_SRC = BASE / "source" / "hulk.bbmodel"
RES = BASE / "src" / "main" / "resources" / "assets" / "hulk"


def rnum(v):
    f = round(float(v), 5)
    return 0.0 if abs(f) < 1e-6 else f


def convert_face_uv(faces):
    """Blockbench per-face UV [u1, v1, u2, v2] -> Bedrock 1.12.0 uv map."""
    out = {}
    # Because Bedrock X is mirrored relative to Blockbench, east (+X) and west (-X) swap.
    remap = {"east": "west", "west": "east"}
    for side in ("north", "south", "east", "west", "up", "down"):
        fd = faces.get(side)
        if not fd or fd.get("texture") is None:
            continue
        uv = fd.get("uv", [0, 0, 0, 0])
        u1, v1, u2, v2 = [float(x) for x in uv]
        target_side = remap.get(side, side)
        if side in ("up", "down"):
            entry = {
                "uv": [rnum(u2), rnum(v2)],
                "uv_size": [rnum(u1 - u2), rnum(v1 - v2)],
            }
        else:
            entry = {
                "uv": [rnum(u1), rnum(v1)],
                "uv_size": [rnum(u2 - u1), rnum(v2 - v1)],
            }
        rot = int(fd.get("rotation", 0) or 0) % 360
        if rot in (90, 180, 270):
            entry["uv_rotation"] = rot
        out[target_side] = entry
    return out


def convert_cube(el):
    fx, fy, fz = [float(x) for x in el["from"]]
    tx, ty, tz = [float(x) for x in el["to"]]
    origin = [rnum(-tx), rnum(fy), rnum(fz)]
    size = [rnum(tx - fx), rnum(ty - fy), rnum(tz - fz)]
    cube = {
        "origin": origin,
        "size": size,
        "uv": convert_face_uv(el.get("faces", {})),
    }
    inflate = float(el.get("inflate", 0.0) or 0.0)
    if abs(inflate) > 1e-6:
        cube["inflate"] = rnum(inflate)
    rot = el.get("rotation")
    if rot and any(abs(float(x)) > 1e-6 for x in rot):
        cx, cy, cz = [float(x) for x in el.get("origin", [0, 0, 0])]
        cube["pivot"] = [rnum(-cx), rnum(cy), rnum(cz)]
        cube["rotation"] = [rnum(-float(rot[0])), rnum(-float(rot[1])), rnum(float(rot[2]))]
    return cube


def build_geo(data):
    groups_by_uuid = {g["uuid"]: g for g in data.get("groups", [])}
    elems_by_uuid = {e["uuid"]: e for e in data.get("elements", []) if e.get("export", True)}

    bones = []

    def visit(nodes, parent_name):
        for n in nodes:
            if not isinstance(n, dict):
                continue
            g = groups_by_uuid.get(n.get("uuid"), n)
            name = g["name"]
            ox, oy, oz = [float(x) for x in g.get("origin", [0, 0, 0])]
            bone = {
                "name": name,
                "pivot": [rnum(-ox), rnum(oy), rnum(oz)],
            }
            if parent_name is not None:
                bone["parent"] = parent_name
            rot = g.get("rotation")
            if rot and any(abs(float(x)) > 1e-6 for x in rot):
                bone["rotation"] = [rnum(-float(rot[0])), rnum(-float(rot[1])), rnum(float(rot[2]))]

            cubes = []
            for child in n.get("children", []):
                if isinstance(child, str) and child in elems_by_uuid:
                    cubes.append(convert_cube(elems_by_uuid[child]))
            if cubes:
                bone["cubes"] = cubes
            bones.append(bone)
            visit(n.get("children", []), name)

    visit(data.get("outliner", []), None)

    res_w = int(data.get("resolution", {}).get("width", 256))
    res_h = int(data.get("resolution", {}).get("height", 256))

    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [
            {
                "description": {
                    "identifier": "geometry.hulk",
                    "texture_width": res_w,
                    "texture_height": res_h,
                    "visible_bounds_width": 6,
                    "visible_bounds_height": 5,
                    "visible_bounds_offset": [0, 1.5, 0],
                },
                "bones": bones,
            }
        ],
    }


def parse_val(v):
    if isinstance(v, (int, float)):
        return float(v)
    return float(str(v).strip())


def transform_kf(channel, dp):
    x, y, z = parse_val(dp["x"]), parse_val(dp["y"]), parse_val(dp["z"])
    if channel == "rotation":
        return [rnum(-x), rnum(-y), rnum(z)]
    if channel == "position":
        return [rnum(-x), rnum(y), rnum(z)]
    return [rnum(x), rnum(y), rnum(z)]


def build_animations(data):
    anims = {}
    for anim in data.get("animations", []):
        name = anim["name"]
        loop_raw = anim.get("loop", "once")
        if loop_raw == "loop":
            loop_val = True
        elif loop_raw == "hold":
            loop_val = "hold_on_last_frame"
        else:
            loop_val = False

        bone_map = {}
        for an in anim.get("animators", {}).values():
            if an.get("type", "bone") != "bone":
                continue
            bname = an.get("name")
            kfs = an.get("keyframes", [])
            if not bname or not kfs:
                continue

            by_chan = {}
            for kf in kfs:
                ch = kf.get("channel")
                if ch not in ("rotation", "position", "scale"):
                    continue
                by_chan.setdefault(ch, []).append(kf)

            b_entry = {}
            for ch, ckfs in by_chan.items():
                ckfs.sort(key=lambda k: float(k["time"]))
                timeline = {}
                for kf in ckfs:
                    t_str = f"{round(float(kf['time']), 4):g}"
                    if "." not in t_str:
                        t_str += ".0"
                    vec = transform_kf(ch, kf["data_points"][0])
                    interp = kf.get("interpolation", "linear")
                    if interp == "catmullrom":
                        timeline[t_str] = {
                            "post": vec,
                            "lerp_mode": "catmullrom",
                        }
                    else:
                        timeline[t_str] = vec
                if timeline:
                    b_entry[ch] = timeline
            if b_entry:
                bone_map[bname] = b_entry

        # Hide shockwave pulses on every non-roar animation as a belt-and-suspenders guard
        # (renderer also hides the shockwave bone outside roar).
        if name != "roar":
            bone_map.setdefault("shockwave", {})["scale"] = {"0.0": [0.0, 0.0, 0.0]}

        anims[name] = {
            "loop": loop_val,
            "animation_length": rnum(anim.get("length", 1.0)),
            "bones": bone_map,
        }

    return {"format_version": "1.8.0", "animations": anims}


def extract_texture(data, out_path):
    tex = data["textures"][0]
    src = tex["source"]
    if "," in src:
        src = src.split(",", 1)[1]
    raw = base64.b64decode(src)
    assert raw[:8] == b"\x89PNG\r\n\x1a\n", "Embedded texture is not a valid PNG"
    out_path.write_bytes(raw)
    return len(raw)


def main():
    src = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_SRC
    data = json.loads(src.read_text(encoding="utf-8"))

    geo_dir = RES / "geo" / "entity"
    anim_dir = RES / "animations" / "entity"
    tex_dir = RES / "textures" / "entity"
    geo_dir.mkdir(parents=True, exist_ok=True)
    anim_dir.mkdir(parents=True, exist_ok=True)
    tex_dir.mkdir(parents=True, exist_ok=True)

    geo = build_geo(data)
    anim = build_animations(data)

    geo_path = geo_dir / "hulk.geo.json"
    anim_path = anim_dir / "hulk.animation.json"
    tex_path = tex_dir / "hulk.png"

    geo_path.write_text(json.dumps(geo, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    anim_path.write_text(json.dumps(anim, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    tex_bytes = extract_texture(data, tex_path)

    bones = geo["minecraft:geometry"][0]["bones"]
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    print(f"Exported geo : {geo_path} ({len(bones)} bones, {total_cubes} cubes)")
    print(f"Exported anim: {anim_path} ({list(anim['animations'].keys())})")
    print(f"Exported tex : {tex_path} ({tex_bytes} bytes)")


if __name__ == "__main__":
    main()
