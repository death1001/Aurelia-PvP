#!/usr/bin/env python3
"""Fetch verified CC0 1.0 real/game-ready sci-fi & heavy impact audio clips for Zulan Titan.

All sources are CC0 1.0 Public Domain from the pinned Open Game SFX Index commit:
- Kenney Sci-Fi Sounds (https://kenney.nl/assets/sci-fi-sounds)
- Kenney Impact Sounds (https://kenney.nl/assets/impact-sounds)
- OpenGameArt Level-Up / Power-Up Pack (https://opengameart.org)
"""

from __future__ import annotations

import concurrent.futures as cf
import hashlib
import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

INDEX_COMMIT = "34bbe8b525b5ceff3804915ea745532af11f6055"
RAW_BASE = f"https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/{INDEX_COMMIT}/audio/"
INDEX_SOURCES_URL = f"https://github.com/Mcamento8/open-game-sfx-index/blob/{INDEX_COMMIT}/SOURCES.md"

PACK_META = {
    "sci-fi-sounds": ("Kenney (Sci-Fi Sounds)", "https://kenney.nl/assets/sci-fi-sounds"),
    "impact-sounds": ("Kenney (Impact Sounds)", "https://kenney.nl/assets/impact-sounds"),
    "oga-levelup-powerup": ("OpenGameArt (Level-Up / Power-Up SFX, CC0)", "https://opengameart.org"),
    "oga-hits-punches": ("OpenGameArt (Hits & Punches, CC0)", "https://opengameart.org"),
}

CLIPS: dict[str, tuple[str, str]] = {
    # Kenney Sci-Fi Sounds (CC0 1.0)
    "door_open_0": ("sci-fi-sounds", "doorOpen_000.ogg"),
    "door_open_1": ("sci-fi-sounds", "doorOpen_001.ogg"),
    "door_open_2": ("sci-fi-sounds", "doorOpen_002.ogg"),
    "door_close_0": ("sci-fi-sounds", "doorClose_000.ogg"),
    "door_close_2": ("sci-fi-sounds", "doorClose_002.ogg"),
    "engine_low_0": ("sci-fi-sounds", "spaceEngineLow_000.ogg"),
    "engine_low_2": ("sci-fi-sounds", "spaceEngineLow_002.ogg"),
    "engine_large_0": ("sci-fi-sounds", "spaceEngineLarge_000.ogg"),
    "engine_circ_0": ("sci-fi-sounds", "engineCircular_000.ogg"),
    "computer_0": ("sci-fi-sounds", "computerNoise_000.ogg"),
    "thruster_0": ("sci-fi-sounds", "thrusterFire_000.ogg"),
    "thruster_2": ("sci-fi-sounds", "thrusterFire_002.ogg"),
    "thruster_4": ("sci-fi-sounds", "thrusterFire_004.ogg"),
    "exp_crunch_1": ("sci-fi-sounds", "explosionCrunch_001.ogg"),
    "exp_crunch_3": ("sci-fi-sounds", "explosionCrunch_003.ogg"),
    "exp_crunch_4": ("sci-fi-sounds", "explosionCrunch_004.ogg"),
    "low_exp_0": ("sci-fi-sounds", "lowFrequency_explosion_000.ogg"),
    "low_exp_1": ("sci-fi-sounds", "lowFrequency_explosion_001.ogg"),
    "force_0": ("sci-fi-sounds", "forceField_000.ogg"),
    "force_1": ("sci-fi-sounds", "forceField_001.ogg"),
    "force_2": ("sci-fi-sounds", "forceField_002.ogg"),
    "force_4": ("sci-fi-sounds", "forceField_004.ogg"),
    "laser_large_0": ("sci-fi-sounds", "laserLarge_000.ogg"),
    "laser_large_2": ("sci-fi-sounds", "laserLarge_002.ogg"),
    "laser_small_0": ("sci-fi-sounds", "laserSmall_000.ogg"),
    "laser_small_2": ("sci-fi-sounds", "laserSmall_002.ogg"),
    "laser_small_3": ("sci-fi-sounds", "laserSmall_003.ogg"),
    "scifi_metal_0": ("sci-fi-sounds", "impactMetal_000.ogg"),
    "scifi_metal_3": ("sci-fi-sounds", "impactMetal_003.ogg"),
    # Kenney Impact Sounds (CC0 1.0)
    "plate_heavy_0": ("impact-sounds", "impactPlate_heavy_000.ogg"),
    "plate_heavy_1": ("impact-sounds", "impactPlate_heavy_001.ogg"),
    "metal_heavy_0": ("impact-sounds", "impactMetal_heavy_000.ogg"),
    "metal_heavy_1": ("impact-sounds", "impactMetal_heavy_001.ogg"),
    "punch_heavy_0": ("impact-sounds", "impactPunch_heavy_000.ogg"),
    "mining_0": ("impact-sounds", "impactMining_000.ogg"),
    "bell_heavy_0": ("impact-sounds", "impactBell_heavy_000.ogg"),
    # OGA Level-Up / Power-Up (CC0 1.0)
    "rise_02": ("oga-levelup-powerup", "Rise02.wav"),
    "rise_04": ("oga-levelup-powerup", "Rise04.wav"),
    "downer_01": ("oga-levelup-powerup", "Downer01.wav"),
    "fx_01": ("oga-levelup-powerup", "FX01.wav"),
}


def http_get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (ZulanTitanAudioFetcher/1.0)"})
    with urllib.request.urlopen(req, timeout=25) as resp:
        return resp.read()


def fetch_all(work_dir: Path) -> Path:
    work_dir.mkdir(parents=True, exist_ok=True)
    tasks: list[dict] = []
    for key, (pack, rel) in CLIPS.items():
        author, page = PACK_META[pack]
        encoded_rel = "/".join(urllib.parse.quote(seg) for seg in f"{pack}/{rel}".split("/"))
        url = RAW_BASE + encoded_rel
        ext = Path(rel).suffix.lower()
        tasks.append({"key": key, "author": author, "page": page, "url": url, "ext": ext})

    def download_one(item: dict) -> dict:
        out_path = work_dir / f"{item['key']}{item['ext']}"
        if not out_path.exists() or out_path.stat().st_size < 400:
            data = http_get(item["url"])
            if len(data) < 400 or data[:1] == b"<":
                raise RuntimeError(f"Invalid audio payload for {item['key']} from {item['url']}")
            out_path.write_bytes(data)
        raw = out_path.read_bytes()
        item["file"] = out_path.name
        item["bytes"] = len(raw)
        item["sha256"] = hashlib.sha256(raw).hexdigest()
        return item

    results: list[dict] = []
    with cf.ThreadPoolExecutor(max_workers=8) as ex:
        for fut in cf.as_completed([ex.submit(download_one, t) for t in tasks]):
            res = fut.result()
            results.append(res)
            print(f"[OK] {res['key']:16s} {res['bytes']:8d} B  <- {res['author']}")

    results.sort(key=lambda r: r["key"])
    manifest = {
        "license": "CC0 1.0 Universal (https://creativecommons.org/publicdomain/zero/1.0/)",
        "index_sources": INDEX_SOURCES_URL,
        "clips": results,
    }
    manifest_path = work_dir / "manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"[DONE] Fetched {len(results)} CC0 audio clips -> {manifest_path}")
    return manifest_path


def main() -> int:
    work_dir = Path("tools/vfx/.work/zulan_titan/audio_raw")
    fetch_all(work_dir)
    return 0


if __name__ == "__main__":
    sys.exit(main())
