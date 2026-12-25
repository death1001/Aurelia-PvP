# -*- coding: utf-8 -*-
"""
将 Blockbench Bedrock 格式的灭霸模型（source/thanos.bbmodel）无损转换为 GeckoLib 4.8.6 资源：
  - assets/thanos/geo/entity/thanos.geo.json
  - assets/thanos/animations/entity/thanos.animation.json
  - assets/thanos/textures/entity/thanos.png

动作复用与补齐规则（严格对齐角色模组文档）：
  - idle   : 直接复用模型原生 idle（4.0s, loop）
  - walk   : 直接复用模型原生 walk（1.2s, loop）
  - attack : 直接复用模型原生 swing_hand（0.4s, once）
  - snap   : 复用模型原生 left_snap（2.8s），按 1.0/2.8 比例压缩至精确 1.0s（含五指响指与 StarShield）
  - run    : 复用 walk 轨迹并提速 1.6x（0.75s, loop）+ 上身略微前倾
  - jump   : 基于 walk 起跳帧构造 0.55s 跳跃动作
  - beam   : 单左臂上抬指向正前方（与 snap 共用抬手起手姿态）+ 掌心微幅震颤 + StarShield 发光
  - blink  : 基于 idle 构造 0.35s 闪现收势动作（配合空间粒子淡出淡入）
"""
import base64
import copy
import json
import pathlib
import sys

BASE = pathlib.Path(__file__).resolve().parent
DEFAULT_SRC = BASE / "source" / "thanos.bbmodel"
RES = BASE / "src" / "main" / "resources" / "assets" / "thanos"


def rnum(v):
    f = round(float(v), 5)
    return 0.0 if abs(f) < 1e-6 else f


def fmt_time(t: float) -> str:
    s = f"{round(float(t), 4):g}"
    if "." not in s:
        s += ".0"
    return s


def convert_face_uv(faces):
    out = {}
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
                    "identifier": "geometry.thanos",
                    "texture_width": res_w,
                    "texture_height": res_h,
                    "visible_bounds_width": 6,
                    "visible_bounds_height": 6,
                    "visible_bounds_offset": [0, 2.0, 0],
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


def convert_single_anim(anim, time_scale: float = 1.0, loop_override=None):
    loop_raw = anim.get("loop", "once")
    if loop_override is not None:
        loop_val = loop_override
    elif loop_raw == "loop":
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
                t_scaled = float(kf["time"]) * time_scale
                t_str = fmt_time(t_scaled)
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

    return {
        "loop": loop_val,
        "animation_length": rnum(float(anim.get("length", 1.0)) * time_scale),
        "bones": bone_map,
    }


def hide_star_shield(anim_obj):
    anim_obj["bones"].setdefault("StarShield", {})["scale"] = {"0.0": [0.0, 0.0, 0.0]}
    return anim_obj


def offset_bone_rot(bones, bname, dx=0.0, dy=0.0, dz=0.0):
    if bname not in bones or "rotation" not in bones[bname]:
        bones.setdefault(bname, {})["rotation"] = {"0.0": [rnum(dx), rnum(dy), rnum(dz)]}
        return
    rot_tl = bones[bname]["rotation"]
    for t, val in list(rot_tl.items()):
        if isinstance(val, dict) and "post" in val:
            v = val["post"]
            val["post"] = [rnum(v[0] + dx), rnum(v[1] + dy), rnum(v[2] + dz)]
        elif isinstance(val, list):
            rot_tl[t] = [rnum(val[0] + dx), rnum(val[1] + dy), rnum(val[2] + dz)]


