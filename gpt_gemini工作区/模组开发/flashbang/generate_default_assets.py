#!/usr/bin/env python3
"""
Generates default开箱即用 assets for the flashbang mod:
- 16x16 item texture (flashbang.png)
- 3 distinct default fullscreen PNG overlays (variant_0..2)
- Native OGG sounds (bounce, detonate, variant_0..2) via ffmpeg
- sounds.json and variants.json
"""
import json
import math
import os
import shutil
import struct
import subprocess
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "flashbang"
TEX_ITEM = ASSETS / "textures" / "item"
TEX_OVERLAY = ASSETS / "textures" / "overlay"
SOUNDS_DIR = ASSETS / "sounds"
CUSTOM_DIR = ROOT / "custom_variants"


def write_png(path: Path, width: int, height: int, rgba_bytes: bytes) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = bytearray()
    stride = width * 4
    for y in range(height):
        raw.append(0)  # filter type 0
        raw.extend(rgba_bytes[y * stride : (y + 1) * stride])

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 6)) + chunk(b"IEND", b"")
    path.write_bytes(png)


def make_item_icon() -> None:
    w, h = 16, 16
    px = bytearray(w * h * 4)

    def set_px(x: int, y: int, r: int, g: int, b: int, a: int = 255) -> None:
        if 0 <= x < w and 0 <= y < h:
            idx = (y * w + x) * 4
            px[idx : idx + 4] = bytes((r, g, b, a))

    # Top pin ring (gold/yellow)
    for x, y in [(9, 1), (10, 1), (11, 2), (11, 3), (10, 4), (9, 3)]:
        set_px(x, y, 245, 205, 70)
    # Fuse cap
    for x in range(6, 10):
        set_px(x, 2, 160, 170, 185)
        set_px(x, 3, 120, 130, 145)
    # Canister body
    for y in range(4, 14):
        for x in range(5, 11):
            if (x in (5, 10)) and (y in (4, 13)):
                continue
            # Shading left-to-right
            if x == 5:
                c = (150, 160, 175)
            elif x == 6:
                c = (225, 235, 245)
            elif x in (7, 8):
                c = (200, 212, 226)
            elif x == 9:
                c = (135, 148, 165)
            else:
                c = (95, 105, 120)
            # Glowing flash band in the middle
            if y in (7, 8, 9):
                if x in (6, 7, 8):
                    c = (255, 255, 255)
                else:
                    c = (140, 225, 255)
            # Dark rim lines
            if y in (6, 10):
                c = (65, 75, 90)
            set_px(x, y, *c)
    # Bottom cap
    for x in range(6, 10):
        set_px(x, 14, 90, 100, 115)

    write_png(TEX_ITEM / "flashbang.png", w, h, bytes(px))


def make_overlay(path: Path, center_rgb, edge_rgb) -> None:
    w, h = 256, 144
    px = bytearray(w * h * 4)
    cx, cy = w / 2.0, h / 2.0
    max_d = math.hypot(cx, cy)
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy) / max_d
            t = min(1.0, d * d * 1.15)
            r = int(center_rgb[0] * (1 - t) + edge_rgb[0] * t)
            g = int(center_rgb[1] * (1 - t) + edge_rgb[1] * t)
            b = int(center_rgb[2] * (1 - t) + edge_rgb[2] * t)
            idx = (y * w + x) * 4
            px[idx : idx + 4] = bytes((r, g, b, 255))
    write_png(path, w, h, bytes(px))


def run_ffmpeg(args: list[str]) -> None:
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg not found in PATH")
    subprocess.run([ffmpeg, "-y", "-hide_banner", "-loglevel", "error", *args], check=True)


