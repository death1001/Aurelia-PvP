#!/usr/bin/env python3
"""Fetch CC0 1.0 real/foley sound assets for Taotie into tools/vfx/.work/taotie/audio_raw/.

All sources are verified CC0 1.0 (Public Domain):
- Open Game SFX Index (pinned commit 34bbe8b525b5ceff3804915ea745532af11f6055):
  Kenney (impact-sounds, rpg-audio, sci-fi-sounds),
  Artisticdude (oga-rpg-pack), Ogrebane (oga-battle).
- Freesound.org (verified CC0 1.0 page): JoelAudio/85568 (monster roar).
"""

from __future__ import annotations

import concurrent.futures as cf
import hashlib
import json
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

INDEX_COMMIT = "34bbe8b525b5ceff3804915ea745532af11f6055"
RAW_BASE = f"https://raw.githubusercontent.com/Mcamento8/open-game-sfx-index/{INDEX_COMMIT}/audio/"
INDEX_SOURCES_URL = f"https://github.com/Mcamento8/open-game-sfx-index/blob/{INDEX_COMMIT}/SOURCES.md"

PACK_META = {
    "impact-sounds": ("Kenney (Impact Sounds)", "https://kenney.nl/assets/impact-sounds"),
    "rpg-audio": ("Kenney (RPG Audio)", "https://kenney.nl/assets/rpg-audio"),
    "sci-fi-sounds": ("Kenney (Sci-Fi Sounds)", "https://kenney.nl/assets/sci-fi-sounds"),
    "oga-rpg-pack": ("Artisticdude (RPG Sound Pack)", "https://opengameart.org/content/rpg-sound-pack"),
    "oga-battle": ("Ogrebane (Battle Sound Effects)", "https://opengameart.org/content/battle-sound-effects"),
}

# key -> (pack, relative path under audio/<pack>/)
INDEX_FILES: dict[str, tuple[str, str]] = {
    # Bells / Metal / Rock / Punch / Glass (Kenney Impact)
    "bell_heavy_0": ("impact-sounds", "impactBell_heavy_000.ogg"),
    "bell_heavy_1": ("impact-sounds", "impactBell_heavy_001.ogg"),
    "metal_heavy_0": ("impact-sounds", "impactMetal_heavy_000.ogg"),
    "metal_light_0": ("impact-sounds", "impactMetal_light_000.ogg"),
    "plate_heavy_0": ("impact-sounds", "impactPlate_heavy_000.ogg"),
    "mining_0": ("impact-sounds", "impactMining_000.ogg"),
    "mining_2": ("impact-sounds", "impactMining_002.ogg"),
    "glass_light_0": ("impact-sounds", "impactGlass_light_000.ogg"),
    "glass_med_0": ("impact-sounds", "impactGlass_medium_000.ogg"),
    "punch_heavy_0": ("impact-sounds", "impactPunch_heavy_000.ogg"),
    # Blades / Cloth (Kenney RPG)
    "knife_slice_1": ("rpg-audio", "knifeSlice.ogg"),
    "knife_slice_2": ("rpg-audio", "knifeSlice2.ogg"),
    "draw_knife_1": ("rpg-audio", "drawKnife1.ogg"),
    "draw_knife_2": ("rpg-audio", "drawKnife2.ogg"),
    "chop": ("rpg-audio", "chop.ogg"),
    "cloth_2": ("rpg-audio", "cloth2.ogg"),
    # Fire / Explosions / Energy (Kenney Sci-Fi)
    "exp_crunch_0": ("sci-fi-sounds", "explosionCrunch_000.ogg"),
    "exp_crunch_2": ("sci-fi-sounds", "explosionCrunch_002.ogg"),
    "low_exp_0": ("sci-fi-sounds", "lowFrequency_explosion_000.ogg"),
    "fire_thrust_0": ("sci-fi-sounds", "thrusterFire_000.ogg"),
    "fire_thrust_2": ("sci-fi-sounds", "thrusterFire_002.ogg"),
    "force_field_0": ("sci-fi-sounds", "forceField_000.ogg"),
    "force_field_2": ("sci-fi-sounds", "forceField_002.ogg"),
    # Beasts / Shades / Bites / Spells / Swords (Artisticdude OGA RPG Pack)
    "beast_1": ("oga-rpg-pack", "RPG Sound Pack/NPC/gutteral beast/mnstr1.wav"),
    "beast_3": ("oga-rpg-pack", "RPG Sound Pack/NPC/gutteral beast/mnstr3.wav"),
    "beast_7": ("oga-rpg-pack", "RPG Sound Pack/NPC/gutteral beast/mnstr7.wav"),
    "beast_11": ("oga-rpg-pack", "RPG Sound Pack/NPC/gutteral beast/mnstr11.wav"),
    "ogre_1": ("oga-rpg-pack", "RPG Sound Pack/NPC/ogre/ogre1.wav"),
    "ogre_2": ("oga-rpg-pack", "RPG Sound Pack/NPC/ogre/ogre2.wav"),
    "wolfman": ("oga-rpg-pack", "RPG Sound Pack/NPC/misc/wolfman.wav"),
    "shade_1": ("oga-rpg-pack", "RPG Sound Pack/NPC/shade/shade1.wav"),
    "shade_4": ("oga-rpg-pack", "RPG Sound Pack/NPC/shade/shade4.wav"),
    "shade_7": ("oga-rpg-pack", "RPG Sound Pack/NPC/shade/shade7.wav"),
    "shade_11": ("oga-rpg-pack", "RPG Sound Pack/NPC/shade/shade11.wav"),
    "bite_1": ("oga-rpg-pack", "RPG Sound Pack/NPC/beetle/bite-small.wav"),
    "bite_2": ("oga-rpg-pack", "RPG Sound Pack/NPC/beetle/bite-small2.wav"),
    "bite_3": ("oga-rpg-pack", "RPG Sound Pack/NPC/beetle/bite-small3.wav"),
    "oga_magic1": ("oga-rpg-pack", "RPG Sound Pack/battle/magic1.wav"),
    "oga_spell": ("oga-rpg-pack", "RPG Sound Pack/battle/spell.wav"),
    "oga_swing1": ("oga-rpg-pack", "RPG Sound Pack/battle/swing.wav"),
    "oga_swing2": ("oga-rpg-pack", "RPG Sound Pack/battle/swing2.wav"),
    "oga_swing3": ("oga-rpg-pack", "RPG Sound Pack/battle/swing3.wav"),
    "oga_unsheathe1": ("oga-rpg-pack", "RPG Sound Pack/battle/sword-unsheathe.wav"),
    "oga_unsheathe3": ("oga-rpg-pack", "RPG Sound Pack/battle/sword-unsheathe3.wav"),
    "oga_metal_ring": ("oga-rpg-pack", "RPG Sound Pack/inventory/metal-ringing.wav"),
    "oga_cloth_heavy": ("oga-rpg-pack", "RPG Sound Pack/inventory/cloth-heavy.wav"),
    # Battle swishes (Ogrebane)
    "swish_2": ("oga-battle", "battle_sound_effects/swish_2.wav"),
    "swish_3": ("oga-battle", "battle_sound_effects/swish_3.wav"),
    "swish_4": ("oga-battle", "battle_sound_effects/swish_4.wav"),
}

