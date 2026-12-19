# -*- coding: utf-8 -*-
"""
生成本次新增功能的全部资源：
  - textures/item/latiao.png       滚木辣条 16x16 像素图标（RGBA 透明背景）
  - geo/entity/web.json            蛛丝投射物模型（Geckolib）
  - animations/entity/web.json     蛛丝飞行/命中动画
  - textures/entity/web.png        蛛丝纹理 32x32
运行：python tools_add_features.py
"""
import json, os, math, struct, zlib

BASE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(BASE, "src", "main", "resources", "assets", "spiderman")


# ---------- 通用 PNG 写出（支持 RGB / RGBA） ----------
def write_png(path, width, height, pixel_fn, rgba=False):
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter 0
        for x in range(width):
            c = pixel_fn(x, y)
            if rgba:
                r, g, b, a = c
                raw += bytes((r & 255, g & 255, b & 255, a & 255))
            else:
                r, g, b = c
                raw += bytes((r & 255, g & 255, b & 255))
    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        c += struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        return c
    color_type = 6 if rgba else 2
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, color_type, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


# ---------- 滚木辣条 16x16 像素图标 ----------
# 造型：一段卷起来的辣条（同心卷），红棕主色 + 亮面 + 香料颗粒
LATIAO_OUTER   = (0x9E, 0x2B, 0x12, 255)  # 深红棕边
LATIAO_MAIN    = (0xC1, 0x3E, 0x1A, 255)  # 主色
LATIAO_LIGHT   = (0xE0, 0x6A, 0x2C, 255)  # 亮面
LATIAO_SPICE   = (0xFF, 0xC1, 0x3C, 255)  # 辣椒籽/香料
LATIAO_CHILI   = (0xFF, 0x3B, 0x20, 255)  # 红辣椒点缀
TRANSPARENT    = (0, 0, 0, 0)


def latiao_pixel(x, y):
    cx, cy = 7.5, 7.5
    dx, dy = x - cx, y - cy
    r = math.sqrt(dx * dx + dy * dy)
    # 卷芯：外圈 3.2~6.2，内圈 1.3~2.9，中心小孔
    in_outer = 3.2 <= r <= 6.2
    in_inner = 1.3 <= r <= 2.9
    if not (in_outer or in_inner):
        return TRANSPARENT
    # 沿角度做一个缺口，让卷看起来有“头尾”
    ang = math.atan2(dy, dx)
    if in_outer and (ang > 2.55 or ang < -2.25) and r > 4.4:
        return TRANSPARENT
    # 边缘描边
    if (in_outer and r > 5.7) or (in_inner and r < 1.7):
        return LATIAO_OUTER
    # 高光：左上打光
    if dx < -1.0 and dy < -1.0 and (r > 4.6 or (in_inner and r > 2.2)):
        return LATIAO_LIGHT
    # 香料颗粒（用坐标散列，稳定分布）
    h = (x * 37 + y * 61 + x * y * 13) % 17
    if h == 0:
        return LATIAO_SPICE
    if h == 5:
        return LATIAO_CHILI
    return LATIAO_MAIN


# ---------- 蛛丝投射物模型（Geckolib geo.json） ----------
# 一个白色丝团 + 6 条放射状丝线，分 core / strands 两根骨骼做动画
def build_web_geo():
    cubes_core = [
        {"origin": [-3, -3, -3], "size": [6, 6, 6], "uv": [0, 0]},
        {"origin": [-2, -4, -2], "size": [4, 1, 4], "uv": [8, 0]},
        {"origin": [-2, 3, -2], "size": [4, 1, 4], "uv": [8, 0]},
    ]
    strands = []
    # 6 个方向各伸出一条细丝
    rays = [
        ([-5, -1, -1], [3, 2, 2]),
        ([2, -1, -1], [3, 2, 2]),
        ([-1, -5, -1], [2, 3, 2]),
        ([-1, 2, -1], [2, 3, 2]),
        ([-1, -1, -5], [2, 2, 3]),
        ([-1, -1, 2], [2, 2, 3]),
    ]
    for o, s in rays:
        strands.append({"origin": o, "size": s, "uv": [16, 0]})
    bones = [
        {"name": "core", "pivot": [0, 0, 0], "cubes": cubes_core},
        {"name": "strands", "pivot": [0, 0, 0], "cubes": strands},
    ]
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.web",
                "texture_width": 32,
                "texture_height": 32,
            },
            "bones": bones,
        }],
    }


