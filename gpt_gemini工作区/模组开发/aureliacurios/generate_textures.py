import math
import os
from PIL import Image, ImageDraw

OUT_DIR = os.path.join(
    os.path.dirname(os.path.abspath(__file__)),
    "src", "main", "resources", "assets", "aureliacurios", "textures", "item"
)
os.makedirs(OUT_DIR, exist_ok=True)


def new_canvas():
    return Image.new("RGBA", (32, 32), (0, 0, 0, 0))


def px(img, x, y, color):
    ix, iy = int(round(x)), int(round(y))
    if 0 <= ix < 32 and 0 <= iy < 32:
        if len(color) == 3:
            color = (*color, 255)
        if color[3] == 255:
            img.putpixel((ix, iy), color)
        elif color[3] > 0:
            bg = img.getpixel((ix, iy))
            a = color[3] / 255.0
            ba = bg[3] / 255.0
            out_a = a + ba * (1 - a)
            if out_a > 0:
                r = int((color[0] * a + bg[0] * ba * (1 - a)) / out_a)
                g = int((color[1] * a + bg[1] * ba * (1 - a)) / out_a)
                b = int((color[2] * a + bg[2] * ba * (1 - a)) / out_a)
                img.putpixel((ix, iy), (r, g, b, int(out_a * 255)))


def add_outline(img, outline_color=(22, 16, 28, 255)):
    src = img.copy()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            if src.getpixel((x, y))[3] > 180:
                continue
            near = False
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src.getpixel((nx, ny))[3] > 180:
                    near = True
                    break
            if near:
                img.putpixel((x, y), outline_color)
    return img


def lerp_c(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3)) + (255,)


def shade_metal(base, hi, lo, x, y, cx=12, cy=10):
    d = ((x - cx) * 0.7 + (y - cy) * 0.9) / 18.0
    if d < 0:
        return lerp_c(base, hi, min(1.0, -d * 1.15))
    return lerp_c(base, lo, min(1.0, d * 1.05))


def draw_gem(img, cx, cy, rx, ry, hi, mid, lo, diamond=True):
    for y in range(int(cy - ry - 1), int(cy + ry + 2)):
        for x in range(int(cx - rx - 1), int(cx + rx + 2)):
            dx = (x - cx) / max(0.5, rx)
            dy = (y - cy) / max(0.5, ry)
            dist = (abs(dx) + abs(dy)) if diamond else math.hypot(dx, dy)
            if dist <= 1.0:
                if dx + dy < -0.25:
                    col = hi
                elif dx + dy > 0.35:
                    col = lo
                else:
                    col = mid
                px(img, x, y, col)
    px(img, cx - rx * 0.35, cy - ry * 0.35, (255, 255, 255, 255))


def draw_sparkle(img, cx, cy, col, r=2):
    px(img, cx, cy, (255, 255, 255, 255))
    for d in range(1, r + 1):
        alpha = 220 if d == 1 else 130
        c = (*col[:3], alpha)
        px(img, cx + d, cy, c)
        px(img, cx - d, cy, c)
        px(img, cx, cy + d, c)
        px(img, cx, cy - d, c)


def draw_ring_band(img, cx, cy, rx, ry, thickness, base, hi, lo):
    for y in range(32):
        for x in range(32):
            dx = (x - cx) / rx
            dy = (y - cy) / ry
            d = math.hypot(dx, dy)
            if 1.0 - thickness <= d <= 1.0 + thickness * 0.35:
                px(img, x, y, shade_metal(base, hi, lo, x, y, cx - 4, cy - 5))


# ==================== 1. 追猎血戒 (bloodhunt_ring) ====================
def make_bloodhunt_ring():
    img = new_canvas()
    draw_ring_band(img, 16, 19, 8.2, 7.6, 0.34, (148, 152, 170), (225, 232, 248), (68, 66, 86))
    # 利爪戒托
    for dx in (-4, -3, 3, 4):
        for dy in range(9, 14):
            px(img, 16 + dx, dy, shade_metal((170, 175, 195), (240, 245, 255), (80, 82, 102), 16 + dx, dy))
    # 猩红血宝石
    draw_gem(img, 16, 10.5, 4.4, 4.8, (255, 105, 130), (215, 24, 52), (112, 10, 26), diamond=True)
    # 血珠微芒
    px(img, 16, 16, (195, 20, 48))
    add_outline(img, (28, 10, 20, 255))
    draw_sparkle(img, 10, 7, (255, 90, 120), 2)
    draw_sparkle(img, 23, 13, (235, 70, 110), 1)
    return img


