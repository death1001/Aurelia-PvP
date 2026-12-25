#!/usr/bin/env python3
"""Procedural DSP + FFmpeg OGG audio synthesizer for Taotie skills (44.1 kHz mono Vorbis)."""

import argparse
import json
import subprocess
import sys
import wave
from pathlib import Path

import numpy as np

SR = 44100


def env_ad(n: int, attack_s: float, decay_p: float = 2.0) -> np.ndarray:
    t = np.linspace(0.0, 1.0, n, endpoint=False)
    a_n = max(1, int(attack_s * SR))
    env = np.power(1.0 - t, decay_p)
    env[:a_n] *= np.linspace(0.0, 1.0, a_n)
    return env


def bandpass_noise(rng: np.random.Generator, n: int, f_lo: float, f_hi: float) -> np.ndarray:
    x = rng.standard_normal(n)
    X = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    mask = (freqs >= f_lo) & (freqs <= f_hi)
    # Soft spectral rolloff
    X *= mask.astype(np.float64)
    y = np.fft.irfft(X, n)
    m = np.max(np.abs(y)) + 1e-9
    return y / m


def sweep_sine(n: int, f0: float, f1: float) -> np.ndarray:
    t = np.linspace(0.0, n / SR, n, endpoint=False)
    phase = 2.0 * np.pi * (f0 * t + 0.5 * (f1 - f0) * t * t / max(n / SR, 1e-6))
    return np.sin(phase)


def normalize(x: np.ndarray, peak: float = 0.88) -> np.ndarray:
    x = np.tanh(x * 1.15)  # warm saturation, prevents digital clipping
    m = np.max(np.abs(x)) + 1e-9
    return x / m * peak


