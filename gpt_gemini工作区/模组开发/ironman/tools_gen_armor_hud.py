# -*- coding: utf-8 -*-
"""
生成小丑盔甲与技能 HUD 的全部资源：
  - textures/models/armor/joker_layer_1.png  64x32（头盔/胸甲/靴子）
  - textures/models/armor/joker_layer_2.png  64x32（护腿）
  - textures/item/{helmet,chestplate,leggings,boots}.png  16x16 物品图标
  - textures/gui/skill_swing.png / skill_jump.png      32x32 HUD 技能图标
  - models/item/{helmet,chestplate,leggings,boots}.json
运行：python tools_gen_armor_hud.py
"""
import json, math, os, struct, zlib

BASE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(BASE, "src", "main", "resources", "assets", "joker")

T = (0, 0, 0, 0)
RED = (91, 44, 111, 255)      # 紫西装（主色）
DRED = (61, 27, 82, 255)      # 深紫（褶皱/靴口）
BLUE = (30, 132, 73, 255)     # 绿马甲（副色）
DBLUE = (17, 87, 47, 255)     # 深绿衬衫
WHITE = (245, 245, 240, 255)  # 白脸
INK = (26, 26, 26, 255)       # 黑眼妆
WEB = (26, 26, 26, 255)       # 黑（格线）
CYAN = (192, 57, 43, 255)     # 红唇
PANEL = (20, 28, 22, 235)
BORDER = (126, 224, 129, 255)
GREY = (170, 178, 190, 255)


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = [[T for _ in range(w)] for _ in range(h)]

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = c

    def rect(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, c)

    def fill_box(self, x0, y0, x1, y1, c):
        self.rect(x0, y0, x1 - x0 + 1, y1 - y0 + 1, c)

    def save(self, path):
        raw = bytearray()
        for y in range(self.h):
            raw.append(0)
            for x in range(self.w):
                r, g, b, a = self.px[y][x]
                raw += bytes((r & 255, g & 255, b & 255, a & 255))

        def chunk(tag, data):
            c = struct.pack(">I", len(data)) + tag + data
            return c + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        png = b"\x89PNG\r\n\x1a\n"
        png += chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
        png += chunk(b"IEND", b"")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(png)


def card_grid(c, x0, y0, x1, y1, step=4):
    """在指定矩形内画飞牌格线（只画已着色像素上，避免透明区域变黑）。"""
    for y in range(y0 + step - 1, y1 + 1, step):
        for x in range(x0, x1 + 1):
            if c.px[y][x] != T:
                c.set(x, y, WEB)
    for x in range(x0 + step - 1, x1 + 1, step):
        for y in range(y0, y1 + 1):
            if c.px[y][x] != T:
                c.set(x, y, WEB)


def draw_map(c, ox, oy, rows, palette, scale=1):
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch in palette:
                col = palette[ch]
                for dy in range(scale):
                    for dx in range(scale):
                        c.set(ox + i * scale + dx, oy + j * scale + dy, col)


# ---------------- 盔甲贴图（64x32 标准人形铠甲 UV 布局） ----------------
def gen_armor_layers():
    # ---- layer 1：头盔(头+帽) / 胸甲(身+双臂) / 靴子(双腿) ----
    c = Canvas(64, 32)

    # 头部盒 (texOffs 0,0)：整块红底 + 飞牌
    c.fill_box(0, 0, 31, 15, RED)
    card_grid(c, 0, 0, 31, 15)
    # 正面脸在 (8,8)-(16,16)：画大白眼
    eye_rows = [
        ".WW..WW.",
        ".WWW.WWW",
        "..WW.WW.",
    ]
    draw_map(c, 8, 8 + 1, eye_rows, {"W": WHITE})
    # 帽层 (32,0)-(64,16) 保持透明（不加厚层）

    # 躯干盒 (texOffs 16,16)：8x12x4
    c.fill_box(16, 16, 39, 31, RED)
    card_grid(c, 16, 16, 39, 31)
    # 两侧 (16-20 与 28-32, y20-32) 蓝色
    c.fill_box(16, 20, 19, 31, BLUE)
    c.fill_box(28, 20, 31, 31, BLUE)
    # 底面 (28,16)-(36,20) 蓝
    c.fill_box(28, 16, 35, 19, BLUE)
    # 正面蜘蛛标志 (正面区域 x20-28,y20-32，中心约 x24,y25)
    c.rect(23, 24, 2, 5, INK)
    c.rect(22, 25, 4, 1, INK)
    c.rect(21, 26, 6, 1, INK)
    c.rect(22, 28, 4, 1, INK)

    # 双臂盒 (texOffs 40,16)：4x12x4
    c.fill_box(40, 16, 55, 31, RED)
    card_grid(c, 40, 16, 55, 31)
    # 手臂下 4 行为蓝色手套
    c.fill_box(40, 28, 55, 31, BLUE)

    # 双腿盒 (texOffs 0,16)：4x12x4 —— layer_1 只给靴子用，上半透明只画靴子
    c.fill_box(0, 28, 15, 31, RED)      # 靴身
    c.fill_box(0, 28, 15, 28, DRED)     # 靴口
    c.fill_box(8, 16, 11, 19, RED)      # 脚底面
    c.save(os.path.join(RES, "textures", "models", "armor", "joker_layer_1.png"))

    # ---- layer 2：护腿（腰部 + 双腿上段） ----
    c2 = Canvas(64, 32)
    # 躯干下缘（腰部）：y28..32 各面
    c2.fill_box(16, 28, 39, 31, BLUE)
    # 双腿上段 9 行（y20..28），留出底部给靴子
    c2.fill_box(0, 20, 15, 28, BLUE)
    card_grid(c2, 0, 20, 15, 28)
    # 腿顶面
    c2.fill_box(4, 16, 7, 19, BLUE)
    c2.save(os.path.join(RES, "textures", "models", "armor", "joker_layer_2.png"))