# ==================== 2. 雷鸣裁决戒 (thunder_verdict_ring) ====================
def make_thunder_verdict_ring():
    img = new_canvas()
    draw_ring_band(img, 16, 19, 8.5, 7.8, 0.38, (230, 178, 52), (255, 242, 150), (138, 86, 16))
    # 黄金雷纹底座
    for x in range(11, 22):
        for y in range(10, 14):
            px(img, x, y, shade_metal((240, 192, 66), (255, 248, 175), (145, 92, 18), x, y))
    # 苍蓝雷晶
    draw_gem(img, 16, 10.5, 4.2, 4.4, (190, 245, 255), (56, 196, 255), (22, 88, 188), diamond=True)
    # 两侧金色雷翼
    for s in (-1, 1):
        for i in range(4):
            px(img, 16 + s * (5 + i), 11 - (i % 2), (255, 224, 96))
            px(img, 16 + s * (5 + i), 12 - (i % 2), (100, 225, 255))
    add_outline(img, (24, 18, 36, 255))
    # 环绕电弧
    for pt in [(9, 6), (10, 7), (9, 8), (23, 6), (22, 7), (23, 8), (25, 16), (7, 17)]:
        px(img, pt[0], pt[1], (145, 240, 255, 220))
    draw_sparkle(img, 16, 5, (140, 240, 255), 2)
    return img


# ==================== 3. 时砂手镯 (timesand_bracelet) ====================
def make_timesand_bracelet():
    img = new_canvas()
    # 宽幅秘银手镯椭圆环
    for y in range(6, 27):
        for x in range(4, 28):
            dx = (x - 16) / 10.5
            dy = (y - 16.5) / 8.8
            d = math.hypot(dx, dy)
            if 0.68 <= d <= 1.02:
                col = shade_metal((165, 178, 205), (238, 245, 255), (76, 86, 118), x, y)
                if 0.80 <= d <= 0.88:
                    col = shade_metal((185, 140, 235), (235, 205, 255), (105, 68, 155), x, y)
                px(img, x, y, col)
    # 中心镶嵌微型沙漏
    for y in range(11, 22):
        half_w = max(0, abs(y - 16) - 1)
        for x in range(16 - half_w - 1, 16 + half_w + 2):
            if y in (11, 21):
                px(img, x, y, (238, 196, 84))
            elif abs(x - 16) == half_w + 1:
                px(img, x, y, (195, 225, 248))
            else:
                if y in (13, 14, 18, 19, 20):
                    px(img, x, y, (248, 214, 102))
                else:
                    px(img, x, y, (118, 176, 225))
    px(img, 16, 16, (255, 236, 140))
    add_outline(img, (22, 18, 34, 255))
    draw_sparkle(img, 24, 9, (210, 170, 255), 2)
    return img


# ==================== 4. 星律回响镯 (astral_echo_bracelet) ====================
def make_astral_echo_bracelet():
    img = new_canvas()
    # 黄金星轨主环 + 斜交星环
    for y in range(4, 28):
        for x in range(4, 28):
            dx = (x - 16) / 10.6
            dy = (y - 16) / 8.2
            if 0.72 <= math.hypot(dx, dy) <= 1.02:
                px(img, x, y, shade_metal((238, 188, 62), (255, 246, 166), (138, 86, 18), x, y))
            # 斜星轨
            rx = (x - 16) * 0.7 - (y - 16) * 0.7
            ry = (x - 16) * 0.7 + (y - 16) * 0.7
            if 0.80 <= math.hypot(rx / 11.2, ry / 5.2) <= 1.0:
                px(img, x, y, shade_metal((135, 195, 255), (225, 248, 255), (56, 92, 185), x, y))
    # 中央星律核心宝石
    draw_gem(img, 16, 15.5, 4.2, 4.2, (230, 210, 255), (126, 98, 255), (48, 26, 148), diamond=False)
    add_outline(img, (20, 14, 34, 255))
    draw_sparkle(img, 16, 7, (255, 245, 175), 2)
    draw_sparkle(img, 7, 22, (140, 220, 255), 2)
    draw_sparkle(img, 25, 10, (255, 225, 120), 1)
    return img


# ==================== 5. 碎盾指虎 (shieldbreaker_knuckles) ====================
def make_shieldbreaker_knuckles():
    img = new_canvas()
    # 四指环主体（斜放）
    centers = [(8, 19), (13, 16), (18, 13), (23, 10)]
    for cx, cy in centers:
        for y in range(cy - 4, cy + 5):
            for x in range(cx - 4, cx + 5):
                d = math.hypot(x - cx, y - cy)
                if 2.0 <= d <= 3.9:
                    px(img, x, y, shade_metal((122, 126, 148), (208, 214, 236), (52, 52, 70), x, y))
        # 每个指节顶部尖锐金色破盾刺
        px(img, cx - 2, cy - 4, (245, 202, 78))
        px(img, cx - 3, cy - 5, (255, 242, 160))
        px(img, cx - 1, cy - 4, (190, 140, 42))
    # 下方厚重掌托握把
    for t in range(18):
        bx = 9 + t * 0.85
        by = 24 - t * 0.52
        for dy in range(-1, 2):
            for dx in range(-1, 2):
                px(img, bx + dx, by + dy, shade_metal((105, 86, 126), (178, 145, 215), (48, 36, 68), bx, by))
    # 紫晶能量裂纹
    for cx, cy in centers[1:3]:
        px(img, cx + 1, cy + 2, (205, 110, 255))
    add_outline(img, (22, 16, 28, 255))
    draw_sparkle(img, 10, 11, (255, 220, 110), 2)
    return img


