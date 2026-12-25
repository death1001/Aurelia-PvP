# -*- coding: utf-8 -*-
"""
生成浩克模组的像素风贴图与 OGG 音效：
  - 像素风【自助餐炒饭】贴图（16x16）
  - 浩克变身器、绑定护甲图标、透明护甲层、狂暴 Buff 图标、V/B/R 技能图标
  - 5 个程序合成的 OGG 技能音效（ffmpeg 路径读取自 tools/vfx/vfx_env.json）
"""
import json
import math
import pathlib
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image, ImageDraw

BASE = pathlib.Path(__file__).resolve().parent
ROOT = BASE.parents[2]  # instance root
RES = BASE / "src" / "main" / "resources" / "assets" / "hulk"


def save_pixel_grid(path: pathlib.Path, grid: list[str], palette: dict[str, tuple[int, int, int, int]]):
    h = len(grid)
    w = len(grid[0])
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch in palette:
                px[x, y] = palette[ch]
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def gen_buffet_fried_rice():
    """16x16 像素风格【自助餐炒饭】贴图：白瓷餐盘 + 金黄蛋炒饭粒 + 葱花/青豆 + 火腿丁/胡萝卜丁 + 热气。"""
    grid = [
        "......s...s.....",
        ".....s.....s....",
        "......s...s.....",
        "................",
        ".....yYgyYr.....",
        "....YyrYygYy....",
        "...yYgYrrYgyY...",
        "..yYrYgYyrYgyY..",
        ".oYygyYrYygYyrO.",
        ".oOyyYyrYygYyOo.",
        ".oWWoOOOOOOoWWo.",
        "..oWWWWWWWWWWo..",
        "...oWWwwwwWWo...",
        "....ooWWWWoo....",
        "......oooo......",
        "................",
    ]
    pal = {
        "s": (235, 245, 250, 150),  # 热气
        "Y": (248, 212, 82, 255),   # 金黄蛋炒饭高光
        "y": (226, 178, 56, 255),   # 炒饭阴影/饭粒
        "g": (74, 178, 68, 255),    # 葱花/青豆
        "r": (224, 92, 68, 255),    # 火腿丁/胡萝卜丁
        "W": (244, 246, 250, 255),  # 白瓷自助餐盘亮部
        "w": (196, 206, 218, 255),  # 餐盘暗部
        "O": (152, 164, 178, 255),  # 盘沿内影
        "o": (78, 86, 98, 255),     # 外轮廓
    }
    save_pixel_grid(RES / "textures" / "item" / "buffet_fried_rice.png", grid, pal)


def gen_morpher():
    """16x16 像素风浩克伽马变身器：深紫金属护腕底座 + 发光伽马绿核心。"""
    grid = [
        "................",
        ".....oooooo.....",
        "....oPPppPPo....",
        "...oPddggddPo...",
        "..oPdgGGGGgdPo..",
        "..oPgGGLLGGgPo..",
        ".oPdgGLWWLGgdPo.",
        ".oPdgGLWWLGgdPo.",
        "..oPgGGLLGGgPo..",
        "..oPdgGGGGgdPo..",
        "...oPddggddPo...",
        "....oPPppPPo....",
        "....oPddddPo....",
        ".....oooooo.....",
        "................",
        "................",
    ]
    pal = {
        "o": (28, 22, 38, 255),
        "P": (118, 72, 168, 255),
        "p": (84, 48, 126, 255),
        "d": (48, 54, 64, 255),
        "g": (40, 148, 52, 255),
        "G": (72, 218, 76, 255),
        "L": (148, 255, 132, 255),
        "W": (232, 255, 228, 255),
    }
    save_pixel_grid(RES / "textures" / "item" / "morpher.png", grid, pal)


