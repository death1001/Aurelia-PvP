#!/usr/bin/env python3
"""Procedural rich multi-color no-shader RGBA textures for Taotie (fixed seeds, Pillow + NumPy).

Design philosophy for Minecraft 1.20.1 NO-SHADER OpenGL baseline:
- Never rely on flat white masks stacked with Additive (which washes out into pure white!).
- Bake rich multi-stop color ramps directly into RGBA textures (obsidian outer edge -> saturated
  midtone -> glowing core) so Alpha-blended layers have crisp dark-to-bright depth in daylight,
  and selective Additive accents never blow out into white rectangles.
"""

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def save_rgba(alpha: np.ndarray, rgb: np.ndarray, out_path: Path):
    h, w = alpha.shape
    rgb_u8 = np.clip(rgb * 255.0, 0, 255).astype(np.uint8)
    a_u8 = np.clip(alpha * 255.0, 0, 255).astype(np.uint8)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.dstack([rgb_u8, a_u8]), mode="RGBA").save(out_path)
    print(f"[OK] Texture {out_path.name} ({w}x{h})")


def ramp3(t: np.ndarray, c0, c1, c2, mid: float = 0.55) -> np.ndarray:
    """Smooth 3-stop RGB gradient for scalar field t in [0, 1]."""
    t = np.clip(t, 0.0, 1.0)
    c0 = np.asarray(c0, dtype=np.float64)
    c1 = np.asarray(c1, dtype=np.float64)
    c2 = np.asarray(c2, dtype=np.float64)
    w_lo = np.clip(t / max(mid, 1e-4), 0.0, 1.0)[..., None]
    w_hi = np.clip((t - mid) / max(1.0 - mid, 1e-4), 0.0, 1.0)[..., None]
    lo = c0 * (1.0 - w_lo) + c1 * w_lo
    hi = c1 * (1.0 - w_hi) + c2 * w_hi
    return np.where(t[..., None] < mid, lo, hi)


def fbm_periodic(size: int, base_freq: int = 4, octaves: int = 4, seed: int = 42) -> np.ndarray:
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float64)
    amp = 1.0
    total = 0.0
    for o in range(octaves):
        freq = base_freq << o
        if freq > size // 2:
            break
        grid = rng.random((freq, freq))
        x = (np.arange(size) + 0.5) * freq / size
        lo = x.astype(int)
        hi = (lo + 1) % freq
        t = x - lo
        w = t * t * (3.0 - 2.0 * t)
        rows = grid[:, lo] * (1.0 - w) + grid[:, hi] * w
        acc += (rows[lo] * (1.0 - w[:, None]) + rows[hi] * w[:, None]) * amp
        total += amp
        amp *= 0.5
    acc /= max(total, 1e-6)
    return (acc - acc.min()) / max(acc.max() - acc.min(), 1e-6)


def _claw_4stripe_fields(size: int = 256, seed: int = 11):
    """Shared sculpted 4-claw rake field with organic flame-edge turbulence."""
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    noise = fbm_periodic(size, base_freq=6, octaves=4, seed=seed)
    # Sharp beast-claw taper along U (sweep length)
    h_env = np.power(np.sin(np.pi * x), 0.45)
    # 4 fierce curved parallel claw gouges across V
    centers = [0.17, 0.39, 0.61, 0.83]
    weights = [0.85, 1.00, 1.00, 0.85]
    val = np.zeros_like(x)
    core = np.zeros_like(x)
    for idx, (c, w) in enumerate(zip(centers, weights)):
        curve = c + 0.04 * np.sin(np.pi * x) * (1.0 if c < 0.5 else -1.0) + (noise - 0.5) * 0.035
        d = np.abs(y - curve)
        stripe = np.exp(-np.power(d / 0.056, 2.0)) * w
        hot = np.exp(-np.power(d / 0.019, 2.0)) * w
        val = np.maximum(val, stripe)
        core = np.maximum(core, hot)
    # Dark smoking slash webbing connecting the 4 claws so silhouette reads bold at distance
    web = np.exp(-np.power((y - 0.50) / 0.34, 2.0)) * (0.48 + 0.30 * noise)
    alpha = np.clip(np.maximum(val, web) * h_env, 0.0, 1.0)
    # Hard outer trim so square U/V boundaries never appear
    v_trim = np.clip(np.minimum(y, 1.0 - y) / 0.06, 0.0, 1.0)
    alpha = np.clip(alpha * v_trim, 0.0, 1.0)
    heat = np.clip(0.32 * val + 0.78 * core + 0.15 * noise * val, 0.0, 1.0)
    return alpha, heat