# ==================== 6. 炽链拳套 (flamechain_gauntlets) ====================
def make_flamechain_gauntlets():
    img = new_canvas()
    # 重装黑曜金拳套轮廓
    for y in range(8, 27):
        w = 8 if y < 18 else (6 if y < 23 else 7)
        for x in range(16 - w, 16 + w + 1):
            # 顶部四指节波浪
            if y < 10 and (x % 4 == 0):
                continue
            col = shade_metal((88, 66, 76), (146, 118, 128), (38, 24, 34), x, y)
            if y in (10, 11, 23, 24, 25) or abs(x - 16) >= w - 1:
                col = shade_metal((236, 178, 52), (255, 240, 152), (138, 78, 16), x, y)
            px(img, x, y, col)
    # 拇指侧面
    for y in range(14, 21):
        for x in range(6, 9):
            px(img, x, y, shade_metal((225, 165, 48), (255, 235, 140), (130, 72, 14), x, y))
    # 缠绕拳面的炽热熔岩锁链
    for i in range(14):
        cx = 9 + i
        cy = 18 - int(i * 0.4)
        px(img, cx, cy, (255, 130, 28))
        px(img, cx, cy - 1, (255, 230, 96))
        if i % 3 == 0:
            px(img, cx, cy + 1, (220, 56, 18))
    # 指节跃动烈焰
    for fx, fh in [(10, 4), (14, 5), (18, 5), (22, 4)]:
        for dy in range(fh):
            c = (255, 245, 140) if dy < 2 else ((255, 145, 32) if dy < 4 else (220, 48, 22))
            px(img, fx, 8 - dy, c)
    add_outline(img, (32, 12, 10, 255))
    draw_sparkle(img, 16, 15, (255, 235, 120), 2)
    return img


# ==================== 7. 避矢银徽 (arrowward_brooch) ====================
def make_arrowward_brooch():
    img = new_canvas()
    # 精银纹章盾形
    for y in range(5, 28):
        if y < 17:
            hw = 9.5
        else:
            hw = max(0.0, 9.5 * (1.0 - ((y - 16) / 11.5) ** 1.35))
        for x in range(int(16 - hw), int(16 + hw) + 1):
            edge = abs(x - 16) >= hw - 1.5 or y <= 6
            if edge:
                col = shade_metal((205, 218, 236), (252, 255, 255), (105, 120, 148), x, y)
            else:
                col = shade_metal((66, 106, 158), (118, 174, 228), (32, 52, 92), x, y)
            px(img, x, y, col)
    # 折断箭矢浮雕
    for i in range(6):
        px(img, 10 + i, 19 - i, (235, 238, 246))
        px(img, 18 + i, 13 - i, (235, 238, 246))
    # 箭头
    px(img, 23, 8, (255, 255, 255))
    px(img, 22, 8, (200, 220, 245))
    px(img, 23, 9, (200, 220, 245))
    # 中央偏折蓝宝石
    draw_gem(img, 16, 15, 3.6, 4.2, (190, 248, 255), (72, 198, 255), (28, 92, 186), diamond=True)
    add_outline(img, (18, 22, 36, 255))
    draw_sparkle(img, 12, 9, (180, 245, 255), 1)
    return img


# ==================== 8. 苍镜护心徽 (azure_mirror_emblem) ====================
def make_azure_mirror_emblem():
    img = new_canvas()
    # 八角圣金外框
    for y in range(4, 29):
        for x in range(4, 29):
            dx, dy = abs(x - 16), abs(y - 16)
            oct_d = max(dx, dy, (dx + dy) * 0.72)
            if oct_d <= 11.2:
                if oct_d >= 8.2:
                    col = shade_metal((238, 186, 54), (255, 248, 168), (142, 88, 16), x, y)
                else:
                    # 苍蓝魔镜镜面 + 高光斜带
                    diag = (x - 16) + (y - 16)
                    if -4 <= diag <= -1:
                        col = (210, 252, 255)
                    elif 3 <= diag <= 4:
                        col = (145, 235, 255)
                    else:
                        col = shade_metal((36, 152, 228), (105, 226, 255), (16, 62, 132), x, y)
                px(img, x, y, col)
    # 四方向金翼装饰
    for d in ((0, -12), (0, 12), (-12, 0), (12, 0)):
        px(img, 16 + d[0], 16 + d[1], (255, 232, 118))
    # 中心灵能符心
    draw_gem(img, 16, 16, 3.0, 3.0, (255, 255, 255), (125, 242, 255), (34, 128, 220), diamond=True)
    add_outline(img, (16, 20, 38, 255))
    draw_sparkle(img, 9, 8, (180, 252, 255), 2)
    draw_sparkle(img, 24, 23, (255, 230, 120), 1)
    return img


