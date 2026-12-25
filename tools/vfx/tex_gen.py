#!/usr/bin/env python3
"""Procedural grayscale/RGBA VFX texture generator (Pillow + NumPy)."""

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def make_radial_glow(size: int, power: float = 2.4) -> Image.Image:
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.clip(np.sqrt(x * x + y * y), 0.0, 1.0)
    v = np.power(1.0 - r, power)
    a = (v * 255.0).astype(np.uint8)
    rgb = np.full((size, size, 3), 255, dtype=np.uint8)
    return Image.fromarray(np.dstack([rgb, a]), mode="RGBA")


def make_ring_aura(size: int, radius: float = 0.72, thickness: float = 0.12) -> Image.Image:
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    d = np.abs(r - radius) / max(thickness, 1e-4)
    v = np.exp(-d * d * 2.5) * np.clip(1.0 - np.maximum(r - 0.95, 0.0) / 0.05, 0.0, 1.0)
    a = (np.clip(v, 0.0, 1.0) * 255.0).astype(np.uint8)
    rgb = np.full((size, size, 3), 255, dtype=np.uint8)
    return Image.fromarray(np.dstack([rgb, a]), mode="RGBA")


def make_slash_gradient(size: int) -> Image.Image:
    """Horizontal UV-scrollable slash mask (sharp leading edge, soft trailing tail)."""
    y, x = np.mgrid[0:1:complex(0, size), 0:1:complex(0, size)]
    # Vertical profile: bright core near v=0.25, fades toward edges
    v_prof = np.exp(-np.power((y - 0.35) / 0.25, 2.0)) * np.sin(np.pi * y)
    # Horizontal taper: fades cleanly at both ends
    h_prof = np.power(np.sin(np.pi * x), 0.7)
    val = np.clip(v_prof * h_prof, 0.0, 1.0)
    a = (val * 255.0).astype(np.uint8)
    rgb = np.full((size, size, 3), 255, dtype=np.uint8)
    return Image.fromarray(np.dstack([rgb, a]), mode="RGBA")


def make_seamless_noise(size: int, octaves: int = 4, seed: int = 42) -> Image.Image:
    """Periodic value noise. Sample pixel centres, wrap both grid axes."""
    if size < 8 or octaves < 1:
        raise ValueError("noise requires size >= 8 and at least one octave")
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
    g = (acc * 255.0).astype(np.uint8)
    return Image.fromarray(np.dstack([g, g, g, g]), mode="RGBA")


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate procedural VFX base textures.")
    parser.add_argument("kind", choices=["radial_glow", "ring_aura", "slash_gradient", "seamless_noise"])
    parser.add_argument("output", help="Output .png path")
    parser.add_argument("--size", type=int, default=256, help="Texture width/height in pixels (default 256)")
    parser.add_argument("--seed", type=int, default=42, help="Random seed for noise")
    args = parser.parse_args()

    out_path = Path(args.output).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)

    if args.kind == "radial_glow":
        img = make_radial_glow(args.size)
    elif args.kind == "ring_aura":
        img = make_ring_aura(args.size)
    elif args.kind == "slash_gradient":
        img = make_slash_gradient(args.size)
    else:
        img = make_seamless_noise(args.size, seed=args.seed)

    from uuid import uuid4
    from vfx_validate import validate
    if out_path.suffix.lower() != ".png":
        parser.error("expected PNG output")
    temp = out_path.with_name(uuid4().hex + ".png")
    try:
        img.save(temp)
        validate(temp, tile=args.kind == "seamless_noise")
        temp.replace(out_path)
    finally:
        temp.unlink(missing_ok=True)
    print(f"[OK] Generated {args.kind} ({args.size}x{args.size}) -> {out_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