def make_default_sounds() -> None:
    SOUNDS_DIR.mkdir(parents=True, exist_ok=True)
    # Bounce: short crisp metallic ping
    run_ffmpeg([
        "-f", "lavfi", "-i", "sine=frequency=1480:duration=0.09",
        "-af", "afade=t=out:st=0.01:d=0.08,volume=0.6",
        "-c:a", "libvorbis", "-q:a", "4", "-ar", "44100", "-ac", "1",
        str(SOUNDS_DIR / "bounce.ogg"),
    ])
    # Detonate: punchy white-noise burst
    run_ffmpeg([
        "-f", "lavfi", "-i", "anoisesrc=d=0.45:c=white:a=0.8",
        "-af", "highpass=f=300,afade=t=out:st=0.04:d=0.41,volume=0.85",
        "-c:a", "libvorbis", "-q:a", "4", "-ar", "44100", "-ac", "1",
        str(SOUNDS_DIR / "detonate.ogg"),
    ])
    # Variant 0: classic flashbang ear-ring
    run_ffmpeg([
        "-f", "lavfi", "-i", "sine=frequency=3200:duration=3.8",
        "-af", "afade=t=in:st=0:d=0.03,afade=t=out:st=1.4:d=2.4,volume=0.35",
        "-c:a", "libvorbis", "-q:a", "4", "-ar", "44100", "-ac", "2",
        str(SOUNDS_DIR / "variant_0.ogg"),
    ])
    # Variant 1: warm holy chord
    run_ffmpeg([
        "-f", "lavfi", "-i", "sine=frequency=523.25:duration=3.8",
        "-f", "lavfi", "-i", "sine=frequency=659.25:duration=3.8",
        "-f", "lavfi", "-i", "sine=frequency=783.99:duration=3.8",
        "-filter_complex", "amix=inputs=3:duration=shortest,afade=t=in:st=0:d=0.05,afade=t=out:st=1.5:d=2.3,volume=0.55",
        "-c:a", "libvorbis", "-q:a", "4", "-ar", "44100", "-ac", "2",
        str(SOUNDS_DIR / "variant_1.ogg"),
    ])
    # Variant 2: sci-fi arc flash
    run_ffmpeg([
        "-f", "lavfi", "-i", "sine=frequency=880:duration=3.8",
        "-f", "lavfi", "-i", "sine=frequency=1320:duration=3.8",
        "-filter_complex", "amix=inputs=2:duration=shortest,tremolo=f=9:d=0.5,afade=t=out:st=1.2:d=2.6,volume=0.45",
        "-c:a", "libvorbis", "-q:a", "4", "-ar", "44100", "-ac", "2",
        str(SOUNDS_DIR / "variant_2.ogg"),
    ])


def write_manifests(variant_indices: list[int]) -> None:
    sounds = {
        "bounce": {
            "subtitle": "subtitles.flashbang.bounce",
            "sounds": ["flashbang:bounce"],
        },
        "detonate": {
            "subtitle": "subtitles.flashbang.detonate",
            "sounds": ["flashbang:detonate"],
        },
    }
    for idx in variant_indices:
        sounds[f"variant_{idx}"] = {
            "subtitle": "subtitles.flashbang.flash",
            "sounds": [{"name": f"flashbang:variant_{idx}", "stream": True}],
        }
    (ASSETS / "sounds.json").write_text(json.dumps(sounds, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    (ASSETS / "variants.json").write_text(json.dumps({"variants": variant_indices}, indent=2) + "\n", encoding="utf-8")


def main() -> None:
    CUSTOM_DIR.mkdir(parents=True, exist_ok=True)
    make_item_icon()
    make_overlay(TEX_OVERLAY / "variant_0.png", (255, 255, 255), (235, 242, 255))
    make_overlay(TEX_OVERLAY / "variant_1.png", (255, 252, 230), (255, 215, 130))
    make_overlay(TEX_OVERLAY / "variant_2.png", (245, 253, 255), (140, 215, 255))
    make_default_sounds()
    write_manifests([0, 1, 2])
    print("Generated default flashbang assets (3 variants).")


if __name__ == "__main__":
    main()