# ==================== 9. 清净吊坠 (purity_pendant) ====================
def make_purity_pendant():
    img = new_canvas()
    # 细银项链完整连到吊坠顶环
    for x in range(8, 25):
        y = 4.5 + ((x - 16) ** 2) * 0.115
        px(img, x, y, (218, 230, 245))
        px(img, x, y + 1, (134, 152, 178))
    # 顶部银质挂扣
    for y in range(10, 14):
        for x in range(15, 18):
            px(img, x, y, shade_metal((212, 224, 242), (255, 255, 255), (110, 126, 152), x, y))
    # 水滴翡翠净石
    for y in range(13, 27):
        t = (y - 13) / 13.0
        hw = 5.8 * math.sin(t * math.pi * 0.90) * (0.45 + 0.65 * t)
        for x in range(int(16 - hw), int(16 + hw) + 1):
            col = shade_metal((68, 222, 182), (208, 255, 242), (20, 114, 96), x, y, 13, 17)
            px(img, x, y, col)
    # 优雅弧形银质莲托（包覆水滴下半弧，无凸起怪脚）
    for dx in range(-6, 7):
        y_arc = 23 + int(3.2 - (dx * dx) * 0.085)
        if abs(dx) <= 5:
            px(img, 16 + dx, y_arc, (236, 246, 255))
            px(img, 16 + dx, y_arc + 1, (152, 176, 202))
    px(img, 16, 27, (238, 248, 255))
    px(img, 14, 18, (255, 255, 255))
    px(img, 15, 17, (255, 255, 255))
    add_outline(img, (14, 28, 30, 255))
    draw_sparkle(img, 22, 14, (170, 255, 230), 2)
    return img


# ==================== 10. 绝境心锁链 (desperation_heartlock) ====================
def make_desperation_heartlock():
    img = new_canvas()
    # 黄金细链连入双心顶部
    for x in range(7, 26):
        y = 3.5 + ((x - 16) ** 2) * 0.095
        px(img, x, y, (255, 232, 122))
        px(img, x, y + 1, (178, 118, 28))
    # 饱满清晰的心形黄金护心镜（明确双心耳 + 顶部中央凹槽 + 尖底）
    def heart_val(x, y):
        nx = (x - 16.0) / 8.2
        ny = (18.5 - y) / 7.8
        return (nx * nx + ny * ny - 0.82) ** 3 - nx * nx * (ny ** 3) * 1.15

    for y in range(10, 29):
        for x in range(5, 28):
            v = heart_val(x, y)
            if v <= 0.0:
                if v > -0.14:
                    col = shade_metal((245, 194, 58), (255, 250, 180), (146, 88, 16), x, y)
                else:
                    col = shade_metal((225, 38, 66), (255, 142, 158), (118, 12, 28), x, y, 13, 15)
                px(img, x, y, col)
    # 中央黄金锁孔徽章
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if abs(dx) + abs(dy) <= 1:
                px(img, 16 + dx, 18 + dy, (255, 238, 138))
    px(img, 16, 18, (64, 14, 24))
    px(img, 16, 20, (255, 224, 98))
    px(img, 16, 21, (255, 208, 68))
    px(img, 12, 14, (255, 255, 255))
    add_outline(img, (36, 14, 18, 255))
    draw_sparkle(img, 11, 12, (255, 248, 190), 2)
    draw_sparkle(img, 23, 22, (255, 215, 95), 1)
    return img


# ==================== 11. 窥影头环 (shadowseer_circlet) ====================
def make_shadowseer_circlet():
    img = new_canvas()
    # 弧形暗银头环
    for x in range(4, 29):
        t = (x - 16) / 11.5
        if abs(t) <= 1.0:
            yc = 20.5 - math.sqrt(max(0.0, 1.0 - t * t)) * 9.5
            for dy in range(-2, 2):
                px(img, x, yc + dy, shade_metal((142, 148, 178), (222, 230, 248), (58, 56, 84), x, yc + dy))
    # 额心紫晶眼框
    for y in range(8, 18):
        for x in range(9, 24):
            dx = (x - 16) / 6.2
            dy = (y - 13) / 3.6
            if abs(dx) ** 1.4 + abs(dy) <= 1.05:
                if abs(dx) ** 1.4 + abs(dy) >= 0.72:
                    px(img, x, y, shade_metal((195, 145, 245), (242, 218, 255), (96, 48, 148), x, y))
                else:
                    px(img, x, y, (235, 220, 255))
    # 紫金竖瞳
    for y in range(11, 16):
        for x in range(15, 18):
            px(img, x, y, (142, 32, 225) if x != 16 else (48, 8, 88))
    px(img, 15, 12, (255, 255, 255))
    add_outline(img, (22, 12, 36, 255))
    draw_sparkle(img, 16, 6, (215, 130, 255), 2)
    return img