FREESOUND_CLIPS = [
    ("fs_roar", "JoelAudio", 85568),
]


def http_get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (TaotieAudioFetcher/1.0)"})
    with urllib.request.urlopen(req, timeout=25) as resp:
        return resp.read()


def resolve_freesound(key: str, author: str, sound_id: int) -> dict | None:
    page_url = f"https://freesound.org/people/{author}/sounds/{sound_id}/"
    try:
        html = http_get(page_url).decode("utf-8", "ignore")
        if "zero/1.0" not in html:
            print(f"[WARN] Freesound {key} missing CC0 1.0 badge, skipping")
            return None
        matches = re.findall(r'https://cdn\.freesound\.org/previews/[^"\s<>]+-hq\.(?:mp3|ogg)', html)
        if not matches:
            print(f"[WARN] Freesound {key} HQ preview URL not found, skipping")
            return None
        dl_url = matches[0]
        ext = Path(urllib.parse.urlparse(dl_url).path).suffix or ".mp3"
        return {
            "key": key,
            "author": f"{author} (Freesound #{sound_id})",
            "page": page_url,
            "url": dl_url,
            "ext": ext,
        }
    except Exception as exc:
        print(f"[WARN] Freesound {key} fetch failed ({exc}), will use OGA beast fallbacks")
        return None


def main() -> int:
    work_dir = Path("tools/vfx/.work/taotie/audio_raw")
    work_dir.mkdir(parents=True, exist_ok=True)

    tasks: list[dict] = []
    for key, (pack, rel) in INDEX_FILES.items():
        author, page = PACK_META[pack]
        encoded_rel = "/".join(urllib.parse.quote(seg) for seg in f"{pack}/{rel}".split("/"))
        url = RAW_BASE + encoded_rel
        ext = Path(rel).suffix.lower()
        tasks.append({"key": key, "author": author, "page": page, "url": url, "ext": ext})

    for key, author, sid in FREESOUND_CLIPS:
        entry = resolve_freesound(key, author, sid)
        if entry:
            tasks.append(entry)

    def download_one(item: dict) -> dict:
        out_path = work_dir / f"{item['key']}{item['ext']}"
        if not out_path.exists() or out_path.stat().st_size < 500:
            data = http_get(item["url"])
            if len(data) < 500 or data[:1] == b"<":
                raise RuntimeError(f"Invalid audio payload for {item['key']} from {item['url']}")
            out_path.write_bytes(data)
        raw = out_path.read_bytes()
        item["file"] = out_path.name
        item["bytes"] = len(raw)
        item["sha256"] = hashlib.sha256(raw).hexdigest()
        return item

    results: list[dict] = []
    with cf.ThreadPoolExecutor(max_workers=8) as ex:
        futs = [ex.submit(download_one, t) for t in tasks]
        for fut in cf.as_completed(futs):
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
    print(f"\n[DONE] Fetched {len(results)} CC0 audio clips -> {manifest_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
