#!/usr/bin/env python3
"""
Generate the smartwatch sounds. Everything is synthesized here, no recording is used.

The set shares one voice, a small glassy bell in E major over soft air, so it reads as the wrist
companion of the smartphone (which uses the Pokédex sounds of Cobblemon) without repeating it:

    close    the hologram powers off and the arm goes down
    page     the wheel scrolls to other apps; the game lowers it when going back
    select   an app opens
    denied   the app can't be opened, or there is no smartphone

Opening the wheel and aiming are silent on purpose, to keep it discreet.
The files are mono: Minecraft only places mono sounds in the world.
Levels are set here, relative to each other. The output is the same on every run.

Usage: python3 scripts/generate_smartwatch_sounds.py   (needs numpy, and ffmpeg with libvorbis)
"""

from __future__ import annotations

import subprocess
from pathlib import Path

import numpy as np

BASE_DIR = Path(__file__).resolve().parent.parent
OUTPUT = BASE_DIR / "common/src/main/resources/assets/cobblemon_smartphone/sounds/smartwatch"
RATE = 44100

# Notes used by the set, in Hz
E4, E5, B5 = 329.63, 659.26, 987.77
E6, GS6, B6 = 1318.51, 1661.22, 1975.53

# Inharmonic partials of a small glass bell: frequency ratio, level, relative decay
BELL = ((1.0, 1.0, 1.0), (2.0, 0.22, 0.7), (2.76, 0.16, 0.45), (5.40, 0.07, 0.22))


def clock(seconds: float) -> np.ndarray:
    return np.arange(int(seconds * RATE)) / RATE


def glide(start: float, end: float, seconds: float, bend: float = 1.0) -> np.ndarray:
    """Frequency going from [start] to [end], even to the ear. bend > 1 moves late, < 1 early."""
    return start * (end / start) ** ((clock(seconds) / seconds) ** bend)


def wave(frequency: np.ndarray) -> np.ndarray:
    return np.sin(2 * np.pi * np.cumsum(frequency) / RATE)


def fade(signal: np.ndarray, attack: float, release: float) -> np.ndarray:
    """Raised cosine edges, so nothing starts or ends with a click."""
    out = signal.copy()
    a, r = max(1, int(attack * RATE)), max(1, int(release * RATE))
    out[:a] *= 0.5 - 0.5 * np.cos(np.pi * np.arange(a) / a)
    out[-r:] *= 0.5 + 0.5 * np.cos(np.pi * np.arange(r) / r)
    return out


def bell(note: float, decay: float, seconds: float, attack: float = 0.002) -> np.ndarray:
    t = clock(seconds)
    out = sum(
        level * np.sin(2 * np.pi * note * ratio * t) * np.exp(-t / (decay * share))
        for ratio, level, share in BELL
        if note * ratio < RATE * 0.45
    )
    return fade(out, attack, min(0.02, seconds / 3))


def air(seed: int, center: np.ndarray, width: float) -> np.ndarray:
    """Noise through a band-pass whose [center] moves. [width] is the bandwidth relative to it."""
    noise = np.random.default_rng(seed).standard_normal(len(center))
    out = np.empty_like(noise)
    low = band = 0.0
    for i, (sample, f) in enumerate(zip(noise, 2 * np.sin(np.pi * np.minimum(center, RATE / 7) / RATE))):
        low += f * band
        band += f * (sample - low - width * band)
        out[i] = band
    return out / np.sqrt(np.mean(out**2))


def mix(seconds: float, *layers: tuple[float, float, np.ndarray]) -> np.ndarray:
    """Adds up layers of (start in seconds, level, signal)."""
    out = np.zeros(int(seconds * RATE))
    for start, level, signal in layers:
        i = int(start * RATE)
        signal = signal[: len(out) - i]
        out[i : i + len(signal)] += level * signal
    return out


def space(signal: np.ndarray, amount: float, decay: float = 0.045) -> np.ndarray:
    """A very short glassy tail. Keeps the length of [signal]."""
    t = clock(decay * 5)
    tail = np.random.default_rng(7).standard_normal(len(t)) * np.exp(-t / decay)
    tail = np.convolve(tail, (0.25, 0.5, 0.25), "same")
    tail /= np.sqrt(np.sum(tail**2))
    size = len(signal) + len(tail)
    wet = np.fft.irfft(np.fft.rfft(signal, size) * np.fft.rfft(tail, size), size)[: len(signal)]
    return signal + amount * wet


