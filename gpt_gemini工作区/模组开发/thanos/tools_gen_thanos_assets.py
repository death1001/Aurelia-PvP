# -*- coding: utf-8 -*-
"""
生成灭霸模组的像素贴图与程序合成 OGG 音效：
  - 16x16【小浣熊的浮木】像素图标（浅褐色带年轮纹圆木 + 两侧各趴一只灰白小浣熊，包子脸/黑眼圈/翘尾/1px深色勾线/透明底）
  - 16x16 灭霸变身器、绑定护甲图标、透明护甲模型层
  - 32x32 6 个无限宝石技能 HUD 图标（power / space / time / reality / beam / snap）
  - 8 个 OGG 技能与交互音效（ffmpeg 读取自 tools/vfx/vfx_env.json）
"""
import json
import pathlib
import subprocess
import tempfile
import wave

import numpy as np
from PIL import Image, ImageDraw

BASE = pathlib.Path(__file__).resolve().parent
ROOT = BASE.parents[2]
RES = BASE / "src" / "main" / "resources" / "assets" / "thanos"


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


def gen_raccoon_driftwood():
    """
    16x16 像素风【小浣熊的浮木】：
    - 居中横放一段浅褐色带年轮纹的圆木（右端可见横截面年轮）
    - 圆木左右两侧各趴一只灰白小浣熊：包子脸、黑眼圈、尖耳、尾巴上翘
    - 边缘 1 像素深色勾线，背景透明
    """
    grid = [
        ".oo..........oo.",
        "oGg o......o gGo",
        "oWWo.oo..oo.oWWo",
        ".oGoWWo..oWWoGo.",
        ".oWKkWo..oWkKWo.",
        ".oWWnWo..oWnWWo.",
        "..oGGoOOOOoGGo..",
        "..oWWoBbbBoWWo..",
        ".ooGGobRRboGGoo.",
        "oGgGoBbrRbbGoGgO",
        "oKKoOBbBBbBBoKKo",
        ".oo.oBbbbbBBo.oo",
        "....oBBrrBBBo...",
        ".....oBBBBBo....",
        "......ooooo.....",
        "................",
    ]
    # 居中一段浅褐色带年轮纹的横向圆木，左右两侧各趴一只灰白小浣熊（包子脸/黑眼圈/翘尾/1px深色勾线）
    grid = [
        "................",
        ".oo..........oo.",
        "oGo.ooo..ooo.oGo",
        "oKo.oWWooWWo.oKo",
        ".oGoWKkWWkKWoGo.",
        ".oGoWWnWWnWWoGo.",
        "..ooGGooooGGoo..",
        ".oooBbbbbbbBooo.",
        "oBBBbBBBBBBbrRBo",
        "oBbbBBBBBBbrRrRo",
        "oBBBBbbbbBbrRBRo",
        "oBBbbBBBBBBbrRBo",
        ".oooBBBBBBBBooo.",
        "....oooooooo....",
        "................",
        "................",
    ]
    pal = {
        "o": (36, 26, 20, 255),     # 1px 深色勾线
        "O": (54, 42, 34, 255),     # 内部深线
        "W": (236, 238, 242, 255),  # 小浣熊白毛/包子脸亮部
        "G": (162, 168, 178, 255),  # 小浣熊灰毛
        "g": (124, 130, 140, 255),  # 灰毛阴影
        "K": (42, 44, 52, 255),     # 黑眼圈 / 尾环深条
        "k": (18, 20, 24, 255),     # 眼珠
        "n": (66, 52, 48, 255),     # 小鼻头
        "B": (184, 136, 86, 255),   # 浅褐色圆木主色
        "b": (152, 106, 62, 255),   # 圆木树皮暗纹
        "r": (218, 178, 126, 255),  # 年轮浅色木心
        "R": (124, 82, 46, 255),    # 年轮深环纹
    }
    assert len(grid) == 16 and all(len(r) == 16 for r in grid)
    save_pixel_grid(RES / "textures" / "item" / "raccoon_driftwood.png", grid, pal)