# ==================== 12. 星穹王冠 (starvault_crown) ====================
def make_starvault_crown():
    img = new_canvas()
    # 华丽五尖圣金王冠
    for y in range(9, 25):
        for x in range(4, 29):
            in_band = y >= 18 and 5 <= x <= 27
            # 五尖峰轮廓
            peaks = [(6, 12), (11, 11), (16, 8), (21, 11), (26, 12)]
            in_peak = False
            for px0, py0 in peaks:
                if y >= py0 and abs(x - px0) <= (y - py0) * 0.55 + 0.6:
                    in_peak = True
                    break
            if in_band or in_peak:
                col = shade_metal((242, 192, 54), (255, 250, 178), (146, 92, 16), x, y)
                if y in (19, 23):
                    col = shade_metal((255, 228, 108), (255, 255, 210), (165, 108, 22), x, y)
                px(img, x, y, col)
    # 三颗星蓝主宝石
    draw_gem(img, 16, 20.5, 2.6, 2.6, (215, 252, 255), (68, 188, 255), (26, 78, 188), diamond=True)
    draw_gem(img, 9.5, 20.5, 1.8, 1.8, (225, 210, 255), (142, 108, 255), (62, 34, 158), diamond=True)
    draw_gem(img, 22.5, 20.5, 1.8, 1.8, (225, 210, 255), (142, 108, 255), (62, 34, 158), diamond=True)
    add_outline(img, (32, 20, 12, 255))
    # 冠顶悬浮星辰
    draw_sparkle(img, 16, 5, (145, 238, 255), 2)
    draw_sparkle(img, 8, 8, (255, 240, 145), 1)
    draw_sparkle(img, 24, 8, (255, 240, 145), 1)
    return img


# ==================== 13. 乘风滑翔披风 (windrider_cape) ====================
def make_windrider_cape():
    img = new_canvas()
    # 飘逸斜扬游侠风行披风（顶部披肩宽阔，中下摆向右后飘动，羽状斜尾，避免像裤子）
    for y in range(7, 28):
        t = (y - 7) / 20.0
        left_x = 10.5 - t * 4.5 + math.sin(t * 2.8) * 1.1
        right_x = 21.5 + t * 4.2 + math.sin(t * 2.2) * 1.4
        for x in range(int(left_x), int(right_x) + 1):
            # 轻盈羽状斜下摆（右长左短，微微波浪）
            bot_y = 22.5 + (x - left_x) / max(1.0, (right_x - left_x)) * 4.2 + math.sin(x * 0.9) * 1.1
            if y > bot_y:
                continue
            edge = (x <= left_x + 1.4) or (x >= right_x - 1.4) or (y >= bot_y - 1.5)
            if edge:
                col = shade_metal((228, 250, 255), (255, 255, 255), (128, 198, 216), x, y)
            else:
                col = shade_metal((52, 188, 198), (138, 244, 240), (20, 96, 118), x, y, 13, 10)
                # 内部优雅青白风纹折褶
                if abs((x - 15) - t * 3.5) < 0.9 or abs((x - 19) - t * 2.5) < 0.8:
                    col = lerp_c(col, (215, 255, 252), 0.35)
            px(img, x, y, col)
    # 弧形银羽领肩披与蓝绿风晶领扣
    for x in range(8, 25):
        y_col = 6.5 + ((x - 16) ** 2) * 0.03
        px(img, x, y_col, (238, 248, 255))
        px(img, x, y_col + 1, (162, 196, 218))
        px(img, x, y_col + 2, (98, 146, 178))
    draw_gem(img, 16, 9, 2.3, 2.3, (220, 255, 250), (78, 238, 224), (24, 128, 138), diamond=True)
    add_outline(img, (16, 30, 38, 255))
    draw_sparkle(img, 26, 13, (165, 255, 248), 2)
    draw_sparkle(img, 7, 19, (200, 252, 255), 1)
    return img