def gen_armor_icons_and_transparent_layers():
    """绑定战甲图标（仅在背包栏可见）与全透明护甲模型层（防止遮挡 GeckoLib 3 格骨骼模型）。"""
    # 透明护甲层
    trans = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    armor_dir = RES / "textures" / "models" / "armor"
    armor_dir.mkdir(parents=True, exist_ok=True)
    trans.save(armor_dir / "hulk_hidden_layer_1.png")
    trans.save(armor_dir / "hulk_hidden_layer_2.png")

    pal = {
        "o": (26, 44, 24, 255),
        "G": (76, 178, 66, 255),
        "g": (52, 132, 46, 255),
        "L": (132, 228, 108, 255),
        "P": (112, 66, 158, 255),
        "p": (78, 44, 114, 255),
    }
    helmet = [
        "................",
        "................",
        "....oooooooo....",
        "...oGLLLLLLGo...",
        "..oGGggggggGGo..",
        "..oGgGooooGgGo..",
        "..oGggGooGggGo..",
        "..oGGggggggGGo..",
        "..oGgGooooGgGo..",
        "...oGggggggGo...",
        "....oooooooo....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    chest = [
        "................",
        "..ooo......ooo..",
        ".oGLGo....oGLGo.",
        ".oGGLGooooGLGGo.",
        ".oGGLLLLLLLLGGo.",
        "..oGGggggggGGo..",
        "...oGggLLggGo...",
        "...oGggggggGo...",
        "...oGggLLggGo...",
        "...oGggggggGo...",
        "...oGPppppPGo...",
        "...oPPppppPPo...",
        "....oooooooo....",
        "................",
        "................",
        "................",
    ]
    legs = [
        "................",
        "................",
        "...oooooooooo...",
        "..oPPPPPPPPPPo..",
        "..oPppPPPPppPo..",
        "..oPPppPPppPPo..",
        "..oPPpo..opPPo..",
        "..oPPpo..opPPo..",
        "..oPppo..oppPo..",
        "..oGggo..oggGo..",
        "..oGggo..oggGo..",
        "...ooo....ooo...",
        "................",
        "................",
        "................",
        "................",
    ]
    boots = [
        "................",
        "................",
        "................",
        "................",
        "................",
        "..oooo....oooo..",
        "..oGGo....oGGo..",
        "..oGgo....ogGo..",
        ".oGGgo....ogGGo.",
        ".oGLGgo..ogGLGo.",
        ".oGgggo..ogggGo.",
        ".oooooo..oooooo.",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, grid in [("helmet", helmet), ("chestplate", chest), ("leggings", legs), ("boots", boots)]:
        save_pixel_grid(RES / "textures" / "item" / f"{name}.png", grid, pal)


def gen_skill_icons():
    """32x32 清晰辨识的 V/B/R 技能图标 + 18x18 狂暴 Buff 图标。"""
    gui_dir = RES / "textures" / "gui"
    gui_dir.mkdir(parents=True, exist_ok=True)

    # 1. Super Jump: 向上冲天箭头 + 地面冲击波弧线
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(24, 46, 26, 235), outline=(92, 224, 96, 255), width=2)
    d.polygon([(16, 5), (25, 14), (20, 14), (20, 22), (12, 22), (12, 14), (7, 14)], fill=(138, 255, 126, 255))
    d.arc([5, 20, 27, 29], start=10, end=170, fill=(240, 255, 190, 255), width=2)
    img.save(gui_dir / "super_jump.png")

    # 2. Rage Smash: 巨大绿拳 + 裂纹与狂暴火花
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(36, 24, 44, 235), outline=(112, 235, 92, 255), width=2)
    d.rounded_rectangle([8, 7, 24, 19], radius=3, fill=(84, 208, 74, 255), outline=(30, 74, 28, 255), width=2)
    for x in (12, 16, 20):
        d.line([(x, 8), (x, 14)], fill=(38, 102, 34, 255), width=1)
    d.line([(5, 24), (13, 22), (16, 26), (20, 22), (27, 25)], fill=(255, 224, 96, 255), width=2)
    img.save(gui_dir / "rage_smash.png")

    # 3. Hulk Roar: 90° 向前扩散三重声波弧
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(26, 40, 34, 235), outline=(150, 255, 130, 255), width=2)
    d.ellipse([5, 12, 13, 20], fill=(92, 218, 86, 255), outline=(28, 76, 30, 255), width=1)
    d.arc([7, 8, 21, 24], start=-50, end=50, fill=(178, 255, 146, 255), width=2)
    d.arc([10, 5, 26, 27], start=-52, end=52, fill=(224, 255, 190, 255), width=2)
    d.arc([13, 2, 30, 30], start=-55, end=55, fill=(255, 255, 240, 255), width=2)
    img.save(gui_dir / "hulk_roar.png")

    # 4. MobEffect rage icon (18x18)
    eff_dir = RES / "textures" / "mob_effect"
    eff_dir.mkdir(parents=True, exist_ok=True)
    eimg = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    ed = ImageDraw.Draw(eimg)
    ed.ellipse([1, 1, 16, 16], fill=(42, 164, 48, 255), outline=(168, 255, 132, 255), width=2)
    ed.polygon([(9, 3), (13, 9), (10, 9), (11, 15), (6, 8), (9, 8)], fill=(238, 255, 168, 255))
    eimg.save(eff_dir / "rage.png")


