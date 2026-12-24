"""Procedural 4x4 VFX sprite atlas generator for Captain America mod."""
from pathlib import Path
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).parent / "src/main/resources/assets/captainamerica"
VFX_DIR = ROOT / "textures/vfx"
VFX_DIR.mkdir(parents=True, exist_ok=True)

TILE = 512
ATLAS_SIZE = TILE * 4

yy, xx = np.mgrid[-TILE // 2 : TILE // 2, -TILE // 2 : TILE // 2] / (TILE / 2.0)
rr = np.hypot(xx, yy)
aa = np.arctan2(yy, xx)


def mask_to_tile(alpha_mask: np.ndarray) -> Image.Image:
    a = np.uint8(np.clip(alpha_mask, 0.0, 1.0) * 255)
    rgb = np.full((TILE, TILE, 3), 255, dtype=np.uint8)
    return Image.fromarray(np.dstack([rgb, a]), mode="RGBA")


def draw_tile_pil(fn, blur: float = 0.0, add_glow: float = 0.0) -> Image.Image:
    im = Image.new("RGBA", (TILE, TILE), (255, 255, 255, 0))
    d = ImageDraw.Draw(im)
    fn(d)
    if add_glow > 0:
        glow = im.filter(ImageFilter.GaussianBlur(add_glow))
        im = Image.alpha_composite(glow, im)
    if blur > 0:
        im = im.filter(ImageFilter.GaussianBlur(blur))
    return im


def star_points(cx: float, cy: float, outer_r: float, inner_r: float, rot: float = -math.pi / 2.0):
    pts = []
    for i in range(10):
        ang = rot + i * math.pi / 5.0
        r = outer_r if i % 2 == 0 else inner_r
        pts.append((cx + math.cos(ang) * r, cy + math.sin(ang) * r))
    return pts


def build_atlas() -> Image.Image:
    atlas = Image.new("RGBA", (ATLAS_SIZE, ATLAS_SIZE), (0, 0, 0, 0))
    tiles: dict[int, Image.Image] = {}

    # 0: Star Shield Emblem (ground sigil for barrier / rally / transform)
    def draw_emblem(d: ImageDraw.ImageDraw):
        c = TILE // 2
        d.ellipse((c - 228, c - 228, c + 228, c + 228), outline=(255, 255, 255, 235), width=11)
        d.ellipse((c - 186, c - 186, c + 186, c + 186), outline=(255, 255, 255, 195), width=7)
        d.ellipse((c - 144, c - 144, c + 144, c + 144), outline=(255, 255, 255, 215), width=6)
        d.ellipse((c - 104, c - 104, c + 104, c + 104), outline=(255, 255, 255, 235), width=8)
        # 5-pointed star in center
        d.polygon(star_points(c, c, 94, 38), fill=(255, 255, 255, 235))
        # Subtle compass ticks around outer rim
        for i in range(20):
            ang = i * (2 * math.pi / 20.0)
            r0 = 192 if i % 2 == 0 else 204
            r1 = 222
            d.line(
                [(c + math.cos(ang) * r0, c + math.sin(ang) * r0),
                 (c + math.cos(ang) * r1, c + math.sin(ang) * r1)],
                fill=(255, 255, 255, 185),
                width=5 if i % 2 == 0 else 3,
            )

    tiles[0] = draw_tile_pil(draw_emblem, add_glow=10.0)

    # 1: Vibranium Ripple (dual resonant acoustic shock ring)
    r_main = np.exp(-(((rr - 0.86) / 0.028) ** 2))
    r_echo = 0.72 * np.exp(-(((rr - 0.67) / 0.022) ** 2))
    r_fill = 0.25 * np.exp(-(((rr - 0.77) / 0.13) ** 2))
    tiles[1] = mask_to_tile(r_main + r_echo + r_fill)

    # 2: Hex Shield Mesh (tileable tech hexagon lattice for barrier dome shell)
    def draw_hex_mesh(d: ImageDraw.ImageDraw):
        rad = 44.0
        dx = rad * 1.5
        dy = rad * math.sqrt(3.0)
        for col in range(-1, int(TILE / dx) + 3):
            for row in range(-1, int(TILE / dy) + 3):
                cx = col * dx
                cy = row * dy + (dy * 0.5 if col % 2 else 0.0)
                pts = [(cx + math.cos(i * math.pi / 3.0) * (rad - 2.5),
                        cy + math.sin(i * math.pi / 3.0) * (rad - 2.5)) for i in range(6)]
                d.polygon(pts, fill=(255, 255, 255, 26), outline=(255, 255, 255, 210), width=4)

    hex_im = draw_tile_pil(draw_hex_mesh, add_glow=4.0)
    # Softly keep interior bright and edges clean
    tiles[2] = hex_im

    # 3: Impact Cross Flare (vibranium clash star)
    ray_h = np.exp(-((np.abs(yy) / (0.042 + 0.085 * np.abs(xx))) ** 1.6)) * np.clip(1.0 - np.abs(xx), 0.0, 1.0) ** 1.25
    ray_v = np.exp(-((np.abs(xx) / (0.042 + 0.085 * np.abs(yy))) ** 1.6)) * np.clip(1.0 - np.abs(yy), 0.0, 1.0) ** 1.25
    d1 = (xx + yy) * 0.7071
    d2 = (xx - yy) * 0.7071
    diag1 = 0.58 * np.exp(-((np.abs(d1) / 0.04) ** 1.5)) * np.clip(1.0 - np.abs(d2) * 1.4, 0.0, 1.0) ** 1.35
    diag2 = 0.58 * np.exp(-((np.abs(d2) / 0.04) ** 1.5)) * np.clip(1.0 - np.abs(d1) * 1.4, 0.0, 1.0) ** 1.35
    center = np.exp(-((rr / 0.17) ** 2)) + 0.35 * np.exp(-((rr / 0.44) ** 2))
    tiles[3] = mask_to_tile(np.maximum.reduce([ray_h, ray_v, diag1, diag2, center]))

    # 4: Sonic Rush Cone (aerodynamic mach shock cone, tip at yy=-1, wake spreads toward yy=+1)
    t_y = (yy + 1.0) * 0.5
    cone_edge = 0.14 + 0.74 * (t_y ** 0.75)
    shell = np.exp(-(((np.abs(xx) - cone_edge) / (0.07 + 0.09 * t_y)) ** 2))
    body = 0.42 * np.exp(-((xx / np.maximum(cone_edge, 0.08)) ** 2)) * (np.abs(xx) < cone_edge * 1.05)
    streaks = 0.35 * np.clip(np.cos(xx * 28.0 + t_y * 6.0), 0.0, 1.0) * body
    fade = np.clip(t_y * 10.0, 0.0, 1.0) * np.clip((1.0 - t_y) ** 1.3, 0.0, 1.0)
    tiles[4] = mask_to_tile((shell + body + streaks) * fade)

    # 5: Energy Stream Band (bright core along length, feathered sides)
    core_x = np.exp(-((xx / 0.24) ** 2)) + 0.45 * np.exp(-((xx / 0.60) ** 2))
    cap_y = np.clip((1.0 - np.abs(yy)) * 10.0, 0.0, 1.0)
    tiles[5] = mask_to_tile(core_x * cap_y)

    # 6: Radial Shockwave (bold expanding ring with radial pressure streaks)
    ring6 = np.exp(-(((rr - 0.85) / 0.036) ** 2))
    rays6 = (
        0.55
        * np.exp(-(((rr - 0.74) / 0.14) ** 2))
        * (rr < 0.88)
        * (0.65 + 0.35 * np.cos(aa * 24.0))
    )
    tiles[6] = mask_to_tile(ring6 + rays6)

    # 7: Kinetic Arc Burst (vibranium discharge sparks)
    def draw_kinetic(d: ImageDraw.ImageDraw):
        cx, cy = TILE // 2, TILE // 2
        rng = np.random.default_rng(1941)
        for k in range(10):
            ang = k * (2 * math.pi / 10.0) + rng.uniform(-0.15, 0.15)
            pts = [(cx, cy)]
            for step in range(1, 6):
                dist = step * 40.0
                jit = rng.uniform(-0.22, 0.22) * (step / 5.0)
                pts.append((cx + math.cos(ang + jit) * dist, cy + math.sin(ang + jit) * dist))
            d.line(pts, fill=(255, 255, 255, 235), width=6)
        d.ellipse((cx - 24, cy - 24, cx + 24, cy + 24), fill=(255, 255, 255, 255))

    tiles[7] = draw_tile_pil(draw_kinetic, add_glow=10.0)

    # 8: Rally Pillar Gradient (bottom bright, fades upward, feathered left/right)
    u_fade = np.exp(-((xx / 0.48) ** 2)) + 0.35 * np.exp(-((xx / 0.78) ** 2))
    v_up = (1.0 - yy) * 0.5  # 0 at bottom (yy=+1), 1 at top (yy=-1)
    v_fade = np.clip(v_up * 12.0, 0.0, 1.0) * np.clip((1.0 - v_up) ** 1.45, 0.0, 1.0)
    shimmer = 0.82 + 0.18 * np.cos(xx * 18.0)
    tiles[8] = mask_to_tile(u_fade * v_fade * shimmer)

    # 9: Parry Aegis Arc (curved tactical shield silhouette with star emblem)
    def draw_aegis(d: ImageDraw.ImageDraw):
        c = TILE // 2
        # Soft translucent shield disc + glowing rim
        d.ellipse((c - 210, c - 210, c + 210, c + 210), fill=(255, 255, 255, 58),
                  outline=(255, 255, 255, 245), width=14)
        d.ellipse((c - 158, c - 158, c + 158, c + 158), outline=(255, 255, 255, 190), width=7)
        d.polygon(star_points(c, c, 96, 40), fill=(255, 255, 255, 215))
        # Curved tactical brackets on left & right
        d.arc((c - 236, c - 236, c + 236, c + 236), start=-35, end=35, fill=(255, 255, 255, 240), width=10)
        d.arc((c - 236, c - 236, c + 236, c + 236), start=145, end=215, fill=(255, 255, 255, 240), width=10)

    tiles[9] = draw_tile_pil(draw_aegis, add_glow=10.0)

    # 10: Dust Cloud Puff
    rng = np.random.default_rng(1776)
    dust = np.zeros_like(rr)
    for _ in range(14):
        cx, cy = rng.uniform(-0.34, 0.34), rng.uniform(-0.34, 0.34)
        rad = rng.uniform(0.24, 0.42)
        w = rng.uniform(0.25, 0.55)
        dust += w * np.exp(-(((xx - cx) ** 2 + (yy - cy) ** 2) / (rad ** 2)))
    dust = dust / (np.max(dust) + 1e-6) * np.clip((0.96 - rr) * 3.5, 0.0, 1.0)
    tiles[10] = mask_to_tile(dust ** 1.15)

    # 11: Metallic Spark Streak
    tiles[11] = mask_to_tile(np.exp(-((xx / 0.10) ** 2)) * np.exp(-((yy / 0.72) ** 2)))

    # 12: Tactical Double Ring
    r12 = (
        np.exp(-(((rr - 0.88) / 0.024) ** 2))
        + 0.78 * np.exp(-(((rr - 0.68) / 0.020) ** 2))
        + 0.32 * np.exp(-(((rr - 0.78) / 0.12) ** 2))
    )
    tiles[12] = mask_to_tile(r12)

    # 13: Star Sparkle (crisp 5-point star particle for Rally buffs)
    def draw_star_sparkle(d: ImageDraw.ImageDraw):
        c = TILE // 2
        d.polygon(star_points(c, c, 190, 74), fill=(255, 255, 255, 250))

    tiles[13] = draw_tile_pil(draw_star_sparkle, add_glow=16.0)

    # 14: Soft Radial Glow
    m14 = np.exp(-((rr / 0.25) ** 2)) + 0.55 * np.exp(-((rr / 0.58) ** 2))
    m14 *= np.clip((1.0 - rr) * 3.2, 0.0, 1.0)
    tiles[14] = mask_to_tile(m14)

    # 15: Dome Meridian Glow (feathered glow strip fading at both ends)
    m15 = np.exp(-((xx / 0.22) ** 2)) * np.clip(np.sin((yy + 1.0) * 0.5 * math.pi), 0.0, 1.0) ** 0.75
    tiles[15] = mask_to_tile(m15)

    for idx, tile_im in tiles.items():
        gx, gy = (idx % 4) * TILE, (idx // 4) * TILE
        atlas.paste(tile_im, (gx, gy))

    return atlas


if __name__ == "__main__":
    atlas = build_atlas()
    out_path = VFX_DIR / "cap_vfx.png"
    atlas.save(out_path)
    print(f"Saved {out_path} ({atlas.size})")
