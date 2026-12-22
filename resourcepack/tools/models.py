"""Özel silah ve aletlerin 3D modelleri (kutu tabanlı), ortak animasyonlu doku ve önizleme çizici."""
import math
import numpy as np
from PIL import Image, ImageDraw

FR = 8          # animasyon karesi
T = 16          # doku karosu (px)

# ---------------- doku atlası (4x4 karo, 64x64) ----------------
MATS = ['crimson', 'crimson_dk', 'gold', 'leather',
        'wood', 'steel', 'steel_dk', 'teal',
        'teal_lt', 'yellow', 'bolt', 'rune',
        'gem_red', 'gem_blue', 'string', 'edge']
BASE = {'crimson': (196, 34, 56), 'crimson_dk': (112, 10, 38), 'gold': (240, 190, 62), 'leather': (92, 52, 36),
        'wood': (128, 82, 48), 'steel': (188, 198, 218), 'steel_dk': (98, 108, 132), 'teal': (34, 168, 178),
        'teal_lt': (140, 244, 236), 'yellow': (255, 222, 74), 'bolt': (130, 120, 255), 'rune': (255, 150, 40),
        'gem_red': (222, 34, 60), 'gem_blue': (44, 140, 232), 'string': (238, 238, 240), 'edge': (255, 224, 222)}


def _tile(name, ph):
    c = np.array(BASE[name], np.float32)
    yy, xx = np.mgrid[0:T, 0:T].astype(np.float32)
    rng = np.random.RandomState(MATS.index(name) + 7)
    noise = rng.uniform(-1, 1, (T, T))
    k = 1.0 + (0.20 - 0.40 * (xx + yy) / (2 * (T - 1)))          # sol üst açık, sağ alt koyu
    if name in ('leather',):
        k += np.where(((xx + yy) % 5) < 2, -0.22, 0.06)
    elif name == 'wood':
        k += np.where((xx % 5) == 0, -0.20, 0) + noise * 0.07
    elif name in ('crimson', 'crimson_dk', 'steel', 'steel_dk', 'teal', 'yellow'):
        k += noise * 0.05 + np.where((yy % 7) == 3, 0.07, 0)
    else:
        k += noise * 0.04
    rgb = c[None, None, :] * k[..., None]
    pulse = 0.5 + 0.5 * math.sin(2 * math.pi * ph)
    if name in ('rune', 'bolt'):
        rgb = rgb * (0.8 + 0.3 * pulse) + 255 * (0.45 * pulse) * np.exp(-(((xx - 7.5) ** 2 + (yy - 7.5) ** 2) / 40))[..., None]
    if name in ('gem_red', 'gem_blue'):
        d = np.sqrt((xx - 5) ** 2 + (yy - 5) ** 2)
        rgb = rgb + (255 - rgb) * np.clip(1 - d / (4 + 3 * pulse), 0, 1)[..., None]
    if name in ('crimson', 'steel', 'teal', 'teal_lt', 'yellow', 'gold', 'edge'):
        t = (xx + yy) / (2.0 * (T - 1))
        band = np.exp(-((t - (ph * 1.8 - 0.4)) / 0.09) ** 2) * 0.55     # gezen parlama
        rgb = rgb + (255 - rgb) * band[..., None]
    return np.clip(rgb, 0, 255).astype(np.uint8)


def atlas(ph):
    a = np.zeros((4 * T, 4 * T, 4), np.uint8)
    for i, m in enumerate(MATS):
        r, c = divmod(i, 4)
        a[r * T:(r + 1) * T, c * T:(c + 1) * T, :3] = _tile(m, ph)
        a[r * T:(r + 1) * T, c * T:(c + 1) * T, 3] = 255
    return Image.fromarray(a, 'RGBA')


def atlas_strip():
    s = Image.new('RGBA', (4 * T, 4 * T * FR))
    for i in range(FR):
        s.paste(atlas(i / FR), (0, i * 4 * T))
    return s


# ---------------- şekiller (dik duran; modelde -45 derece yatırılır) ----------------
def B(x0, y0, x1, y1, d, mat, z=8.0):
    """xy dikdörtgeni, z ekseninde d kalınlık."""
    return (min(x0, x1), y0, z - d / 2, max(x0, x1), y1, z + d / 2, mat)