def write_ogg_via_ffmpeg(ffmpeg_bin: str, samples: np.ndarray, sr: int, out_path: pathlib.Path):
    out_path.parent.mkdir(parents=True, exist_ok=True)
    peak = float(np.max(np.abs(samples))) if samples.size else 1.0
    if peak > 1e-6:
        samples = samples / max(peak, 1.0) * 0.92
    pcm = np.clip(samples * 32767.0, -32768, 32767).astype(np.int16)

    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        wav_path = pathlib.Path(tf.name)
    try:
        with wave.open(str(wav_path), "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(sr)
            wf.writeframes(pcm.tobytes())
        subprocess.run(
            [ffmpeg_bin, "-y", "-loglevel", "error", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "4", str(out_path)],
            check=True,
        )
    finally:
        wav_path.unlink(missing_ok=True)


def gen_sounds():
    env_path = ROOT / "tools" / "vfx" / "vfx_env.json"
    ffmpeg_bin = "ffmpeg"
    if env_path.exists():
        ffmpeg_bin = json.loads(env_path.read_text(encoding="utf-8")).get("ffmpeg", "ffmpeg")

    sr = 44100
    rng = np.random.default_rng(20261225)
    snd_dir = RES / "sounds"

    # 1. transform: 低频伽马涌动 + 上升谐波
    t = np.linspace(0, 0.9, int(sr * 0.9), endpoint=False)
    freq = 65.0 + 95.0 * (t / 0.9) ** 1.4
    phase = 2 * np.pi * np.cumsum(freq) / sr
    env = np.sin(np.pi * np.clip(t / 0.9, 0, 1)) ** 0.7
    sig = (0.7 * np.sin(phase) + 0.35 * np.sin(phase * 2.0) + 0.15 * rng.normal(0, 1, t.size)) * env
    write_ogg_via_ffmpeg(ffmpeg_bin, sig, sr, snd_dir / "transform.ogg")

    # 2. super_jump: 厚重蹬地轰鸣 + 破风上升
    t = np.linspace(0, 0.65, int(sr * 0.65), endpoint=False)
    thump = np.sin(2 * np.pi * (120 * np.exp(-t * 9) + 38) * t) * np.exp(-t * 7.5)
    whoosh = rng.normal(0, 1, t.size) * np.exp(-((t - 0.18) / 0.16) ** 2) * 0.45
    write_ogg_via_ffmpeg(ffmpeg_bin, thump * 0.95 + whoosh, sr, snd_dir / "super_jump.ogg")

    # 3. land_slam: 地震级重锤砸地 + 碎石低频余震
    t = np.linspace(0, 0.95, int(sr * 0.95), endpoint=False)
    sub = np.sin(2 * np.pi * (105 * np.exp(-t * 10) + 32) * t) * np.exp(-t * 4.2)
    noise = rng.normal(0, 1, t.size)
    # 简易低通滤波突出低沉轰鸣
    kernel = np.ones(18) / 18.0
    rumble = np.convolve(noise, kernel, mode="same") * np.exp(-t * 3.8) * 1.4
    crack = noise * np.exp(-t * 28.0) * 0.7
    write_ogg_via_ffmpeg(ffmpeg_bin, sub + rumble + crack, sr, snd_dir / "land_slam.ogg")

    # 4. smash_rage: 双拳砸击 + 狂暴脉冲
    t = np.linspace(0, 1.0, int(sr * 1.0), endpoint=False)
    hit = np.sin(2 * np.pi * (140 * np.exp(-t * 11) + 42) * t) * np.exp(-t * 5.0)
    growl = np.tanh(2.2 * np.sin(2 * np.pi * (88 + 18 * np.sin(2 * np.pi * 6 * t)) * t)) * np.exp(-((t - 0.35) / 0.28) ** 2) * 0.55
    write_ogg_via_ffmpeg(ffmpeg_bin, hit * 0.9 + growl, sr, snd_dir / "smash_rage.ogg")

    # 5. roar: 浩克多层低沉怒吼 + 声波震荡
    t = np.linspace(0, 1.6, int(sr * 1.6), endpoint=False)
    f0 = 96.0 + 38.0 * np.exp(-((t - 0.45) / 0.35) ** 2) - 24.0 * (t / 1.6)
    ph = 2 * np.pi * np.cumsum(f0) / sr
    vocal = np.tanh(3.0 * (0.65 * np.sin(ph) + 0.45 * np.sin(ph * 1.52) + 0.3 * np.sin(ph * 2.03)))
    grit = np.convolve(rng.normal(0, 1, t.size), np.ones(10) / 10.0, mode="same") * 0.65
    env = np.clip(t / 0.14, 0, 1) * np.exp(-np.maximum(0, t - 0.45) * 1.9)
    sig = (vocal * 0.8 + grit) * env
    write_ogg_via_ffmpeg(ffmpeg_bin, sig, sr, snd_dir / "roar.ogg")


def main():
    gen_buffet_fried_rice()
    gen_morpher()
    gen_armor_icons_and_transparent_layers()
    gen_skill_icons()
    gen_sounds()
    print("Generated Hulk textures and OGG sounds successfully.")


if __name__ == "__main__":
    main()
