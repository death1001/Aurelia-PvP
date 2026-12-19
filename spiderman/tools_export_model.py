# -*- coding: utf-8 -*-
"""
把方块蜘蛛侠的拼装数据导出成 Geckolib 资源：
  - assets/spiderman/geo/entity/spiderman.json   （带骨骼分组的模型）
  - assets/spiderman/animations/entity/spiderman.json （6 条滑稽动画）
  - assets/spiderman/textures/entity/spiderman.png    （调色板纹理，纯标准库生成）

方块定义镜像自 ../gen.py（史蒂夫比例 头8:身12:腿12）。
运行：python tools_export_model.py
"""
import json, os, struct, zlib

BASE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(BASE, "src", "main", "resources", "assets", "spiderman")

# ---------- 调色板 ----------
# 每种颜色一块 32x32，纹理 192x32。cube 的 uv 指向色块左上角，
# 单面采样区域 <= 17x12，均落在色块内 => 纯色无串色。
PALETTE = [
    (0xC8, 0x32, 0x3F),  # 0 RED  红
    (0x90, 0x20, 0x2C),  # 1 DARKRED 深红（褶皱）
    (0x2B, 0x4F, 0x98),  # 2 BLUE 蓝
    (0x1C, 0x33, 0x63),  # 3 DARKBLUE 深蓝（战靴）
    (0xF6, 0xF7, 0xFB),  # 4 WHITE 白（眼白）
    (0x13, 0x13, 0x13),  # 5 BLACK 黑（眼圈/蜘蛛）
]
RED, DARKRED, BLUE, DARKBLUE, WHITE, BLACK = range(6)
CELL = 32

# ---------- 方块收集 ----------
# 每条: (bone, x0,x1, y0,y1, z0,z1, colorIndex)
cubes = []

def add(bone, x0, x1, y0, y1, z0, z1, col):
    cubes.append((bone, x0, x1, y0, y1, z0, z1, col))

# 腿（12 格，脚底 2 格深蓝战靴）—— pivot 在髋部
add("legLeft", -6, -1, 0, 1, -3, 3, DARKBLUE)
add("legLeft", -6, -1, 2, 11, -3, 3, BLUE)
add("legRight", 1, 6, 0, 1, -3, 3, DARKBLUE)
add("legRight", 1, 6, 2, 11, -3, 3, BLUE)

# 躯干（12 格，红上蓝下，分界 y17）
add("body", -7, 7, 12, 16, -4, 4, BLUE)
add("body", -7, 7, 17, 23, -4, 4, RED)
# 黑色腰带
add("body", -7, 7, 12, 12, -4, 4, BLACK)
add("belly", -8, 8, 12, 12, 5, 7, BLACK)

# 大肚子赘肉（游泳圈）—— 独立骨骼，可做呼吸/拍肚子动画
add("belly", -8, 8, 13, 14, 5, 6, RED)
add("belly", -8, 8, 15, 21, 5, 8, RED)
add("belly", -8, 8, 22, 23, 5, 6, RED)
# 褶皱
add("belly", -8, 8, 15, 15, 8, 8, DARKRED)
add("belly", -8, 8, 21, 21, 8, 8, DARKRED)
add("belly", -8, -6, 18, 18, 8, 8, DARKRED)
add("belly", 6, 8, 18, 18, 8, 8, DARKRED)

# 手臂（红肩 + 蓝前臂 + 红拳）
add("armLeft", -11, -8, 18, 23, -3, 3, RED)
add("armLeft", -11, -8, 14, 17, -3, 3, BLUE)
add("armLeft", -11, -8, 12, 13, -3, 3, RED)
add("armRight", 8, 11, 18, 23, -3, 3, RED)
add("armRight", 8, 11, 14, 17, -3, 3, BLUE)
add("armRight", 8, 11, 12, 13, -3, 3, RED)

# 头（8 格）
add("head", -4, 4, 24, 31, -4, 4, RED)

