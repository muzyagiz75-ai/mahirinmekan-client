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


def reverb(x, wet=0.25, tail=0.5, seed=9):
    """sentetik oda yankısı: sönümlenen gürültü dürtüsüyle evrişim."""
    n = int(SR * tail)
    ir = np.random.RandomState(seed).uniform(-1, 1, n) * np.exp(-6 * np.arange(n) / n)
    ir = lowpass(ir, 4500)
    ir /= np.sqrt((ir ** 2).sum())
    size = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)
    dry = np.concatenate([x, np.zeros(n)])
    return dry * (1 - wet) + y * wet


def tone(f0, f1, d, k=4.0):
    x = t(d)
    ph = 2 * np.pi * (f0 * x + (f1 - f0) * x ** 2 / (2 * d))
    return np.sin(ph) * env(d, 0.004, k)


def whoosh(d, lo, hi, seed):
    x = t(d)
    fc = lo + (hi - lo) * np.sin(np.pi * x / d) ** 2
    n = noise(d, seed)
    return (lowpass(n, fc) - lowpass(n, fc * 0.35)) * np.sin(np.pi * x / d) ** 1.5 * 3


def thud(f, d, seed, grit=0.5):
    x = t(d)
    return tone(f, f * 0.45, d, 6) + lowpass(noise(d, seed), 1800 * np.exp(-x * 25) + 120) * np.exp(-x * 18) * grit * 2


def coin(v):
    r = 1 + 0.05 * v
    return reverb(mix([(0, bell(988 * r, 0.12)), (0.06, bell(1319 * r, 0.5)), (0.12, bell(2637 * r, 0.35) * 0.3)], 0.6), 0.18, 0.35)


def success(v):
    notes = (523, 659, 784, 1047, 1319)
    parts = [(i * 0.085, bell(f, 0.7, 4)) for i, f in enumerate(notes)]
    parts += [(0.34, bell(f, 1.0, 3) * 0.4) for f in (523, 659, 784)]
    return reverb(mix(parts, 1.4), 0.3, 0.8)


def crate(v):
    x = t(0.9)
    rise = np.sin(2 * np.pi * (300 * x + 500 * x ** 2)) * 0.3 * np.minimum(1, x / 0.6) * (x < 0.75)
    ticks = [(i * 0.085, bell(700 + i * 90, 0.07) * 0.6) for i in range(8)]
    end = [(0.72, bell(f, 1.0, 3.5)) for f in (1047, 1319, 1568, 2093)]
    return reverb(mix(ticks + [(0, rise), (0.45, whoosh(0.35, 400, 6000, 11))] + end, 1.8), 0.28, 0.9)


def thunder(v):
    d = 2.0
    x = t(d)
    crack = noise(d, 1 + v) * np.exp(-x * 20) + noise(d, 20 + v) * np.exp(-np.abs(x - 0.09) * 40) * 0.6
    rumble = lowpass(noise(d, 2 + v), 130) * 8 * np.exp(-x * 2.0) * (1 + 0.5 * np.sin(2 * np.pi * (6 + v) * x))
    zap = np.sign(np.sin(2 * np.pi * (1900 * x - 4400 * x ** 2))) * np.exp(-x * 18) * 0.3
    return reverb((crack + rumble + zap) * np.minimum(1, (d - x) / 0.2), 0.22, 1.0)


def flame(v):
    d = 1.2
    x = t(d)
    body = whoosh(d, 250, 3400 + 300 * v, 3 + v) + lowpass(noise(d, 8 + v), 220) * 3 * np.exp(-x * 3)
    crackle = noise(d, 4 + v) * (np.random.RandomState(5 + v).rand(len(x)) > 0.995) * 1.8 * np.exp(-x * 1.4)
    return reverb(body + crackle, 0.15, 0.5)


def boom(v):
    d = 1.4
    x = t(d)
    sub = np.sin(2 * np.pi * ((105 + 8 * v) * x - 32 * x ** 2)) * np.exp(-x * 3.5) * 1.3
    blast = lowpass(noise(d, 6 + v), 2800 * np.exp(-x * 5) + 90) * 2.4 * np.exp(-x * 3.2)
    debris = noise(d, 30 + v) * (np.random.RandomState(31 + v).rand(len(x)) > 0.997) * np.exp(-x * 2) * 0.8
    return reverb(np.tanh((sub + blast + debris) * 1.3) * np.minimum(1, (d - x) / 0.1), 0.2, 0.8)


