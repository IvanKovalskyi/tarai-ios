#!/usr/bin/env python3
"""Synthesises the app's sounds so they carry no third-party licence.

    python3 tools/make_sounds.py        # writes ios/Tarai/Resources/Sounds/*.m4a

Pure standard library (no numpy); macOS `afconvert` turns the WAVs into AAC.
- shuffle: a riffle of cards, about 1.3 s
- flip:    one card turned over, a short swish and a soft tap (the original, kept by Ivan)
- ambient: a calm 48 s pad with sparse bells, built to loop seamlessly
- chime:   a calm, slow swell of soft bells for moving between screens
"""
import math
import os
import sys
import random
import struct
import subprocess
import tempfile
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "ios", "Tarai", "Resources", "Sounds")
TAU = 2 * math.pi


def write_wav(path, samples, rate):
    peak = max(1e-9, max(abs(s) for s in samples))
    scale = 0.89 / peak
    with wave.open(path, "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(rate)
        f.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s * scale)) * 32767)) for s in samples))


def to_m4a(wav, name, bitrate):
    os.makedirs(OUT, exist_ok=True)
    dest = os.path.join(OUT, name + ".m4a")
    subprocess.run(["afconvert", "-f", "m4af", "-d", "aac", "-b", str(bitrate), wav, dest], check=True)
    print("wrote", os.path.relpath(dest, ROOT))


class Filter:
    """One-pole low-pass and high-pass, enough to shape noise into paper sounds."""

    def __init__(self, rate):
        self.rate = rate
        self.lp = 0.0
        self.hp_in = 0.0
        self.hp_out = 0.0

    def run(self, x, low_cut, high_cut):
        a = 1 - math.exp(-TAU * high_cut / self.rate)
        self.lp += a * (x - self.lp)
        rc = 1 / (TAU * low_cut)
        b = rc / (rc + 1 / self.rate)
        self.hp_out = b * (self.hp_out + self.lp - self.hp_in)
        self.hp_in = self.lp
        return self.hp_out


def riffle_burst(rate, length, brightness, rng):
    """One card edge slapping past the next: a band of noise with a fast attack."""
    n = int(rate * length)
    flt = Filter(rate)
    out = []
    for i in range(n):
        t = i / n
        env = (t / 0.04) if t < 0.04 else math.exp(-(t - 0.04) * 9)
        out.append(flt.run(rng.uniform(-1, 1), 900, brightness) * env)
    return out


def mix_into(buffer, sound, start, gain=1.0):
    for i, s in enumerate(sound):
        j = start + i
        if j < len(buffer):
            buffer[j] += s * gain


def soft_bell(rate, freq, length, gain, attack=0.06):
    """A glassy bell that fades in instead of striking: two slightly detuned sines and a soft
    overtone with a long exponential tail."""
    n = int(rate * length)
    out = []
    for i in range(n):
        t = i / rate
        env = min(1, t / attack) ** 2 * math.exp(-t * 3.2)
        s = math.sin(TAU * freq * t) + 0.6 * math.sin(TAU * (freq + 0.9) * t)
        s += 0.15 * math.sin(TAU * freq * 2.0 * t) * math.exp(-t * 5)
        out.append(s * env * gain)
    return out


def make_shuffle(rate=44100):
    """Ivan, 19.12: quieter and more magical. Soft, dull card riffles (no crisp slaps) under a
    drift of glassy bells from the A minor pentatonic."""
    rng = random.Random(11)
    total = [0.0] * int(rate * 1.9)
    t = 0.05
    for riffle in range(2):
        gap = 0.06
        for k in range(14):
            burst = riffle_burst(rate, rng.uniform(0.04, 0.07), rng.uniform(1600, 2600), rng)
            mix_into(total, burst, int(t * rate), rng.uniform(0.25, 0.45))
            t += gap * rng.uniform(0.8, 1.15)
            gap = max(0.028, gap * 0.9)
        mix_into(total, riffle_burst(rate, 0.14, 1200, rng), int(t * rate), 0.4)
        t += 0.14
    notes = [440.0, 523.25, 659.25, 783.99, 880.0, 659.25, 523.25]
    for k, f in enumerate(notes):
        mix_into(total, soft_bell(rate, f, 1.0, 0.09), int((0.08 + k * 0.17) * rate))
    tail = int(rate * 0.4)
    for i in range(tail):
        total[-tail + i] *= 1 - i / tail
    return total


def make_flip(rate=44100):
    # Ivan, 19.12: the original flip sound is back (the bell version was tried and dropped).
    rng = random.Random(5)
    n = int(rate * 0.34)
    flt = Filter(rate)
    out = []
    for i in range(n):
        t = i / rate
        # Swish: the filter opens as the card turns, then the card lands.
        sweep = 1800 + 5200 * math.sin(math.pi * min(1, t / 0.22))
        env = math.sin(math.pi * min(1, t / 0.22)) ** 1.5 if t < 0.22 else 0.0
        out.append(flt.run(rng.uniform(-1, 1), 500, sweep) * env * 0.6)
    tap = riffle_burst(rate, 0.08, 3000, rng)
    mix_into(out, tap, int(0.2 * rate), 0.9)
    return out


