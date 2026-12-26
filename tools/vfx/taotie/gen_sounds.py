#!/usr/bin/env python3
"""CC0 real/foley layered audio mixer for Taotie skills (44.1 kHz mono Vorbis).

Workflow:
1. Ensures CC0 1.0 raw clips exist in tools/vfx/.work/taotie/audio_raw/ (runs fetch_sounds.py if missing).
2. Loads raw recordings via FFmpeg (44.1 kHz mono float32), trims dead silence, layers real foley/beast/
   metal/fire/shadow recordings aligned to each skill's exact server tick timeline.
3. Applies warm bus saturation, subtle early reflections, fade-in/out de-click, loudness balancing,
   and encodes 44.1 kHz mono Vorbis (.ogg) for proper Minecraft 3D positional attenuation.
4. Writes assets/taotie/sounds.json (with attenuation_distance & slash variants) and SOUND-CREDITS.md.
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


def norm(x: np.ndarray) -> np.ndarray:
    peak = float(np.max(np.abs(x)))
    return x / max(1e-7, peak)


def biquad_filter(x: np.ndarray, kind: str, cutoff_hz: float, q: float = 0.707) -> np.ndarray:
    """Simple FFT-domain smooth lowpass/highpass/bandpass filter for clean spectral shaping."""
    n = len(x)
    if n < 8:
        return x
    X = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    eps = 1e-6
    if kind == "lp":
        ratio = np.maximum(freqs / max(cutoff_hz, eps), 0.0)
        gain = 1.0 / np.sqrt(1.0 + np.power(ratio, 4.0))
    elif kind == "hp":
        ratio = np.maximum(cutoff_hz / np.maximum(freqs, eps), 0.0)
        gain = 1.0 / np.sqrt(1.0 + np.power(ratio, 4.0))
        gain[0] = 0.0
    else:
        raise ValueError(f"Unknown filter kind: {kind}")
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
            a = norm(a)
            # Keep thruster fire continuous segments intact; trim silence on one-shots
            if not key.startswith("fire_thrust"):
                idx = np.flatnonzero(np.abs(a) > 0.025)
                if len(idx) > 0:
                    a = a[max(0, idx[0] - 220) : min(len(a), idx[-1] + 440)]
            self.samples[key] = a

    def take(
        self,
        key: str,
        rate: float = 1.0,
        gain: float = 1.0,
        start_s: float = 0.0,
        dur_s: float | None = None,
        reverse: bool = False,
        lp_hz: float | None = None,
        hp_hz: float | None = None,
        fade_in_s: float = 0.004,
        fade_out_s: float = 0.02,
    ) -> np.ndarray:
        self.used_keys.add(key)
        a = self.samples[key]
        s0 = int(start_s * SR)
        if dur_s is not None:
            s1 = min(len(a), s0 + int(dur_s * SR * max(rate, 0.25)))
            a = a[s0:s1]
        elif s0 > 0:
            a = a[s0:]

        if abs(rate - 1.0) > 1e-4:
            idx = np.arange(0.0, len(a) - 1, rate)
            a = np.interp(idx, np.arange(len(a)), a)

        if dur_s is not None and len(a) > int(dur_s * SR):
            a = a[: int(dur_s * SR)]

        if reverse:
            a = a[::-1].copy()

        if lp_hz is not None:
            a = biquad_filter(a, "lp", lp_hz)
        if hp_hz is not None:
            a = biquad_filter(a, "hp", hp_hz)

        a = a.copy()
        fi = min(len(a) // 2, max(1, int(fade_in_s * SR)))
        fo = min(len(a) // 2, max(1, int(fade_out_s * SR)))
        if fi > 1:
            a[:fi] *= np.linspace(0.0, 1.0, fi)
        if fo > 1:
            a[-fo:] *= np.linspace(1.0, 0.0, fo)

        return norm(a) * gain


def shape_env(x: np.ndarray, attack_pow: float = 1.0, decay_pow: float = 1.0, peak_pos: float = 0.0) -> np.ndarray:
    n = len(x)
    if n < 4:
        return x
    env = np.ones(n, dtype=np.float64)
    if peak_pos > 0.0:
        pk = max(1, min(n - 1, int(n * peak_pos)))
        env[:pk] = np.power(np.linspace(0.0, 1.0, pk), attack_pow)
        env[pk:] = np.power(np.linspace(1.0, 0.0, n - pk), decay_pow)
    else:
        env = np.power(np.linspace(1.0, 0.0, n), decay_pow)
    return x * env


def render_mix(
    duration_s: float,
    layers: list[tuple[float, np.ndarray]],
    *,
    reverb: bool = True,
    drive: float = 1.45,
    target_peak: float = 0.86,
    tail_fade_s: float = 0.06,
) -> np.ndarray:
    n = int(round(duration_s * SR))
    buf = np.zeros(n, dtype=np.float64)
    for delay_s, clip in layers:
        i = int(round(delay_s * SR))
        if i >= n:
            continue
        m = min(n - i, len(clip))
        if m > 0:
            buf[i : i + m] += clip[:m]

    # Subtle room early reflections for cohesion without muddying fast slashes
    if reverb:
        dry = buf.copy()
        for d_s, amp in ((0.031, 0.11), (0.067, 0.075), (0.123, 0.045)):
            k = int(d_s * SR)
            if k < n:
                buf[k:] += amp * dry[:-k]

    # Remove DC offset + soft analog saturation
    buf -= float(np.mean(buf))
    buf = biquad_filter(buf, "hp", 32.0)
    buf = np.tanh(norm(buf) * drive)

    # Anti-click edges
    fi = min(n // 8, 88)
    fo = min(n // 3, max(160, int(tail_fade_s * SR)))
    buf[:fi] *= np.linspace(0.0, 1.0, fi)
    buf[-fo:] *= np.linspace(1.0, 0.0, fo)

    return norm(buf) * target_peak


def build_all_sounds(sb: SampleBank) -> dict[str, np.ndarray]:
    out: dict[str, np.ndarray] = {}

    # 1. awaken (1.40s): Bronze heavy bell + deep sub surge + dual ancient beast roar + inferno ignition
    out["awaken"] = render_mix(
        1.40,
        [
            (0.00, sb.take("plate_heavy_0", rate=0.74, gain=0.62, lp_hz=4500)),
            (0.00, sb.take("bell_heavy_1", rate=0.78, gain=0.88, lp_hz=3200)),
            (0.02, sb.take("low_exp_0", rate=0.86, gain=0.95)),
            (0.06, sb.take("ogre_2", rate=0.60, gain=0.82, lp_hz=2600)),
            (0.11, sb.take("beast_11", rate=0.68, gain=0.68, lp_hz=3400)),
            (0.04, shape_env(sb.take("fire_thrust_0", rate=0.92, start_s=0.3, dur_s=1.25, gain=0.58, lp_hz=3600, hp_hz=120), attack_pow=1.2, decay_pow=1.8, peak_pos=0.14)),
        ],
        reverb=True,
        drive=1.55,
        target_peak=0.88,
        tail_fade_s=0.14,
    )

    # 2. devour_channel (0.24s): Crisp predatory weapon-crunch bite replacing vanilla GENERIC_EAT
    out["devour_channel"] = render_mix(
        0.24,
        [
            (0.00, sb.take("bite_2", rate=1.18, gain=0.88, lp_hz=6800, hp_hz=180)),
            (0.02, sb.take("metal_light_0", rate=1.12, gain=0.46, hp_hz=900)),
            (0.00, sb.take("force_field_0", rate=1.30, dur_s=0.22, reverse=True, gain=0.40, lp_hz=1800)),
        ],
        reverb=False,
        drive=1.35,
        target_peak=0.78,
        tail_fade_s=0.035,
    )

    # 3. devour_complete (0.72s): Metallic shatter crunch + beast swallow growl + forged bronze resonance
    out["devour_complete"] = render_mix(
        0.72,
        [
            (0.00, sb.take("bite_3", rate=0.84, gain=0.85, lp_hz=6000)),
            (0.01, sb.take("mining_2", rate=1.12, gain=0.72, lp_hz=4800)),
            (0.07, sb.take("beast_1", rate=0.64, gain=0.80, lp_hz=2200)),
            (0.10, sb.take("oga_metal_ring", rate=0.86, gain=0.45, hp_hz=1100)),
            (0.08, sb.take("bell_heavy_0", rate=0.96, dur_s=0.58, gain=0.42, lp_hz=2600)),
        ],
        reverb=True,
        drive=1.45,
        target_peak=0.86,
        tail_fade_s=0.09,
    )

    # 4. claw_z_dash (0.56s): High-speed forward dash + staggered dual cross-claw rip + fiery wake
    out["claw_z_dash"] = render_mix(
        0.56,
        [
            (0.00, sb.take("swish_3", rate=1.16, gain=0.82, hp_hz=160)),
            (0.00, sb.take("oga_cloth_heavy", rate=1.08, gain=0.55)),
            (0.01, sb.take("knife_slice_1", rate=0.96, gain=0.90, hp_hz=450)),
            (0.015, sb.take("oga_unsheathe1", rate=1.15, gain=0.52, hp_hz=1400)),
            (0.06, sb.take("knife_slice_2", rate=1.08, gain=0.84, hp_hz=500)),
            (0.065, sb.take("chop", rate=0.95, gain=0.65)),
            (0.02, shape_env(sb.take("fire_thrust_2", rate=1.0, start_s=0.4, dur_s=0.48, gain=0.48, lp_hz=3800, hp_hz=180), attack_pow=1.0, decay_pow=2.1, peak_pos=0.10)),
        ],
        reverb=True,
        drive=1.50,
        target_peak=0.86,
        tail_fade_s=0.07,
    )

    # 5. claw_x_cast (0.62s): Violet crystalline triple-blade release
    out["claw_x_cast"] = render_mix(
        0.62,
        [
            (0.00, sb.take("oga_unsheathe3", rate=1.05, gain=0.72, hp_hz=1200)),
            (0.015, sb.take("oga_magic1", rate=1.04, gain=0.92, hp_hz=200)),
            (0.025, sb.take("glass_light_0", rate=1.22, gain=0.62, hp_hz=1000)),
            (0.00, sb.take("swish_2", rate=1.12, gain=0.68)),
            (0.06, sb.take("oga_swing2", rate=1.05, gain=0.52)),
        ],
        reverb=True,
        drive=1.35,
        target_peak=0.85,
        tail_fade_s=0.08,
    )

    # 6. claw_x_hit (0.32s): Crisp violet crystal pierce + brief ember sear
    out["claw_x_hit"] = render_mix(
        0.32,
        [
            (0.00, sb.take("glass_med_0", rate=1.26, gain=0.88, hp_hz=350)),
            (0.01, sb.take("knife_slice_1", rate=1.32, dur_s=0.20, gain=0.72, hp_hz=700)),
            (0.02, shape_env(sb.take("fire_thrust_0", rate=1.15, start_s=0.6, dur_s=0.26, gain=0.46, lp_hz=4500, hp_hz=400), decay_pow=2.3)),
        ],
        reverb=False,
        drive=1.35,
        target_peak=0.80,
        tail_fade_s=0.045,
    )

    # 7. claw_c_start (0.50s): Short ferocious predatory snarl + blade draw warning cue
    out["claw_c_start"] = render_mix(
        0.50,
        [
            (0.00, sb.take("wolfman", rate=0.72, gain=0.88, lp_hz=3600)),
            (0.03, sb.take("beast_3", rate=0.78, gain=0.76, lp_hz=2800)),
            (0.02, sb.take("draw_knife_1", rate=0.92, gain=0.68, hp_hz=1000)),
            (0.05, sb.take("oga_unsheathe1", rate=0.94, gain=0.52, hp_hz=1300)),
        ],
        reverb=True,
        drive=1.50,
        target_peak=0.86,
        tail_fade_s=0.06,
    )

    # 8. claw_c_slash (3 tight variations, 0.28-0.30s each): Snappy fiery metallic flurry swipes
    out["claw_c_slash"] = render_mix(
        0.29,
        [
            (0.00, sb.take("oga_swing1", rate=1.08, gain=0.78)),
            (0.01, sb.take("knife_slice_1", rate=1.24, gain=0.92, hp_hz=500)),
            (0.015, shape_env(sb.take("fire_thrust_0", rate=1.1, start_s=0.2, dur_s=0.23, gain=0.44, lp_hz=4200, hp_hz=300), decay_pow=2.4)),
        ],
        reverb=False,
        drive=1.45,
        target_peak=0.84,
        tail_fade_s=0.04,
    )
    out["claw_c_slash_1"] = render_mix(
        0.29,
        [
            (0.00, sb.take("swish_2", rate=1.18, gain=0.80)),
            (0.01, sb.take("knife_slice_2", rate=1.28, gain=0.90, hp_hz=550)),
            (0.02, sb.take("chop", rate=1.12, gain=0.55)),
            (0.015, shape_env(sb.take("fire_thrust_2", rate=1.05, start_s=0.8, dur_s=0.23, gain=0.42, lp_hz=4200, hp_hz=300), decay_pow=2.4)),
        ],
        reverb=False,
        drive=1.45,
        target_peak=0.84,
        tail_fade_s=0.04,
    )
    out["claw_c_slash_2"] = render_mix(
        0.30,
        [
            (0.00, sb.take("oga_swing3", rate=1.05, gain=0.78)),
            (0.01, sb.take("draw_knife_2", rate=1.22, gain=0.86, hp_hz=900)),
            (0.015, sb.take("metal_light_0", rate=1.18, gain=0.52, hp_hz=800)),
            (0.02, shape_env(sb.take("fire_thrust_0", rate=1.15, start_s=1.3, dur_s=0.24, gain=0.45, lp_hz=4000, hp_hz=280), decay_pow=2.3)),
        ],
        reverb=False,
        drive=1.45,
        target_peak=0.84,
        tail_fade_s=0.04,
    )

    # 9. claw_c_slam (0.92s): Heavy earth-shatter finisher + magma burst + bronze crack resonance
    out["claw_c_slam"] = render_mix(
        0.92,
        [
            (0.00, sb.take("plate_heavy_0", rate=0.76, gain=0.88, lp_hz=5200)),
            (0.00, sb.take("metal_heavy_0", rate=0.82, gain=0.65)),
            (0.01, sb.take("low_exp_0", rate=0.92, gain=1.00)),
            (0.02, sb.take("exp_crunch_0", rate=0.88, gain=0.84, lp_hz=4600)),
            (0.035, sb.take("mining_0", rate=0.80, gain=0.70, lp_hz=3800)),
            (0.05, sb.take("bell_heavy_0", rate=0.68, gain=0.48, lp_hz=2400)),
            (0.03, shape_env(sb.take("fire_thrust_2", rate=0.95, start_s=1.0, dur_s=0.78, gain=0.52, lp_hz=3200, hp_hz=120), decay_pow=2.0)),
        ],
        reverb=True,
        drive=1.60,
        target_peak=0.90,
        tail_fade_s=0.11,
    )

    # 10. skill_v_devour (0.88s): Abyssal vacuum suction rising to 0.50s -> jaw snap closure
    out["skill_v_devour"] = render_mix(
        0.88,
        [
            (0.00, shape_env(sb.take("fire_thrust_0", rate=0.95, start_s=1.8, dur_s=0.52, reverse=True, gain=0.78, lp_hz=2200, hp_hz=100), attack_pow=1.7, decay_pow=3.0, peak_pos=0.92)),
            (0.02, shape_env(sb.take("shade_7", rate=1.22, dur_s=0.50, reverse=True, gain=0.74, lp_hz=3200), attack_pow=1.5, decay_pow=2.5, peak_pos=0.88)),
            (0.00, shape_env(sb.take("force_field_2", rate=1.08, dur_s=0.52, reverse=True, gain=0.62, lp_hz=1600), attack_pow=1.6, decay_pow=2.8, peak_pos=0.90)),
            (0.49, sb.take("punch_heavy_0", rate=0.78, gain=0.95)),
            (0.50, sb.take("beast_7", rate=0.68, dur_s=0.36, gain=0.72, lp_hz=2600)),
            (0.50, sb.take("bite_1", rate=0.86, gain=0.58, lp_hz=4500)),
        ],
        reverb=True,
        drive=1.50,
        target_peak=0.88,
        tail_fade_s=0.09,
    )

    # 11. skill_b_step (0.46s): Crisp shadow blink + spatial slice arrival behind target
    out["skill_b_step"] = render_mix(
        0.46,
        [
            (0.00, sb.take("oga_cloth_heavy", rate=1.20, gain=0.72, hp_hz=180)),
            (0.00, sb.take("swish_4", rate=1.25, gain=0.76, hp_hz=240)),
            (0.02, sb.take("shade_1", rate=1.18, gain=0.74, lp_hz=3600)),
            (0.055, sb.take("knife_slice_2", rate=1.34, dur_s=0.22, gain=0.82, hp_hz=900)),
            (0.06, sb.take("glass_light_0", rate=1.35, gain=0.42, hp_hz=1400)),
        ],
        reverb=True,
        drive=1.40,
        target_peak=0.85,
        tail_fade_s=0.06,
    )

    # 12. skill_r_harvest (0.78s): Buff-strip arcane siphon + surging crimson power swell
    out["skill_r_harvest"] = render_mix(
        0.78,
        [
            (0.00, shape_env(sb.take("oga_spell", rate=1.08, start_s=0.0, dur_s=0.72, gain=0.88, hp_hz=180), attack_pow=0.6, decay_pow=1.7, peak_pos=0.18)),
            (0.02, sb.take("force_field_0", rate=1.02, reverse=True, dur_s=0.54, gain=0.66, lp_hz=2200)),
            (0.08, sb.take("shade_4", rate=0.92, gain=0.58, lp_hz=2800)),
            (0.22, sb.take("oga_metal_ring", rate=0.92, gain=0.46, hp_hz=1000)),
            (0.24, sb.take("bell_heavy_0", rate=1.05, dur_s=0.50, gain=0.42, lp_hz=2600)),
        ],
        reverb=True,
        drive=1.40,
        target_peak=0.86,
        tail_fade_s=0.10,
    )

    return out


SOUND_EVENTS: dict[str, tuple[list[str], int]] = {
    # event_name: ([ogg_stems], attenuation_distance)
    "awaken": (["awaken"], 48),
    "devour_channel": (["devour_channel"], 20),
    "devour_complete": (["devour_complete"], 32),
    "claw_z_dash": (["claw_z_dash"], 28),
    "claw_x_cast": (["claw_x_cast"], 32),
    "claw_x_hit": (["claw_x_hit"], 24),
    "claw_c_start": (["claw_c_start"], 32),
    "claw_c_slash": (["claw_c_slash", "claw_c_slash_1", "claw_c_slash_2"], 28),
    "claw_c_slam": (["claw_c_slam"], 48),
    "skill_v_devour": (["skill_v_devour"], 44),
    "skill_b_step": (["skill_b_step"], 32),
    "skill_r_harvest": (["skill_r_harvest"], 44),
}


def encode_ogg(samples: np.ndarray, ogg_out: Path, ffmpeg: str = "ffmpeg") -> None:
    ogg_out.parent.mkdir(parents=True, exist_ok=True)
    raw = samples.astype("<f4").tobytes()
    ff(
        "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
        "-c:a", "libvorbis", "-q:a", "6",
        str(ogg_out),
        data=raw,
        ffmpeg=ffmpeg,
    )
    rms_db = 20.0 * np.log10(float(np.sqrt(np.mean(samples * samples))) + 1e-12)
    peak_db = 20.0 * np.log10(float(np.max(np.abs(samples))) + 1e-12)
    print(f"[OK] {ogg_out.name:20s} {len(samples)/SR:5.2f}s  {ogg_out.stat().st_size:6d} B  peak={peak_db:5.1f} dBFS  rms={rms_db:5.1f} dBFS")


def write_credits(sb: SampleBank, credits_path: Path) -> None:
    lines = [
        "# 魔武饕餮（taotie）音效音源清单（CC0 1.0）",
        "",
        "以下全部原始素材均来源于 [Open Game SFX Index]("
        + sb.manifest["index_sources"]
        + ") 锁定提交，上游作者页面均标明 [Creative Commons CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/)（公有领域，免费商用与修改，无版权限制）。",
        "",
        "全部 `.ogg` 均由 `tools/vfx/taotie/fetch_sounds.py` 下载并经 `tools/vfx/taotie/gen_sounds.py` 通过 FFmpeg 进行静音裁切、变速/滤波、多层实录混音、响度平衡与 44.1 kHz 单声道 Vorbis 编码。",
        "",
        "## 本次实际使用的 CC0 原始素材",
        "",
    ]
    for key in sorted(sb.used_keys):
        meta = sb.clips_meta[key]
        lines.append(
            f"- `{key}` · [{meta['author']}]({meta['page']}) · [直链]({meta['url']}) · SHA256 `{meta['sha256']}`"
        )
    credits_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"[OK] Wrote {credits_path} ({len(sb.used_keys)} CC0 source clips)")


def main() -> int:
    parser = argparse.ArgumentParser(description="Build Taotie CC0 layered OGG skill sounds via FFmpeg.")
    parser.add_argument(
        "out_dir",
        nargs="?",
        type=Path,
        default=Path("gpt_gemini工作区/模组开发/taotie/src/main/resources/assets/taotie/sounds"),
        help="assets/taotie/sounds directory",
    )
    parser.add_argument("--raw-dir", type=Path, default=Path("tools/vfx/.work/taotie/audio_raw"))
    parser.add_argument(
        "--credits",
        type=Path,
        default=Path("gpt_gemini工作区/模组开发/taotie/SOUND-CREDITS.md"),
    )
    parser.add_argument("--ffmpeg", default="ffmpeg")
    args = parser.parse_args()

    raw_dir = args.raw_dir.resolve()
    if not (raw_dir / "manifest.json").exists():
        fetcher = Path(__file__).with_name("fetch_sounds.py")
        subprocess.run([sys.executable, str(fetcher)], check=True)

    sb = SampleBank(raw_dir, ffmpeg=args.ffmpeg)
    sounds = build_all_sounds(sb)

    out_dir = args.out_dir.resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    for stem, samples in sounds.items():
        encode_ogg(samples, out_dir / f"{stem}.ogg", ffmpeg=args.ffmpeg)

    sounds_json: dict[str, dict] = {}
    for event_name, (stems, atten) in SOUND_EVENTS.items():
        sounds_json[event_name] = {
            "sounds": [
                {"name": f"taotie:{stem}", "stream": False, "attenuation_distance": atten}
                for stem in stems
            ]
        }

    sounds_json_path = out_dir.parent / "sounds.json"
    sounds_json_path.write_text(json.dumps(sounds_json, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"[OK] Wrote {sounds_json_path} ({len(sounds_json)} events, {len(sounds)} files)")

    write_credits(sb, args.credits.resolve())
    return 0


if __name__ == "__main__":
    sys.exit(main())