def make_claw_4stripe_crimson(size: int = 256):
    """Molten Crimson Lacquer 4-claw texture: obsidian-maroon edge -> blazing crimson -> molten gold core."""
    alpha, heat = _claw_4stripe_fields(size, seed=11)
    rgb = ramp3(
        heat,
        c0=(0.14, 0.02, 0.04),  # obsidian lacquer shadow
        c1=(0.86, 0.10, 0.14),  # rich cinnabar crimson
        c2=(1.00, 0.78, 0.24),  # molten gold core (not pure white!)
        mid=0.52,
    )
    return alpha, rgb


def make_claw_4stripe_violet(size: int = 256):
    """Abyssal Violet Crystal 4-claw texture for Skill X cast/waves: dark void -> royal violet -> neon magenta-gold."""
    alpha, heat = _claw_4stripe_fields(size, seed=23)
    rgb = ramp3(
        heat,
        c0=(0.10, 0.02, 0.18),  # deep abyss obsidian
        c1=(0.56, 0.12, 0.92),  # rich neon violet
        c2=(1.00, 0.62, 0.98),  # bright crystal lilac core
        mid=0.52,
    )
    return alpha, rgb


def make_taotie_rune_ring(size: int = 256):
    """Volcanic bronze cloud-thunder (云雷纹) seal with dark obsidian crater backing + molten crimson cracks + gold frets."""
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    ang = np.arctan2(y, x)
    noise = fbm_periodic(size, base_freq=8, octaves=4, seed=71)

    # Outer double ring + inner altar ring
    outer = np.exp(-np.power((r - 0.89) / 0.038, 2.0))
    outer2 = np.exp(-np.power((r - 0.79) / 0.020, 2.0)) * 0.80
    inner = np.exp(-np.power((r - 0.60) / 0.030, 2.0))
    core_ring = np.exp(-np.power((r - 0.34) / 0.024, 2.0)) * 0.75

    # 12-fold antique bronze fret pattern between r=0.61 and r=0.88
    sector = (ang + np.pi) / (2.0 * np.pi) * 12.0
    frac = sector - np.floor(sector)
    radial_band = (r >= 0.61) & (r <= 0.88)
    bar_radial = (frac < 0.20) | ((frac > 0.44) & (frac < 0.62) & (r > 0.72))
    bar_arc = ((r > 0.72) & (r < 0.78) & (frac > 0.16) & (frac < 0.78)) | \
              ((r > 0.82) & (r < 0.86) & (frac > 0.44) & (frac < 0.90))
    fret = np.where(radial_band & (bar_radial | bar_arc), 0.96, 0.0)

    # 8 fierce jagged magma ground-cracks radiating from center
    crack_sec = (ang + np.pi) / (2.0 * np.pi) * 8.0 + (noise - 0.5) * 0.28
    crack_d = np.abs((crack_sec - np.floor(crack_sec)) - 0.5)
    crack = np.exp(-np.power(crack_d / 0.055, 2.0)) * np.clip((0.92 - r) / 0.15, 0.0, 1.0) * (r > 0.14)

    # 6 sharp Taotie fang wedges pointing inward
    fang_sec = (ang + np.pi) / (2.0 * np.pi) * 6.0
    fang_d = np.abs((fang_sec - np.floor(fang_sec)) - 0.5)
    fang = np.where((r > 0.38) & (r < 0.60) & (fang_d < (r - 0.36) * 0.72), 0.92, 0.0)

    # Subtle dark scorched disc backing inside r<0.93 so runes pop sharply against bright stone!
    scorch = np.clip((0.94 - r) / 0.10, 0.0, 1.0) * (0.42 + 0.22 * noise) * (1.0 - 0.55 * np.exp(-np.power(r / 0.22, 2.0)))

    rune_line = np.maximum.reduce([outer, outer2, inner, core_ring, fret, fang])
    edge = np.clip((0.97 - r) / 0.04, 0.0, 1.0)
    alpha = np.clip(np.maximum.reduce([scorch, rune_line, crack * 0.92]) * edge, 0.0, 1.0)

    # Color: dark obsidian-charcoal scorch -> molten crimson cracks -> antique gold/amber runes
    rgb = np.zeros((size, size, 3), dtype=np.float64)
    # Base scorched volcanic charcoal-crimson
    rgb[:] = np.array([0.11, 0.02, 0.03])
    # Layer crimson cracks
    c_w = np.clip(crack, 0.0, 1.0)[..., None]
    crack_col = ramp3(crack, (0.35, 0.03, 0.05), (0.92, 0.16, 0.12), (1.00, 0.64, 0.18), mid=0.55)
    rgb = rgb * (1.0 - c_w) + crack_col * c_w
    # Layer antique molten-bronze runes on top
    r_w = np.clip(rune_line, 0.0, 1.0)[..., None]
    rune_col = ramp3(rune_line, (0.58, 0.10, 0.08), (0.94, 0.42, 0.14), (1.00, 0.80, 0.34), mid=0.58)
    rgb = rgb * (1.0 - r_w) + rune_col * r_w
    return alpha, rgb