def synth_awaken(rng):
    """Deep bronze bell gong + abyssal beast roar + sub-bass surge (1.35s)."""
    n = int(1.35 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    sub = sweep_sine(n, 110, 42) * env_ad(n, 0.03, 1.6) * 0.85
    # Bronze bell inharmonic partials
    bell = (np.sin(2*np.pi*210*t) + 0.55*np.sin(2*np.pi*418*t) + 0.35*np.sin(2*np.pi*635*t)) * env_ad(n, 0.008, 2.4) * 0.55
    # Growl formant noise
    growl = bandpass_noise(rng, n, 140, 620) * (0.65 + 0.35 * np.sin(2*np.pi*28*t)) * env_ad(n, 0.06, 1.5) * 0.65
    sparkle = bandpass_noise(rng, n, 2400, 6500) * env_ad(n, 0.02, 3.2) * 0.25
    return normalize(sub + bell + growl + sparkle)


def synth_claw_z_dash(rng):
    """Explosive forward dash wind + dual metallic claw cross-rip (0.55s)."""
    n = int(0.55 * SR)
    whoosh = bandpass_noise(rng, n, 350, 2800) * env_ad(n, 0.015, 2.1) * 0.85
    rip1 = sweep_sine(n, 920, 210) * env_ad(n, 0.005, 3.0) * 0.70
    # Second offset cross-rip at 45ms
    off = int(0.045 * SR)
    rip2 = np.zeros(n)
    rip2[off:] = sweep_sine(n - off, 1280, 310) * env_ad(n - off, 0.004, 3.2) * 0.65
    metal = bandpass_noise(rng, n, 3200, 7600) * env_ad(n, 0.004, 4.0) * 0.45
    return normalize(whoosh + rip1 + rip2 + metal)


def synth_claw_x_cast(rng):
    """Crystalline violet triple-blade release resonance (0.60s)."""
    n = int(0.60 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    whip = sweep_sine(n, 1650, 380) * env_ad(n, 0.008, 2.3) * 0.65
    chime = (np.sin(2*np.pi*1320*t) + 0.6*np.sin(2*np.pi*1980*t) + 0.4*np.sin(2*np.pi*2640*t)) * env_ad(n, 0.005, 2.8) * 0.55
    air = bandpass_noise(rng, n, 1200, 5200) * env_ad(n, 0.01, 2.6) * 0.55
    return normalize(whip + chime + air)


def synth_claw_c_start(rng):
    """Short predatory Taotie snarl warning cue (0.48s)."""
    n = int(0.48 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    roar = sweep_sine(n, 175, 92) * (0.6 + 0.4 * np.sin(2*np.pi*36*t)) * env_ad(n, 0.02, 1.7) * 0.85
    grit = bandpass_noise(rng, n, 240, 1400) * (0.55 + 0.45 * np.sin(2*np.pi*42*t)) * env_ad(n, 0.025, 1.9) * 0.70
    return normalize(roar + grit)


def synth_claw_c_slash(rng):
    """Snappy fiery metallic claw swipe (0.28s)."""
    n = int(0.28 * SR)
    swipe = bandpass_noise(rng, n, 700, 4800) * env_ad(n, 0.006, 2.5) * 0.85
    edge = sweep_sine(n, 1400, 290) * env_ad(n, 0.003, 3.2) * 0.65
    spark = bandpass_noise(rng, n, 4200, 9000) * env_ad(n, 0.003, 4.0) * 0.35
    return normalize(swipe + edge + spark)


def synth_claw_c_slam(rng):
    """Heavy earth-shatter finisher + bronze bell crack + fiery rumble (0.85s)."""
    n = int(0.85 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    boom = sweep_sine(n, 145, 34) * env_ad(n, 0.004, 1.9) * 1.15
    crack = bandpass_noise(rng, n, 900, 5600) * env_ad(n, 0.002, 4.5) * 0.80
    rumble = bandpass_noise(rng, n, 55, 240) * env_ad(n, 0.02, 1.5) * 0.85
    bronze = (np.sin(2*np.pi*310*t) + 0.5*np.sin(2*np.pi*590*t)) * env_ad(n, 0.004, 3.0) * 0.38
    return normalize(boom + crack + rumble + bronze)


def synth_skill_v_devour(rng):
    """Reverse-vacuum abyssal suction inhale + ghostly soul resonance (0.85s)."""
    n = int(0.85 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    # Rising suction envelope peaking at 0.52s then snapping shut
    pk = int(0.52 * SR)
    env_in = np.zeros(n)
    env_in[:pk] = np.power(np.linspace(0.0, 1.0, pk), 1.6)
    env_in[pk:] = np.power(np.linspace(1.0, 0.0, n - pk), 2.5)
    suck = bandpass_noise(rng, n, 180, 1800) * env_in * 0.85
    sweep = sweep_sine(n, 130, 520) * env_in * 0.65
    soul = (np.sin(2*np.pi*660*t) + 0.5*np.sin(2*np.pi*990*t)) * env_in * 0.35
    # Snap closure thump at peak
    thump = np.zeros(n)
    thump[pk:] = sweep_sine(n - pk, 150, 48) * env_ad(n - pk, 0.003, 2.8) * 0.90
    return normalize(suck + sweep + soul + thump)


def synth_skill_b_step(rng):
    """Razor-sharp spatial tear + shadow snap arrival (0.45s)."""
    n = int(0.45 * SR)
    tear = sweep_sine(n, 2100, 190) * env_ad(n, 0.004, 3.4) * 0.75
    snap = bandpass_noise(rng, n, 1600, 7200) * env_ad(n, 0.002, 4.2) * 0.70
    sub = sweep_sine(n, 180, 62) * env_ad(n, 0.008, 2.4) * 0.65
    return normalize(tear + snap + sub)


def synth_skill_r_harvest(rng):
    """Mystical buff-strip chime + surging crimson power swell (0.75s)."""
    n = int(0.75 * SR)
    t = np.linspace(0, n / SR, n, endpoint=False)
    strip = sweep_sine(n, 1780, 620) * env_ad(n, 0.01, 2.2) * 0.55
    swell = (np.sin(2*np.pi*220*t) + 0.6*np.sin(2*np.pi*330*t) + 0.4*np.sin(2*np.pi*523*t)) * env_ad(n, 0.09, 1.6) * 0.60
    shimmer = bandpass_noise(rng, n, 1800, 6400) * env_ad(n, 0.05, 2.1) * 0.45
    sub = sweep_sine(n, 85, 130) * env_ad(n, 0.08, 1.8) * 0.55
    return normalize(strip + swell + shimmer + sub)


def synth_devour_complete(rng):
    """Metallic weapon crunch + deep resonant beast swallow pulse (0.65s)."""
    n = int(0.65 * SR)
    crunch = bandpass_noise(rng, n, 900, 5200) * env_ad(n, 0.004, 4.2) * 0.80
    gulp = sweep_sine(n, 240, 68) * env_ad(n, 0.02, 2.0) * 0.90
    ring = sweep_sine(n, 540, 810) * env_ad(n, 0.06, 2.2) * 0.40
    return normalize(crunch + gulp + ring)


SOUNDS = {
    "awaken": synth_awaken,
    "claw_z_dash": synth_claw_z_dash,
    "claw_x_cast": synth_claw_x_cast,
    "claw_c_start": synth_claw_c_start,
    "claw_c_slash": synth_claw_c_slash,
    "claw_c_slam": synth_claw_c_slam,
    "skill_v_devour": synth_skill_v_devour,
    "skill_b_step": synth_skill_b_step,
    "skill_r_harvest": synth_skill_r_harvest,
    "devour_complete": synth_devour_complete,
}


def encode_ogg(samples: np.ndarray, wav_tmp: Path, ogg_out: Path, ffmpeg: str = "ffmpeg"):
    pcm = np.clip(samples * 32767.0, -32768, 32767).astype(np.int16)
    wav_tmp.parent.mkdir(parents=True, exist_ok=True)
    ogg_out.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(wav_tmp), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())
    subprocess.run(
        [ffmpeg, "-y", "-loglevel", "error", "-i", str(wav_tmp),
         "-ac", "1", "-ar", str(SR), "-c:a", "libvorbis", "-q:a", "5", str(ogg_out)],
        check=True,
    )
    print(f"[OK] Audio {ogg_out.name} ({ogg_out.stat().st_size} bytes)")


def main() -> int:
    parser = argparse.ArgumentParser(description="Synthesize Taotie OGG skill sounds via FFmpeg.")
    parser.add_argument("out_dir", type=Path, help="assets/taotie/sounds directory")
    parser.add_argument("--work-dir", type=Path, default=Path("tools/vfx/.work/taotie/wav"))
    parser.add_argument("--seed", type=int, default=2026)
    args = parser.parse_args()

    out = args.out_dir.resolve()
    work = args.work_dir.resolve()
    out.mkdir(parents=True, exist_ok=True)
    work.mkdir(parents=True, exist_ok=True)

    rng = np.random.default_rng(args.seed)
    sounds_json = {}
    for name, fn in SOUNDS.items():
        data = fn(rng)
        encode_ogg(data, work / f"{name}.wav", out / f"{name}.ogg")
        sounds_json[name] = {"sounds": [{"name": f"taotie:{name}", "stream": False}]}

    sounds_json_path = out.parent / "sounds.json"
    sounds_json_path.write_text(json.dumps(sounds_json, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"[OK] Wrote {sounds_json_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