def C(w, y0, y1, d, mat):
    return B(8 - w / 2, y0, 8 + w / 2, y1, d, mat)


def mirror(boxes):
    return [(16 - b[3], b[1], b[2], 16 - b[0], b[4], b[5], b[6]) for b in boxes]


def hilt(gem):
    return [C(2.8, -2.6, -0.4, 2.8, 'gold'), C(1.8, -3.0, -2.6, 1.8, 'gold'), C(1.2, -2.1, -0.9, 3.2, gem),
            C(1.5, -0.4, 4.2, 1.5, 'leather'), C(1.9, 0.5, 0.9, 1.9, 'gold'), C(1.9, 2.4, 2.8, 1.9, 'gold')]


def mekan_kilici():
    e = hilt('gem_red')
    e += [C(4.2, 4.2, 6.2, 2.4, 'gold'), C(1.8, 4.6, 5.8, 3.0, 'gem_red')]
    wing = [B(3.6, 4.5, 6.0, 5.8, 1.8, 'gold'), B(2.4, 5.2, 3.8, 6.6, 1.5, 'gold'),
            B(2.0, 6.4, 3.0, 8.0, 1.1, 'gold'), B(4.4, 6.0, 6.4, 7.4, 0.9, 'crimson_dk')]
    e += wing + mirror(wing)
    e += [C(3.2, 6.2, 15.2, 0.8, 'crimson'), C(1.0, 6.2, 14.6, 1.25, 'crimson_dk')]
    side = [B(5.95, 7.4, 6.4, 15.2, 0.45, 'edge')]
    e += side + mirror(side)
    e += [C(2.8, 15.2, 16.4, 0.7, 'crimson'), C(2.0, 16.4, 17.5, 0.65, 'crimson'),
          C(1.2, 17.5, 18.4, 0.55, 'edge'), C(0.5, 18.4, 19.0, 0.45, 'edge')]
    for y in (7.4, 9.8, 12.2):
        e += [C(0.6, y, y + 1.4, 1.45, 'rune'), C(1.4, y + 0.5, y + 0.9, 1.4, 'rune')]
    return e


def simsek_kilici():
    e = hilt('gem_blue')
    e += [C(3.6, 4.2, 5.8, 2.2, 'gold'), C(1.4, 4.5, 5.5, 2.7, 'gem_blue')]
    wing = [B(3.8, 4.6, 6.2, 5.6, 1.6, 'yellow'), B(2.6, 3.8, 4.0, 5.0, 1.4, 'yellow'), B(1.8, 3.0, 2.8, 4.2, 1.1, 'gold'),
            B(4.2, 5.6, 5.4, 6.8, 1.0, 'gold')]
    e += wing + mirror(wing)
    e += [C(2.8, 5.8, 15.6, 0.8, 'yellow'), C(2.2, 15.6, 17.0, 0.7, 'yellow'), C(1.4, 17.0, 18.1, 0.6, 'edge'),
          C(0.6, 18.1, 19.0, 0.5, 'edge')]
    zig = [(8.1, 6.4), (7.3, 8.0), (8.1, 9.2), (7.2, 10.8), (8.0, 12.0), (7.3, 13.6), (8.0, 14.8)]
    for x, y in zig:
        e.append(B(x, y, x + 0.8, y + 1.8, 1.2, 'bolt'))
    for x, y in ((5.3, 9.0), (10.2, 12.4), (5.4, 14.6), (10.4, 7.6)):     # kıvılcımlar
        e.append(B(x, y, x + 0.6, y + 0.6, 0.6, 'bolt'))
    return e


def haft(top):
    e = [C(1.6, -2.4, top, 1.6, 'wood'), C(2.6, -3.0, -1.6, 2.6, 'gold'), C(1.0, -2.8, -1.8, 3.0, 'gem_red')]
    for y in (0.0, 1.4, 2.8):
        e.append(C(2.0, y, y + 0.9, 2.0, 'leather'))
    return e


