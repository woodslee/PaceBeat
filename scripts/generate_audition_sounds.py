#!/usr/bin/env python3
"""Generate six original audition timbres as 44.1 kHz mono, signed 16-bit LE PCM.

Uses only Python's standard library. No recordings or third-party sound assets
are used; the acoustic names describe synthesized approximations for audition.
Run from any directory: python3 scripts/generate_audition_sounds.py
"""

import math
from pathlib import Path
import random
import struct


SAMPLE_RATE = 44_100
OUTPUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/sounds"


def noise_band(frames, seed, low_hz, high_hz):
    """Band-shaped noise using cascaded one-pole low-pass filters."""
    rng = random.Random(seed)
    low_alpha = 1 - math.exp(-2 * math.pi * low_hz / SAMPLE_RATE)
    high_alpha = 1 - math.exp(-2 * math.pi * high_hz / SAMPLE_RATE)
    low = high = 0.0
    result = []
    for _ in range(frames):
        high += high_alpha * (rng.uniform(-1, 1) - high)
        low += low_alpha * (high - low)
        result.append(high - low)
    return result


def attack(t, seconds):
    return 1 - math.exp(-t / seconds)


def sine(hz, t):
    return math.sin(2 * math.pi * hz * t)


def render(name, accent):
    durations = {
        "soft_beep": 0.12,
        "mechanical_tick": 0.075,
        "finger_snap": 0.08,
        "closed_hat": 0.085,
        "shaker": 0.13,
        "cajon": 0.16,
    }
    frames = round(SAMPLE_RATE * durations[name])
    # Fixed seeds make regeneration byte-for-byte repeatable.
    seed = 1701 + list(durations).index(name) * 101 + (0 if accent else 37)
    bright = noise_band(frames, seed, 1800, 10_000)
    mid = noise_band(frames, seed + 1, 450, 3500)
    air = noise_band(frames, seed + 2, 5500, 14_000)
    result = []
    for i in range(frames):
        t = i / SAMPLE_RATE
        if name == "soft_beep":
            hz = 660 if accent else 550
            envelope = attack(t, 0.004) * math.exp(-t / 0.026)
            value = (sine(hz, t) + 0.035 * sine(hz * 2, t)) * envelope
        elif name == "mechanical_tick":
            pitch = 1.0 if accent else 0.82
            modes = (sine(980 * pitch, t) * math.exp(-t / 0.009)
                     + 0.55 * sine(2140 * pitch, t) * math.exp(-t / 0.005)
                     + 0.22 * sine(3370 * pitch, t) * math.exp(-t / 0.003))
            value = attack(t, 0.00035) * (
                modes + 0.6 * bright[i] * math.exp(-t / 0.0025))
        elif name == "finger_snap":
            pitch = 1.0 if accent else 0.94
            crack = (1.7 * bright[i] * math.exp(-t / 0.0045)
                     + 0.5 * mid[i] * math.exp(-t / 0.013))
            body = (0.32 * sine(1180 * pitch, t)
                    + 0.18 * sine(1830 * pitch, t)
                    + 0.12 * sine(2670 * pitch, t)) * math.exp(-t / 0.008)
            value = attack(t, 0.00045) * (crack + body)
        elif name == "closed_hat":
            modes = sum(sine(hz, t) for hz in (4210, 5640, 6890, 8170, 9460, 10_530)) / 6
            # A short noisy metallic hit, without an open cymbal's long tail.
            value = attack(t, 0.0005) * math.exp(-t / 0.012) * (
                0.85 * air[i] + 0.23 * bright[i] + 0.22 * modes)
        elif name == "shaker":
            grain = 0.82 + 0.12 * sine(73, t) + 0.06 * sine(137, t)
            value = attack(t, 0.004) * math.exp(-t / 0.024) * grain * (
                0.9 * bright[i] + 0.25 * mid[i])
        else:  # cajon: resonating box body plus a brief snare-wire rattle.
            hz = 125 if accent else 165
            phase = 2 * math.pi * hz * (t + 0.08 * 0.008 * (1 - math.exp(-t / 0.008)))
            body = (math.sin(phase) * math.exp(-t / 0.032)
                    + 0.4 * sine(hz * 1.91, t) * math.exp(-t / 0.022)
                    + 0.2 * sine(hz * 3.12, t) * math.exp(-t / 0.013))
            slap = 0.75 * mid[i] * math.exp(-t / 0.008)
            rattle = 0.45 * bright[i] * math.exp(-t / 0.019) * (0.8 + 0.2 * sine(190, t))
            value = attack(t, 0.0007) * (body + slap + rattle)
        result.append(value)

    # Remove DC and smoothly close both ends before peak normalization. Playback
    # applies its existing K-weighted calibration and 3 dB accent relationship.
    mean = sum(result) / frames
    for i in range(frames):
        fade_in = min(1, i / (SAMPLE_RATE * 0.00025))
        fade_out = min(1, (frames - 1 - i) / (SAMPLE_RATE * 0.008))
        result[i] = (result[i] - mean) * fade_in * fade_out
    peak = max(abs(value) for value in result)
    return [round(value / peak * 0.72 * 32767) for value in result]


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name in ("soft_beep", "mechanical_tick", "finger_snap", "closed_hat", "shaker", "cajon"):
        for accent in (True, False):
            samples = render(name, accent)
            kind = "accent" if accent else "normal"
            path = OUTPUT / f"audition_{name}_{kind}.pcm"
            path.write_bytes(struct.pack(f"<{len(samples)}h", *samples))
            print(f"{path.name}: {len(samples) / SAMPLE_RATE * 1000:.0f} ms")


if __name__ == "__main__":
    main()