def make_abyss_rune_ring(size: int = 256):
    """Abyssal purple-teal rune seal for Skill V maw, Skill B shadowstep, and Skill R harvest."""
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    ang = np.arctan2(y, x)
    noise = fbm_periodic(size, base_freq=8, octaves=4, seed=97)

    outer = np.exp(-np.power((r - 0.88) / 0.042, 2.0))
    inner = np.exp(-np.power((r - 0.56) / 0.032, 2.0))
    # Swirling spiral arms pulling into the center
    spiral_ang = ang + r * 3.8
    swirl = np.power(0.5 + 0.5 * np.sin(spiral_ang * 6.0 + noise * 2.2), 3.0) * np.clip((0.88 - r) / 0.15, 0.0, 1.0) * (r > 0.16)
    # 12 sharp rune ticks
    tick_sec = (ang + np.pi) / (2.0 * np.pi) * 12.0
    tick = np.where((r > 0.62) & (r < 0.84) & ((tick_sec - np.floor(tick_sec)) < 0.24), 0.90, 0.0)

    dark_void = np.clip((0.93 - r) / 0.09, 0.0, 1.0) * (0.48 + 0.25 * noise)
    energy = np.maximum.reduce([outer, inner, swirl * 0.95, tick])
    edge = np.clip((0.97 - r) / 0.04, 0.0, 1.0)
    alpha = np.clip(np.maximum(dark_void, energy) * edge, 0.0, 1.0)

    rgb = ramp3(
        energy,
        c0=(0.07, 0.01, 0.14),  # obsidian void
        c1=(0.56, 0.12, 0.94),  # deep abyss violet
        c2=(0.24, 0.96, 0.88),  # crisp soul-teal highlight
        mid=0.58,
    )
    return alpha, rgb


