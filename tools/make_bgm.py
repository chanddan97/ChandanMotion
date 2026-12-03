#!/usr/bin/env python3
"""Generate 5 rich, loopable stereo studio BGM tracks into app/assets/bgm/*.m4a."""
import math
import os
import struct
import subprocess
import wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BGM_DIR = os.path.join(ROOT, "app", "assets", "bgm")
os.makedirs(BGM_DIR, exist_ok=True)
TMP_WAV = "/data/user/0/ai.antigem/files/usr/tmp/cm_bgm_tmp.wav"

SR = 44100
DUR = 32.0
N = int(SR * DUR)

def write_track(fname, fn):
    buf = bytearray()
    for i in range(N):
        t = i / SR
        fade = 1.0
        if t < 1.0:
            fade = t
        elif t > DUR - 1.5:
            fade = max(0.0, (DUR - t) / 1.5)
        l, r = fn(t)
        sl = max(-32767, min(32767, int(l * fade * 26000)))
        sr = max(-32767, min(32767, int(r * fade * 26000)))
        buf.extend(struct.pack("<hh", sl, sr))
    with wave.open(TMP_WAV, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(buf)
    out = os.path.join(BGM_DIR, fname)
    subprocess.run(["ffmpeg", "-y", "-i", TMP_WAV, "-c:a", "aac", "-b:a", "192k", out],
                   check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    print("Generated:", fname, os.path.getsize(out))

def nasheed_ambient(t):
    ch = int(t // 4) % 4
    roots = [146.83, 174.61, 130.81, 164.81]
    f0 = roots[ch]
    pad = 0.22 * math.sin(2 * math.pi * f0 * t) + 0.14 * math.sin(2 * math.pi * (f0 * 1.5) * t)
    chime = 0.12 * math.sin(2 * math.pi * (f0 * 4.0) * t) * math.exp(-3.5 * (t % 2.0))
    pulse = 0.18 * math.sin(2 * math.pi * 73.42 * t) * math.exp(-7.0 * (t % 1.0))
    return pad + chime + pulse, pad * 0.95 + 0.12 * math.sin(2 * math.pi * (f0 * 3.0) * t) * math.exp(-3.5 * ((t + 1.0) % 2.0)) + pulse

def cinematic_epic(t):
    ch = int(t // 4) % 4
    roots = [65.41, 58.27, 51.91, 61.74]
    f0 = roots[ch]
    swell = 0.45 + 0.55 * math.sin(math.pi * (t % 4.0) / 4.0)
    sub = 0.28 * math.sin(2 * math.pi * f0 * t)
    strings = swell * (0.20 * math.sin(2 * math.pi * f0 * 2 * t) + 0.14 * math.sin(2 * math.pi * f0 * 3 * t))
    hit = 0.28 * math.sin(2 * math.pi * 50.0 * t) * math.exp(-3.0 * (t % 4.0))
    return sub + strings + hit, sub + strings * 1.05 + hit

def lofi_chill(t):
    ch = int(t // 2) % 4
    roots = [174.61, 164.81, 146.83, 130.81]
    f0 = roots[ch]
    chord = 0.18 * math.sin(2 * math.pi * f0 * t) + 0.11 * math.sin(2 * math.pi * f0 * 1.25 * t) + 0.10 * math.sin(2 * math.pi * f0 * 1.5 * t)
    kick = 0.24 * math.sin(2 * math.pi * 58.0 * t) * math.exp(-10.0 * (t % 1.0))
    wobble = 1.0 + 0.04 * math.sin(2 * math.pi * 0.7 * t)
    return (chord * wobble + kick), (chord + kick)

def tech_coder(t):
    step = int(t * 4) % 8
    notes = [220, 261.63, 329.63, 392, 329.63, 261.63, 293.66, 349.23]
    fn = notes[step]
    arp = 0.18 * math.sin(2 * math.pi * fn * t) * math.exp(-5.0 * ((t * 4) % 1.0))
    bass = 0.20 * math.sin(2 * math.pi * 55.0 * t) * math.exp(-6.0 * ((t * 2) % 1.0))
    return arp + bass, 0.18 * math.sin(2 * math.pi * (fn * 1.5) * t) * math.exp(-5.0 * (((t + 0.125) * 4) % 1.0)) + bass

def inspirational_piano(t):
    step = int(t * 2) % 8
    notes = [261.63, 329.63, 392.00, 523.25, 293.66, 349.23, 440.00, 587.33]
    fn = notes[step]
    pl = 0.24 * math.sin(2 * math.pi * fn * t) * math.exp(-2.8 * ((t * 2) % 1.0))
    pad = 0.15 * math.sin(2 * math.pi * 130.81 * t) + 0.10 * math.sin(2 * math.pi * 196.00 * t)
    return pl + pad, pl * 0.85 + pad * 1.05

if __name__ == "__main__":
    write_track("nasheed_ambient.m4a", nasheed_ambient)
    write_track("cinematic_epic.m4a", cinematic_epic)
    write_track("lofi_chill.m4a", lofi_chill)
    write_track("tech_coder.m4a", tech_coder)
    write_track("inspirational_piano.m4a", inspirational_piano)