def gen_morpher():
    """16x16 灭霸变身器：暗金无限手套核心 + 六颗无限宝石。"""
    grid = [
        "................",
        ".....oooooo.....",
        "....oGGGGGGoo...",
        "...oGgYYYYgGGo..",
        "..oGgYPBTRYgGo..",
        "..oGgYGGGGYgGo..",
        "..oGgYOggOYgGo..",
        "..oGgYGGGGYgGo..",
        "...oGGgOOgGGo...",
        "...oGGgddgGGo...",
        "...oGgYddYgGo...",
        "....oGGddGGo....",
        "....oGgddgGo....",
        ".....oooooo.....",
        "................",
        "................",
    ]
    pal = {
        "o": (34, 24, 18, 255),
        "G": (218, 174, 62, 255),
        "g": (164, 122, 38, 255),
        "Y": (255, 226, 98, 255),
        "d": (92, 66, 118, 255),
        "P": (182, 62, 255, 255),   # 力量紫
        "B": (58, 152, 255, 255),   # 空间蓝
        "T": (58, 232, 114, 255),   # 时间绿
        "R": (244, 58, 72, 255),    # 现实红
        "O": (255, 146, 42, 255),   # 灵魂橙
    }
    save_pixel_grid(RES / "textures" / "item" / "morpher.png", grid, pal)


