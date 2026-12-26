#!/usr/bin/env python3
"""Generate ultra-saturated, opaque-core cyber-mecha RGBA textures for Zulan Titan VFX.

Design mandate:
- High color saturation, rich dark outer outlines, crisp vivid core bands (NO washed-out pale haze).
- High alpha (230..255) on main geometric energy bands so AlphaBlend=1 silhouettes pop crisply in
  broad daylight with zero shaders!
"""

import argparse
import math
from pathlib import Path
import numpy as np
from PIL import Image


def clamp01(a):
    return np.clip(a, 0.0, 1.0)


def smoothstep(e0, e1, x):
    t = clamp01((x - e0) / np.maximum(e1 - e0, 1e-6))
    return t * t * (3.0 - 2.0 * t)


def save_rgba(path: Path, r, g, b, a):
    path.parent.mkdir(parents=True, exist_ok=True)
    arr = np.stack([
        np.clip(r * 255.0, 0, 255).astype(np.uint8),
        np.clip(g * 255.0, 0, 255).astype(np.uint8),
        np.clip(b * 255.0, 0, 255).astype(np.uint8),
        np.clip(a * 255.0, 0, 255).astype(np.uint8),
    ], axis=-1)
    Image.fromarray(arr, mode="RGBA").save(path)
    print(f"[OK] Texture {path.name} ({arr.shape[1]}x{arr.shape[0]})")


def color_ramp(t, dark, mid, bright):
    """Map t in [0,1] through dark -> mid -> bright with vivid saturation."""
    t = clamp01(t)
    w1 = clamp01(t * 2.0)
    w2 = clamp01((t - 0.5) * 2.0)
    c = np.zeros(t.shape + (3,), dtype=np.float32)
    for i in range(3):
        lo = dark[i] * (1.0 - w1) + mid[i] * w1
        hi = mid[i] * (1.0 - w2) + bright[i] * w2
        c[..., i] = np.where(t < 0.5, lo, hi)
    return c[..., 0], c[..., 1], c[..., 2]


