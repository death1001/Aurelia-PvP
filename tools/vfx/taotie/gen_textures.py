#!/usr/bin/env python3
"""Procedural no-shader crisp VFX textures for Taotie (fixed seeds, Pillow + NumPy)."""

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def save_rgba(arr_alpha: np.ndarray, out_path: Path, rgb_arr: np.ndarray | None = None):
    h, w = arr_alpha.shape
    if rgb_arr is None:
        rgb = np.full((h, w, 3), 255, dtype=np.uint8)
    else:
        rgb = np.clip(rgb_arr * 255.0, 0, 255).astype(np.uint8)
    a = np.clip(arr_alpha * 255.0, 0, 255).astype(np.uint8)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.dstack([rgb, a]), mode="RGBA").save(out_path)
    print(f"[OK] Texture {out_path.name} ({w}x{h})")


def make_claw_4stripe(size: int = 256):
    """Four razor-sharp parallel claw-rake stripes (U along sweep, V across width)."""
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    # Taper lengthwise so tips point sharply like beast claws
    h_env = np.power(np.sin(np.pi * x), 0.55)
    # 4 distinct claw grooves positioned across V
    centers = [0.20, 0.40, 0.60, 0.80]
    weights = [0.78, 1.00, 1.00, 0.78]
    val = np.zeros_like(x)
    core = np.zeros_like(x)
    for c, w in zip(centers, weights):
        # Slight curve offset per claw along length
        curve = c + 0.03 * np.sin(np.pi * x) * (1.0 if c < 0.5 else -1.0)
        d = np.abs(y - curve)
        stripe = np.exp(-np.power(d / 0.042, 2.0)) * w
        hot = np.exp(-np.power(d / 0.016, 2.0)) * w
        val = np.maximum(val, stripe)
        core = np.maximum(core, hot)
    # Subtle connecting slash haze between the 4 claws
    band = np.exp(-np.power((y - 0.50) / 0.28, 2.0)) * 0.22
    alpha = np.clip((val + band) * h_env, 0.0, 1.0)
    # Slight bright-core tinting so even alpha-blended layers show crisp bright edges
    rgb = np.stack([
        np.clip(0.85 + 0.15 * core, 0, 1),
        np.clip(0.70 + 0.30 * core, 0, 1),
        np.clip(0.65 + 0.35 * core, 0, 1),
    ], axis=-1)
    return alpha, rgb


def make_taotie_rune_ring(size: int = 256):
    """Concentric bronze cloud-thunder (云雷纹) ritual ring with crisp geometric frets."""
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    ang = np.arctan2(y, x)  # -pi..pi

    outer = np.exp(-np.power((r - 0.88) / 0.035, 2.0))
    inner = np.exp(-np.power((r - 0.64) / 0.028, 2.0))
    core_ring = np.exp(-np.power((r - 0.42) / 0.022, 2.0)) * 0.65

    # 12-fold bronze fret notches between inner and outer rings
    sector = (ang + np.pi) / (2.0 * np.pi) * 12.0
    frac = sector - np.floor(sector)
    radial_band = (r >= 0.65) & (r <= 0.87)
    # Step-key pattern: radial bars + alternating horizontal bars
    bar_radial = (frac < 0.18) | ((frac > 0.45) & (frac < 0.60) & (r > 0.73))
    bar_arc = ((r > 0.74) & (r < 0.79) & (frac > 0.15) & (frac < 0.78)) | \
              ((r > 0.82) & (r < 0.86) & (frac > 0.45) & (frac < 0.90))
    fret = np.where(radial_band & (bar_radial | bar_arc), 0.92, 0.0)

    # 6 cardinal fang spikes pointing inward from outer ring
    fang_sec = (ang + np.pi) / (2.0 * np.pi) * 6.0
    fang_d = np.abs((fang_sec - np.floor(fang_sec)) - 0.5)
    fang = np.where((r > 0.46) & (r < 0.64) & (fang_d < (r - 0.44) * 0.65), 0.85, 0.0)

    # Soft outer edge clamp so square borders never show
    edge = np.clip((0.97 - r) / 0.05, 0.0, 1.0)
    alpha = np.clip(np.maximum.reduce([outer, inner, core_ring, fret, fang]) * edge, 0.0, 1.0)
    return alpha, None