# ---------- 面部像素（眼睛）----------
def paint_eyes():
    # 与 gen.py 的 paintFace 一致：x -4..4, y 25..30, 画在 z=5（外凸一层）
    painted = {}
    for x in range(-4, 5):
        for y in range(25, 31):
            col = None
            for s in (-1, 1):
                ex = s * 2.2 + s * 0.15 * (y - 27.5)
                dw = abs(x - ex) <= 1.5 and abs(y - 27.5) <= 1.8
                db = abs(x - ex) <= 2.3 and abs(y - 27.5) <= 2.6
                if dw:
                    col = WHITE
                    break
                elif db:
                    col = BLACK
            if col is not None:
                painted[(x, y)] = col
    # 逐像素合并成水平连续段，减少 cube 数量
    emit_runs(painted, "head", 5)

SPIDER = [
    "..#####..",
    ".##...##.",
    "##..#..##",
    ".##.#.##.",
    "..#####..",
    "...#.#...",
    "..#...#..",
]

def paint_spider():
    painted = {}
    for r, row in enumerate(SPIDER):
        for c, ch in enumerate(row):
            if ch == "#":
                x, y = c - 4, 21 - r
                painted[(x, y)] = BLACK
    emit_runs(painted, "belly", 9)  # 肚子最前面外凸一层
    emit_runs(painted, "body", -5)  # 背后（torso 后面一层）

def emit_runs(painted, bone, z):
    # 按 y 分组，把同一行连续 x 合并成一个 cube
    rows = {}
    for (x, y), col in painted.items():
        rows.setdefault(y, []).append((x, col))
    for y, cells in rows.items():
        cells.sort()
        i = 0
        while i < len(cells):
            x0, col = cells[i]
            x1 = x0
            j = i + 1
            while j < len(cells) and cells[j][1] == col and cells[j][0] == x1 + 1:
                x1 = cells[j][0]
                j += 1
            add(bone, x0, x1, y, y, z, z, col)
            i = j

paint_eyes()
paint_spider()

# ---------- 骨骼枢轴 ----------
PIVOTS = {
    "body":     [0.0, 12.0, 0.0],
    "belly":    [0.0, 16.0, 4.0],
    "head":     [0.0, 24.0, 0.0],
    "armLeft":  [-9.5, 23.0, 0.0],
    "armRight": [9.5, 23.0, 0.0],
    "legLeft":  [-3.5, 12.0, 0.0],
    "legRight": [3.5, 12.0, 0.0],
}
BONES = ["body", "belly", "head", "armLeft", "armRight", "legLeft", "legRight"]

# 骨骼层级：body 为根，其余全部挂到 body 下。
# 缺 parent 时各骨骼平级，victory 的 body 转 360° 只有躯干转、头/四肢不跟随，整体会散架。
PARENTS = {
    "body": None,
    "belly": "body", "head": "body",
    "armLeft": "body", "armRight": "body",
    "legLeft": "body", "legRight": "body",
}

def build_geo():
    bones = []
    for name in BONES:
        b = {"name": name, "pivot": PIVOTS[name], "cubes": []}
        if PARENTS[name] is not None:
            b["parent"] = PARENTS[name]
        for (bone, x0, x1, y0, y1, z0, z1, col) in cubes:
            if bone != name:
                continue
            origin = [x0, y0, z0]
            size = [x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1]
            b["cubes"].append({
                "origin": origin,
                "size": size,
                "uv": [col * CELL, 0],
            })
        bones.append(b)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.spiderman",
                "texture_width": len(PALETTE) * CELL,
                "texture_height": CELL,
            },
            "bones": bones,
        }],
    }

