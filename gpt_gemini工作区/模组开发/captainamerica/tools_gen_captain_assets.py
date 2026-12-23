# -*- coding: utf-8 -*-
"""生成美国队长实体调色板贴图、盾牌贴图/几何/动画与物品模型。"""
import json, os, sys
BASE = os.path.dirname(os.path.abspath(__file__))
GAME_DIR = os.path.abspath(os.path.join(BASE, "..", "..", "..", ".."))  # .../测试2
sys.path.insert(0, os.path.join(GAME_DIR, "marvel-voxel"))
from png_util import read_png, write_png

RES = os.path.join(BASE, "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "captainamerica")
VOXEL = os.path.join(GAME_DIR, "marvel-voxel", "out", "captain_america")
SKIN = r"D:\lumen-skin-202612230406-fcb6af4b.png"

def ensure(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p

# 1) 实体 352x32 调色板：沿用铁侠 geo 的 6 个色位，换美国队长蓝/红/白配色
pal = [
    (46, 102, 172, 255),   # 0 主蓝（原红甲）
    (29, 70, 124, 255),    # 1 深蓝
    (205, 40, 46, 255),    # 2 红（原金）
    (152, 24, 30, 255),    # 3 深红
    (246, 246, 242, 255),  # 4 白
    (18, 26, 40, 255),     # 5 深蓝黑描边
]
p = ensure(os.path.join(ASSETS, "textures", "entity", "captain_america.png"))
w, h, px = read_png(p)
rows = [[pal[min(5, x // 32)] for x in range(w)] for y in range(h)]
write_png(p, rows)
print("entity palette ->", w, h)

# 2) 玩家 64x64 皮肤副本（供资源/预览留档）
ensure(os.path.join(ASSETS, "textures", "skin", "captain_america_skin.png"))
sw, sh, spx = read_png(SKIN)
write_png(os.path.join(ASSETS, "textures", "skin", "captain_america_skin.png"), spx)
print("skin copy ->", sw, sh)

# 3) 盾牌 32x32 像素贴图（实体 + 物品）
shield = read_png(os.path.join(VOXEL, "captain-shield.png"))
for rel in ("textures/entity/captain_shield.png", "textures/item/shield.png"):
    write_png(ensure(os.path.join(ASSETS, rel)), shield[2])
print("shield texture ->", shield[0], shield[1])

# 4) 盾牌 Geckolib 几何（正面 UV 整张 32x32 圆形贴图）
geo = {
    "format_version": "1.12.0",
    "minecraft:geometry": [{
        "description": {
            "identifier": "geometry.captain_shield",
            "texture_width": 32, "texture_height": 32,
            "visible_bounds_width": 2, "visible_bounds_height": 2,
            "visible_bounds_offset": [0, 0, 0]
        },
        "bones": [{
            "name": "shield",
            "cubes": [
                {"origin": [-7, -7, -0.5], "size": [14, 14, 1], "uv": [0, 0]}
            ]
        }]
    }]
}
json.dump(geo, open(ensure(os.path.join(ASSETS, "geo/entity/captain_shield.json")), "w", encoding="utf-8"),
          ensure_ascii=False, indent=2)

anim = {
    "format_version": "1.8.0",
    "animations": {
        "spin": {
            "loop": True, "animation_length": 0.6,
            "bones": {"shield": {"rotation": {"0.0": [0, 0, 0], "0.3": [0, 180, 0], "0.6": [0, 360, 0]}}}
        }
    }
}
json.dump(anim, open(ensure(os.path.join(ASSETS, "animations/entity/captain_shield.json")), "w", encoding="utf-8"),
          ensure_ascii=False, indent=2)

# 5) 物品模型
for name, tex in [("shield", "captainamerica:item/shield"), ("morpher", "captainamerica:item/morpher"),
                  ("ration", "captainamerica:item/ration")]:
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": tex}}
    json.dump(model, open(ensure(os.path.join(ASSETS, "models/item/" + name + ".json")), "w", encoding="utf-8"),
              ensure_ascii=False, indent=2)

# 6) 语言文件
lang_zh = {
    "itemGroup.captainamerica": "美国队长",
    "item.captainamerica.morpher": "美国队长变身器",
    "item.captainamerica.ration": "能量棒",
    "item.captainamerica.shield": "振金盾牌（史诗战斗武器）",
    "item.captainamerica.spawn_egg": "美国队长刷怪蛋",
    "entity.captainamerica.captain_america": "美国队长",
    "entity.captainamerica.captain_shield": "振金盾牌",
    "key.categories.captainamerica.shield": "美国队长 · 盾牌技能",
    "key.captainamerica.throw": "回旋飞盾 (Z)",
    "key.captainamerica.wall": "壁垒护盾 (X)",
    "key.captainamerica.bounce": "振金弹跳 (C)",
    "skill.captainamerica.rush": "奔袭擒抱",
    "skill.captainamerica.parry": "格斗卸力",
    "skill.captainamerica.rally": "集结号令",
    "skill.captainamerica.throw": "回旋飞盾",
    "skill.captainamerica.wall": "壁垒护盾",
    "skill.captainamerica.bounce": "振金弹跳",
    "tip.captainamerica.shield": "§e持盾按 Z / X / C 释放振金盾牌技；未持盾按 V / B / R 释放身体格斗技",
}
json.dump(lang_zh, open(ensure(os.path.join(ASSETS, "lang/zh_cn.json")), "w", encoding="utf-8"),
          ensure_ascii=False, indent=2)
lang_en = {
    "item.captainamerica.morpher": "Captain America Morpher",
    "item.captainamerica.ration": "Energy Bar",
    "item.captainamerica.shield": "Vibranium Shield (Epic Fight Weapon)",
    "entity.captainamerica.captain_america": "Captain America",
    "key.categories.captainamerica.shield": "Captain America Shield Skills",
}
json.dump(lang_en, open(ensure(os.path.join(ASSETS, "lang/en_us.json")), "w", encoding="utf-8"),
          ensure_ascii=False, indent=2)
print("assets generated")
