#!/usr/bin/env python3
"""Real CC0 1.0 game/foley audio mixer for Zulan Titan (44.1 kHz mono Vorbis .ogg via FFmpeg).

Zero synthetic oscillators — 100% real downloaded CC0 sound assets from Kenney (Sci-Fi Sounds &
Impact Sounds) and OpenGameArt CC0 packs, cleanly trimmed, gently filtered, layered to exact
animation timelines, loudness-balanced to comfortable game levels (no harsh clipping or piercing
sine screeches), and documented in SOUND-CREDITS.md.
"""

from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path
import numpy as np

SR = 44100


def ff(*opts: str, data: bytes | None = None, ffmpeg: str = "ffmpeg") -> bytes:
    proc = subprocess.run(
        [ffmpeg, "-loglevel", "error", "-y", *opts],
        input=data,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=True,
    )
    return proc.stdout


def smooth_filter(x: np.ndarray, kind: str, cutoff_hz: float) -> np.ndarray:
    n = len(x)
    if n < 16:
        return x
    X = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    if kind == "lp":
        gain = 1.0 / np.sqrt(1.0 + (freqs / max(cutoff_hz, 1.0)) ** 4)
    elif kind == "hp":
        gain = 1.0 / np.sqrt(1.0 + (max(cutoff_hz, 1.0) / np.maximum(freqs, 1e-3)) ** 4)
        gain[0] = 0.0
    else:
        raise ValueError(kind)
    return np.fft.irfft(X * gain, n).astype(np.float64)


