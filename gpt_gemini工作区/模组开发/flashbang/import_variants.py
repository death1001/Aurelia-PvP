#!/usr/bin/env python3
"""
Scans custom_variants/ for paired PNG + audio files (same stem, e.g. meme1.png + meme1.mp3),
converts audio to native Minecraft OGG Vorbis via ffmpeg, copies PNGs into assets/flashbang/textures/overlay/,
and updates sounds.json and variants.json (up to 20 pairs).

If custom_variants/ has no valid pairs, keeps existing assets untouched.
"""
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
CUSTOM_DIR = ROOT / "custom_variants"
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "flashbang"
TEX_OVERLAY = ASSETS / "textures" / "overlay"
SOUNDS_DIR = ASSETS / "sounds"
AUDIO_EXTS = (".mp3", ".ogg", ".wav", ".m4a", ".flac")
MAX_VARIANTS = 20


def find_pairs() -> list[tuple[str, Path, Path]]:
    if not CUSTOM_DIR.exists():
        return []
    pngs = {p.stem: p for p in CUSTOM_DIR.iterdir() if p.is_file() and p.suffix.lower() == ".png"}
    pairs = []
    for stem in sorted(pngs.keys()):
        audio_match = None
        for ext in AUDIO_EXTS:
            candidate = CUSTOM_DIR / f"{stem}{ext}"
            if candidate.is_file():
                audio_match = candidate
                break
        if audio_match is not None:
            pairs.append((stem, pngs[stem], audio_match))
    return pairs


def convert_audio_to_ogg(src: Path, dst: Path) -> None:
    dst.parent.mkdir(parents=True, exist_ok=True)
    if src.suffix.lower() == ".ogg":
        shutil.copy2(src, dst)
        return
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        raise RuntimeError("ffmpeg not found in PATH; required to convert audio to .ogg")
    subprocess.run(
        [
            ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
            "-i", str(src),
            "-vn",
            "-c:a", "libvorbis", "-q:a", "5", "-ar", "44100",
            str(dst),
        ],
        check=True,
    )


def main() -> None:
    pairs = find_pairs()
    if not pairs:
        print("custom_variants/ has no paired PNG + audio files; keeping current built-in variants.")
        return

    if len(pairs) > MAX_VARIANTS:
        print(f"Warning: found {len(pairs)} pairs, truncating to max {MAX_VARIANTS}.", file=sys.stderr)
        pairs = pairs[:MAX_VARIANTS]

    TEX_OVERLAY.mkdir(parents=True, exist_ok=True)
    SOUNDS_DIR.mkdir(parents=True, exist_ok=True)

    # Remove old variant_* files so removed pairs do not linger
    for old in TEX_OVERLAY.glob("variant_*.png"):
        old.unlink()
    for old in SOUNDS_DIR.glob("variant_*.ogg"):
        old.unlink()

    indices = []
    for idx, (stem, png_path, audio_path) in enumerate(pairs):
        shutil.copy2(png_path, TEX_OVERLAY / f"variant_{idx}.png")
        convert_audio_to_ogg(audio_path, SOUNDS_DIR / f"variant_{idx}.ogg")
        indices.append(idx)
        print(f"  [variant_{idx}] {png_path.name} + {audio_path.name} -> OGG")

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
    for idx in indices:
        sounds[f"variant_{idx}"] = {
            "subtitle": "subtitles.flashbang.flash",
            "sounds": [{"name": f"flashbang:variant_{idx}", "stream": True}],
        }

    (ASSETS / "sounds.json").write_text(json.dumps(sounds, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    (ASSETS / "variants.json").write_text(json.dumps({"variants": indices}, indent=2) + "\n", encoding="utf-8")
    print(f"Imported {len(indices)} custom PNG+audio pair(s) successfully.")


if __name__ == "__main__":
    main()