def mekan_baltasi():
    e = haft(18.4)
    e += [C(2.6, 10.6, 11.6, 2.6, 'gold'), C(2.6, 16.4, 17.4, 2.6, 'gold'), C(1.2, 18.4, 19.0, 1.2, 'gold')]
    e += [B(5.4, 11.4, 7.3, 16.6, 1.8, 'steel_dk'), B(3.6, 10.2, 5.4, 17.6, 1.3, 'steel'),
          B(2.2, 9.0, 3.6, 18.4, 0.95, 'steel'), B(1.2, 8.2, 2.2, 11.4, 0.6, 'edge'), B(1.2, 16.4, 2.2, 19.0, 0.6, 'edge'),
          B(0.8, 10.6, 2.2, 17.0, 0.5, 'edge'), B(3.6, 17.6, 4.6, 18.2, 0.8, 'steel_dk')]
    e += [B(8.7, 12.4, 10.4, 15.6, 1.4, 'crimson_dk'), B(10.4, 13.2, 11.8, 14.8, 1.0, 'crimson'),
          B(11.8, 13.7, 12.8, 14.3, 0.7, 'edge')]
    e += [B(4.2, 12.6, 6.0, 15.4, 2.1, 'gem_red'), B(4.7, 12.0, 5.5, 16.0, 2.0, 'gold')]
    return e


def kazma3():
    e = haft(15.2)
    e += [B(6.0, 12.8, 10.0, 17.2, 2.2, 'gold'), C(1.4, 17.2, 18.4, 1.4, 'gold')]
    arm = [B(3.2, 13.9, 6.0, 16.4, 1.6, 'teal'), B(3.2, 16.4, 6.0, 16.9, 1.2, 'teal_lt'),
           B(1.0, 12.6, 3.2, 15.4, 1.4, 'teal'), B(1.0, 15.4, 3.2, 15.9, 1.0, 'teal_lt'),
           B(-0.6, 10.9, 1.0, 13.8, 1.0, 'teal'), B(-0.6, 13.8, 1.0, 14.3, 0.7, 'teal_lt'),
           B(-1.4, 9.4, -0.2, 11.4, 0.6, 'teal_lt')]
    e += arm + mirror(arm)
    for x in (6.55, 7.65, 8.75):
        for y in (13.55, 14.65, 15.75):
            e.append(B(x, y, x + 0.7, y + 0.7, 2.7, 'gem_blue'))
    return e


def kurek3():
    e = haft(9.6)
    e += [C(2.8, 8.8, 10.4, 2.4, 'gold')]
    e += [C(7.0, 10.4, 16.0, 1.1, 'teal'), C(5.6, 16.0, 17.6, 1.0, 'teal'), C(3.6, 17.6, 18.6, 0.8, 'teal'),
          C(1.6, 18.6, 19.0, 0.6, 'teal_lt'), C(1.0, 10.4, 17.4, 1.6, 'teal_lt')]
    rim = [B(4.0, 10.4, 4.7, 16.2, 1.5, 'teal_lt'), B(4.7, 16.0, 5.5, 17.4, 1.3, 'teal_lt'),
           B(5.5, 17.4, 6.6, 18.4, 1.1, 'teal_lt')]
    e += rim + mirror(rim)
    for x in (5.4, 7.6, 9.8):
        for y in (11.3, 13.1, 14.9):
            e.append(B(x, y, x + 0.8, y + 0.8, 1.9, 'gem_blue' if x == 7.6 and y == 13.1 else 'gold'))
    return e