# ==================== 14. 陨星战披 (meteor_warcloak) ====================
def make_meteor_warcloak():
    img = new_canvas()
    # 深红黑金重战披风
    for y in range(6, 28):
        t = (y - 6) / 21.0
        half_w = 6.0 + t * 5.6
        for x in range(int(16 - half_w), int(16 + half_w) + 1):
            # 底部燃烧锯齿焰尾
            flame_cut = 24 + int(math.sin(x * 1.15) * 2.2)
            if y > flame_cut + 2:
                continue
            if y >= flame_cut - 1:
                col = (255, 225, 92) if y == flame_cut - 1 else (255, 118, 26)
            elif abs(x - 16) >= half_w - 1.5:
                col = shade_metal((238, 184, 52), (255, 244, 162), (142, 84, 16), x, y)
            else:
                col = shade_metal((158, 28, 38), (224, 68, 56), (76, 12, 22), x, y, 13, 10)
            px(img, x, y, col)
    # 居中金色陨星坠落纹章
    for i in range(7):
        px(img, 19 - i, 11 + i, (255, 236, 132))
        px(img, 20 - i, 11 + i, (255, 152, 42))
    draw_gem(img, 13, 18, 2.6, 2.6, (255, 252, 205), (255, 178, 48), (195, 62, 18), diamond=False)
    # 黄金肩甲领扣
    for x in range(9, 24):
        px(img, x, 6, (255, 232, 124))
        px(img, x, 7, (215, 152, 34))
    add_outline(img, (34, 12, 12, 255))
    draw_sparkle(img, 22, 9, (255, 225, 105), 2)
    return img


# ==================== 15. 净界抗毒腰带 (purifier_belt) ====================
def make_purifier_belt():
    img = new_canvas()
    # 宽皮革与秘银腰带弧形
    for y in range(11, 23):
        for x in range(3, 29):
            curve = ((x - 16) ** 2) * 0.022
            if 12 + curve <= y <= 19.5 + curve:
                if y <= 13.2 + curve or y >= 18.2 + curve:
                    col = shade_metal((172, 188, 205), (235, 245, 255), (86, 98, 118), x, y)
                else:
                    col = shade_metal((114, 78, 52), (162, 118, 82), (58, 36, 22), x, y)
                px(img, x, y, col)
    # 两侧翠绿抗毒微型药瓶
    for bx in (8, 24):
        for y in range(14, 21):
            for x in range(bx - 1, bx + 2):
                px(img, x, y, (92, 238, 148) if y > 15 else (210, 235, 245))
    # 中央净化菱晶扣
    for y in range(12, 22):
        for x in range(12, 21):
            if abs(x - 16) + abs(y - 17) <= 5:
                px(img, x, y, shade_metal((195, 212, 228), (250, 255, 255), (96, 112, 134), x, y))
    draw_gem(img, 16, 17, 3.0, 3.0, (205, 255, 215), (56, 224, 118), (18, 118, 62), diamond=True)
    add_outline(img, (16, 28, 22, 255))
    draw_sparkle(img, 16, 10, (135, 255, 175), 2)
    return img


# ==================== 16. 魔导引擎腰带 (arcane_engine_belt) ====================
def make_arcane_engine_belt():
    img = new_canvas()
    # 精金机械腰带
    for y in range(11, 23):
        for x in range(3, 29):
            curve = ((x - 16) ** 2) * 0.02
            if 12 + curve <= y <= 19.5 + curve:
                col = shade_metal((218, 162, 48), (255, 235, 138), (118, 74, 18), x, y)
                if 14.5 + curve <= y <= 17.0 + curve and x % 3 != 0:
                    col = (62, 215, 255)  # 魔导能量管
                px(img, x, y, col)
    # 居中魔导齿轮反应堆
    for y in range(10, 24):
        for x in range(10, 23):
            d = math.hypot(x - 16, y - 16.5)
            ang = math.atan2(y - 16.5, x - 16)
            tooth = 0.9 if math.cos(ang * 8) > 0.25 else 0.0
            if d <= 5.8 + tooth:
                if d >= 3.6:
                    px(img, x, y, shade_metal((242, 192, 62), (255, 248, 172), (138, 84, 16), x, y))
                else:
                    px(img, x, y, shade_metal((48, 208, 255), (215, 252, 255), (18, 88, 175), x, y))
    px(img, 16, 16, (255, 255, 255))
    add_outline(img, (22, 18, 32, 255))
    draw_sparkle(img, 24, 10, (120, 240, 255), 2)
    draw_sparkle(img, 8, 11, (255, 225, 105), 1)
    return img


