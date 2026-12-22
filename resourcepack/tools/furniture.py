"""Yere konabilen mobilyaların 3D modelleri. Ön yüz -z (kuzey) tarafına bakar; 16 birim = 1 blok."""
import math
import numpy as np
from PIL import Image, ImageDraw
import models as M

MATS = ['fabric', 'fabric_dk', 'wood', 'wood_dk',
        'white', 'black', 'screen', 'leaf',
        'leaf_lt', 'pot', 'lamp', 'gold',
        'flower', 'soil', 'cushion', 'metal']
BASE = {'fabric': (176, 40, 52), 'fabric_dk': (128, 24, 40), 'wood': (146, 98, 58), 'wood_dk': (96, 60, 36),
        'white': (232, 232, 236), 'black': (34, 34, 40), 'screen': (54, 150, 220), 'leaf': (52, 130, 58),
        'leaf_lt': (96, 176, 74), 'pot': (176, 94, 60), 'lamp': (255, 224, 140), 'gold': (232, 186, 66),
        'flower': (236, 90, 150), 'soil': (78, 52, 36), 'cushion': (238, 196, 84), 'metal': (120, 126, 140)}


def atlas():
    T = M.T
    a = np.zeros((4 * T, 4 * T, 4), np.uint8)
    yy, xx = np.mgrid[0:T, 0:T].astype(np.float32)
    for i, m in enumerate(MATS):
        rng = np.random.RandomState(i + 31)
        k = 1.0 + (0.14 - 0.28 * (xx + yy) / (2 * (T - 1))) + rng.uniform(-1, 1, (T, T)) * 0.04
        if m.startswith('fabric') or m == 'cushion':
            k += np.where((xx + yy) % 2 == 0, 0.05, -0.04)           # kumaş dokusu
        if m.startswith('wood'):
            k += np.where(yy % 5 == 0, -0.16, 0)
        rgb = np.array(BASE[m], np.float32)[None, None, :] * k[..., None]
        if m == 'screen':                                            # basit manzara
            rgb[10:, :] = np.array((70, 160, 80), np.float32)
            rgb[2:6, 10:14] = np.array((255, 232, 120), np.float32)
        r, c = divmod(i, 4)
        a[r * T:(r + 1) * T, c * T:(c + 1) * T, :3] = np.clip(rgb, 0, 255)
        a[r * T:(r + 1) * T, c * T:(c + 1) * T, 3] = 255
    return Image.fromarray(a, 'RGBA')


def B(x0, y0, z0, x1, y1, z1, mat):
    return (x0, y0, z0, x1, y1, z1, mat)


def legs(x0, z0, x1, z1, h, w, mat):
    return [B(x, 0, z, x + w, h, z + w, mat) for x in (x0, x1 - w) for z in (z0, z1 - w)]


def koltuk():
    e = legs(0.5, 2, 15.5, 15, 2, 1.5, 'wood_dk')
    e += [B(0, 2, 1.5, 16, 5, 15.5, 'fabric_dk'),
          B(3, 5, 2, 8, 7.2, 12, 'fabric'), B(8, 5, 2, 13, 7.2, 12, 'fabric'),       # minderler
          B(0, 5, 1.5, 3, 10.5, 15.5, 'fabric_dk'), B(13, 5, 1.5, 16, 10.5, 15.5, 'fabric_dk'),  # kolçaklar
          B(-0.2, 10.5, 1.3, 3.2, 11.3, 15.6, 'fabric'), B(12.8, 10.5, 1.3, 16.2, 11.3, 15.6, 'fabric'),
          B(3, 5, 12, 13, 15, 15.5, 'fabric_dk'), B(3.3, 7.2, 10.8, 7.9, 13.6, 12, 'fabric'),
          B(8.1, 7.2, 10.8, 12.7, 13.6, 12, 'fabric'), B(3.6, 7.2, 9.4, 6.8, 10.4, 10.8, 'cushion')]
    return e


def sandalye():
    e = legs(3, 3, 13, 13, 6, 1.3, 'wood_dk')
    e += [B(2.5, 6, 2.5, 13.5, 7.2, 13.5, 'wood'), B(3.3, 7.2, 3.3, 12.7, 7.8, 11.8, 'fabric'),
          B(3, 7.2, 12, 4.3, 17, 13.3, 'wood_dk'), B(11.7, 7.2, 12, 13, 17, 13.3, 'wood_dk'),
          B(4.3, 14, 12.2, 11.7, 16.6, 13.1, 'wood'), B(4.3, 10.5, 12.2, 11.7, 12.2, 13.1, 'wood')]
    return e


def masa():
    e = legs(1, 1, 15, 15, 11, 1.6, 'wood_dk')
    e += [B(0, 11, 0, 16, 12.6, 16, 'wood'), B(2, 9.8, 2, 14, 11, 14, 'wood_dk'),
          B(4, 12.6, 4, 12, 12.9, 12, 'white'), B(6.8, 12.9, 6.8, 9.2, 15, 9.2, 'metal'),
          B(7.4, 15, 7.4, 8.6, 17, 8.6, 'leaf'), B(6.8, 16.6, 6.8, 9.2, 18.4, 9.2, 'flower')]
    return e