def bow(pull):
    """pull: None = gergin değil, 0..1 = çekiliyor. Yay gövdesi -x'e bombeli, kiriş +x tarafında."""
    e = [B(3.8, 5.8, 5.6, 10.2, 1.9, 'leather'), B(3.5, 6.2, 5.9, 6.8, 2.2, 'gold'), B(3.5, 9.2, 5.9, 9.8, 2.2, 'gold'),
         B(3.4, 7.2, 4.4, 8.8, 2.5, 'gem_blue')]
    upper = [B(4.0, 10.2, 5.6, 12.4, 1.5, 'wood'), B(4.6, 12.4, 6.2, 14.4, 1.4, 'wood'),
             B(5.6, 14.4, 7.2, 15.9, 1.3, 'crimson'), B(6.8, 15.9, 8.6, 17.2, 1.2, 'crimson'),
             B(8.2, 17.2, 10.0, 18.2, 1.2, 'gold'), B(9.4, 18.2, 10.6, 19.0, 0.9, 'gold')]
    lower = [(b[0], 16 - b[4], b[2], b[3], 16 - b[1], b[5], b[6]) for b in upper]
    e += upper + lower
    top, bot = 18.2, -2.2
    if pull is None:
        e.append(B(9.9, bot, 10.15, top, 0.25, 'string'))
        return e
    nock = 10.0 + 4.6 * pull
    n = 12
    for i in range(n):                       # iki düz kiriş parçası, küçük basamaklarla
        a, b = i / n, (i + 1) / n
        for end in (top, bot):
            ya, yb = end + (8 - end) * a, end + (8 - end) * b
            xa, xb = 10.0 + (nock - 10.0) * a, 10.0 + (nock - 10.0) * b
            e.append(B(xa - 0.12, min(ya, yb), xb + 0.12, max(ya, yb), 0.22, 'string'))
    tip = nock - 13.0
    e += [B(tip + 1.4, 7.75, nock + 0.3, 8.25, 0.5, 'wood'), B(tip + 0.6, 7.2, tip + 1.6, 8.8, 0.6, 'steel'),
          B(tip - 0.2, 7.6, tip + 0.6, 8.4, 0.5, 'edge'), B(tip + 1.6, 6.8, tip + 2.2, 9.2, 0.45, 'steel'),
          B(nock - 2.0, 8.25, nock - 0.2, 9.0, 0.3, 'crimson'), B(nock - 2.0, 7.0, nock - 0.2, 7.75, 0.3, 'crimson')]
    return e


ITEMS = {'mekan_kilici': (mekan_kilici(), 'minecraft:item/handheld'),
         'simsek_kilici': (simsek_kilici(), 'minecraft:item/handheld'),
         'mekan_baltasi': (mekan_baltasi(), 'minecraft:item/handheld'),
         'kazma3': (kazma3(), 'minecraft:item/handheld'),
         'kurek3': (kurek3(), 'minecraft:item/handheld'),
         'mekan_yayi': (bow(None), 'minecraft:item/bow'),
         'mekan_yayi_pulling_0': (bow(0.3), 'minecraft:item/bow'),
         'mekan_yayi_pulling_1': (bow(0.65), 'minecraft:item/bow'),
         'mekan_yayi_pulling_2': (bow(1.0), 'minecraft:item/bow')}
GUI_ROT = (12, -22, 0)


def _faces(b):
    x0, y0, z0, x1, y1, z1 = b[:6]
    # yüz: (ad, başlangıç köşesi, u kenarı, v kenarı, normal, u boyu, v boyu)
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return [('south', (x0, y1, z1), (dx, 0, 0), (0, -dy, 0), (0, 0, 1), dx, dy),
            ('north', (x1, y1, z0), (-dx, 0, 0), (0, -dy, 0), (0, 0, -1), dx, dy),
            ('east', (x1, y1, z1), (0, 0, -dz), (0, -dy, 0), (1, 0, 0), dz, dy),
            ('west', (x0, y1, z0), (0, 0, dz), (0, -dy, 0), (-1, 0, 0), dz, dy),
            ('up', (x0, y1, z0), (dx, 0, 0), (0, 0, dz), (0, 1, 0), dx, dz),
            ('down', (x0, y0, z1), (dx, 0, 0), (0, 0, -dz), (0, -1, 0), dx, dz)]


def _uv(mat, w, h):
    r, c = divmod(MATS.index(mat), 4)
    uw, vh = min(4.0, max(0.5, w * 0.5)), min(4.0, max(0.5, h * 0.5))
    u0, v0 = c * 4 + (4 - uw) / 2, r * 4 + (4 - vh) / 2
    return [round(u0, 3), round(v0, 3), round(u0 + uw, 3), round(v0 + vh, 3)]