def make_vortex_streaks(size: int = 256, seed: int = 17):
    """Deep abyssal purple + luminous soul-teal suction currents for Skill V devour cone."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    noise = fbm_periodic(size, base_freq=6, octaves=4, seed=seed + 5)

    streaks = np.zeros_like(x)
    teal_veins = np.zeros_like(x)
    # 16 dramatic inward-sweeping suction ribbons
    for i in range(16):
        u0 = (i + 0.5) / 16.0 + rng.uniform(-0.018, 0.018)
        twist = 0.07 * np.sin(y * np.pi * 1.6 + i) + (noise - 0.5) * 0.03
        du = np.abs(x - (u0 + twist))
        w = rng.uniform(0.016, 0.028)
        s = np.exp(-np.power(du / w, 2.0)) * (0.72 + 0.28 * rng.random())
        radial = np.power(np.sin(np.pi * y), 0.45) * (1.25 - 0.35 * y)
        streaks = np.maximum(streaks, s * radial)
        if i % 3 == 0:
            teal_veins = np.maximum(teal_veins, np.exp(-np.power(du / (w * 0.55), 2.0)) * radial)

    # Clear 8.5m outer rim arc + flanking cone walls so PvP hitbox is unmistakably readable
    rim = np.exp(-np.power((y - 0.91) / 0.042, 2.0)) * 0.98
    edge_left = np.exp(-np.power((x - 0.05) / 0.032, 2.0)) * 0.90
    edge_right = np.exp(-np.power((x - 0.95) / 0.032, 2.0)) * 0.90
    # Dark translucent abyssal mist bed
    mist = (0.36 + 0.24 * noise) * np.power(np.sin(np.pi * y), 0.55)

    side = np.power(np.sin(np.pi * x), 0.28)
    energy = np.maximum.reduce([streaks, rim, edge_left, edge_right])
    alpha = np.clip(np.maximum(mist, energy) * side, 0.0, 1.0)

    # Rich color: dark abyssal purple bed -> vivid violet -> soul-teal veins & rim highlight
    rgb = ramp3(
        energy,
        c0=(0.10, 0.02, 0.20),
        c1=(0.54, 0.14, 0.92),
        c2=(0.82, 0.38, 1.00),
        mid=0.55,
    )
    t_w = np.clip(np.maximum(teal_veins, rim * 0.72), 0.0, 1.0)[..., None]
    teal_col = np.array([0.22, 0.96, 0.86])
    rgb = rgb * (1.0 - t_w * 0.85) + teal_col * (t_w * 0.85)
    return alpha, rgb


def make_spark_shard(size: int = 128):
    """Crisp diamond ember/crystal shard with saturated warm core (no blown-out square halo)."""
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    d_dia = np.abs(x) * 1.75 + np.abs(y) * 0.95
    core = np.clip(1.0 - d_dia, 0.0, 1.0)
    val = np.power(core, 1.40)
    glint = np.exp(-np.power(x / 0.10, 2.0)) * np.exp(-np.power(y / 0.68, 2.0)) * 0.90
    alpha = np.clip(np.maximum(val, glint), 0.0, 1.0)
    # Neutral-warm soft tint so vertex colors (gold/crimson/violet/teal) tint cleanly without whiteout
    rgb = ramp3(alpha, (0.55, 0.55, 0.55), (0.92, 0.92, 0.92), (1.00, 1.00, 1.00), mid=0.55)
    return alpha, rgb


def make_rift_mask(size: int = 256, seed: int = 33):
    """Volcanic obsidian-to-crimson/violet veined vertical pillar/rift energy texture with wispy feathered ends."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    noise = fbm_periodic(size, base_freq=6, octaves=4, seed=seed)
    val = np.zeros_like(x)
    core = np.zeros_like(x)
    for i in range(9):
        u0 = (i + 0.5) / 9.0
        wiggle = 0.036 * np.sin(y * np.pi * (2.0 + i % 3) + rng.uniform(0, 6.28)) + (noise - 0.5) * 0.035
        du = np.abs(((x - (u0 + wiggle) + 0.5) % 1.0) - 0.5)
        val = np.maximum(val, np.exp(-np.power(du / 0.036, 2.0)))
        core = np.maximum(core, np.exp(-np.power(du / 0.014, 2.0)))
    # Organic flame/rift-tip taper at top & bottom so cylinder NEVER shows a flat horizontal cutoff rim!
    y_top_cut = 0.88 - 0.22 * noise
    top_fade = np.clip((y_top_cut - y) / 0.24, 0.0, 1.0)
    bot_fade = np.clip((y - 0.04) / 0.14, 0.0, 1.0)
    v_env = np.power(np.sin(np.pi * y), 1.35) * top_fade * bot_fade
    alpha = np.clip(np.maximum(val * 0.96, 0.36 * noise + 0.12) * v_env, 0.0, 1.0)
    heat = np.clip(0.28 + 0.52 * val + 0.35 * core, 0.0, 1.0)
    rgb = ramp3(heat, (0.20, 0.16, 0.22), (0.82, 0.76, 0.85), (1.00, 0.96, 0.92), mid=0.60)
    return alpha, rgb


