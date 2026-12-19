"""把蜘蛛侠实体 geo 转换成 Geckolib 盔甲 geo（直接把建模套到变身玩家身上）。

Geckolib GeoArmorRenderer 要求骨骼名固定：
  armorHead / armorBody / armorRightArm / armorLeftArm /
  armorRightLeg / armorLeftLeg / armorRightBoot / armorLeftBoot
每个槽位只显示对应骨骼，因此按部位把 cube 分配到这些骨骼。
坐标沿用 Geckolib 的 1/16 方块像素约定（与原 geo 完全一致）。

朝向修正（“玩家变身的蜘蛛侠模型脸反了”）：
  实体 geo 是面朝 +Z 建模的（眼睛/肚子都在 +Z 侧），而玩家骨骼正面朝 -Z，
  GeoArmorRenderer 没有实体的那圈 180° 修正。这里把整个网格绕竖轴（json x=0.5, z=0）旋转 180°：
    - 位置：origin.x' = 1 - (ox + sx)，origin.z' = -(oz + sz)
    - 左右臂/腿的 cube 来源对调（旋转后仍落在玩家同侧）
    - box-UV 展开成逐面 UV（uv + uv_size），按 Geckolib 的面朝向规则重排/翻转，
      保证每个面贴图随几何一起旋转（数学上等价于刚体旋转）。
"""
import json
import math
import os

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                   "src", "main", "resources", "assets", "spiderman")
SRC = os.path.join(RES, "geo", "entity", "spiderman.json")
DST = os.path.join(RES, "geo", "item", "spiderman_armor.json")

FACES = ["west", "east", "north", "south", "up", "down"]


# ---------------------------------------------------------------------------
# Geckolib 烘焙规则（4.8.6，BakedModelFactory）：box-UV 每面矩形 + 面顶点顺序
# ---------------------------------------------------------------------------
def _floor_size(size):
    return (math.floor(size[0]), math.floor(size[1]), math.floor(size[2]))


def box_rect(uv, size, face):
    """box-UV(u,v) 与尺寸 -> 该面的 (u, v, w, h) 矩形（down 面高为负，Geckolib 原样）。"""
    u, v = uv[0], uv[1]
    w, h, d = _floor_size(size)
    if face == "west":
        return (u + d + w, v + d, d, h)
    if face == "east":
        return (u, v + d, d, h)
    if face == "north":
        return (u + d, v + d, w, h)
    if face == "south":
        return (u + 2 * d + w, v + d, w, h)
    if face == "up":
        return (u + d, v, w, d)
    if face == "down":
        return (u + d + w, v + d, w, -d)
    raise ValueError(face)


# 烘焙后的“内部/渲染”坐标：x = -(json x)，y = json y，z = json z（像素单位）
def _bounds(origin, size):
    ox, oy, oz = origin
    sx, sy, sz = size
    return {"x0": -(ox + sx), "x1": -ox, "y0": oy, "y1": oy + sy, "z0": oz, "z1": oz + sz}


# Geckolib VertexSet / GeoQuad 的顶点顺序（x0 = minX, x1 = maxX ...）
_QUAD_ORDER = {
    "west": lambda b: [(b["x0"], b["y1"], b["z1"]), (b["x0"], b["y1"], b["z0"]),
                       (b["x0"], b["y0"], b["z0"]), (b["x0"], b["y0"], b["z1"])],
    "east": lambda b: [(b["x1"], b["y1"], b["z0"]), (b["x1"], b["y1"], b["z1"]),
                       (b["x1"], b["y0"], b["z1"]), (b["x1"], b["y0"], b["z0"])],
    "north": lambda b: [(b["x0"], b["y1"], b["z0"]), (b["x1"], b["y1"], b["z0"]),
                        (b["x1"], b["y0"], b["z0"]), (b["x0"], b["y0"], b["z0"])],
    "south": lambda b: [(b["x1"], b["y1"], b["z1"]), (b["x0"], b["y1"], b["z1"]),
                        (b["x0"], b["y0"], b["z1"]), (b["x1"], b["y0"], b["z1"])],
    "up": lambda b: [(b["x0"], b["y1"], b["z1"]), (b["x1"], b["y1"], b["z1"]),
                     (b["x1"], b["y1"], b["z0"]), (b["x0"], b["y1"], b["z0"])],
    "down": lambda b: [(b["x0"], b["y0"], b["z0"]), (b["x1"], b["y0"], b["z0"]),
                       (b["x1"], b["y0"], b["z1"]), (b["x0"], b["y0"], b["z1"])],
}


def _r(v):
    v = round(v, 6)
    return 0.0 if v == 0 else v


def _sim_box_quads(cube):
    """用 Geckolib 规则把 box-UV 方块展开成每面 4 个 (顶点位置, (u,v))。"""
    b = _bounds(cube["origin"], cube["size"])
    out = {}
    for f in FACES:
        ru, rv, rw, rh = box_rect(cube["uv"], cube["size"], f)
        pos = _QUAD_ORDER[f](b)
        # GeoQuad.build（Rotation.NONE / 非 mirror）：v0=(u2,vt) v1=(u1,vt) v2=(u1,vb) v3=(u2,vb)
        uvs = [(ru + rw, rv), (ru, rv), (ru, rv + rh), (ru + rw, rv + rh)]
        out[f] = [(tuple(_r(v) for v in p), (_r(u), _r(vv))) for p, (u, vv) in zip(pos, uvs)]
    return out


