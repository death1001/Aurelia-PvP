# -*- coding: utf-8 -*-
"""生成最终 3 个技能 HUD 图标：Z 飞牌缓慢 / X 飞牌拉取 / C 领域。

复用 tools_gen_armor_hud.py 的 Canvas 与配色；运行 python tools_gen_skill_icons.py
"""
import math
import os

from tools_gen_armor_hud import (Canvas, RES, panel, draw_map,
                                 RED, DRED, BLUE, WHITE, INK, WEB, CYAN, GREY, BORDER)

OUT = os.path.join(RES, "textures", "gui")


def ring(c, cx, cy, radius, color, thickness=1):
    steps = int(radius * 10)
    for i in range(steps + 1):
        ang = 2 * math.pi * i / max(1, steps)
        for t in range(thickness):
            r = radius - t
            c.set(int(round(cx + math.cos(ang) * r)),
                  int(round(cy + math.sin(ang) * r)), color)


def gen_z():
    """Z：飞牌 + 缓慢（沙漏/蓝色）"""
    c = panel()
    cx, cy = 15.5, 15.5
    for k in range(8):
        ang = k * math.pi / 4
        for r in range(2, 13):
            c.set(int(round(cx + math.cos(ang) * r)),
                  int(round(cy + math.sin(ang) * r)), WHITE)
    for rad in (5, 9, 12):
        ring(c, cx, cy, rad, WHITE if rad < 12 else CYAN)
    # 中心蓝色沙漏（缓慢）
    for y, half in enumerate((0, 1, 2, 2, 1, 0)):
        for x in range(13 - half, 18 + half):
            c.set(x, 13 + y, CYAN)
    c.save(os.path.join(OUT, "skill_z.png"))


def gen_x():
    """X：向中心拉取的两支箭头"""
    c = panel()
    # 中心飞牌团
    for x in range(14, 18):
        for y in range(14, 18):
            c.set(x, y, WHITE)
    # 左右两支朝中心的白色箭头
    for y in range(12, 20):
        c.set(8, y, WHITE)
        c.set(23, y, WHITE)
    for d in range(1, 4):
        c.set(8 + d, 15 - d + 1, WHITE)
        c.set(8 + d, 15 + d - 1, WHITE)
        c.set(23 - d, 15 - d + 1, WHITE)
        c.set(23 - d, 15 + d - 1, WHITE)
    # 箭头尖
    for y in range(14, 17):
        c.set(4, y, CYAN)
        c.set(27, y, CYAN)
    c.set(5, 13, CYAN); c.set(5, 17, CYAN)
    c.set(26, 13, CYAN); c.set(26, 17, CYAN)
    c.save(os.path.join(OUT, "skill_x.png"))


def gen_c():
    """C：彩色圆形屏障"""
    c = panel()
    cx, cy = 15.5, 15.5
    for i, rad in enumerate((6, 9, 12)):
        ring(c, cx, cy, rad, (CYAN, RED, BLUE)[i], thickness=1)
    for k in range(8):
        ang = k * math.pi / 4
        for r in range(7, 12):
            c.set(int(round(cx + math.cos(ang) * r)),
                  int(round(cy + math.sin(ang) * r)), BORDER)
    # 中心小人（领域以玩家为中心）
    c.set(15, 13, WHITE); c.set(16, 13, WHITE)
    for y in range(14, 18):
        c.set(15, y, RED); c.set(16, y, RED)
    c.save(os.path.join(OUT, "skill_c.png"))


def main():
    os.makedirs(OUT, exist_ok=True)
    gen_z(); gen_x(); gen_c()
    print("skill icons:", "textures/gui/skill_z.png, skill_x.png, skill_c.png")


if __name__ == "__main__":
    main()