# ==================== 17. 猩红赏金符 (crimson_bounty_charm) ====================
def make_crimson_bounty_charm():
    img = new_canvas()
    # 顶部挂环
    draw_ring_band(img, 16, 6.5, 2.8, 2.4, 0.42, (224, 178, 62), (255, 240, 155), (128, 78, 16))
    # 菱盾暗金血纹悬赏令
    for y in range(8, 24):
        hw = 7.5 if y < 18 else max(1.0, 7.5 * (1.0 - (y - 17) / 7.0))
        for x in range(int(16 - hw), int(16 + hw) + 1):
            edge = abs(x - 16) >= hw - 1.4 or y <= 9
            if edge:
                col = shade_metal((225, 174, 58), (255, 238, 148), (125, 76, 18), x, y)
            else:
                col = shade_metal((142, 18, 34), (205, 42, 62), (68, 8, 18), x, y)
            px(img, x, y, col)
    # 中心血色十字剑/赏金印
    for y in range(11, 21):
        px(img, 16, y, (255, 232, 160))
    for x in range(13, 20):
        px(img, x, 14, (255, 232, 160))
    draw_gem(img, 16, 14, 2.0, 2.0, (255, 130, 148), (235, 22, 52), (118, 8, 22), diamond=True)
    # 底部绯红流苏
    for dx in (-2, 0, 2):
        for y in range(24, 29):
            px(img, 16 + dx, y, (215, 32, 56) if y < 27 else (255, 118, 92))
    add_outline(img, (32, 10, 16, 255))
    draw_sparkle(img, 23, 10, (255, 92, 118), 2)
    return img


# ==================== 18. 幽影替身符 (phantom_decoy_charm) ====================
def make_phantom_decoy_charm():
    img = new_canvas()
    # 幽影替身人偶/面具轮廓
    # 头部
    for y in range(5, 16):
        for x in range(10, 23):
            if math.hypot((x - 16) / 5.5, (y - 10.5) / 5.0) <= 1.0:
                px(img, x, y, shade_metal((92, 68, 148), (164, 132, 228), (38, 24, 72), x, y))
    # 发光青蓝双目
    for ex in (13, 14, 18, 19):
        px(img, ex, 10, (112, 248, 255))
    px(img, 14, 10, (255, 255, 255))
    px(img, 18, 10, (255, 255, 255))
    # 斗篷身躯 + 飘散幽烟尾巴
    for y in range(15, 28):
        t = (y - 15) / 12.0
        hw = 6.5 - t * 2.5
        sway = math.sin(t * 3.5) * 1.6
        for x in range(int(16 - hw + sway), int(16 + hw + sway) + 1):
            if y > 24 and (x % 2 == 0):
                continue
            col = shade_metal((62, 46, 118), (118, 96, 192), (24, 18, 52), x, y)
            px(img, x, y, col)
    # 胸口金色封印符条
    for y in range(16, 23):
        px(img, 16, y, (255, 224, 96))
        px(img, 15, y, (220, 168, 42))
    px(img, 16, 18, (185, 38, 62))
    px(img, 16, 20, (185, 38, 62))
    add_outline(img, (18, 12, 34, 255))
    # 环绕青烟微光
    draw_sparkle(img, 8, 17, (115, 245, 255), 2)
    draw_sparkle(img, 24, 12, (195, 135, 255), 1)
    return img


# ==================== 19. 同心契印 (concord_sigil) ====================
def make_concord_sigil():
    img = new_canvas()
    # 交织双环（左银右金，象征小队并肩同心）
    draw_ring_band(img, 12.5, 16, 7.6, 7.6, 0.30, (188, 208, 232), (248, 252, 255), (84, 104, 136))
    draw_ring_band(img, 19.5, 16, 7.6, 7.6, 0.30, (240, 192, 64), (255, 248, 172), (144, 92, 18))
    # 交汇中心暖金圣光菱心
    draw_gem(img, 16, 16, 4.4, 5.2, (255, 252, 210), (255, 208, 72), (218, 122, 26), diamond=True)
    add_outline(img, (26, 20, 32, 255))
    draw_sparkle(img, 16, 8, (255, 245, 165), 2)
    draw_sparkle(img, 16, 24, (195, 235, 255), 2)
    return img


# ==================== 20. 超维变身核 (hyper_morph_core) ====================
def make_hyper_morph_core():
    img = new_canvas()
    # 黑曜圣金六边形反应炉外框
    for y in range(4, 29):
        for x in range(4, 29):
            dx, dy = abs(x - 16), abs(y - 16)
            hex_d = max(dy * 0.95, dx * 0.85 + dy * 0.48)
            if hex_d <= 11.4:
                if hex_d >= 8.6:
                    col = shade_metal((242, 192, 56), (255, 248, 172), (142, 86, 16), x, y)
                elif hex_d >= 6.4:
                    col = shade_metal((48, 42, 72), (96, 86, 138), (20, 16, 36), x, y)
                else:
                    # 中心超维能量反应核
                    col = shade_metal((120, 224, 255), (255, 255, 255), (68, 86, 235), x, y, 14, 14)
                px(img, x, y, col)
    # 中心白金星核
    draw_gem(img, 16, 16, 3.6, 3.6, (255, 255, 255), (175, 242, 255), (112, 82, 255), diamond=True)
    # 六颗不同颜色的无限原石环绕嵌在外环六角（力量紫/空间蓝/现实红/灵魂橙/时间绿/心灵黄）
    stones = [
        (0, (195, 72, 255)),
        (60, (56, 172, 255)),
        (120, (255, 58, 72)),
        (180, (255, 148, 36)),
        (240, (58, 235, 112)),
        (300, (255, 235, 68)),
    ]
    for deg, scol in stones:
        rad = math.radians(deg - 90)
        sx = 16 + math.cos(rad) * 9.2
        sy = 16 + math.sin(rad) * 9.2
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                if abs(dx) + abs(dy) <= 1:
                    px(img, sx + dx, sy + dy, scol)
        px(img, sx, sy, lerp_c(scol, (255, 255, 255), 0.55))
    add_outline(img, (20, 14, 34, 255))
    draw_sparkle(img, 16, 16, (255, 255, 255), 2)
    return img