def make_vortex_streaks(size: int = 256, seed: int = 17):
    """High-contrast curved suction filaments for Skill V devour fan vortex."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    # U=angle across fan, V=radius (0=near mouth, 1=outer rim)
    val = np.zeros_like(x)
    # 14 crisp inward-sweeping soul filaments
    for i in range(14):
        u0 = (i + 0.5) / 14.0 + rng.uniform(-0.02, 0.02)
        twist = 0.08 * np.sin(y * np.pi * 1.4 + i)
        du = np.abs(x - (u0 + twist))
        w = rng.uniform(0.014, 0.026)
        streak = np.exp(-np.power(du / w, 2.0)) * (0.65 + 0.35 * rng.random())
        # Fade smoothly at outer rim and concentrate near inner mouth
        radial = np.power(np.sin(np.pi * y), 0.55) * (1.25 - 0.45 * y)
        val = np.maximum(val, streak * radial)
    # Outer rim boundary arc so players clearly read the 8.5m edge
    rim = np.exp(-np.power((y - 0.90) / 0.045, 2.0)) * 0.95
    # Side borders of the 130-deg cone
    side = np.power(np.sin(np.pi * x), 0.35)
    alpha = np.clip(np.maximum(val, rim) * side, 0.0, 1.0)
    return alpha, None


def make_spark_shard(size: int = 128):
    """Crisp elongated diamond spark/crystal shard for sharp no-shader embers."""
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    # Diamond Manhattan + stretched vertical spike
    d_dia = np.abs(x) * 1.65 + np.abs(y) * 0.95
    core = np.clip(1.0 - d_dia, 0.0, 1.0)
    val = np.power(core, 1.35)
    # Thin cross glint
    glint = np.exp(-np.power(x / 0.12, 2.0)) * np.exp(-np.power(y / 0.72, 2.0)) * 0.85
    alpha = np.clip(np.maximum(val, glint), 0.0, 1.0)
    return alpha, None


def make_crackle_noise(size: int = 256, octaves: int = 4, seed: int = 2026):
    """Periodic seamless value noise (passes vfx_validate --tile)."""
    rng = np.random.default_rng(seed)
    acc = np.zeros((size, size), dtype=np.float64)
    for o in range(octaves):
        freq = 4 << o
        if freq > size // 2:
            break
        grid = rng.random((freq, freq))
        x = (np.arange(size) + 0.5) * freq / size
        lo = x.astype(int)
        hi = (lo + 1) % freq
        t = x - lo
        w = t * t * (3 - 2 * t)
        rows = grid[:, lo] * (1 - w) + grid[:, hi] * w
        acc += (rows[lo] * (1 - w[:, None]) + rows[hi] * w[:, None]) / (2 ** o)
    acc = (acc - acc.min()) / max(acc.max() - acc.min(), 1e-6)
    g = np.clip(acc * 255.0, 0, 255).astype(np.uint8)
    return Image.fromarray(np.dstack([g, g, g, g]), mode="RGBA")


def make_rift_mask(size: int = 256, seed: int = 33):
    """Vertical jagged spatial-tear and flame-pillar energy mask."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    val = np.zeros_like(x)
    # 7 vertical energy veins wrapping seamlessly around U
    for i in range(7):
        u0 = (i + 0.5) / 7.0
        wiggle = 0.025 * np.sin(y * np.pi * (2.0 + i % 3) + rng.uniform(0, 6.28))
        du = np.abs(((x - (u0 + wiggle) + 0.5) % 1.0) - 0.5)
        vein = np.exp(-np.power(du / 0.032, 2.0))
        val = np.maximum(val, vein)
    # Clean fade at top and bottom of column
    v_env = np.power(np.sin(np.pi * y), 0.75)
    alpha = np.clip((val * 0.92 + 0.14) * v_env, 0.0, 1.0)
    return alpha, None


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate all Taotie VFX textures.")
    parser.add_argument("out_dir", type=Path, help="Output textures directory")
    args = parser.parse_args()
    out = args.out_dir.resolve()
    out.mkdir(parents=True, exist_ok=True)

    for name, fn in [
        ("claw_4stripe.png", lambda: make_claw_4stripe(256)),
        ("taotie_rune_ring.png", lambda: make_taotie_rune_ring(256)),
        ("vortex_streaks.png", lambda: make_vortex_streaks(256)),
        ("spark_shard.png", lambda: make_spark_shard(128)),
        ("rift_mask.png", lambda: make_rift_mask(256)),
    ]:
        a, rgb = fn()
        save_rgba(a, out / name, rgb)

    noise_img = make_crackle_noise(256, seed=2026)
    noise_path = out / "crackle_noise.png"
    noise_img.save(noise_path)
    print(f"[OK] Texture {noise_path.name} (256x256 seamless)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