def lamba():
    return [B(4.5, 0, 4.5, 11.5, 1.2, 11.5, 'metal'), B(7.3, 1.2, 7.3, 8.7, 17, 8.7, 'gold'),
            B(4, 17, 4, 12, 18.4, 12, 'lamp'), B(4.8, 18.4, 4.8, 11.2, 22, 11.2, 'lamp'),
            B(5.6, 22, 5.6, 10.4, 23.4, 10.4, 'cushion'), B(3.7, 16.6, 3.7, 12.3, 17.2, 12.3, 'gold')]


def televizyon():
    return [B(0, 0, 5, 16, 5, 13, 'wood_dk'), B(1, 1, 4.7, 7.6, 4, 5, 'wood'), B(8.4, 1, 4.7, 15, 4, 5, 'wood'),
            B(3.6, 2.2, 4.4, 4.4, 2.8, 4.7, 'gold'), B(11.6, 2.2, 4.4, 12.4, 2.8, 4.7, 'gold'),
            B(6, 5, 8, 10, 6, 10, 'metal'), B(-1, 6, 8, 17, 17, 9.6, 'black'), B(-0.2, 6.8, 7.7, 16.2, 16.2, 8, 'screen')]


def saksi():
    return [B(5, 0, 5, 11, 1, 11, 'pot'), B(4.4, 1, 4.4, 11.6, 6, 11.6, 'pot'), B(3.8, 6, 3.8, 12.2, 7.4, 12.2, 'pot'),
            B(4.6, 7.4, 4.6, 11.4, 7.7, 11.4, 'soil'), B(7.4, 7.7, 7.4, 8.6, 13, 8.6, 'wood_dk'),
            B(3.5, 10, 5, 12.5, 15, 11, 'leaf'), B(5, 11, 3.5, 11, 16, 12.5, 'leaf'), B(5, 15, 5, 11, 18, 11, 'leaf_lt'),
            B(3.2, 12, 7, 3.8, 13.4, 8.4, 'flower'), B(9, 18, 7, 10.4, 18.8, 8.4, 'flower'),
            B(6, 13, 2.9, 7.4, 14.4, 3.5, 'flower')]


ITEMS = {'koltuk': koltuk(), 'sandalye': sandalye(), 'masa': masa(), 'lamba': lamba(),
         'televizyon': televizyon(), 'saksi': saksi()}


def _uv(mat, w, h):
    r, c = divmod(MATS.index(mat), 4)
    uw, vh = min(4.0, max(0.5, w * 0.5)), min(4.0, max(0.5, h * 0.5))
    u0, v0 = c * 4 + (4 - uw) / 2, r * 4 + (4 - vh) / 2
    if mat == 'screen' and w > 8:
        u0, v0, uw, vh = c * 4, r * 4, 4, 4
    return [round(u0, 3), round(v0, 3), round(u0 + uw, 3), round(v0 + vh, 3)]


def model_json(name):
    els = [{"from": [round(v, 3) for v in b[:3]], "to": [round(v, 3) for v in b[3:6]],
            "faces": {f[0]: {"uv": _uv(b[6], f[5], f[6]), "texture": "#d"} for f in M._faces(b)}}
           for b in ITEMS[name]]
    return {"textures": {"d": "mekan:item/deco", "particle": "mekan:item/deco"}, "elements": els,
            "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [0.6, 0.6, 0.6]},
                        "ground": {"translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
                        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
                        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]}}}


def render(name, size=256):
    tex = np.array(atlas())
    ss = size * 3
    img = Image.new('RGBA', (ss, ss), (0, 0, 0, 0))
    quads = []

    def view(p):
        p = M._rot((p[0] - 8, p[1] - 10, p[2] - 8), 1, 150)
        return M._rot(p, 0, 25)

    for b in ITEMS[name]:
        for f in M._faces(b):
            _, o, eu, ev, n, w, h = f
            nv = M._rot(M._rot(n, 1, 150), 0, 25)
            if nv[2] <= 0.01:
                continue
            light = 0.6 + 0.3 * nv[2] + 0.25 * max(0, nv[1])
            uv = _uv(b[6], w, h)
            nu, nvv = max(1, int(math.ceil(w))), max(1, int(math.ceil(h)))
            for i in range(nu):
                for j in range(nvv):
                    pts = [view(tuple(o[k] + eu[k] * (i + du) / nu + ev[k] * (j + dv) / nvv for k in range(3)))
                           for du, dv in ((0, 0), (1, 0), (1, 1), (0, 1))]
                    tu = (uv[0] + (uv[2] - uv[0]) * (i + 0.5) / nu) * 4
                    tv = (uv[1] + (uv[3] - uv[1]) * (j + 0.5) / nvv) * 4
                    col = tex[min(63, int(tv)), min(63, int(tu)), :3] * min(1.15, light)
                    quads.append((sum(p[2] for p in pts) / 4, pts, tuple(int(min(255, c)) for c in col)))
    d = ImageDraw.Draw(img)
    k = ss / 28.0
    for _, pts, col in sorted(quads, key=lambda q: q[0]):
        d.polygon([(ss / 2 + p[0] * k, ss / 2 - p[1] * k) for p in pts], fill=col + (255,))
    return img.resize((size, size), Image.LANCZOS)
