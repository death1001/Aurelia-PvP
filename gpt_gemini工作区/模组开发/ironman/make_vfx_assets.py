"""Procedural VFX sprite atlas & missile glowmask generator for IronMan mod."""
from pathlib import Path
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).parent / "src/main/resources/assets/ironman"
VFX_DIR = ROOT / "textures/vfx"
ENT_DIR = ROOT / "textures/entity"
VFX_DIR.mkdir(parents=True, exist_ok=True)

TILE = 512
ATLAS_SIZE = TILE * 4

# Normalized grid [-1, 1] for a single 512x512 tile
yy, xx = np.mgrid[-TILE // 2 : TILE // 2, -TILE // 2 : TILE // 2] / (TILE / 2.0)
rr = np.hypot(xx, yy)
aa = np.arctan2(yy, xx)


def mask_to_tile(alpha_mask: np.ndarray, rgb_boost: np.ndarray | None = None) -> Image.Image:
    """Convert a [0,1] alpha mask (and optional brightness) to a white-core RGBA tile."""
    a = np.uint8(np.clip(alpha_mask, 0.0, 1.0) * 255)
    if rgb_boost is None:
        rgb = np.full((TILE, TILE, 3), 255, dtype=np.uint8)
    else:
        c = np.uint8(np.clip(rgb_boost, 0.0, 1.0) * 255)
        rgb = np.stack([c, c, c], axis=-1)
    rgba = np.dstack([rgb, a])
    return Image.fromarray(rgba, mode="RGBA")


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


def build_atlas() -> Image.Image:
    atlas = Image.new("RGBA", (ATLAS_SIZE, ATLAS_SIZE), (0, 0, 0, 0))
    tiles: dict[int, Image.Image] = {}

    # 0: Soft Arc Glow (radial core + smooth halo)
    m0 = np.exp(-((rr / 0.24) ** 2)) + 0.55 * np.exp(-((rr / 0.56) ** 2))
    m0 *= np.clip((1.0 - rr) * 3.2, 0.0, 1.0)
    tiles[0] = mask_to_tile(m0)

    # 1: Beam Ribbon (bright core along horizontal/vertical quad, soft feathered sides across U)
    # U is horizontal (xx), V is vertical (yy). Feather left/right (xx) and gentle caps on ends (yy)
    core_x = np.exp(-((xx / 0.26) ** 2)) + 0.45 * np.exp(-((xx / 0.62) ** 2))
    cap_y = np.clip((1.0 - np.abs(yy)) * 10.0, 0.0, 1.0)
    tiles[1] = mask_to_tile(core_x * cap_y)

    # 2: Tech Radar Ring (10-block laser warning ring)
    ring_outer = np.exp(-(((rr - 0.90) / 0.022) ** 2))
    ring_inner = 0.65 * np.exp(-(((rr - 0.82) / 0.014) ** 2))
    seg_band = (
        0.55
        * np.exp(-(((rr - 0.86) / 0.032) ** 2))
        * np.clip(np.cos(aa * 16.0) * 2.5, 0.0, 1.0)
    )
    ticks = (
        0.90
        * np.exp(-(((rr - 0.74) / 0.055) ** 2))
        * np.clip((np.cos(aa * 8.0) - 0.93) * 18.0, 0.0, 1.0)
    )
    halo = 0.28 * np.exp(-(((rr - 0.87) / 0.095) ** 2))
    tiles[2] = mask_to_tile(ring_outer + ring_inner + seg_band + ticks + halo)

    # 3: Sharp Cross Flare (muzzle flash / impact star)
    ray_h = np.exp(-((np.abs(yy) / (0.045 + 0.09 * np.abs(xx))) ** 1.6)) * np.clip(1.0 - np.abs(xx), 0.0, 1.0) ** 1.3
    ray_v = np.exp(-((np.abs(xx) / (0.045 + 0.09 * np.abs(yy))) ** 1.6)) * np.clip(1.0 - np.abs(yy), 0.0, 1.0) ** 1.3
    d1 = (xx + yy) * 0.7071
    d2 = (xx - yy) * 0.7071
    diag1 = 0.55 * np.exp(-((np.abs(d1) / 0.045) ** 1.5)) * np.clip(1.0 - np.abs(d2) * 1.45, 0.0, 1.0) ** 1.4
    diag2 = 0.55 * np.exp(-((np.abs(d2) / 0.045) ** 1.5)) * np.clip(1.0 - np.abs(d1) * 1.45, 0.0, 1.0) ** 1.4
    center = np.exp(-((rr / 0.16) ** 2)) + 0.35 * np.exp(-((rr / 0.42) ** 2))
    tiles[3] = mask_to_tile(np.maximum.reduce([ray_h, ray_v, diag1, diag2, center]))

    # 4: Thruster Cone (jetpack / missile exhaust plume, nozzle at top yy=-1, tail fades toward yy=+1)
    t_y = (yy + 1.0) * 0.5  # 0 at top nozzle, 1 at bottom tip
    width = 0.12 + 0.42 * (t_y ** 0.72) * (1.0 - 0.45 * (t_y ** 2.2))
    radial_profile = np.exp(-((xx / np.maximum(width, 0.04)) ** 2))
    core_plume = 0.85 * np.exp(-((xx / (0.09 + 0.10 * t_y)) ** 2)) * np.exp(-t_y * 2.2)
    length_fade = np.clip(t_y * 12.0, 0.0, 1.0) * np.clip((1.0 - t_y) ** 1.35, 0.0, 1.0)
    ripples = 0.88 + 0.12 * np.sin(t_y * 24.0)
    tiles[4] = mask_to_tile((radial_profile * 0.78 + core_plume) * length_fade * ripples)

    # 5: Soft Smoke Puff (multi-lobe cloud)
    rng = np.random.default_rng(2026)
    smoke = np.zeros_like(rr)
    for _ in range(14):
        cx, cy = rng.uniform(-0.34, 0.34), rng.uniform(-0.34, 0.34)
        rad = rng.uniform(0.24, 0.42)
        w = rng.uniform(0.25, 0.55)
        smoke += w * np.exp(-(((xx - cx) ** 2 + (yy - cy) ** 2) / (rad ** 2)))
    smoke = smoke / (np.max(smoke) + 1e-6) * np.clip((0.96 - rr) * 3.5, 0.0, 1.0)
    tiles[5] = mask_to_tile(smoke ** 1.15)

    # 6: Shockwave Ring (sharp outer edge, soft inner trail)
    sh_outer = np.exp(-(((rr - 0.86) / 0.032) ** 2))
    sh_inner = 0.52 * np.exp(-(((rr - 0.74) / 0.11) ** 2)) * (rr < 0.88)
    tiles[6] = mask_to_tile(sh_outer + sh_inner)

    # 7: Electric Arc burst (jagged lightning spokes)
    def draw_arc(d: ImageDraw.ImageDraw):
        cx, cy = TILE // 2, TILE // 2
        local_rng = np.random.default_rng(771)
        for k in range(8):
            base_ang = k * math.pi / 4.0 + local_rng.uniform(-0.18, 0.18)
            pts = [(cx, cy)]
            for step in range(1, 7):
                dist = step * 35.0
                jitter = local_rng.uniform(-0.24, 0.24) * (step / 6.0)
                px = cx + math.cos(base_ang + jitter) * dist
                py = cy + math.sin(base_ang + jitter) * dist
                pts.append((px, py))
            d.line(pts, fill=(255, 255, 255, 240), width=6)
            if k % 2 == 0 and len(pts) > 4:
                bx, by = pts[3]
                b_ang = base_ang + local_rng.choice([-0.55, 0.55])
                b_end = (bx + math.cos(b_ang) * 75, by + math.sin(b_ang) * 75)
                d.line([(bx, by), b_end], fill=(255, 255, 255, 190), width=4)
        d.ellipse((cx - 26, cy - 26, cx + 26, cy + 26), fill=(255, 255, 255, 255))

    tiles[7] = draw_tile_pil(draw_arc, add_glow=10.0)

    # 8: Arc Reactor Sigil (transform ground emblem)
    def draw_reactor(d: ImageDraw.ImageDraw):
        c = TILE // 2
        # Outer rings
        d.ellipse((c - 228, c - 228, c + 228, c + 228), outline=(255, 255, 255, 235), width=10)
        d.ellipse((c - 196, c - 196, c + 196, c + 196), outline=(255, 255, 255, 180), width=5)
        d.ellipse((c - 118, c - 118, c + 118, c + 118), outline=(255, 255, 255, 230), width=8)
        d.ellipse((c - 58, c - 58, c + 58, c + 58), fill=(255, 255, 255, 245))
        # 10 iconic reactor coils
        for i in range(10):
            a0 = i * (2 * math.pi / 10.0)
            a1 = a0 + 0.16
            a2 = a0 - 0.16
            p1 = (c + math.cos(a2) * 128, c + math.sin(a2) * 128)
            p2 = (c + math.cos(a1) * 128, c + math.sin(a1) * 128)
            p3 = (c + math.cos(a1 * 0.995) * 188, c + math.sin(a1 * 0.995) * 188)
            p4 = (c + math.cos(a2 * 0.995) * 188, c + math.sin(a2 * 0.995) * 188)
            # Clean trapezoidal coil block
            p3 = (c + math.cos(a1) * 186, c + math.sin(a1) * 186)
            p4 = (c + math.cos(a2) * 186, c + math.sin(a2) * 186)
            d.polygon([p1, p2, p3, p4], fill=(255, 255, 255, 220))
        # Inner triangular core accent (Mark VI/VII vibe)
        tri = []
        for i in range(3):
            ang = i * (2 * math.pi / 3.0) - math.pi / 2.0
            tri.append((c + math.cos(ang) * 95, c + math.sin(ang) * 95))
        d.polygon(tri, outline=(255, 255, 255, 210), width=7)

    tiles[8] = draw_tile_pil(draw_reactor, add_glow=12.0)

    # 9: Plasma Blast Core (turbulent fiery explosion core)
    turb = 0.82 + 0.18 * np.sin(aa * 7.0 + rr * 14.0) * np.cos(aa * 5.0 - rr * 9.0)
    blast = np.exp(-((rr / (0.58 * turb)) ** 2.4)) + 0.65 * np.exp(-((rr / 0.25) ** 2))
    blast *= np.clip((0.96 - rr) * 4.0, 0.0, 1.0)
    tiles[9] = mask_to_tile(blast)

    # 10: Sweep Arc Gradient (for spin laser trailing fan — bright on right U=1, fades to U=0)
    u01 = (xx + 1.0) * 0.5  # 0..1 across width
    v01 = (yy + 1.0) * 0.5  # 0..1 along radius
    sweep = (u01 ** 2.2) * np.clip(v01 * 6.0, 0.0, 1.0) * np.clip((1.0 - v01) * 6.0, 0.0, 1.0)
    edge_boost = np.exp(-(((u01 - 0.94) / 0.05) ** 2)) * 0.6
    tiles[10] = mask_to_tile((sweep * 0.8 + edge_boost) * np.clip((1.0 - np.abs(yy)) * 8.0, 0.0, 1.0))

    # 11: Spark Streak (elongated high-speed spark)
    spark = np.exp(-((xx / 0.10) ** 2)) * np.exp(-((yy / 0.72) ** 2))
    tiles[11] = mask_to_tile(spark)

    # 12: Nano Scan Ring (hex-tech ring for transform vertical sweep)
    def draw_hex_ring(d: ImageDraw.ImageDraw):
        c = TILE // 2
        for r, w, al in [(215, 10, 240), (192, 5, 170)]:
            pts = [(c + math.cos(i * math.pi / 3) * r, c + math.sin(i * math.pi / 3) * r) for i in range(6)]
            d.polygon(pts, outline=(255, 255, 255, al), width=w)
        d.ellipse((c - 228, c - 228, c + 228, c + 228), outline=(255, 255, 255, 150), width=4)

    tiles[12] = draw_tile_pil(draw_hex_ring, add_glow=10.0)

    # 13: Hex Glow (small hexagon tech shard)
    def draw_hex(d: ImageDraw.ImageDraw):
        c = TILE // 2
        pts = [(c + math.cos(i * math.pi / 3) * 185, c + math.sin(i * math.pi / 3) * 185) for i in range(6)]
        d.polygon(pts, fill=(255, 255, 255, 110), outline=(255, 255, 255, 245), width=14)

    tiles[13] = draw_tile_pil(draw_hex, add_glow=10.0)

    # 14: Double Tech Ring (muzzle accelerator / spin hub)
    r14 = (
        np.exp(-(((rr - 0.84) / 0.024) ** 2))
        + 0.75 * np.exp(-(((rr - 0.62) / 0.022) ** 2))
        + 0.35 * np.exp(-(((rr - 0.73) / 0.14) ** 2))
    )
    tiles[14] = mask_to_tile(r14)

    # 15: Soft Dot (general glowing orb)
    dot = np.clip((0.88 - rr) * 3.0, 0.0, 1.0) ** 1.6
    tiles[15] = mask_to_tile(dot)

    for idx, tile_im in tiles.items():
        gx, gy = (idx % 4) * TILE, (idx // 4) * TILE
        atlas.paste(tile_im, (gx, gy))

    return atlas


def build_missile_glowmask():
    """Create micro_missile_glowmask.png highlighting exhaust nozzle (x>=12) and warhead sensor tip (uv 6..8, 0..3)."""
    src = Image.open(ENT_DIR / "micro_missile.png").convert("RGBA")
    w, h = src.size
    px = np.array(src)
    glow = np.zeros_like(px)

    # Exhaust nozzle cube uv=[12,0], size=[2,2,1] -> x in [12..15] (bright orange/white hot thruster)
    glow[:, 12:w] = px[:, 12:w]
    # Boost nozzle core brightness slightly
    nozzle_mask = glow[:, 12:w, 3] > 0
    glow[:, 12:w, 0][nozzle_mask] = 255
    glow[:, 12:w, 1][nozzle_mask] = np.minimum(255, glow[:, 12:w, 1][nozzle_mask].astype(np.int32) + 55)
    glow[:, 12:w, 2][nozzle_mask] = np.minimum(255, glow[:, 12:w, 2][nozzle_mask].astype(np.int32) + 25)

    # Warhead tip uv=[6,0], size=[1,1,1] -> small golden/red seeker light in x=[6..8], y=[0..3]
    for y in range(min(4, h)):
        for x in range(6, min(9, w)):
            if px[y, x, 3] > 0:
                glow[y, x] = [255, 220, 90, 255]

    out = Image.fromarray(glow, mode="RGBA")
    out.save(ENT_DIR / "micro_missile_glowmask.png")
    print(f"Saved micro_missile_glowmask.png ({w}x{h})")


if __name__ == "__main__":
    atlas = build_atlas()
    out_path = VFX_DIR / "ironman_vfx.png"
    atlas.save(out_path)
    print(f"Saved {out_path} ({atlas.size})")
    build_missile_glowmask()