# ---------- 6 条滑稽动画 ----------
def build_anims():
    A = {}
    A["idle"] = {
        "loop": True, "animation_length": 2.0,
        "bones": {
            "belly": {"scale": {"0.0": [1, 1, 1], "1.0": [1.06, 0.95, 1.06], "2.0": [1, 1, 1]}},
            "head": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 6, 0], "2.0": [0, 0, 0]}},
        },
    }
    A["walk"] = {
        "loop": True, "animation_length": 1.0,
        "bones": {
            "legLeft":  {"rotation": {"0.0": [30, 0, 0], "0.5": [-30, 0, 0], "1.0": [30, 0, 0]}},
            "legRight": {"rotation": {"0.0": [-30, 0, 0], "0.5": [30, 0, 0], "1.0": [-30, 0, 0]}},
            "armLeft":  {"rotation": {"0.0": [-25, 0, 0], "0.5": [25, 0, 0], "1.0": [-25, 0, 0]}},
            "armRight": {"rotation": {"0.0": [25, 0, 0], "0.5": [-25, 0, 0], "1.0": [25, 0, 0]}},
            "body": {"position": {"0.0": [0, 0, 0], "0.25": [0, 1, 0], "0.5": [0, 0, 0], "0.75": [0, 1, 0], "1.0": [0, 0, 0]}},
        },
    }
    A["attack"] = {
        "loop": False, "animation_length": 0.8,
        "bones": {
            "armRight": {"rotation": {"0.0": [0, 0, 0], "0.25": [-120, 0, 0], "0.55": [60, 0, 0], "0.8": [0, 0, 0]}},
            "body": {"rotation": {"0.0": [0, 0, 0], "0.3": [0, -12, 0], "0.8": [0, 0, 0]}},
        },
    }
    A["hurt"] = {
        "loop": False, "animation_length": 0.5,
        "bones": {
            "body": {"rotation": {"0.0": [0, 0, 0], "0.15": [-22, 0, 0], "0.5": [0, 0, 0]}},
            "head": {"rotation": {"0.0": [0, 0, 0], "0.15": [-15, 0, 0], "0.5": [0, 0, 0]}},
        },
    }
    A["taunt"] = {
        "loop": False, "animation_length": 1.4,
        "bones": {
            "armRight": {"rotation": {"0.0": [0, 0, 0], "0.35": [-95, 0, 0], "0.7": [-70, 0, 0], "1.4": [0, 0, 0]}},
            "belly": {"scale": {"0.0": [1, 1, 1], "0.5": [1.1, 0.9, 1.1], "0.7": [1, 1, 1], "0.9": [1.08, 0.92, 1.08], "1.4": [1, 1, 1]}},
            "head": {"rotation": {"0.0": [0, 0, 0], "0.5": [0, -15, 0], "1.0": [0, 15, 0], "1.4": [0, 0, 0]}},
        },
    }
    A["victory"] = {
        "loop": False, "animation_length": 2.0,
        "bones": {
            "body": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 180, 0], "2.0": [0, 360, 0]}},
            "armLeft":  {"rotation": {"0.0": [0, 0, 0], "0.5": [-150, 0, 0], "2.0": [-150, 0, 0]}},
            "armRight": {"rotation": {"0.0": [0, 0, 0], "0.5": [-150, 0, 0], "2.0": [-150, 0, 0]}},
            "belly": {"scale": {"0.0": [1, 1, 1], "0.5": [1.08, 0.94, 1.08], "1.0": [1, 1, 1], "1.5": [1.08, 0.94, 1.08], "2.0": [1, 1, 1]}},
        },
    }
    return {"format_version": "1.8.0", "animations": A}

# ---------- 纯标准库写 PNG ----------
def write_png(path, width, height, pixel_fn):
    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter type 0
        for x in range(width):
            r, g, b = pixel_fn(x, y)
            raw += bytes((r, g, b))
    def chunk(tag, data):
        c = struct.pack(">I", len(data)) + tag + data
        c += struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        return c
    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)

def palette_pixel(x, y):
    idx = min(x // CELL, len(PALETTE) - 1)
    return PALETTE[idx]

# ---------- 写出 ----------
def main():
    os.makedirs(os.path.join(RES, "geo", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "animations", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "entity"), exist_ok=True)

    geo_path = os.path.join(RES, "geo", "entity", "spiderman.json")
    with open(geo_path, "w", encoding="utf-8") as f:
        json.dump(build_geo(), f, ensure_ascii=False, indent=2)

    anim_path = os.path.join(RES, "animations", "entity", "spiderman.json")
    with open(anim_path, "w", encoding="utf-8") as f:
        json.dump(build_anims(), f, ensure_ascii=False, indent=2)

    tex_path = os.path.join(RES, "textures", "entity", "spiderman.png")
    write_png(tex_path, len(PALETTE) * CELL, CELL, palette_pixel)

    print("geo.json   :", geo_path, "| cubes:", len(cubes))
    for name in BONES:
        n = sum(1 for c in cubes if c[0] == name)
        print(f"   {name:10s}: {n} cubes")
    print("animation  :", anim_path, "| 6 animations")
    print("texture    :", tex_path, f"| {len(PALETTE)*CELL}x{CELL}")

if __name__ == "__main__":
    main()