class SampleBank:
    def __init__(self, raw_dir: Path, ffmpeg: str = "ffmpeg"):
        self.raw_dir = raw_dir
        self.ffmpeg = ffmpeg
        self.manifest = json.loads((raw_dir / "manifest.json").read_text(encoding="utf-8"))
        self.clips_meta = {c["key"]: c for c in self.manifest["clips"]}
        self.samples: dict[str, np.ndarray] = {}
        self.used_keys: set[str] = set()
        self._load_all()

    def _load_all(self) -> None:
        for key, meta in self.clips_meta.items():
            path = self.raw_dir / meta["file"]
            raw = ff("-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-", ffmpeg=self.ffmpeg)
            a = np.frombuffer(raw, dtype="<f4").astype(np.float64)
            if len(a) == 0:
                continue
            peak = float(np.max(np.abs(a)))
            if peak > 1e-6:
                a = a / peak
            # Trim dead leading/trailing silence on one-shots while keeping engines/thrusters smooth
            if not key.startswith(("engine_", "thruster_", "force_", "computer_")):
                idx = np.flatnonzero(np.abs(a) > 0.015)
                if len(idx) > 0:
                    a = a[max(0, idx[0] - 200) : min(len(a), idx[-1] + 500)]
            self.samples[key] = a

    def take(
        self,
        key: str,
        rate: float = 1.0,
        gain: float = 1.0,
        start_s: float = 0.0,
        dur_s: float | None = None,
        lp_hz: float | None = None,
        hp_hz: float | None = None,
        fade_in_s: float = 0.008,
        fade_out_s: float = 0.04,
    ) -> np.ndarray:
        self.used_keys.add(key)
        a = self.samples[key].copy()
        s0 = int(start_s * SR)
        if dur_s is not None:
            s1 = min(len(a), s0 + int(dur_s * SR * max(rate, 0.25)) + 64)
            a = a[s0:s1]
        elif s0 > 0:
            a = a[s0:]

        if abs(rate - 1.0) > 1e-4 and len(a) > 2:
            idx = np.arange(0.0, len(a) - 1, rate)
            a = np.interp(idx, np.arange(len(a)), a)

        if dur_s is not None and len(a) > int(dur_s * SR):
            a = a[: int(dur_s * SR)]

        if lp_hz is not None:
            a = smooth_filter(a, "lp", lp_hz)
        if hp_hz is not None:
            a = smooth_filter(a, "hp", hp_hz)

        n = len(a)
        fi = min(n // 2, int(fade_in_s * SR))
        fo = min(n // 2, int(fade_out_s * SR))
        if fi > 1:
            a[:fi] *= np.linspace(0.0, 1.0, fi)
        if fo > 1:
            a[-fo:] *= np.linspace(1.0, 0.0, fo)
        return a * gain


def mix_layers(total_s: float, layers: list[tuple[float, np.ndarray]], target_rms: float = 0.16, peak_cap: float = 0.78) -> np.ndarray:
    buf = np.zeros(int(total_s * SR), dtype=np.float64)
    for offset_s, clip in layers:
        i0 = int(max(0.0, offset_s) * SR)
        if i0 >= len(buf):
            continue
        i1 = min(len(buf), i0 + len(clip))
        buf[i0:i1] += clip[: i1 - i0]

    # Gentle high-cut above 9.5 kHz to eliminate any digital harshness, clean de-click edges
    buf = smooth_filter(buf, "lp", 9500.0)
    buf = smooth_filter(buf, "hp", 32.0)

    # Comfortable game-audio loudness normalization (soft RMS target + gentle peak ceiling, no distortion)
    rms = float(np.sqrt(np.mean(buf * buf) + 1e-12))
    if rms > 1e-6:
        buf *= min(target_rms / rms, peak_cap / max(float(np.max(np.abs(buf))), 1e-6))
    peak = float(np.max(np.abs(buf)))
    if peak > peak_cap:
        buf *= peak_cap / peak

    # Clean fade-in / fade-out
    fi = min(len(buf) // 4, int(0.006 * SR))
    fo = min(len(buf) // 3, int(0.06 * SR))
    if fi > 1:
        buf[:fi] *= np.linspace(0.0, 1.0, fi)
    if fo > 1:
        buf[-fo:] *= np.linspace(1.0, 0.0, fo)
    return buf


def encode_ogg(samples: np.ndarray, out_path: Path, ffmpeg: str = "ffmpeg") -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.clip(samples, -1.0, 1.0).astype("<f4").tobytes()
    ff("-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "5", str(out_path), data=pcm, ffmpeg=ffmpeg)
    rms_db = 20.0 * np.log10(max(float(np.sqrt(np.mean(samples * samples))), 1e-7))
    peak_db = 20.0 * np.log10(max(float(np.max(np.abs(samples))), 1e-7))
    print(f"[OK] {out_path.name:24s} dur={len(samples)/SR:4.2f}s  RMS={rms_db:5.1f} dB  Peak={peak_db:5.1f} dB")


def build_all(bank: SampleBank) -> dict[str, np.ndarray]:
    out: dict[str, np.ndarray] = {}

    # 1. wake_alert (1.85s): heavy reactor hum + hydraulic hatch wake + crisp lock-on chime
    out["wake_alert"] = mix_layers(1.85, [
        (0.00, bank.take("engine_low_0", rate=0.92, gain=0.62, dur_s=1.70, lp_hz=1800, fade_in_s=0.18, fade_out_s=0.35)),
        (0.18, bank.take("door_open_0", rate=0.78, gain=0.72, lp_hz=3200)),
        (0.65, bank.take("scifi_metal_0", rate=0.82, gain=0.45, lp_hz=2600)),
        (1.05, bank.take("force_1", rate=1.05, gain=0.50, dur_s=0.65, lp_hz=3800, fade_in_s=0.05, fade_out_s=0.18)),
    ], target_rms=0.15, peak_cap=0.72)

    # 2. footstep_heavy (0.55s): weighty armored mech stomp (metal plate + low punch thud)
    out["footstep_heavy"] = mix_layers(0.55, [
        (0.00, bank.take("punch_heavy_0", rate=0.65, gain=0.95, lp_hz=450)),
        (0.01, bank.take("plate_heavy_0", rate=0.76, gain=0.62, lp_hz=2400)),
        (0.02, bank.take("metal_heavy_0", rate=0.72, gain=0.38, lp_hz=2200)),
    ], target_rms=0.14, peak_cap=0.70)

    # 3. charge_dash (1.45s): dual plasma thruster ignition + kinetic jet whoosh
    out["charge_dash"] = mix_layers(1.45, [
        (0.00, bank.take("door_open_2", rate=0.85, gain=0.55, lp_hz=3400)),
        (0.10, bank.take("low_exp_1", rate=0.95, gain=0.68, lp_hz=900)),
        (0.12, bank.take("thruster_0", rate=1.00, gain=0.78, dur_s=1.22, lp_hz=4500, fade_in_s=0.06, fade_out_s=0.28)),
        (0.20, bank.take("force_0", rate=0.90, gain=0.36, dur_s=0.85, lp_hz=3200)),
    ], target_rms=0.17, peak_cap=0.78)

    # 4. ground_punch (1.45s): deep seismic fist impact + ground crack + metallic thud
    out["ground_punch"] = mix_layers(1.45, [
        (0.00, bank.take("low_exp_0", rate=0.92, gain=0.92, dur_s=1.35, lp_hz=1200)),
        (0.00, bank.take("exp_crunch_1", rate=0.88, gain=0.72, dur_s=1.15, lp_hz=3600)),
        (0.01, bank.take("mining_0", rate=0.75, gain=0.60, lp_hz=2800)),
        (0.04, bank.take("plate_heavy_0", rate=0.72, gain=0.45, lp_hz=2200)),
    ], target_rms=0.18, peak_cap=0.80)

    # 5. light_sweep_charge (0.95s): smooth sci-fi plasma capacitor charge rise
    out["light_sweep_charge"] = mix_layers(0.95, [
        (0.00, bank.take("rise_02", rate=1.55, gain=0.72, dur_s=0.90, lp_hz=3600, fade_in_s=0.05, fade_out_s=0.08)),
        (0.05, bank.take("force_1", rate=0.95, gain=0.48, dur_s=0.85, lp_hz=2800, fade_in_s=0.10, fade_out_s=0.12)),
    ], target_rms=0.14, peak_cap=0.70)

    # 6. light_sweep_beam (1.70s): heavy laser ignition + deep sustained energy beam sweep
    out["light_sweep_beam"] = mix_layers(1.70, [
        (0.00, bank.take("laser_large_0", rate=0.85, gain=0.75, lp_hz=3800)),
        (0.04, bank.take("engine_large_0", rate=1.10, gain=0.68, dur_s=1.55, lp_hz=2600, fade_in_s=0.08, fade_out_s=0.30)),
        (0.08, bank.take("force_0", rate=0.82, gain=0.56, dur_s=0.95, lp_hz=3200, fade_in_s=0.06, fade_out_s=0.18)),
        (0.68, bank.take("force_2", rate=0.85, gain=0.50, dur_s=0.90, lp_hz=3000, fade_in_s=0.12, fade_out_s=0.28)),
    ], target_rms=0.16, peak_cap=0.76)

    # 7. gravity_pull (1.60s): atmospheric swirling gravity well field
    out["gravity_pull"] = mix_layers(1.60, [
        (0.00, bank.take("engine_circ_0", rate=0.85, gain=0.72, dur_s=1.50, lp_hz=2200, fade_in_s=0.14, fade_out_s=0.30)),
        (0.06, bank.take("force_2", rate=0.72, gain=0.62, dur_s=1.30, lp_hz=2600, fade_in_s=0.12, fade_out_s=0.26)),
        (0.25, bank.take("fx_01", rate=0.92, gain=0.35, dur_s=1.15, lp_hz=2400, fade_in_s=0.15, fade_out_s=0.25)),
    ], target_rms=0.15, peak_cap=0.72)

    # 8. gravity_slam (1.40s): heavy gravitational implosion + metallic shockwave impact
    out["gravity_slam"] = mix_layers(1.40, [
        (0.00, bank.take("exp_crunch_3", rate=0.85, gain=0.82, dur_s=1.30, lp_hz=3400)),
        (0.00, bank.take("low_exp_0", rate=0.86, gain=0.88, dur_s=1.30, lp_hz=1100)),
        (0.02, bank.take("bell_heavy_0", rate=0.68, gain=0.45, lp_hz=2000)),
    ], target_rms=0.18, peak_cap=0.80)

    # 9. deploy_orbs (1.15s): 4 crisp pneumatic bay ejections at exact orb release cadence
    out["deploy_orbs"] = mix_layers(1.15, [
        (0.00, bank.take("door_open_1", rate=1.10, gain=0.65, lp_hz=3800)),
        (0.06, bank.take("laser_small_2", rate=0.95, gain=0.55, lp_hz=3600)),
        (0.28, bank.take("door_close_0", rate=1.15, gain=0.55, lp_hz=3600)),
        (0.32, bank.take("laser_small_2", rate=1.04, gain=0.55, lp_hz=3600)),
        (0.55, bank.take("door_open_1", rate=1.18, gain=0.58, lp_hz=3800)),
        (0.58, bank.take("laser_small_2", rate=1.12, gain=0.55, lp_hz=3600)),
        (0.80, bank.take("door_close_0", rate=1.22, gain=0.55, lp_hz=3600)),
        (0.83, bank.take("laser_small_2", rate=1.20, gain=0.58, lp_hz=3600)),
    ], target_rms=0.14, peak_cap=0.72)

    # 10. overload_enter (1.75s): overdrive power surge + crimson core detonation + thruster flare
    out["overload_enter"] = mix_layers(1.75, [
        (0.00, bank.take("rise_04", rate=1.80, gain=0.58, dur_s=0.85, lp_hz=3400, fade_in_s=0.05, fade_out_s=0.12)),
        (0.22, bank.take("exp_crunch_4", rate=0.90, gain=0.85, dur_s=1.45, lp_hz=3600)),
        (0.24, bank.take("low_exp_0", rate=0.90, gain=0.80, dur_s=1.35, lp_hz=1100)),
        (0.30, bank.take("thruster_2", rate=0.92, gain=0.65, dur_s=1.35, lp_hz=4200, fade_in_s=0.08, fade_out_s=0.35)),
    ], target_rms=0.18, peak_cap=0.80)

    # 11. overload_exhausted (1.45s): clean reactor power-down + pressurized vent hiss
    out["overload_exhausted"] = mix_layers(1.45, [
        (0.00, bank.take("downer_01", rate=1.15, gain=0.68, dur_s=1.25, lp_hz=2800, fade_in_s=0.04, fade_out_s=0.22)),
        (0.05, bank.take("door_close_2", rate=0.78, gain=0.60, lp_hz=3000)),
        (0.12, bank.take("thruster_4", rate=1.15, gain=0.48, dur_s=1.20, hp_hz=900, lp_hz=5200, fade_in_s=0.08, fade_out_s=0.35)),
    ], target_rms=0.14, peak_cap=0.72)

    # 12. adaptive_plate (0.55s): crisp metallic reactive armor lock + energy shield ping
    out["adaptive_plate"] = mix_layers(0.55, [
        (0.00, bank.take("scifi_metal_3", rate=1.08, gain=0.72, lp_hz=3800)),
        (0.02, bank.take("plate_heavy_1", rate=1.12, gain=0.65, lp_hz=3400)),
        (0.04, bank.take("force_4", rate=1.25, gain=0.48, dur_s=0.45, lp_hz=3600, fade_in_s=0.02, fade_out_s=0.14)),
    ], target_rms=0.14, peak_cap=0.72)

    # 13. satellite_fire (0.40s): clean sci-fi energy pulse bolt
    out["satellite_fire"] = mix_layers(0.40, [
        (0.00, bank.take("laser_small_0", rate=0.95, gain=0.78, lp_hz=4200)),
        (0.02, bank.take("laser_small_3", rate=1.05, gain=0.52, lp_hz=3600)),
    ], target_rms=0.13, peak_cap=0.68)

    # 14. death_shutdown (2.75s): deep power-down whine -> 1.85s heavy metallic knee collapse
    out["death_shutdown"] = mix_layers(2.75, [
        (0.00, bank.take("downer_01", rate=0.72, gain=0.75, dur_s=2.10, lp_hz=2400, fade_in_s=0.05, fade_out_s=0.35)),
        (0.05, bank.take("engine_low_2", rate=0.75, gain=0.55, dur_s=1.95, lp_hz=1400, fade_in_s=0.10, fade_out_s=0.45)),
        (1.85, bank.take("low_exp_1", rate=0.80, gain=0.92, dur_s=0.85, lp_hz=1000)),
        (1.86, bank.take("metal_heavy_1", rate=0.70, gain=0.78, lp_hz=2600)),
        (1.90, bank.take("plate_heavy_0", rate=0.72, gain=0.62, lp_hz=2400)),
    ], target_rms=0.16, peak_cap=0.78)

    return out


def write_credits(bank: SampleBank, credits_path: Path) -> None:
    lines = [
        "# 祖蓝泰坦（zulan_titan）音效音源清单（CC0 1.0）",
        "",
        "以下全部原始素材均来源于 [Open Game SFX Index](" + bank.manifest["index_sources"] + ") 锁定提交，"
        "上游作者页面均标明 [Creative Commons CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/)（公有领域，免费商用与修改）。",
        "",
        "全部 `.ogg` 均由 `tools/vfx/zulan_titan/fetch_sounds.py` 下载并经 `tools/vfx/zulan_titan/gen_sounds.py` "
        "使用 FFmpeg 完成裁切、多层实录混音、舒适响度均衡与 44.1 kHz 单声道 Vorbis 编码（零合成振荡器）。",
        "",
        "## 本次实际使用的 CC0 原始素材",
        "",
    ]
    for key in sorted(bank.used_keys):
        m = bank.clips_meta[key]
        lines.append(f"- `{key}` · [{m['author']}]({m['page']}) · [直链]({m['url']}) · SHA256 `{m['sha256']}`")
    credits_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"[OK] Wrote {credits_path} ({len(bank.used_keys)} CC0 source clips)")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--assets-dir", type=Path, required=True)
    parser.add_argument("--raw-dir", type=Path, default=Path("tools/vfx/.work/zulan_titan/audio_raw"))
    parser.add_argument("--credits-out", type=Path, default=Path("gpt_gemini工作区/模组开发/zulan_titan/SOUND-CREDITS.md"))
    args = parser.parse_args()

    raw_dir = args.raw_dir.resolve()
    if not (raw_dir / "manifest.json").exists():
        import fetch_sounds
        fetch_sounds.fetch_all(raw_dir)

    bank = SampleBank(raw_dir)
    clips = build_all(bank)

    assets = args.assets_dir.resolve()
    sounds_dir = assets / "sounds"
    manifest = {}
    for name, data in clips.items():
        encode_ogg(data, sounds_dir / f"{name}.ogg")
        dist = 48 if name in ("ground_punch", "overload_enter", "gravity_slam", "light_sweep_beam", "death_shutdown") else 32
        manifest[name] = {
            "subtitle": f"subtitles.zulan_titan.{name}",
            "sounds": [
                {
                    "name": f"zulan_titan:{name}",
                    "attenuation_distance": dist,
                }
            ],
        }

    (assets / "sounds.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    write_credits(bank, args.credits_out.resolve())
    print(f"[OK] Wrote {assets / 'sounds.json'} ({len(manifest)} entries)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