def make_ambient(rate=22050, seconds=48):
    rng = random.Random(3)
    n = rate * seconds
    out = [0.0] * n
    # Am – F – C – G in a low register; each chord holds 12 s and cross-fades into the next.
    chords = [
        [110.00, 164.81, 220.00, 261.63],
        [87.31, 130.81, 174.61, 220.00],
        [65.41, 130.81, 164.81, 196.00],
        [98.00, 146.83, 196.00, 246.94],
    ]
    hold = seconds / len(chords)
    for c, chord in enumerate(chords):
        centre = (c + 0.5) * hold
        for f in chord:
            for detune in (-0.12, 0.12):
                freq = f + detune
                phase = rng.uniform(0, TAU)
                # Each voice swells around its chord's centre; the window wraps so the loop is seamless.
                for i in range(n):
                    t = i / rate
                    d = (t - centre + seconds / 2) % seconds - seconds / 2
                    w = math.cos(math.pi * d / (2 * hold)) if abs(d) < hold else 0.0
                    if w <= 0:
                        continue
                    s = math.sin(TAU * freq * t + phase)
                    s += 0.25 * math.sin(2 * TAU * freq * t + phase)
                    out[i] += s * (w * w) * 0.05
    # A slow tremolo makes the pad breathe; 6 cycles per loop keeps it seamless.
    for i in range(n):
        out[i] *= 0.85 + 0.15 * math.sin(TAU * 6 * i / n)
    # Sparse, quiet bells from the A minor pentatonic.
    bell_notes = [440.0, 523.25, 587.33, 659.25, 783.99, 880.0]
    t = 2.0
    while t < seconds - 0.5:
        f = rng.choice(bell_notes)
        start = int(t * rate)
        length = int(rate * 3.5)
        for i in range(length):
            j = (start + i) % n  # wraps around the loop point
            tt = i / rate
            env = math.exp(-tt * 1.6) * min(1, tt / 0.005)
            out[j] += (math.sin(TAU * f * tt) + 0.3 * math.sin(TAU * f * 2.76 * tt) * math.exp(-tt * 3)) * env * 0.05
        t += rng.uniform(3.0, 6.5)
    return out


def make_chime(rate=44100):
    """A calm, airy swell (about 2.4 s): soft low bells that fade in slowly over a breath of
    filtered air, with no sharp attack. Ivan, 19.12: calm and magic, not a doorbell."""
    rng = random.Random(9)
    seconds = 2.4
    n = int(rate * seconds)
    out = [0.0] * n
    # Slow, wide A minor colour in a low-middle register; each voice swells in over ~0.35 s.
    for k, f in enumerate([220.0, 329.63, 440.0, 523.25, 659.25]):
        start = int(k * 0.14 * rate)
        phase = rng.uniform(0, TAU)
        for i in range(n - start):
            t = i / rate
            attack = min(1, t / 0.35) ** 2
            env = attack * math.exp(-t * 1.5)
            s = math.sin(TAU * f * t + phase) + 0.18 * math.sin(TAU * f * 2.0 * t + phase) * math.exp(-t * 3)
            # A gentle shimmer: two voices a hair apart beat slowly.
            s += 0.5 * math.sin(TAU * (f + 0.7) * t)
            out[start + i] += s * env * 0.07
    # A soft breath of air that rises and falls under the bells.
    flt = Filter(rate)
    for i in range(n):
        t = i / rate
        env = math.sin(math.pi * min(1, t / 1.8)) ** 2 if t < 1.8 else 0.0
        out[i] += flt.run(rng.uniform(-1, 1), 1500, 6000) * env * 0.025
    # Fade the tail out fully.
    tail = int(rate * 0.6)
    for i in range(tail):
        out[n - tail + i] *= 1 - i / tail
    return out


def main():
    only = set(sys.argv[1:])  # e.g. `make_sounds.py chime` rebuilds one sound
    with tempfile.TemporaryDirectory() as tmp:
        for name, maker, rate, bitrate in (
            ("shuffle", make_shuffle, 44100, 96000),
            ("flip", make_flip, 44100, 96000),
            ("ambient", make_ambient, 22050, 48000),
            ("chime", make_chime, 44100, 96000),
        ):
            if only and name not in only:
                continue
            wav = os.path.join(tmp, name + ".wav")
            write_wav(wav, maker(), rate)
            to_m4a(wav, name, bitrate)


if __name__ == "__main__":
    main()