# ---------------- 物品图标（16x16） ----------------
ICON_HELMET = [
    "................",
    ".....RRRRRR.....",
    "...RRRRRRRRRR...",
    "..RRRRRRRRRRRR..",
    "..RRWWRRRRWWRR..",
    ".RRRWWWRRWWWRRR.",
    ".RRRWWWRRWWWRRR.",
    ".RRRWWWRRWWWRRR.",
    ".RRRRRRRRRRRRRR.",
    "..RRRRRRRRRRRR..",
    "..RRRRRRRRRRRR..",
    "...RRRRRRRRRR...",
    "....RRRRRRRR....",
    ".....RRRRRR.....",
    "......RRRR......",
    "................",
]

ICON_CHEST = [
    "................",
    ".BBB......BBB...",
    "BBRRRBBBBRRRBB..",
    "BRRRRRRRRRRRRRB.",
    "BRRRRRRRRRRRRRB.",
    "BRRRRRKKRRRRRB..",
    "BRRRRKRKKRRRRB..",
    ".RRRRKRKKRRRR...",
    ".RRRRKKKKRRRR...",
    ".RRRRRRRRRRRR...",
    "..RRRRRRRRRR....",
    "..BBBBBBBBBB....",
    "...BBBBBBBB.....",
    "................",
    "................",
    "................",
]

ICON_LEGS = [
    "................",
    "...RRRRRRRRRR...",
    "...BBBBBBBBBB...",
    "...BBBBB.BBBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...BBBB...BBB...",
    "...DDDD...DDD...",
    "...DDDD...DDD...",
    "................",
    "................",
]

ICON_BOOTS = [
    "................",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRR.....RRR...",
    "..RRRR...RRRR...",
    "..RRRRR.RRRRR...",
    "..DRRRR.DRRRR...",
    "..DDDDD.DDDDD...",
    "................",
    "................",
    "................",
    "................",
]


def gen_item_icons():
    pal = {"R": RED, "D": DRED, "B": BLUE, "W": WHITE, "K": INK}
    for name, rows in (("helmet", ICON_HELMET), ("chestplate", ICON_CHEST),
                       ("leggings", ICON_LEGS), ("boots", ICON_BOOTS)):
        c = Canvas(16, 16)
        draw_map(c, 0, 0, rows, pal)
        c.save(os.path.join(RES, "textures", "item", name + ".png"))


def gen_item_models():
    for name in ("helmet", "chestplate", "leggings", "boots"):
        model = {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "joker:item/" + name},
        }
        path = os.path.join(RES, "models", "item", name + ".json")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            json.dump(model, f, ensure_ascii=False, indent=2)


# ---------------- HUD 技能图标（32x32） ----------------
def panel():
    c = Canvas(32, 32)
    # 圆角深色底板 + 亮蓝描边
    for y in range(32):
        for x in range(32):
            if (x in (0, 31) or y in (0, 31)) and (x in (0, 31) and y in (0, 31)):
                continue
            inside = 1 <= x <= 30 and 1 <= y <= 30
            if not inside:
                continue
            on_border = x <= 1 or x >= 30 or y <= 1 or y >= 30
            # 圆角切角
            if (x + y < 2) or (x + (30 - y) < 2) or ((30 - x) + y < 2) or ((30 - x) + (30 - y) < 2):
                continue
            c.set(x, y, BORDER if on_border else PANEL)
    return c


def gen_hud_swing():
    c = panel()
    cx, cy = 15.5, 15.5
    # 8 根辐条
    for k in range(8):
        ang = k * math.pi / 4 + math.pi / 8
        for r in range(2, 13):
            x = int(round(cx + math.cos(ang) * r))
            y = int(round(cy + math.sin(ang) * r))
            c.set(x, y, WHITE)
    # 3 圈同心飞牌
    for rad in (5, 9, 12.5):
        steps = int(rad * 8)
        for i in range(steps + 1):
            ang = 2 * math.pi * i / max(1, steps)
            x = int(round(cx + math.cos(ang) * rad))
            y = int(round(cy + math.sin(ang) * rad))
            c.set(x, y, WHITE if rad < 12 else CYAN)
    c.set(15, 15, WHITE)
    c.set(16, 15, WHITE)
    c.set(15, 16, WHITE)
    c.set(16, 16, WHITE)
    c.save(os.path.join(RES, "textures", "gui", "skill_swing.png"))


ICON_JUMP = [
    ".......WW.......",
    "......WWWW......",
    ".....WWWWWW.....",
    "....WWWWWWWW....",
    "...WWW.WW.WWW...",
    "..WW...WW...WW..",
    ".WW....WW....WW.",
    ".......WW.......",
    ".......WW.......",
    ".......WW.......",
    ".......WW.......",
    ".......WW.......",
    ".......WW.......",
    ".......WW.......",
    "......GGGG......",
    "................",
]


def gen_hud_jump():
    c = panel()
    draw_map(c, 0, 0, ICON_JUMP, {"W": CYAN, "G": GREY}, scale=2)
    c.save(os.path.join(RES, "textures", "gui", "skill_jump.png"))


def main():
    gen_armor_layers()
    gen_item_icons()
    gen_item_models()
    gen_hud_swing()
    gen_hud_jump()
    print("armor layers :", "textures/models/armor/joker_layer_1.png, joker_layer_2.png")
    print("item icons   :", "textures/item/{helmet,chestplate,leggings,boots}.png")
    print("item models  :", "models/item/{helmet,chestplate,leggings,boots}.json")
    print("hud icons    :", "textures/gui/skill_swing.png, skill_jump.png")


if __name__ == "__main__":
    main()
