#!/usr/bin/env python3
"""Generate all procedural VFX textures for crescentbow (Effekseer + Arrow trails)."""

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

MOD_RES = Path(__file__).resolve().parents[3] / "gpt_gemini工作区/模组开发/crescentbow/src/main/resources/assets/crescentbow"
EFFEK_TEX = MOD_RES / "effeks/textures"
FX_TEX = MOD_RES / "textures/fx"


def save_rgba(arr: np.ndarray, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(arr.astype(np.uint8), mode="RGBA").save(path)


def gen_star4(size: int = 256) -> np.ndarray:
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    # Sharp 4-point celestial cross + soft core
    spike_h = np.exp(-np.abs(y) * 14.0) * np.exp(-np.abs(x) * 2.4)
    spike_v = np.exp(-np.abs(x) * 14.0) * np.exp(-np.abs(y) * 2.4)
    diag = np.exp(-np.abs(x - y) * 16.0) * np.exp(-r * 4.5) * 0.45 + np.exp(-np.abs(x + y) * 16.0) * np.exp(-r * 4.5) * 0.45
    core = np.exp(-r * r * 14.0)
    fade = np.clip(1.0 - np.maximum(r - 0.85, 0.0) / 0.15, 0.0, 1.0)
    a = np.clip((spike_h + spike_v + diag + core) * fade, 0.0, 1.0)
    rgb = np.full((size, size, 3), 255.0)
    return np.dstack([rgb, a * 255.0])


def gen_rune_circle(size: int = 512) -> np.ndarray:
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    r = np.sqrt(x * x + y * y)
    ang = np.arctan2(y, x)

    outer = np.exp(-np.power((r - 0.88) / 0.022, 2.0))
    inner = np.exp(-np.power((r - 0.72) / 0.016, 2.0))
    core_ring = np.exp(-np.power((r - 0.34) / 0.018, 2.0)) * 0.85

    # 12 celestial tick marks + rhythmic dashed rune band
    ticks = np.exp(-np.power((r - 0.80) / 0.06, 2.0)) * np.power(np.maximum(0.0, np.cos(ang * 12.0)), 14.0)
    runes = np.exp(-np.power((r - 0.80) / 0.032, 2.0)) * (0.5 + 0.5 * np.sin(ang * 24.0 + np.sin(ang * 6.0) * 1.5)) * 0.65

    # 6-point star inscribed
    star_acc = np.zeros_like(r)
    for k in range(6):
        a0 = k * math.pi / 3.0
        a1 = (k + 2) * math.pi / 3.0
        x0, y0 = 0.72 * math.cos(a0), 0.72 * math.sin(a0)
        x1, y1 = 0.72 * math.cos(a1), 0.72 * math.sin(a1)
        dx, dy = x1 - x0, y1 - y0
        l2 = dx * dx + dy * dy
        t = np.clip(((x - x0) * dx + (y - y0) * dy) / l2, 0.0, 1.0)
        dist = np.sqrt((x - (x0 + t * dx)) ** 2 + (y - (y0 + t * dy)) ** 2)
        star_acc = np.maximum(star_acc, np.exp(-np.power(dist / 0.014, 2.0)) * 0.75)

    a = np.clip(outer + inner + core_ring + ticks + runes + star_acc, 0.0, 1.0)
    a *= np.clip(1.0 - np.maximum(r - 0.94, 0.0) / 0.06, 0.0, 1.0)
    rgb = np.full((size, size, 3), 255.0)
    return np.dstack([rgb, a * 255.0])


def gen_hex_mirror(size: int = 256) -> np.ndarray:
    y, x = np.mgrid[-1:1:complex(0, size), -1:1:complex(0, size)]
    # Exact signed distance to regular hexagon of radius 0.82
    px, py = np.abs(x), np.abs(y)
    hex_r = np.maximum(px * 0.8660254 + py * 0.5, py)
    edge = np.exp(-np.power((hex_r - 0.78) / 0.032, 2.0))
    inner_edge = np.exp(-np.power((hex_r - 0.64) / 0.018, 2.0)) * 0.75
    fill = (hex_r < 0.78).astype(np.float64) * (0.20 + 0.25 * np.exp(-hex_r * 2.5))
    # Radial crystal facet lines
    ang = np.arctan2(y, x)
    facets = (hex_r < 0.78).astype(np.float64) * np.power(np.abs(np.cos(ang * 3.0)), 28.0) * 0.65
    a = np.clip(edge + inner_edge + fill + facets, 0.0, 1.0)
    rgb = np.full((size, size, 3), 255.0)
    return np.dstack([rgb, a * 255.0])


def gen_trail_beam(w: int = 256, h: int = 64) -> np.ndarray:
    """Soft luminous energy ribbon with subtle stardust modulation for arrow trails."""
    y, x = np.mgrid[-1:1:complex(0, h), 0:1:complex(0, w)]
    core = np.exp(-y * y * 10.0)
    halo = np.exp(-y * y * 2.8) * 0.45
    # Subtle energy ripple along trail length
    wave = 0.82 + 0.18 * np.sin(x * math.pi * 6.0) * np.cos(y * math.pi * 2.0)
    # Soft fade at tail (x -> 1) and clean tip (x -> 0)
    length_fade = np.power(1.0 - x, 0.55) * np.clip(x / 0.04, 0.0, 1.0)
    a = np.clip((core + halo) * wave * length_fade, 0.0, 1.0)
    rgb = np.full((h, w, 3), 255.0)
    return np.dstack([rgb, a * 255.0])


def main() -> None:
    # Call shared tex_gen.py primitives for core textures
    import subprocess, sys
    tex_gen = Path(__file__).resolve().parents[1] / "tex_gen.py"
    for kind, fname in [
        ("radial_glow", "glow.png"),
        ("ring_aura", "ring.png"),
        ("slash_gradient", "slash.png"),
        ("seamless_noise", "noise.png"),
    ]:
        subprocess.run([sys.executable, str(tex_gen), kind, str(EFFEK_TEX / fname), "--size", "256"], check=True)

    save_rgba(gen_star4(256), EFFEK_TEX / "star4.png")
    save_rgba(gen_rune_circle(512), EFFEK_TEX / "rune_circle.png")
    save_rgba(gen_hex_mirror(256), EFFEK_TEX / "hex_mirror.png")

    # Also place arrow trail & moon glow textures in standard MC textures/fx/
    save_rgba(gen_trail_beam(256, 64), FX_TEX / "trail_beam.png")
    save_rgba(gen_star4(256), FX_TEX / "star4.png")
    print(f"[OK] All crescentbow VFX textures generated in {EFFEK_TEX} and {FX_TEX}")


if __name__ == "__main__":
    main()
