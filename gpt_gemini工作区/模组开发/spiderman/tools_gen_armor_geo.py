"""把蜘蛛侠实体 geo 转换成 Geckolib 盔甲 geo（直接把建模套到变身玩家身上）。

Geckolib GeoArmorRenderer 要求骨骼名固定：
  armorHead / armorBody / armorRightArm / armorLeftArm /
  armorRightLeg / armorLeftLeg / armorRightBoot / armorLeftBoot
每个槽位只显示对应骨骼，因此按部位把 cube 分配到这些骨骼。
坐标沿用 Geckolib 的 1/16 方块像素约定（与原 geo 完全一致）。
"""
import json
import os

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                   "src", "main", "resources", "assets", "spiderman")
SRC = os.path.join(RES, "geo", "entity", "spiderman.json")
DST = os.path.join(RES, "geo", "item", "spiderman_armor.json")


def cubes_of(geo, name):
    for b in geo["minecraft:geometry"][0]["bones"]:
        if b["name"] == name:
            return [dict(c) for c in b.get("cubes", [])]
    return []


def bone(name, parent=None, pivot=(0, 24, 0), cubes=None):
    b = {"name": name, "pivot": list(pivot)}
    if parent:
        b["parent"] = parent
    b["cubes"] = cubes or []
    return b


def below(cubes, y):
    return [c for c in cubes if c["origin"][1] < y]


def at_or_above(cubes, y):
    return [c for c in cubes if c["origin"][1] >= y]


def main():
    with open(SRC, encoding="utf-8") as f:
        geo = json.load(f)
    g = geo["minecraft:geometry"][0]

    head = cubes_of(geo, "head")
    body = cubes_of(geo, "body") + cubes_of(geo, "belly")
    # 原 geo 中 armLeft/legLeft 位于 -X，对应玩家右侧（Minecraft 模型约定）
    right_arm = cubes_of(geo, "armLeft")
    left_arm = cubes_of(geo, "armRight")
    right_leg = cubes_of(geo, "legLeft")
    left_leg = cubes_of(geo, "legRight")

    bones = [
        bone("bipedHead", pivot=(0, 24, 0)),
        bone("armorHead", "bipedHead", (0, 24, 0), head),
        bone("bipedBody", pivot=(0, 24, 0)),
        bone("armorBody", "bipedBody", (0, 24, 0), body),
        bone("bipedRightArm", pivot=(-4, 22, 0)),
        bone("armorRightArm", "bipedRightArm", (-4, 22, 0), right_arm),
        bone("bipedLeftArm", pivot=(4, 22, 0)),
        bone("armorLeftArm", "bipedLeftArm", (4, 22, 0), left_arm),
        bone("bipedRightLeg", pivot=(-1.9, 12, 0)),
        bone("armorRightLeg", "bipedRightLeg", (-1.9, 12, 0), at_or_above(right_leg, 2)),
        bone("armorRightBoot", "bipedRightLeg", (-1.9, 12, 0), below(right_leg, 2)),
        bone("bipedLeftLeg", pivot=(1.9, 12, 0)),
        bone("armorLeftLeg", "bipedLeftLeg", (1.9, 12, 0), at_or_above(left_leg, 2)),
        bone("armorLeftBoot", "bipedLeftLeg", (1.9, 12, 0), below(left_leg, 2)),
    ]

    out = {
        "format_version": g.get("format_version", "1.8.0"),
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.spiderman_armor",
                "texture_width": 192,
                "texture_height": 32,
                "visible_bounds_width": 4,
                "visible_bounds_height": 3.5,
                "visible_bounds_offset": [0, 1.25, 0],
            },
            "bones": bones,
        }],
    }
    os.makedirs(os.path.dirname(DST), exist_ok=True)
    with open(DST, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=2)
    total = sum(len(b["cubes"]) for b in bones)
    print("armor geo:", DST, "|", len(bones), "bones |", total, "cubes")


if __name__ == "__main__":
    main()