def _sim_face_quads(cube):
    """用 Geckolib 规则把逐面 UV 方块展开成每面 4 个 (顶点位置, (u,v))，用于回验。"""
    b = _bounds(cube["origin"], cube["size"])
    out = {}
    for f in FACES:
        d = cube["uv"][f]
        ua, va = d["uv"]
        du, dv = d["uv_size"]
        pos = _QUAD_ORDER[f](b)
        uvs = [(ua + du, va), (ua, va), (ua, va + dv), (ua + du, va + dv)]
        out[f] = [(tuple(_r(v) for v in p), (_r(u), _r(vv))) for p, (u, vv) in zip(pos, uvs)]
    return out


def _rot(p):
    """绕竖轴旋转 180°：json 轴心 (0.5, 0) == 渲染空间轴心 (-0.5, 0)。"""
    x, y, z = p
    return (-1.0 - x, y, -z)


def _face_of(points, nb):
    xs = [p[0] for p in points]
    ys = [p[1] for p in points]
    zs = [p[2] for p in points]
    if all(abs(x - nb["x0"]) < 1e-6 for x in xs):
        return "west"
    if all(abs(x - nb["x1"]) < 1e-6 for x in xs):
        return "east"
    if all(abs(z - nb["z0"]) < 1e-6 for z in zs):
        return "north"
    if all(abs(z - nb["z1"]) < 1e-6 for z in zs):
        return "south"
    if all(abs(y - nb["y1"]) < 1e-6 for y in ys):
        return "up"
    if all(abs(y - nb["y0"]) < 1e-6 for y in ys):
        return "down"
    raise AssertionError("rotated quad does not lie on any cube face")


def rotate_cube_180(cube):
    """把 box-UV 方块绕竖轴旋转 180°，输出逐面 UV 的新方块。"""
    if not isinstance(cube["uv"], (list, tuple)):
        raise ValueError("expected box-UV cube")
    old = _sim_box_quads(cube)
    ox, oy, oz = cube["origin"]
    sx, sy, sz = cube["size"]
    new_origin = [1 - ox - sx, oy, -(oz + sz)]
    new_size = [sx, sy, sz]
    nb = _bounds(new_origin, new_size)

    moved = {}
    for quad in old.values():
        pts = [_rot(p) for p, _ in quad]
        nf = _face_of(pts, nb)
        assert nf not in moved, "two faces mapped to same direction"
        moved[nf] = [(tuple(_r(v) for v in _rot(p)), uv) for p, uv in quad]
    assert len(moved) == 6, moved.keys()

    face_uv = {}
    for f in FACES:
        order = [tuple(_r(v) for v in p) for p in _QUAD_ORDER[f](nb)]  # 新方块该面的顶点顺序
        lookup = {p: uv for p, uv in moved[f]}
        assert len(lookup) == 4, f
        p0, p1, p2, p3 = (lookup[p] for p in order)
        ua = p1[0]               # v1 -> (ua, va)
        va = p0[1]               # v0 -> (ua+du, va)
        du = p0[0] - ua
        dv = p2[1] - va          # v2 -> (ua, va+dv)
        assert abs(p3[0] - (ua + du)) < 1e-6 and abs(p3[1] - (va + dv)) < 1e-6, (f, p3)
        assert abs(p1[1] - va) < 1e-6 and abs(p2[0] - ua) < 1e-6
        face_uv[f] = {"uv": [_r(ua), _r(va)], "uv_size": [_r(du), _r(dv)]}

    new_cube = {"origin": [_r(v) for v in new_origin],
                "size": [_r(v) for v in new_size],
                "uv": face_uv}

    # 回验：逐面 UV 重新烘焙的结果 == 旋转后的原 quad
    sim = _sim_face_quads(new_cube)
    for f in FACES:
        a = sorted((p, uv) for p, uv in sim[f])
        b = sorted((p, uv) for p, uv in moved[f])
        assert a == b, (f, a, b)
    return new_cube


# ---------------------------------------------------------------------------
# 骨骼拆分
# ---------------------------------------------------------------------------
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

    # 先旋转 180°（位置/贴图随几何一起转），再按部位分配到盔甲骨骼：
    # 旋转后左右对调，所以右臂取原 armRight、左臂取原 armLeft（腿部同理）。
    head = [rotate_cube_180(c) for c in cubes_of(geo, "head")]
    body = [rotate_cube_180(c) for c in (cubes_of(geo, "body") + cubes_of(geo, "belly"))]
    right_arm = [rotate_cube_180(c) for c in cubes_of(geo, "armRight")]
    left_arm = [rotate_cube_180(c) for c in cubes_of(geo, "armLeft")]
    right_leg = [rotate_cube_180(c) for c in cubes_of(geo, "legRight")]
    left_leg = [rotate_cube_180(c) for c in cubes_of(geo, "legLeft")]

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
                "texture_width": g["description"].get("texture_width", 192),
                "texture_height": g["description"].get("texture_height", 32),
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
    print("armor geo:", DST, "|", len(bones), "bones |", total, "cubes | face-UV rotated 180deg")


if __name__ == "__main__":
    main()