def click(v):
    return mix([(0, bell(1500, 0.06, 7) * 0.6), (0, thud(380, 0.05, 40, 0.2) * 0.5)], 0.08)


def error(v):
    return reverb(mix([(0, tone(230, 200, 0.14, 2)), (0.15, tone(170, 140, 0.22, 2))], 0.4), 0.1, 0.25)


def slash(v):
    """alev kılıcı vuruşu: savurma + metal + yanık."""
    return reverb(mix([(0, whoosh(0.22, 700, 6500 + 500 * v, 50 + v)), (0.09, thud(150 + 15 * v, 0.22, 51 + v, 0.8)),
                       (0.09, bell(2300 + 180 * v, 0.18, 9) * 0.25)], 0.4), 0.15, 0.3)


def zap(v):
    d = 0.35
    x = t(d)
    buzz = np.sign(np.sin(2 * np.pi * ((900 + 200 * v) * x + 40 * np.sin(2 * np.pi * 47 * x)))) * 0.35
    spark = noise(d, 60 + v) * (np.sin(2 * np.pi * (31 + 7 * v) * x) > 0.3)
    return reverb((buzz + spark) * env(d, 0.002, 4), 0.15, 0.3)


def chop(v):
    return reverb(mix([(0, whoosh(0.16, 300, 2500, 70 + v)), (0.07, thud(105 + 12 * v, 0.3, 71 + v, 1.1)),
                       (0.07, bell(820 + 60 * v, 0.12, 10) * 0.2)], 0.45), 0.14, 0.3)


def mine(v):
    """3x3 kazma: taş yığını kırılması."""
    r = np.random.RandomState(80 + v)
    parts = [(0, thud(90 + 10 * v, 0.3, 81 + v, 1.0))]
    parts += [(r.uniform(0.01, 0.22), thud(r.uniform(180, 420), 0.08, 90 + i + v, 1.6) * r.uniform(0.25, 0.6)) for i in range(9)]
    return reverb(mix(parts, 0.45), 0.18, 0.35)


def shoot(v):
    return reverb(mix([(0, tone(240 + 20 * v, 130, 0.18, 7)), (0.01, whoosh(0.3, 900, 5000, 100 + v) * 0.7)], 0.36), 0.12, 0.25)


def sold(v):
    return reverb(mix([(0, thud(160, 0.1, 110, 0.7)), (0.08, bell(1760, 0.35)), (0.16, bell(2217, 0.4)),
                       (0.24, bell(2637, 0.55) * 0.8)], 0.85), 0.22, 0.45)


def perk(v):
    d = 0.9
    x = t(d)
    sweep = (tone(220, 880, d, 1.2) + 0.5 * tone(330, 1320, d, 1.2)) * np.minimum(1, x / 0.3)
    spark = mix([(0.45 + i * 0.05, bell(1568 + 262 * i, 0.3, 6) * 0.35) for i in range(5)], d)
    return reverb(sweep * 0.6 + spark, 0.35, 0.8)


def place(v):
    return reverb(mix([(0, thud(170 + 20 * v, 0.14, 120 + v, 0.9)), (0.06, thud(230 + 20 * v, 0.1, 121 + v, 0.6) * 0.6)], 0.22), 0.12, 0.25)


def sit(v):
    d = 0.3
    x = t(d)
    return reverb(lowpass(noise(d, 130), 900) * 2 * np.sin(np.pi * x / d) ** 2 + thud(95, d, 131, 0.3) * 0.5, 0.1, 0.2)


def render(fn, v):
    return fn(v)


# ad -> (üretici, çeşit sayısı)
SOUNDS = {'coin': (coin, 3), 'success': (success, 1), 'crate': (crate, 1), 'thunder': (thunder, 2), 'flame': (flame, 2),
          'boom': (boom, 3), 'click': (click, 1), 'error': (error, 1), 'slash': (slash, 3), 'zap': (zap, 3),
          'chop': (chop, 3), 'mine': (mine, 3), 'shoot': (shoot, 3), 'sold': (sold, 1), 'perk': (perk, 1),
          'place': (place, 2), 'sit': (sit, 1)}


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