def swell(seconds: float, peak: float) -> np.ndarray:
    """Rises until [peak] (0..1 of the length), then falls."""
    x = clock(seconds) / seconds
    return np.where(x < peak, np.sin(np.pi / 2 * x / peak), np.cos(np.pi / 2 * (x - peak) / (1 - peak))) ** 2


# --------------------------------------------------------------------------------------------------
# Sounds: name -> (loudness, signal)


def sound_close() -> np.ndarray:
    fall = glide(E6, E5 / 2, 0.19, bend=1.1)
    power = (wave(fall) + 0.25 * wave(fall * 2)) * swell(0.19, 0.15)
    whoosh = air(3, glide(1500, 320, 0.24), 0.9) * swell(0.24, 0.4)
    rest = wave(glide(170, 95, 0.07)) * np.exp(-clock(0.07) / 0.018)
    return space(
        mix(
            0.42,
            (0.0, 0.30, bell(B5, 0.04, 0.16, attack=0.004)),
            (0.0, 0.34, power),
            (0.03, 0.12, whoosh),
            (0.2, 0.30, fade(rest, 0.003, 0.02)),
        ),
        amount=0.25,
    )


def sound_page() -> np.ndarray:
    swipe = air(5, glide(1200, 4200, 0.09), 0.7) * swell(0.09, 0.45)
    return space(
        mix(
            0.22,
            (0.0, 0.10, swipe),
            (0.012, 0.45, bell(B5, 0.02, 0.09, attack=0.002)),
            (0.062, 0.60, bell(E6, 0.028, 0.14, attack=0.002)),
        ),
        amount=0.2,
        decay=0.03,
    )


def sound_select() -> np.ndarray:
    beam = air(6, glide(5200, 1400, 0.13), 0.5) * swell(0.13, 0.2)
    return space(
        mix(
            0.55,
            (0.0, 0.05, beam),
            (0.0, 0.50, bell(E6, 0.05, 0.25, attack=0.003)),
            (0.055, 0.50, bell(GS6, 0.055, 0.28, attack=0.003)),
            (0.11, 0.62, bell(B6, 0.095, 0.42, attack=0.003)),
        ),
        amount=0.3,
    )


def sound_denied() -> np.ndarray:
    def pulse(note: float, seconds: float) -> np.ndarray:
        # Odd harmonics, rounded off: hollow and dull next to the bells
        t = clock(seconds)
        tone = sum(np.sin(2 * np.pi * note * k * t) / k**1.5 for k in (1, 3, 5))
        return fade(tone * np.exp(-t / (seconds * 0.9)), 0.004, 0.03)

    return space(mix(0.34, (0.0, 0.5, pulse(E4, 0.085)), (0.115, 0.55, pulse(E4 * 0.84, 0.14))), amount=0.15)


# Loudest 50 ms of each file. For reference, the Pokédex click of Cobblemon is at 0.12 and its opening at 0.20.
SOUNDS = {
    "close": (0.15, sound_close),
    "page": (0.12, sound_page),
    "select": (0.18, sound_select),
    "denied": (0.17, sound_denied),
}


def level(signal: np.ndarray, loudness: float) -> np.ndarray:
    window = int(0.05 * RATE)
    loudest = np.sqrt(np.convolve(signal**2, np.ones(window) / window).max())
    signal = signal * loudness / loudest
    peak = np.abs(signal).max()
    if peak > 0.95:
        raise ValueError(f"too loud: peak {peak:.2f}")
    return fade(signal, 0.0005, 0.03)


def encode(signal: np.ndarray, path: Path) -> None:
    subprocess.run(
        ["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-"]
        + ["-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact"]
        + ["-c:a", "libvorbis", "-q:a", "5", str(path)],
        input=signal.astype("<f4").tobytes(),
        check=True,
    )


def main() -> None:
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for name, (loudness, make) in SOUNDS.items():
        signal = level(make(), loudness)
        path = OUTPUT / f"{name}.ogg"
        encode(signal, path)
        print(f"{name:7s} {len(signal) / RATE * 1000:4.0f} ms  peak {np.abs(signal).max():.2f}  {path.stat().st_size} bytes")


if __name__ == "__main__":
    main()
