"""Özel sesler: tamamı burada sentezlenir (telif yok), ffmpeg ile mono OGG'ye çevrilir."""
import io, os, subprocess, tempfile, wave
import numpy as np

SR = 44100


def t(d):
    return np.arange(int(SR * d)) / SR


def env(d, a=0.005, k=4.0):
    x = t(d)
    return np.minimum(1, x / a) * np.exp(-k * x / d) * np.minimum(1, (d - x) / 0.02)


def lowpass(x, fc):
    """basit tek kutuplu alçak geçiren; fc sabit ya da dizi."""
    al = 1 - np.exp(-2 * np.pi * np.broadcast_to(fc, x.shape) / SR)
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += al[i] * (x[i] - acc)
        y[i] = acc
    return y


def bell(f, d, k=5.0):
    x = t(d)
    return (np.sin(2 * np.pi * f * x) + 0.45 * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-6 * x)
            + 0.25 * np.sin(2 * np.pi * f * 2 * x)) * env(d, 0.003, k)


def mix(parts, d):
    out = np.zeros(int(SR * d))
    for start, sig in parts:
        i = int(SR * start)
        n = min(len(sig), len(out) - i)
        out[i:i + n] += sig[:n]
    return out


def noise(d, seed):
    return np.random.RandomState(seed).uniform(-1, 1, int(SR * d))


def coin():
    return mix([(0, bell(988, 0.12)), (0.07, bell(1319, 0.45))], 0.55)


def success():
    return mix([(i * 0.09, bell(f, 0.5)) for i, f in enumerate((523, 659, 784, 1047))], 0.85)


def crate():
    x = t(0.9)
    rise = np.sin(2 * np.pi * (300 * x + 500 * x ** 2)) * 0.35 * np.minimum(1, x / 0.6) * (x < 0.75)
    ticks = [(i * 0.085, bell(700 + i * 90, 0.06) * 0.6) for i in range(8)]
    return mix(ticks + [(0, rise), (0.72, bell(1568, 0.8, 4)), (0.72, bell(2093, 0.8, 4) * 0.7)], 1.6)


def thunder():
    d = 1.8
    x = t(d)
    crack = noise(d, 1) * np.exp(-x * 22)
    rumble = lowpass(noise(d, 2), 140) * 7 * np.exp(-x * 2.2) * (1 + 0.5 * np.sin(2 * np.pi * 7 * x))
    zap = np.sign(np.sin(2 * np.pi * (1800 * x - 4200 * x ** 2))) * np.exp(-x * 18) * 0.35
    return (crack + rumble + zap) * np.minimum(1, (d - x) / 0.2)


def flame():
    d = 1.1
    x = t(d)
    sweep = 300 + 3200 * np.sin(np.pi * np.minimum(1, x / d)) ** 2
    body = lowpass(noise(d, 3), sweep) * 2.5 * np.sin(np.pi * x / d) ** 0.7
    crackle = noise(d, 4) * (np.random.RandomState(5).rand(len(x)) > 0.996) * 1.5 * np.exp(-x * 1.5)
    return body + crackle


def boom():
    d = 1.2
    x = t(d)
    sub = np.sin(2 * np.pi * (110 * x - 38 * x ** 2)) * np.exp(-x * 4)
    blast = lowpass(noise(d, 6), 2500 * np.exp(-x * 5) + 90) * 2.2 * np.exp(-x * 3.5)
    return (sub + blast) * np.minimum(1, (d - x) / 0.1)


def click():
    return bell(1400, 0.07, 6) * 0.6


def error():
    x = t(0.25)
    s = np.sign(np.sin(2 * np.pi * 160 * x)) * 0.5
    return lowpass(s, 1200) * env(0.25, 0.005, 1.5) * ((x % 0.125) < 0.1)


SOUNDS = {'coin': coin, 'success': success, 'crate': crate, 'thunder': thunder, 'flame': flame,
          'boom': boom, 'click': click, 'error': error}


def ogg(sig):
    sig = sig / max(1e-9, np.abs(sig).max()) * 0.89
    with tempfile.TemporaryDirectory() as td:
        wav, out = os.path.join(td, 'a.wav'), os.path.join(td, 'a.ogg')
        with wave.open(wav, 'wb') as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes((sig * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-i', wav, '-c:a', 'libvorbis', '-q:a', '5',
                        '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', out], check=True)
        return open(out, 'rb').read()
