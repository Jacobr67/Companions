"""Companions: original, fully synthesized sounds (no recordings, no samples, no game sounds).
  hound-bark-1   a single short bark: falling pulse train through open-mouth resonances
  hound-bark-2   a softer double "ruff"
  hound-whine    a high nasal whine with a little wobble (the hound misses you)
  whistle        your two-note whistle (the whistle key)
Usage: python3 sound/gen_sounds.py <output folder>   (Python 3 + numpy)
"""
import numpy as np, wave, sys, os
SR = 44100
OUT = sys.argv[1] if len(sys.argv) > 1 else '.'
os.makedirs(OUT, exist_ok=True)
rng = np.random.default_rng(20261203)

def save(name, sig, peak=0.85, fade=True):
    sig = sig - sig.mean()
    n = len(sig)
    if fade:
        f = int(0.01 * SR)
        sig[:f] *= np.linspace(0, 1, f); sig[-f:] *= np.linspace(1, 0, f)
    sig = sig / np.max(np.abs(sig)) * peak
    pcm = (sig * 32767).astype('<i2')
    w = wave.open(os.path.join(OUT, name + '.wav'), 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes(pcm.tobytes()); w.close()
    print(f'{name}: {n / SR:.2f} s, peak {np.max(np.abs(pcm))}, ends at {pcm[0]}/{pcm[-1]}')

def env(n, a, r, shape=1.0):
    t = np.arange(n) / SR; d = n / SR
    return np.clip(np.minimum(1, t / a) * np.minimum(1, (d - t) / r), 0, 1) ** shape

def pulses(f0):
    ph = 2 * np.pi * np.cumsum(f0) / SR
    out = np.zeros(len(f0))
    for k in range(1, 40):
        out += (1.0 / k ** 1.1) * (k * f0 < SR * 0.45) * np.sin(k * ph)
    return out

def formants(x, peaks):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    H = np.zeros_like(f)
    for c, bw, g in peaks: H += g / (1 + ((f - c) / (bw / 2)) ** 2)
    return np.fft.irfft(X * H, len(x))

def bandnoise(n, lo, hi):
    X = np.fft.rfft(rng.standard_normal(n)); f = np.fft.rfftfreq(n, 1 / SR)
    X[(f < lo) | (f > hi)] = 0
    return np.fft.irfft(X, n)

def bark(dur, f_a, f_b, open_):
    n = int(dur * SR); t = np.arange(n) / SR
    f0 = f_a + (f_b - f_a) * (t / dur) ** 0.6
    src = pulses(f0) + 0.25 * bandnoise(n, 300, 6000)
    s = formants(src, [(520 + 250 * open_, 180, 1.0), (1250, 260, 0.75), (2600, 400, 0.3)])
    return s * env(n, 0.006, dur * 0.6, 1.6)

# ------------------------------------------------------------------ hound
save('hound-bark-1', np.concatenate([bark(0.20, 430, 290, 1.0), np.zeros(int(0.08 * SR))]))
b2 = np.zeros(int(0.62 * SR))
for s0, d, fa, fb in ((0.0, 0.15, 330, 250), (0.27, 0.17, 350, 240)):
    x = bark(d, fa, fb, 0.4); i = int(s0 * SR); b2[i:i + len(x)] += x
save('hound-bark-2', b2, peak=0.75)

n = int(0.95 * SR); t = np.arange(n) / SR
f0 = 820 + 260 * np.sin(np.pi * np.minimum(1, t / 0.8)) + 25 * np.sin(2 * np.pi * 7 * t)
whine = formants(pulses(f0) * 0.6 + 0.05 * bandnoise(n, 1000, 6000), [(1100, 300, 1.0), (2300, 500, 0.5)])
save('hound-whine', whine * env(n, 0.06, 0.35, 1.3), peak=0.6)

# ------------------------------------------------------------------ your whistle
n = int(0.75 * SR); t = np.arange(n) / SR
f = np.where(t < 0.3, 1750 + 700 * (t / 0.3) ** 0.7, 2050 + 650 * np.minimum(1, (t - 0.38) / 0.25).clip(0) ** 0.6)
ph = 2 * np.pi * np.cumsum(f) / SR
gate = np.where(t < 0.3, np.minimum(1, t / 0.03) * np.minimum(1, (0.3 - t) / 0.04), 0) \
     + np.where(t >= 0.38, np.minimum(1, (t - 0.38) / 0.03) * np.minimum(1, (0.75 - t) / 0.15), 0)
wh = (np.sin(ph) + 0.05 * np.sin(2 * ph)) * np.clip(gate, 0, 1) + 0.04 * bandnoise(n, 2000, 8000) * np.clip(gate, 0, 1)
save('whistle', wh, peak=0.6)