def gen_armor_icons_and_transparent_layers():
    """绑定战甲图标与全透明护甲模型层（防遮挡 3 格 GeckoLib 模型）。"""
    trans = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    armor_dir = RES / "textures" / "models" / "armor"
    armor_dir.mkdir(parents=True, exist_ok=True)
    trans.save(armor_dir / "thanos_hidden_layer_1.png")
    trans.save(armor_dir / "thanos_hidden_layer_2.png")

    pal = {
        "o": (32, 22, 42, 255),
        "G": (218, 174, 62, 255),
        "g": (158, 116, 36, 255),
        "P": (122, 74, 168, 255),
        "p": (86, 48, 124, 255),
        "Y": (255, 228, 110, 255),
    }
    helmet = [
        "................",
        "...oo......oo...",
        "..oGGo....oGGo..",
        "...oGooooooGo...",
        "..oGYYYYYYYYGo..",
        "..oGGggggggGGo..",
        "..oGgPooooPgGo..",
        "..oGgPPooPPgGo..",
        "..oGGggggggGGo..",
        "...oGppppppGo...",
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
        ".oGYGo....oGYGo.",
        ".oGGYGooooGYGGo.",
        ".oGGYYYYYYYYGGo.",
        "..oGGggggggGGo..",
        "...oGppYYppGo...",
        "...oGppppppGo...",
        "...oGggYYggGo...",
        "...oGppppppGo...",
        "...oGGggggGGo...",
        "....oooooooo....",
        "................",
        "................",
        "................",
        "................",
    ]
    legs = [
        "................",
        "................",
        "...oooooooooo...",
        "..oGGYYYYYYGGo..",
        "..oPppPPPPppPo..",
        "..oPPppGGppPPo..",
        "..oPPpo..opPPo..",
        "..oPPpo..opPPo..",
        "..oGggo..oggGo..",
        "..oGggo..oggGo..",
        "...ooo....ooo...",
        "................",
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
        "..oGYo....oYGo..",
        ".oGGgo....ogGGo.",
        ".oGggo....oggGo.",
        ".oooooo..oooooo.",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    for name, grid in [("helmet", helmet), ("chestplate", chest), ("leggings", legs), ("boots", boots)]:
        save_pixel_grid(RES / "textures" / "item" / f"{name}.png", grid, pal)


def gen_skill_icons():
    """32x32 清晰辨识的 6 宝石技能图标。"""
    gui_dir = RES / "textures" / "gui"
    gui_dir.mkdir(parents=True, exist_ok=True)

    # 1. V: 力量宝石（紫拳/紫晶）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(36, 16, 52, 235), outline=(196, 98, 255, 255), width=2)
    d.polygon([(16, 5), (25, 14), (21, 26), (11, 26), (7, 14)], fill=(184, 70, 255, 255), outline=(245, 200, 255, 255))
    d.polygon([(16, 9), (20, 15), (16, 22), (12, 15)], fill=(246, 210, 255, 255))
    img.save(gui_dir / "power_stone.png")

    # 2. B: 空间宝石（蔚蓝折跃漩涡）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(14, 28, 56, 235), outline=(88, 182, 255, 255), width=2)
    d.ellipse([6, 6, 26, 26], outline=(82, 178, 255, 255), width=3)
    d.ellipse([10, 10, 22, 22], fill=(148, 224, 255, 255), outline=(235, 250, 255, 255), width=1)
    d.line([(5, 26), (26, 5)], fill=(220, 246, 255, 255), width=2)
    img.save(gui_dir / "space_stone.png")

    # 3. R: 时间宝石（翠绿时间环与指针）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(14, 42, 28, 235), outline=(74, 238, 132, 255), width=2)
    d.ellipse([6, 6, 26, 26], outline=(92, 255, 148, 255), width=2)
    d.polygon([(16, 8), (22, 16), (16, 24), (10, 16)], fill=(64, 220, 118, 220))
    d.line([(16, 16), (16, 9)], fill=(235, 255, 240, 255), width=2)
    d.line([(16, 16), (22, 16)], fill=(235, 255, 240, 255), width=2)
    img.save(gui_dir / "time_stone.png")

    # 4. Z: 现实宝石（猩红三虚影）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(52, 14, 20, 235), outline=(255, 86, 102, 255), width=2)
    for cx, alpha in [(9, 150), (23, 150), (16, 255)]:
        col = (255, 92, 110, alpha)
        d.ellipse([cx - 3, 8, cx + 3, 14], fill=col)
        d.rounded_rectangle([cx - 4, 15, cx + 4, 25], radius=2, fill=col)
    img.save(gui_dir / "reality_stone.png")

    # 5. X: 六宝石射线（六色光束汇聚）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(24, 18, 36, 235), outline=(255, 212, 92, 255), width=2)
    colors = [
        (192, 76, 255, 255),
        (72, 168, 255, 255),
        (255, 224, 68, 255),
        (255, 76, 86, 255),
        (72, 236, 126, 255),
        (255, 148, 48, 255),
    ]
    for i, col in enumerate(colors):
        y0 = 6 + i * 4
        d.line([(4, y0), (16, 16)], fill=col, width=2)
    d.line([(15, 16), (28, 16)], fill=(255, 250, 230, 255), width=5)
    d.line([(16, 16), (28, 16)], fill=(255, 214, 96, 255), width=2)
    img.save(gui_dir / "six_beam.png")

    # 6. C: 打响指（橙金宇宙响指爆散）
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([1, 1, 30, 30], radius=5, fill=(52, 26, 10, 235), outline=(255, 168, 52, 255), width=2)
    d.ellipse([9, 9, 23, 23], fill=(255, 178, 62, 240), outline=(255, 246, 206, 255), width=2)
    for (x1, y1, x2, y2) in [(16, 4, 16, 9), (16, 23, 16, 28), (4, 16, 9, 16), (23, 16, 28, 16),
                             (7, 7, 11, 11), (21, 21, 25, 25), (25, 7, 21, 11), (11, 21, 7, 25)]:
        d.line([(x1, y1), (x2, y2)], fill=(255, 242, 186, 255), width=2)
    d.ellipse([13, 13, 19, 19], fill=(255, 255, 245, 255))
    img.save(gui_dir / "snap.png")


def write_ogg_via_ffmpeg(ffmpeg_bin: str, samples: np.ndarray, sr: int, out_path: pathlib.Path):
    out_path.parent.mkdir(parents=True, exist_ok=True)
    peak = float(np.max(np.abs(samples))) if samples.size else 1.0
    if peak > 1e-6:
        samples = samples / max(peak, 1.0) * 0.90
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
    rng = np.random.default_rng(20261226)
    snd_dir = RES / "sounds"

    # 1. transform: 六宝石共鸣和弦 + 宇宙低频涌动
    t = np.linspace(0, 1.0, int(sr * 1.0), endpoint=False)
    chord = (
        0.45 * np.sin(2 * np.pi * (82 + 40 * t) * t)
        + 0.30 * np.sin(2 * np.pi * 220 * t)
        + 0.25 * np.sin(2 * np.pi * 330 * t)
        + 0.20 * np.sin(2 * np.pi * 440 * t)
    )
    env = np.sin(np.pi * np.clip(t / 1.0, 0, 1)) ** 0.7
    write_ogg_via_ffmpeg(ffmpeg_bin, chord * env, sr, snd_dir / "transform.ogg")

    # 2. power_punch: 紫能蓄力脉冲 + 重拳冲击波
    t = np.linspace(0, 0.7, int(sr * 0.7), endpoint=False)
    sub = np.sin(2 * np.pi * (150 * np.exp(-t * 10) + 40) * t) * np.exp(-t * 5.2)
    crackle = rng.normal(0, 1, t.size) * np.exp(-t * 18.0) * 0.65
    write_ogg_via_ffmpeg(ffmpeg_bin, sub + crackle, sr, snd_dir / "power_punch.ogg")

    # 3. space_blink: 空间折跃压缩 + 清脆瞬移爆响
    t = np.linspace(0, 0.5, int(sr * 0.5), endpoint=False)
    sweep = np.sin(2 * np.pi * (920 * np.exp(-t * 8.5) + 180) * t) * np.exp(-t * 6.5)
    shimmer = np.sin(2 * np.pi * 1480 * t) * np.exp(-t * 12.0) * 0.35
    write_ogg_via_ffmpeg(ffmpeg_bin, sweep * 0.8 + shimmer, sr, snd_dir / "space_blink.ogg")

    # 4. time_dodge: 时间倒流滴答钟鸣 + 翠绿余韵
    t = np.linspace(0, 0.75, int(sr * 0.75), endpoint=False)
    bell = (np.sin(2 * np.pi * 784 * t) + 0.5 * np.sin(2 * np.pi * 1175 * t) + 0.3 * np.sin(2 * np.pi * 1568 * t)) * np.exp(-t * 4.5)
    tick = np.sin(2 * np.pi * 2200 * t) * np.exp(-((t - 0.08) / 0.015) ** 2) * 0.6
    write_ogg_via_ffmpeg(ffmpeg_bin, bell * 0.7 + tick, sr, snd_dir / "time_dodge.ogg")

    # 5. reality_clone: 现实扭曲波纹
    t = np.linspace(0, 0.65, int(sr * 0.65), endpoint=False)
    mod = 260 + 95 * np.sin(2 * np.pi * 16 * t)
    ph = 2 * np.pi * np.cumsum(mod) / sr
    sig = np.tanh(1.8 * np.sin(ph)) * np.exp(-t * 3.8)
    write_ogg_via_ffmpeg(ffmpeg_bin, sig, sr, snd_dir / "reality_clone.ogg")

    # 6. six_beam: 六宝石高能射线持续嗡鸣
    t = np.linspace(0, 1.2, int(sr * 1.2), endpoint=False)
    hum = (
        0.5 * np.sin(2 * np.pi * 130 * t)
        + 0.35 * np.sin(2 * np.pi * 260 * t)
        + 0.25 * np.sin(2 * np.pi * 520 * t)
        + 0.15 * rng.normal(0, 1, t.size)
    )
    env = np.clip(t / 0.08, 0, 1) * np.clip((1.2 - t) / 0.18, 0, 1)
    write_ogg_via_ffmpeg(ffmpeg_bin, hum * env, sr, snd_dir / "six_beam.ogg")

    # 7. snap: 标志性清脆响指 + 宇宙能量震荡爆散
    t = np.linspace(0, 1.35, int(sr * 1.35), endpoint=False)
    snap_crack = rng.normal(0, 1, t.size) * np.exp(-((t - 0.04) / 0.012) ** 2) * 1.35
    snap_click = np.sin(2 * np.pi * 1850 * t) * np.exp(-((t - 0.04) / 0.018) ** 2) * 0.9
    boom = np.sin(2 * np.pi * (110 * np.exp(-np.maximum(0, t - 0.05) * 5.0) + 28) * t) * np.exp(-np.maximum(0, t - 0.05) * 2.5)
    rumble = np.convolve(rng.normal(0, 1, t.size), np.ones(16) / 16.0, mode="same") * np.exp(-np.maximum(0, t - 0.05) * 2.8) * 0.9
    write_ogg_via_ffmpeg(ffmpeg_bin, snap_crack + snap_click + boom * 0.85 + rumble, sr, snd_dir / "snap.ogg")

    # 8. blocked: 外置武器禁用时的短促低沉失败提示音
    t = np.linspace(0, 0.18, int(sr * 0.18), endpoint=False)
    sig = (np.sin(2 * np.pi * 210 * t) + 0.5 * np.sin(2 * np.pi * 165 * t)) * np.exp(-t * 16.0)
    write_ogg_via_ffmpeg(ffmpeg_bin, sig, sr, snd_dir / "blocked.ogg")


def main():
    gen_raccoon_driftwood()
    gen_morpher()
    gen_armor_icons_and_transparent_layers()
    gen_skill_icons()
    gen_sounds()
    print("Generated Thanos textures and OGG sounds successfully.")


if __name__ == "__main__":
    main()
