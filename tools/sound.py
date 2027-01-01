#!/usr/bin/env python3
"""Synthesises the worm's voice from scratch (oscillators and noise) and writes assets/sandmaw/sounds."""
import json
import os
import subprocess
import wave

import numpy as np

RATE = 44100
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/sandmaw')


def t(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def band(signal, low, high):
    spectrum = np.fft.rfft(signal)
    f = np.fft.rfftfreq(len(signal), 1 / RATE)
    gain = 1 / (1 + (low / np.maximum(f, 1e-3)) ** 4) / (1 + (f / high) ** 4)
    return np.fft.irfft(spectrum * gain, len(signal))


def noise(seconds, low, high, rng):
    x = band(rng.standard_normal(len(t(seconds))), low, high)
    return x / (np.abs(x).max() + 1e-9)


def voice(freq, rng, rough=0.3):
    """A throat: a buzzy tone following the freq curve, shaken by slow noise."""
    n = len(freq)
    wobble = band(rng.standard_normal(n), 3, 25)
    wobble /= np.abs(wobble).max() + 1e-9
    phase = np.cumsum(freq * (1 + rough * wobble)) / RATE
    saw = 2 * (phase % 1) - 1
    sub = np.sin(np.pi * phase)
    return 0.6 * saw + 0.6 * sub


def env(seconds, attack, release):
    x = t(seconds)
    return np.minimum(1, x / attack) * np.minimum(1, np.maximum(0, (seconds - x) / release))


def roar(rng, s=2.2):
    x = t(s)
    freq = 95 - 50 * (x / s) + 30 * np.exp(-((x - 0.35) / 0.25) ** 2) + rng.uniform(-6, 6)
    body = band(voice(freq, rng, 0.45), 35, 900) + 0.5 * noise(s, 200, 1600, rng)
    return np.tanh(2.2 * body) * env(s, 0.15, 0.9)


def growl(rng, s=1.8):
    x = t(s)
    freq = 48 + 8 * np.sin(2 * np.pi * 0.8 * x) + rng.uniform(-4, 4)
    body = band(voice(freq, rng, 0.35), 25, 420) + 0.25 * noise(s, 60, 500, rng)
    throb = 0.7 + 0.3 * np.sin(2 * np.pi * rng.uniform(9, 14) * x)
    return body * throb * env(s, 0.4, 0.7)


def hurt(rng, s=0.7):
    x = t(s)
    freq = 260 * np.exp(-2.2 * x) + 60 + rng.uniform(-15, 15)
    return np.tanh(1.8 * (band(voice(freq, rng, 0.3), 60, 2200) + 0.4 * noise(s, 500, 3000, rng))) * env(s, 0.02, 0.4)


def death(rng, s=3.6):
    x = t(s)
    freq = 120 * np.exp(-0.55 * x) + 14
    body = band(voice(freq, rng, 0.4), 25, 700) + 0.3 * noise(s, 80, 900, rng) * np.exp(-0.6 * x)
    return np.tanh(1.6 * body) * env(s, 0.1, 1.6)


def bite(rng, s=0.35):
    x = t(s)
    snap = noise(s, 900, 6000, rng) * np.exp(-28 * x)
    thud = np.sin(2 * np.pi * 85 * x) * np.exp(-14 * x)
    return (snap + thud + 0.4 * noise(s, 200, 900, rng) * np.exp(-9 * x)) * env(s, 0.003, 0.08)


def dive(rng, s=1.3):
    x = t(s)
    hiss = noise(s, 500, 4500, rng) * np.exp(-2.4 * x)
    low = noise(s, 30, 220, rng) * np.exp(-1.6 * x)
    return (0.7 * hiss + low) * env(s, 0.05, 0.4)


def slam(rng, s=1.5):
    x = t(s)
    boom = np.sin(2 * np.pi * np.cumsum(70 * np.exp(-2 * x) + 24) / RATE) * np.exp(-3 * x)
    debris = noise(s, 100, 1800, rng) * np.exp(-6 * x) + 0.3 * noise(s, 1500, 5000, rng) * np.exp(-3 * x)
    return (1.4 * boom + debris) * env(s, 0.005, 0.5)


def rumble(rng, s=1.3):
    x = t(s)
    grind = noise(s, 18, 130, rng)
    grit = noise(s, 300, 1500, rng) * (0.5 + 0.5 * np.sin(2 * np.pi * 7 * x)) ** 3
    return (grind + 0.18 * grit) * env(s, 0.35, 0.5)


def warn(rng, s=1.25):
    x = t(s)
    rise = x / s
    tone = np.sin(2 * np.pi * np.cumsum(34 + 90 * rise ** 2) / RATE)
    return (tone + noise(s, 25, 300, rng) + 0.5 * noise(s, 600, 3000, rng) * rise ** 2) * (0.25 + 0.75 * rise) \
        * env(s, 0.05, 0.08)


def gasp(rng, s=1.6):
    x = t(s)
    breaths = np.exp(-((x - 0.35) / 0.22) ** 2) + 0.75 * np.exp(-((x - 1.05) / 0.28) ** 2)
    freq = 70 - 25 * rise(x, s)
    return (noise(s, 150, 1200, rng) + 0.35 * band(voice(freq, rng, 0.2), 30, 400)) * breaths * env(s, 0.02, 0.2)


def rise(x, s):
    return x / s


SOUNDS = {
    'roar': (roar, 2, 'Sand worm roars'),
    'growl': (growl, 3, 'Sand worm growls'),
    'hurt': (hurt, 2, 'Sand worm screeches'),
    'death': (death, 1, 'Sand worm dies'),
    'bite': (bite, 2, 'Sand worm bites'),
    'dive': (dive, 2, 'Sand worm dives'),
    'slam': (slam, 2, 'Sand worm crashes down'),
    'rumble': (rumble, 3, 'Something moves under the sand'),
    'warn': (warn, 1, 'The sand heaves'),
    'gasp': (gasp, 1, 'Sand worm gasps'),
}


def save(path, signal):
    signal = signal / (np.abs(signal).max() + 1e-9) * 0.89
    wav = path[:-4] + '.wav'
    with wave.open(wav, 'wb') as f:
        f.setnchannels(1)          # mono, so the game can place it in the world
        f.setsampwidth(2)
        f.setframerate(RATE)
        f.writeframes((signal * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '3', path], check=True)
    os.remove(wav)


def main():
    os.makedirs(f'{ROOT}/sounds/worm', exist_ok=True)
    index = {}
    for number, (name, (make, variants, subtitle)) in enumerate(SOUNDS.items()):
        names = []
        for v in range(variants):
            save(f'{ROOT}/sounds/worm/{name}{v + 1}.ogg', make(np.random.default_rng(100 * number + v)))
            names.append({'name': f'sandmaw:worm/{name}{v + 1}'})
        index[f'worm.{name}'] = {'subtitle': f'subtitles.sandmaw.worm.{name}', 'sounds': names}
    with open(f'{ROOT}/sounds.json', 'w') as f:
        json.dump(index, f, indent=1)


if __name__ == '__main__':
    main()