def gen_shock_ring(path: Path, dark, mid, bright, size=512):
    """Concentric crisp cyber-hex shockwave ring with segmented tech arcs."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    nx = (x + 0.5) / size * 2.0 - 1.0
    ny = (y + 0.5) / size * 2.0 - 1.0
    r = np.sqrt(nx * nx + ny * ny)
    ang = np.arctan2(ny, nx)

    # Outer main thick high-contrast plasma ring (r=0.72..0.95)
    outer_ring = smoothstep(0.68, 0.74, r) * (1.0 - smoothstep(0.91, 0.97, r))
    outer_core = smoothstep(0.77, 0.82, r) * (1.0 - smoothstep(0.85, 0.90, r))

    # Segmented mechanical lock ring (r=0.50..0.63) with 12 crisp tech notches
    seg_mask = (np.sin(ang * 12.0) > -0.35).astype(np.float32)
    mid_ring = smoothstep(0.49, 0.52, r) * (1.0 - smoothstep(0.60, 0.63, r)) * (0.25 + 0.75 * seg_mask)

    # Inner reactor ring (r=0.28..0.38)
    inner_ring = smoothstep(0.27, 0.30, r) * (1.0 - smoothstep(0.36, 0.39, r))

    # 8 radial cyber-circuit spokes connecting mid to outer
    spoke_wave = np.abs(np.cos(ang * 4.0))
    spokes = smoothstep(0.955, 0.985, spoke_wave) * smoothstep(0.35, 0.40, r) * (1.0 - smoothstep(0.84, 0.88, r))

    alpha = clamp01(np.maximum.reduce([outer_ring, mid_ring * 0.95, inner_ring * 0.92, spokes * 0.88]))
    # Make core completely opaque & crisp
    alpha = smoothstep(0.08, 0.32, alpha)

    # Color intensity: dark outline at edges, saturated mid in body, vivid bright on inner spine
    intensity = clamp01(outer_core * 0.95 + mid_ring * 0.68 + inner_ring * 0.82 + spokes * 0.75 + outer_ring * 0.38)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_shock_wall(path: Path, dark, mid, bright, w=512, h=256):
    """Vertical rising cyber-shockwave wall with jagged electric plasma teeth."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    u = x / w
    v = y / h  # 0=bottom, 1=top

    # Seamless horizontal jagged wave height along u
    crest = 0.70 + 0.14 * np.sin(u * math.pi * 6.0) + 0.08 * np.sin(u * math.pi * 18.0 + 1.2) + 0.05 * np.cos(u * math.pi * 30.0)
    # Band shape: strong base, fierce crest
    base_fade = smoothstep(0.0, 0.09, v)
    top_cut = 1.0 - smoothstep(crest - 0.10, crest + 0.03, v)
    # Horizontal high-energy tech scanlines
    ribs = 0.65 + 0.35 * np.sin(v * math.pi * 10.0)
    # Sharp vertical lightning striations
    stripes = 0.55 + 0.45 * np.power(np.abs(np.sin(u * math.pi * 24.0 + v * 3.5)), 2.5)

    mask = base_fade * top_cut
    alpha = smoothstep(0.10, 0.35, mask * (0.75 + 0.25 * stripes))
    crest_rim = smoothstep(crest - 0.18, crest - 0.05, v) * top_cut
    intensity = clamp01(0.28 + 0.45 * ribs * stripes + 0.55 * crest_rim)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_dash_cone(path: Path, dark, mid, bright, w=512, h=256):
    """Mach plasma shock-cone chevrons + jet streaks (seamless horizontally in u)."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    u = x / w
    v = y / h  # 0=nose, 1=tail

    # 3 crisp Mach shock chevron rings along v
    ring1 = np.exp(-((v - 0.18) / 0.085) ** 2)
    ring2 = np.exp(-((v - 0.48) / 0.095) ** 2)
    ring3 = np.exp(-((v - 0.76) / 0.105) ** 2) * 0.85

    # High-speed longitudinal jet plasma streaks
    streaks = np.power(0.5 + 0.5 * np.cos(u * math.pi * 16.0), 3.0) * smoothstep(0.05, 0.25, v) * (1.0 - smoothstep(0.75, 0.98, v))
    nose_cap = smoothstep(0.02, 0.10, v) * (1.0 - smoothstep(0.84, 0.98, v))

    shape = clamp01(np.maximum.reduce([ring1, ring2 * 0.92, ring3 * 0.80, streaks * 0.88])) * nose_cap
    alpha = smoothstep(0.08, 0.30, shape)
    intensity = clamp01(0.25 + 0.72 * ring1 + 0.58 * ring2 + 0.50 * streaks)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_gravity_sigil(path: Path, size=512):
    """Hex-lattice gravity field sigil in ultra-saturated royal indigo + cobalt + vivid cyan."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    nx = (x + 0.5) / size * 2.0 - 1.0
    ny = (y + 0.5) / size * 2.0 - 1.0
    r = np.sqrt(nx * nx + ny * ny)
    ang = np.arctan2(ny, nx)

    # Hexagonal distance metric for sharp geometric mech array
    a_hex = np.mod(ang + math.pi / 6.0, math.pi / 3.0) - math.pi / 6.0
    r_hex = r * np.cos(a_hex) / math.cos(math.pi / 6.0)

    outer_hex = smoothstep(0.72, 0.76, r_hex) * (1.0 - smoothstep(0.84, 0.88, r_hex))
    inner_hex = smoothstep(0.40, 0.44, r_hex) * (1.0 - smoothstep(0.50, 0.54, r_hex))
    circ_ring = smoothstep(0.59, 0.62, r) * (1.0 - smoothstep(0.67, 0.70, r))

    # 6 inward-pointing gravitational lock chevrons
    spokes = smoothstep(0.96, 0.99, np.abs(np.cos(ang * 3.0))) * smoothstep(0.18, 0.24, r) * (1.0 - smoothstep(0.80, 0.86, r))
    core_eye = smoothstep(0.10, 0.14, r) * (1.0 - smoothstep(0.22, 0.26, r))

    shape = clamp01(np.maximum.reduce([outer_hex, inner_hex, circ_ring * 0.92, spokes * 0.90, core_eye]))
    alpha = smoothstep(0.08, 0.30, shape)

    dark = (0.06, 0.04, 0.34)
    mid = (0.16, 0.34, 1.00)
    bright = (0.12, 0.92, 1.00)
    intensity = clamp01(outer_hex * 0.65 + circ_ring * 0.82 + inner_hex * 0.90 + core_eye * 1.0 + spokes * 0.75)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_overload_burst(path: Path, w=512, h=256):
    """Fierce crimson-orange thermal plasma spire streaks with deep ruby outline."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    u = x / w
    v = y / h  # 0=base, 1=tip

    cx = np.abs(u - 0.5) * 2.0  # 0 at blade center, 1 at edge
    width_env = 1.0 - smoothstep(0.55 - 0.35 * v, 0.98 - 0.30 * v, cx)
    len_env = smoothstep(0.0, 0.08, v) * (1.0 - smoothstep(0.78, 0.98, v))
    core_spine = 1.0 - smoothstep(0.0, 0.34, cx)
    veins = 0.65 + 0.35 * np.sin((v * 14.0 - cx * 4.0) * math.pi)

    alpha = smoothstep(0.08, 0.32, width_env * len_env)
    dark = (0.34, 0.01, 0.05)
    mid = (0.95, 0.08, 0.12)
    bright = (1.00, 0.58, 0.05)
    intensity = clamp01(0.22 + 0.55 * core_spine + 0.32 * veins * core_spine)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_hex_shield(path: Path, size=512):
    """Crisp high-contrast honeycomb hex barrier in electric cyan + gold accent."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    u = x / size
    v = y / size

    # Repeating hexagonal cell edges
    scale = 7.5
    px = u * scale
    py = v * scale * (2.0 / math.sqrt(3.0))
    # Approximate crisp hex grid via 3-axis cosine interference
    g1 = np.abs(np.sin(px * math.pi))
    g2 = np.abs(np.sin((0.5 * px + 0.8660254 * py) * math.pi))
    g3 = np.abs(np.sin((-0.5 * px + 0.8660254 * py) * math.pi))
    edge = 1.0 - np.minimum(np.minimum(g1, g2), g3)
    hex_lines = smoothstep(0.76, 0.90, edge)

    # Soft vignette on UV borders so curved dome edge has crisp bevel
    border = smoothstep(0.02, 0.14, u) * smoothstep(0.02, 0.14, 1.0 - u) * smoothstep(0.02, 0.14, v) * smoothstep(0.02, 0.14, 1.0 - v)
    rim_band = (1.0 - smoothstep(0.06, 0.18, np.minimum(np.minimum(u, 1.0 - u), np.minimum(v, 1.0 - v)))) * border

    alpha = clamp01((0.36 * border + 0.64 * hex_lines * border + 0.70 * rim_band))
    alpha = smoothstep(0.06, 0.28, alpha)

    dark = (0.02, 0.20, 0.48)
    mid = (0.00, 0.68, 1.00)
    bright = (0.35, 0.98, 1.00)
    intensity = clamp01(0.25 + 0.75 * hex_lines + 0.45 * rim_band)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_beam_ribbon(path: Path, dark, mid, bright, w=512, h=128):
    """Ultra-vivid solid-core energy beam texture (u=along beam, v=across width)."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    u = x / w
    v = np.abs((y + 0.5) / h * 2.0 - 1.0)  # 0=center, 1=edge

    # Crisp opaque sheath + electric flow chevrons along u
    sheath = 1.0 - smoothstep(0.70, 0.96, v)
    core = 1.0 - smoothstep(0.22, 0.48, v)
    flow = 0.78 + 0.22 * np.sin((u * 12.0 + v * 2.0) * math.pi * 2.0)

    alpha = smoothstep(0.06, 0.28, sheath)
    intensity = clamp01(0.20 + 0.50 * (1.0 - v) * flow + 0.52 * core)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def gen_spark_shard(path: Path, dark, mid, bright, size=128):
    """Crisp angular diamond plasma shard (opaque vivid core, zero foggy blob)."""
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    nx = np.abs((x + 0.5) / size * 2.0 - 1.0)
    ny = np.abs((y + 0.5) / size * 2.0 - 1.0)
    # Elongated sharp tech diamond
    d = nx * 1.45 + ny * 0.78
    mask = 1.0 - smoothstep(0.68, 0.88, d)
    core = 1.0 - smoothstep(0.25, 0.52, d)
    alpha = smoothstep(0.08, 0.25, mask)
    intensity = clamp01(0.28 + 0.72 * core)
    cr, cg, cb = color_ramp(intensity, dark, mid, bright)
    save_rgba(path, cr, cg, cb, alpha)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    out = args.out

    BLUE_DARK = (0.02, 0.14, 0.42)
    BLUE_MID = (0.00, 0.52, 1.00)
    BLUE_BRIGHT = (0.18, 0.95, 1.00)

    RED_DARK = (0.36, 0.02, 0.06)
    RED_MID = (0.96, 0.08, 0.14)
    RED_BRIGHT = (1.00, 0.56, 0.06)

    AMBER_DARK = (0.32, 0.12, 0.02)
    AMBER_MID = (0.96, 0.52, 0.04)
    AMBER_BRIGHT = (1.00, 0.86, 0.18)

    gen_shock_ring(out / "mech_shock_ring.png", BLUE_DARK, BLUE_MID, BLUE_BRIGHT)
    gen_shock_ring(out / "mech_shock_ring_red.png", RED_DARK, RED_MID, RED_BRIGHT)
    gen_shock_wall(out / "mech_shock_wall.png", BLUE_DARK, BLUE_MID, BLUE_BRIGHT)
    gen_shock_wall(out / "mech_shock_wall_red.png", RED_DARK, RED_MID, RED_BRIGHT)
    gen_dash_cone(out / "mech_dash_cone.png", BLUE_DARK, BLUE_MID, BLUE_BRIGHT)
    gen_gravity_sigil(out / "mech_gravity_sigil.png")
    gen_overload_burst(out / "mech_overload_burst.png")
    gen_hex_shield(out / "mech_hex_shield.png")
    gen_beam_ribbon(out / "mech_beam_ribbon.png", BLUE_DARK, BLUE_MID, BLUE_BRIGHT)
    gen_beam_ribbon(out / "mech_beam_ribbon_red.png", RED_DARK, RED_MID, RED_BRIGHT)
    gen_spark_shard(out / "mech_spark_shard.png", BLUE_DARK, BLUE_MID, BLUE_BRIGHT)
    gen_spark_shard(out / "mech_spark_shard_red.png", RED_DARK, RED_MID, RED_BRIGHT)
    gen_spark_shard(out / "mech_spark_shard_amber.png", AMBER_DARK, AMBER_MID, AMBER_BRIGHT)


if __name__ == "__main__":
    main()