def build_web_anims():
    return {
        "format_version": "1.8.0",
        "animations": {
            "fly": {
                "loop": True,
                "animation_length": 0.8,
                "bones": {
                    "strands": {"rotation": {
                        "0.0": [0, 0, 0],
                        "0.4": [0, 180, 0],
                        "0.8": [0, 360, 0],
                    }},
                    "core": {"scale": {
                        "0.0": [1, 1, 1],
                        "0.4": [1.1, 0.9, 1.1],
                        "0.8": [1, 1, 1],
                    }},
                },
            },
            "impact": {
                "loop": False,
                "animation_length": 0.5,
                "bones": {
                    "core": {"scale": {
                        "0.0": [1, 1, 1],
                        "0.15": [1.6, 0.4, 1.6],
                        "0.5": [1.3, 0.6, 1.3],
                    }},
                    "strands": {"rotation": {
                        "0.0": [0, 0, 0],
                        "0.5": [0, 45, 0],
                    }},
                },
            },
        },
    }


WEB_WHITE = (0xF6, 0xF7, 0xFB)
WEB_GRAY = (0xC9, 0xCE, 0xD6)


def web_pixel(x, y):
    if x < 8:
        return WEB_WHITE
    if x < 16:
        return WEB_GRAY
    return WEB_WHITE


# ---------- 蜘蛛侠面具 16x16 像素图标 ----------
MASK_RED = (0xC8, 0x32, 0x3F, 255)     # 面具红
MASK_DARK = (0x8C, 0x1E, 0x2C, 255)    # 描边深红
MASK_WHITE = (0xF6, 0xF7, 0xFB, 255)   # 眼白
MASK_BLACK = (0x13, 0x13, 0x13, 255)   # 眼圈


def mask_pixel(x, y):
    # 面具外形：中间宽、上下略收的圆角轮廓
    cx, cy = 7.5, 7.5
    dx, dy = abs(x - cx), abs(y - cy)
    # 椭圆体
    if (dx / 7.0) ** 2 + (dy / 7.5) ** 2 > 1.0:
        return TRANSPARENT
    # 描边
    if (dx / 7.0) ** 2 + (dy / 7.5) ** 2 > 0.78:
        return MASK_DARK
    # 眼睛：左右两个白色杏仁形，黑边
    for s in (-1, 1):
        ex = cx + s * 3.2
        ew = 2.2 - 0.06 * abs(y - cy)
        if ew > 0 and abs(x - ex) <= ew and abs(y - cy) <= 2.0:
            # 眼圈（黑）略大于眼白
            if abs(x - ex) <= ew + 0.6 and abs(y - cy) <= 2.5:
                return MASK_WHITE if abs(x - ex) <= ew and abs(y - cy) <= 2.0 else MASK_BLACK
    return MASK_RED


def main():
    os.makedirs(os.path.join(RES, "textures", "item"), exist_ok=True)
    os.makedirs(os.path.join(RES, "geo", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "animations", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "models", "item"), exist_ok=True)

    latiao = os.path.join(RES, "textures", "item", "latiao.png")
    write_png(latiao, 16, 16, latiao_pixel, rgba=True)

    mask = os.path.join(RES, "textures", "item", "transform_item.png")
    write_png(mask, 16, 16, mask_pixel, rgba=True)

    geo = os.path.join(RES, "geo", "entity", "web.json")
    with open(geo, "w", encoding="utf-8") as f:
        json.dump(build_web_geo(), f, ensure_ascii=False, indent=2)

    anim = os.path.join(RES, "animations", "entity", "web.json")
    with open(anim, "w", encoding="utf-8") as f:
        json.dump(build_web_anims(), f, ensure_ascii=False, indent=2)

    tex = os.path.join(RES, "textures", "entity", "web.png")
    write_png(tex, 32, 32, web_pixel)

    models = {
        "latiao": {"parent": "minecraft:item/generated",
                   "textures": {"layer0": "spiderman:item/latiao"}},
        "transform_item": {"parent": "minecraft:item/generated",
                           "textures": {"layer0": "spiderman:item/transform_item"}},
        # ForgeSpawnEggItem 需要 template_spawn_egg 父模型，颜色由物品本身提供
        "spawn_egg": {"parent": "minecraft:item/template_spawn_egg"},
    }
    for name, data in models.items():
        path = os.path.join(RES, "models", "item", name + ".json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f, ensure_ascii=False, indent=2)

    print("latiao icon:", latiao, "| 16x16 RGBA")
    print("mask icon  :", mask, "| 16x16 RGBA")
    print("web geo    :", geo, "| 2 bones")
    print("web anim   :", anim, "| fly/impact")
    print("web texture:", tex, "| 32x32")
    print("item models:", len(models), "files")


if __name__ == "__main__":
    main()