MAKERS = [
    ("bloodhunt_ring", "追猎血戒 (紫·戒)", make_bloodhunt_ring),
    ("thunder_verdict_ring", "雷鸣裁决戒 (金·戒)", make_thunder_verdict_ring),
    ("timesand_bracelet", "时砂手镯 (紫·镯)", make_timesand_bracelet),
    ("astral_echo_bracelet", "星律回响镯 (金·镯)", make_astral_echo_bracelet),
    ("shieldbreaker_knuckles", "碎盾指虎 (紫·手)", make_shieldbreaker_knuckles),
    ("flamechain_gauntlets", "炽链拳套 (金·手)", make_flamechain_gauntlets),
    ("arrowward_brooch", "避矢银徽 (紫·胸)", make_arrowward_brooch),
    ("azure_mirror_emblem", "苍镜护心徽 (金·胸)", make_azure_mirror_emblem),
    ("purity_pendant", "清净吊坠 (紫·链)", make_purity_pendant),
    ("desperation_heartlock", "绝境心锁链 (金·链)", make_desperation_heartlock),
    ("shadowseer_circlet", "窥影头环 (紫·首)", make_shadowseer_circlet),
    ("starvault_crown", "星穹王冠 (金·首)", make_starvault_crown),
    ("windrider_cape", "乘风滑翔披风 (紫·背)", make_windrider_cape),
    ("meteor_warcloak", "陨星战披 (金·背)", make_meteor_warcloak),
    ("purifier_belt", "净界抗毒腰带 (紫·腰)", make_purifier_belt),
    ("arcane_engine_belt", "魔导引擎腰带 (金·腰)", make_arcane_engine_belt),
    ("crimson_bounty_charm", "猩红赏金符 (紫·符)", make_crimson_bounty_charm),
    ("phantom_decoy_charm", "幽影替身符 (金·符)", make_phantom_decoy_charm),
    ("concord_sigil", "同心契印 (紫·饰)", make_concord_sigil),
    ("hyper_morph_core", "超维变身核 (金·饰)", make_hyper_morph_core),
]


def main():
    # Generate all 20 textures + 5x4 contact sheet preview (4x nearest upscale)
    cols, rows = 4, 5
    cell = 160
    sheet = Image.new("RGBA", (cols * cell, rows * cell), (28, 30, 38, 255))
    draw = ImageDraw.Draw(sheet)

    for idx, (item_id, label, fn) in enumerate(MAKERS):
        img = fn()
        out_path = os.path.join(OUT_DIR, f"{item_id}.png")
        img.save(out_path)

        r, c = divmod(idx, cols)
        x0, y0 = c * cell, r * cell
        # Draw MC inventory slot background (purple border for rare, gold for legendary)
        is_gold = (idx % 2 == 1)
        border = (218, 165, 42, 255) if is_gold else (168, 92, 224, 255)
        draw.rectangle([x0 + 8, y0 + 8, x0 + cell - 8, y0 + cell - 8], fill=(48, 50, 62, 255), outline=border, width=3)
        scaled = img.resize((128, 128), Image.Resampling.NEAREST)
        sheet.alpha_composite(scaled, (x0 + 16, y0 + 12))
        draw.text((x0 + 14, y0 + cell - 22), item_id, fill=(235, 235, 245, 255))

    preview_dir = r"C:\Users\hongjiuge061229\.gemini\antigravity\brain\5e8aa280-0e51-4948-8c08-ea273158568c\scratch"
    os.makedirs(preview_dir, exist_ok=True)
    preview_path = os.path.join(preview_dir, "curios_preview_sheet.png")
    sheet.save(preview_path)
    print(f"Generated {len(MAKERS)} textures in {OUT_DIR}")
    print(f"Saved preview sheet to {preview_path}")


if __name__ == "__main__":
    main()