def _view(p, view):
    p = (p[0] - 8, p[1] - 8, p[2] - 8)
    p = _rot(p, 2, -45)
    for ax in (2, 1, 0):
        p = _rot(p, ax, view[ax])
    return p


def gui_fit(name, view=GUI_ROT):
    """Envanter yuvasına sığacak ölçek ve ortalama kaydırması (taşan kısım oyunda kırpılır)."""
    pts = [_view((x, y, z), view) for b in ITEMS[name][0]
           for x in (b[0], b[3]) for y in (b[1], b[4]) for z in (b[2], b[5])]
    lo = [min(p[i] for p in pts) for i in range(2)]
    hi = [max(p[i] for p in pts) for i in range(2)]
    sc = min(1.0, 15.6 / max(hi[0] - lo[0], hi[1] - lo[1]))
    return round(sc, 3), [round(-(lo[0] + hi[0]) / 2 * sc, 3), round(-(lo[1] + hi[1]) / 2 * sc, 3), 0]


def model_json(name):
    boxes, parent = ITEMS[name]
    els = []
    for b in boxes:
        els.append({"from": [round(v, 3) for v in b[:3]], "to": [round(v, 3) for v in b[3:6]],
                    "rotation": {"angle": -45, "axis": "z", "origin": [8, 8, 8]},
                    "faces": {f[0]: {"uv": _uv(b[6], f[5], f[6]), "texture": "#a"} for f in _faces(b)}})
    m = {"parent": parent, "textures": {"a": "mekan:item/atlas", "particle": "mekan:item/atlas"}, "elements": els}
    sc, tr = gui_fit(name)
    m["display"] = {"gui": {"rotation": list(GUI_ROT), "translation": tr, "scale": [sc, sc, sc]}}
    return m


def _rot(v, ax, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = v
    if ax == 0:
        return (x, c * y - s * z, s * y + c * z)
    if ax == 1:
        return (c * x + s * z, y, -s * x + c * z)
    return (c * x - s * y, s * x + c * y, z)


def render(name, size=256, ph=0.25, view=GUI_ROT):
    """Modelin yaklaşık görüntüsü (önizleme ve pack.png için)."""
    tex = np.array(atlas(ph))
    boxes = ITEMS[name][0]
    ss = size * 3
    img = Image.new('RGBA', (ss, ss), (0, 0, 0, 0))
    quads = []

    sc, off = gui_fit(name, view)

    def tr(p):
        v = _view(p, view)
        return (v[0] * sc + off[0], v[1] * sc + off[1], v[2])

    for b in boxes:
        for f in _faces(b):
            _, o, eu, ev, n, w, h = f
            nv = _view((n[0] + 8, n[1] + 8, n[2] + 8), view)
            if nv[2] <= 0.01:
                continue
            light = 0.62 + 0.38 * nv[2] + 0.18 * max(0, nv[1])
            uv = _uv(b[6], w, h)
            nu, nvv = max(1, int(math.ceil(w * 1.5))), max(1, int(math.ceil(h * 1.5)))
            for i in range(nu):
                for j in range(nvv):
                    pts = []
                    for du, dv in ((0, 0), (1, 0), (1, 1), (0, 1)):
                        s, t = (i + du) / nu, (j + dv) / nvv
                        pts.append(tr(tuple(o[k] + eu[k] * s + ev[k] * t for k in range(3))))
                    tu = (uv[0] + (uv[2] - uv[0]) * (i + 0.5) / nu) * 4
                    tv = (uv[1] + (uv[3] - uv[1]) * (j + 0.5) / nvv) * 4
                    col = tex[min(63, int(tv)), min(63, int(tu)), :3] * min(1.15, light)
                    quads.append((sum(p[2] for p in pts) / 4, pts, tuple(int(min(255, c)) for c in col)))
    d = ImageDraw.Draw(img)
    k = ss / 16.2
    for _, pts, col in sorted(quads, key=lambda q: q[0]):
        d.polygon([(ss / 2 + p[0] * k, ss / 2 - p[1] * k) for p in pts], fill=col + (255,))
    return img.resize((size, size), Image.LANCZOS)