def make_claw_pillar_magma(size: int = 256, seed: int = 44):
    """Obsidian beast-claw spire texture with glowing crimson-gold magma veins for C Slam & Awaken."""
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    noise = fbm_periodic(size, base_freq=6, octaves=4, seed=seed)
    # Solid curved blade silhouette (U across blade width, V up blade height)
    u_edge = np.exp(-np.power((np.abs(x - 0.5) - 0.34) / 0.09, 2.0)) * (np.abs(x - 0.5) < 0.46)
    body = np.clip((0.46 - np.abs(x - 0.5)) / 0.08, 0.0, 1.0)
    v_fade = np.clip(y / 0.08, 0.0, 1.0) * np.clip((1.0 - y) / 0.14, 0.0, 1.0)
    # Glowing magma cracks running up the obsidian claw
    vein = np.power(np.clip(1.0 - np.abs(noise - 0.50) * 5.2, 0.0, 1.0), 1.6)
    glow = np.clip(np.maximum(u_edge * 0.95, vein * 0.88) + 0.35 * (y ** 1.4), 0.0, 1.0)
    alpha = np.clip(body * v_fade, 0.0, 1.0)
    rgb = ramp3(
        glow,
        c0=(0.12, 0.02, 0.04),  # obsidian claw armor
        c1=(0.88, 0.12, 0.12),  # volcanic crimson fissure
        c2=(1.00, 0.76, 0.22),  # molten gold razor edge
        mid=0.52,
    )
    return alpha, rgb


def make_crackle_noise(size: int = 256, octaves: int = 4, seed: int = 2026):
    """Periodic seamless magma/abyssal crackle noise (passes vfx_validate --tile)."""
    acc = fbm_periodic(size, base_freq=4, octaves=octaves, seed=seed)
    # Contrast-boosted smooth periodic noise
    g = np.clip(acc * 255.0, 0, 255).astype(np.uint8)
    # Tinted dark crimson-violet periodic noise so it never washes out
    r = np.clip((0.25 + 0.75 * acc) * 255.0, 0, 255).astype(np.uint8)
    gr = np.clip((0.08 + 0.55 * (acc ** 1.4)) * 255.0, 0, 255).astype(np.uint8)
    b = np.clip((0.18 + 0.65 * acc) * 255.0, 0, 255).astype(np.uint8)
    return Image.fromarray(np.dstack([r, gr, b, g]), mode="RGBA")


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate all Taotie VFX textures.")
    parser.add_argument("out_dir", type=Path, help="Output textures directory")
    args = parser.parse_args()
    out = args.out_dir.resolve()
    out.mkdir(parents=True, exist_ok=True)

    for name, fn in [
        ("claw_4stripe.png", lambda: make_claw_4stripe_crimson(256)),
        ("claw_4stripe_violet.png", lambda: make_claw_4stripe_violet(256)),
        ("taotie_rune_ring.png", lambda: make_taotie_rune_ring(256)),
        ("abyss_rune_ring.png", lambda: make_abyss_rune_ring(256)),
        ("vortex_streaks.png", lambda: make_vortex_streaks(256)),
        ("spark_shard.png", lambda: make_spark_shard(128)),
        ("rift_mask.png", lambda: make_rift_mask(256)),
        ("claw_pillar_magma.png", lambda: make_claw_pillar_magma(256)),
    ]:
        a, rgb = fn()
        save_rgba(a, rgb, out / name)

    noise_img = make_crackle_noise(256, seed=2026)
    noise_path = out / "crackle_noise.png"
    noise_img.save(noise_path)
    print(f"[OK] Texture {noise_path.name} (256x256 seamless)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