def build_animations(data):
    raw_by_name = {a["name"]: a for a in data.get("animations", [])}
    anims = {}

    # 1. idle（直接复用原生）
    anims["idle"] = hide_star_shield(convert_single_anim(raw_by_name["idle"], 1.0, True))

    # 2. walk（直接复用原生）
    anims["walk"] = hide_star_shield(convert_single_anim(raw_by_name["walk"], 1.0, True))

    # 3. attack（直接复用原生 swing_hand）
    anims["attack"] = hide_star_shield(convert_single_anim(raw_by_name["swing_hand"], 1.0, False))

    # 4. snap（复用原生 left_snap，2.8s 精确压缩到 1.0s，保留完整五指响指与 StarShield 闪耀）
    snap_raw = raw_by_name["left_snap"]
    snap_scale = 1.0 / max(0.01, float(snap_raw.get("length", 2.8)))
    anims["snap"] = convert_single_anim(snap_raw, snap_scale, False)

    # 5. run（复用 walk 并提速 1.6x + 轻微前倾体现追击压迫感）
    run_anim = convert_single_anim(raw_by_name["walk"], 1.0 / 1.6, True)
    offset_bone_rot(run_anim["bones"], "UpBody", dx=10.0)
    anims["run"] = hide_star_shield(run_anim)

    # 6. jump（基于 walk 起跳帧：微蹬腿收膝、双臂打开）
    anims["jump"] = hide_star_shield({
        "loop": False,
        "animation_length": 0.55,
        "bones": {
            "AllBody": {
                "position": {"0.0": [0.0, 0.0, 0.0], "0.2": [0.0, 2.5, 0.0], "0.55": [0.0, 0.0, 0.0]},
            },
            "UpBody": {
                "rotation": {"0.0": [6.0, 0.0, 0.0], "0.25": [-4.0, 0.0, 0.0], "0.55": [0.0, 0.0, 0.0]},
            },
            "RightArm": {
                "rotation": {"0.0": [12.0, 0.0, 14.0], "0.25": [-22.0, 0.0, 26.0], "0.55": [0.0, 0.0, 6.0]},
            },
            "LeftArm": {
                "rotation": {"0.0": [-14.0, 0.0, -14.0], "0.25": [-28.0, 0.0, -26.0], "0.55": [0.0, 0.0, -6.0]},
            },
            "RightLeg": {
                "rotation": {"0.0": [-22.0, 0.0, 0.0], "0.25": [-34.0, 0.0, 0.0], "0.55": [-8.0, 0.0, 0.0]},
            },
            "RightLowerLeg": {
                "rotation": {"0.0": [28.0, 0.0, 0.0], "0.25": [42.0, 0.0, 0.0], "0.55": [10.0, 0.0, 0.0]},
            },
            "LeftLeg": {
                "rotation": {"0.0": [14.0, 0.0, 0.0], "0.25": [-12.0, 0.0, 0.0], "0.55": [4.0, 0.0, 0.0]},
            },
            "LeftLowerLeg": {
                "rotation": {"0.0": [16.0, 0.0, 0.0], "0.25": [28.0, 0.0, 0.0], "0.55": [6.0, 0.0, 0.0]},
            },
        },
    })

    # 7. beam（单左臂上抬指向正前方共用姿态，无限手套宝石面朝前 + 能量微振 + StarShield 发光）
    anims["beam"] = {
        "loop": True,
        "animation_length": 0.8,
        "bones": {
            "UpBody": {
                "rotation": {
                    "0.0": [4.0, 14.0, 0.0],
                    "0.4": [6.0, 16.0, 0.0],
                    "0.8": [4.0, 14.0, 0.0],
                },
            },
            "AllHead": {
                "rotation": {
                    "0.0": [-2.0, -12.0, 0.0],
                    "0.4": [-3.0, -14.0, 0.0],
                    "0.8": [-2.0, -12.0, 0.0],
                },
            },
            "LeftArm": {
                "rotation": {
                    "0.0": [-86.0, -10.0, -6.0],
                    "0.2": [-89.0, -10.0, -8.0],
                    "0.4": [-85.0, -10.0, -5.0],
                    "0.6": [-88.0, -10.0, -7.0],
                    "0.8": [-86.0, -10.0, -6.0],
                },
            },
            "LeftForeArm": {
                "rotation": {
                    "0.0": [-10.0, 0.0, 0.0],
                    "0.4": [-14.0, 0.0, 0.0],
                    "0.8": [-10.0, 0.0, 0.0],
                },
            },
            "SnapWrist": {
                "rotation": {
                    "0.0": [22.0, 0.0, 0.0],
                    "0.4": [26.0, 0.0, 0.0],
                    "0.8": [22.0, 0.0, 0.0],
                },
            },
            "RightArm": {
                "rotation": {
                    "0.0": [18.0, 8.0, 18.0],
                    "0.4": [22.0, 10.0, 20.0],
                    "0.8": [18.0, 8.0, 18.0],
                },
            },
            "RightForeArm": {
                "rotation": {"0.0": [-28.0, 0.0, 0.0]},
            },
            "StarShield": {
                "position": {"0.0": [0.0, 2.0, 0.0]},
                "scale": {
                    "0.0": [0.85, 0.85, 0.85],
                    "0.4": [1.05, 1.05, 1.05],
                    "0.8": [0.85, 0.85, 0.85],
                },
            },
        },
    }

    # 8. blink（基于 idle 的闪现收势动作，配合空间粒子淡出淡入）
    blink_anim = copy.deepcopy(anims["idle"])
    blink_anim["loop"] = False
    blink_anim["animation_length"] = 0.35
    blink_anim["bones"] = {
        "AllBody": {
            "position": {"0.0": [0.0, 0.0, 0.0], "0.15": [0.0, 1.2, -1.5], "0.35": [0.0, 0.0, 0.0]},
        },
        "UpBody": {
            "rotation": {"0.0": [10.0, 0.0, 0.0], "0.18": [4.0, 8.0, 0.0], "0.35": [0.0, 0.0, 0.0]},
        },
        "LeftArm": {
            "rotation": {"0.0": [-42.0, 0.0, -18.0], "0.18": [-22.0, 0.0, -10.0], "0.35": [0.0, 0.0, 0.0]},
        },
        "RightArm": {
            "rotation": {"0.0": [14.0, 0.0, 14.0], "0.35": [0.0, 0.0, 0.0]},
        },
        "StarShield": {"scale": {"0.0": [0.0, 0.0, 0.0]}},
    }
    anims["blink"] = blink_anim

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

    geo_path = geo_dir / "thanos.geo.json"
    anim_path = anim_dir / "thanos.animation.json"
    tex_path = tex_dir / "thanos.png"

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
