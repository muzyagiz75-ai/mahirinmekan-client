#!/usr/bin/env python3
"""Mahir'in Mekan kaynak paketini üretir: 64x64 animasyonlu texture + model + item tanımları + zip + sha1.
Kullanım: python3 resourcepack/tools/gen_pack.py   (repo kökünden). PREVIEW=1 ile preview.png da yazar."""
import hashlib, io, json, math, os, zipfile
import sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import icons as ic
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT_ZIP = os.path.join(ROOT, 'MahirinMekanPack.zip')
ICON_FILE = os.path.join(ROOT, '..', 'plugin', 'src', 'main', 'resources', 'icons.txt')
SHA_FILE = os.path.join(ROOT, '..', 'plugin', 'src', 'main', 'resources', 'pack.sha1')
CMD = 7351
K = 2                 # birim -> piksel
W = 512 * K           # çalışma tuvali (birim: +-256)
C0 = W // 2
FR = 8                # animasyon kare sayısı

def canvas():
    return Image.new('RGBA', (W, W), (0, 0, 0, 0))

def xy(x, y):
    return (C0 + x * K, C0 - y * K)

def hexc(c):
    return np.array(c[:3], dtype=np.float32)

def _paste(im, mask, x0, y0, x1, y1, col):
    layer = np.zeros((y1 - y0, x1 - x0, 4), dtype=np.uint8)
    layer[..., :3] = np.clip(col, 0, 255).astype(np.uint8)
    layer[..., 3] = np.array(mask.crop((x0, y0, x1, y1)))
    im.alpha_composite(Image.fromarray(layer, 'RGBA'), (x0, y0))

def _bbox(pts, pad=2):
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    return (max(0, int(min(xs)) - pad), max(0, int(min(ys)) - pad), min(W, int(max(xs)) + pad), min(W, int(max(ys)) + pad))

def gpoly(im, pts, c0, c1, ang=0.0):
    """çokgen, ang yönünde c0->c1 gradyanı (0: soldan sağa, 90: aşağıdan yukarı)."""
    P = [xy(*p) for p in pts]
    m = Image.new('L', im.size, 0); ImageDraw.Draw(m).polygon(P, fill=255)
    x0, y0, x1, y1 = _bbox(P)
    if x1 <= x0 or y1 <= y0:
        return
    yy, xx = np.mgrid[y0:y1, x0:x1].astype(np.float32)
    a = math.radians(ang); dx, dy = math.cos(a), -math.sin(a)
    proj = (xx - (x0 + x1) / 2) * dx + (yy - (y0 + y1) / 2) * dy
    half = max(1.0, (abs(x1 - x0) * abs(dx) + abs(y1 - y0) * abs(dy)) / 2)
    t = np.clip(proj / half * 0.5 + 0.5, 0, 1)[..., None]
    col = hexc(c0) * (1 - t) + hexc(c1) * t
    _paste(im, m, x0, y0, x1, y1, col)

def grect(im, x0, y0, x1, y1, c0, c1, ang=0.0):
    gpoly(im, [(x0, y0), (x1, y0), (x1, y1), (x0, y1)], c0, c1, ang)

def gell(im, cx, cy, rx, ry, c0, c1, hl=(-0.35, 0.35)):
    """radyal gradyanlı elips; c0 parlak merkez (hl ofseti), c1 kenar."""
    P = xy(cx, cy)
    m = Image.new('L', im.size, 0)
    ImageDraw.Draw(m).ellipse([P[0] - rx * K, P[1] - ry * K, P[0] + rx * K, P[1] + ry * K], fill=255)
    x0, y0, x1, y1 = _bbox([(P[0] - rx * K, P[1] - ry * K), (P[0] + rx * K, P[1] + ry * K)])
    yy, xx = np.mgrid[y0:y1, x0:x1].astype(np.float32)
    hx, hy = P[0] + hl[0] * rx * K, P[1] - hl[1] * ry * K
    d = np.sqrt(((xx - hx) / (rx * K)) ** 2 + ((yy - hy) / (ry * K)) ** 2)
    t = np.clip(d / 1.25, 0, 1)[..., None]
    col = hexc(c0) * (1 - t) + hexc(c1) * t
    _paste(im, m, x0, y0, x1, y1, col)

def line(im, pts, col, w):
    ImageDraw.Draw(im).line([xy(*p) for p in pts], fill=col, width=int(w * K))

def glow(im, layer_fn, radius=10, strength=1.0):
    g = canvas(); layer_fn(g)
    b = g.filter(ImageFilter.GaussianBlur(radius * K))
    if strength != 1.0:
        a = np.array(b).astype(np.float32); a[..., 3] *= strength
        b = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
    im.alpha_composite(b)
    im.alpha_composite(g)

def finish(img, rot=-45, sc=1.0, outline=(22, 12, 28), shine_ph=None):
    if sc != 1.0:
        n = int(W * sc)
        small = img.resize((n, n), Image.LANCZOS)
        img = canvas(); img.alpha_composite(small, ((W - n) // 2, (W - n) // 2))
    if rot:
        img = img.rotate(rot, resample=Image.BICUBIC, center=(C0, C0))
    q = W // 4
    img = img.crop((q, q, W - q, W - q))
    a = img.split()[3]
    grow = a.filter(ImageFilter.MaxFilter(13))
    base = Image.new('RGBA', img.size, outline + (0,)); base.putalpha(grow)
    base.alpha_composite(img)
    out = base.resize((64, 64), Image.LANCZOS)
    if shine_ph is not None:
        arr = np.array(out).astype(np.float32)
        yy, xx = np.mgrid[0:64, 0:64].astype(np.float32)
        t = (xx + (63 - yy)) / 126.0           # sol-alt -> sag-ust
        c = -0.25 + shine_ph * 1.5
        band = np.exp(-((t - c) / 0.055) ** 2)[..., None] * 0.55
        solid = (arr[..., 3:4] > 200).astype(np.float32)
        dark = (arr[..., :3].sum(axis=2, keepdims=True) > 150).astype(np.float32)   # kenar çizgisini parlatma
        arr[..., :3] = arr[..., :3] + (255 - arr[..., :3]) * band * solid * dark
        out = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), 'RGBA')
    return out

def pulse(ph, lo=0.55):
    return lo + (1 - lo) * (0.5 + 0.5 * math.sin(2 * math.pi * ph))

def col(c, k):
    return tuple(int(min(255, v * k)) for v in c[:3]) + (255,)

# ---- ortak parçalar ----
def grip(im, y0, y1, hw=9):
    grect(im, -hw, y0, hw, y1, (60, 32, 24), (140, 84, 52), 0)
    n = int((y1 - y0) / 16)
    for k in range(n):
        yy = y0 + 6 + k * 16
        gpoly(im, [(-hw, yy), (hw, yy + 8), (hw, yy + 13), (-hw, yy + 5)], (40, 20, 16), (88, 50, 34), 90)

def pommel(im, y, c0, c1, r=16):
    gell(im, 0, y, r, r, c0, c1)
    gell(im, -r * .3, y + r * .3, max(3, r // 4), max(3, r // 4), (255, 255, 255), (255, 255, 255))

def gem(im, cx, cy, r, bright, dark):
    gell(im, cx, cy, r, r, bright, dark)
    gell(im, cx - r * .35, cy + r * .35, max(3, r // 3), max(3, r // 3), (255, 255, 255), (255, 255, 255))

def blade(im, y0, y1, hw, light, mid, dark, tip=60):
    gpoly(im, [(-hw, y0), (0, y0), (0, y1 + tip), (-hw, y1)], light, mid, 0)
    gpoly(im, [(0, y0), (hw, y0), (hw, y1), (0, y1 + tip)], mid, dark, 0)
    # kenar parlaması ve fuller oluğu
    line(im, [(-hw + 3, y0 + 4), (-hw + 3, y1 - 2), (-2, y1 + tip - 10)], col(light, 1.15), 3)
    gpoly(im, [(-2.5, y0 + 10), (2.5, y0 + 10), (2.5, y1 + tip - 28), (-2.5, y1 + tip - 28)], col(dark, .8)[:3], col(dark, .6)[:3], 90)
    gpoly(im, [(hw * .45, y0 + 4), (hw, y0 + 4), (hw, y1 - 2), (hw * .45, y1 - 14)], col(dark, .8)[:3], col(dark, .7)[:3], 90)
    # uç parlaması
    gpoly(im, [(-4, y1 + tip - 30), (0, y1 + tip - 4), (4, y1 + tip - 30)], (255, 255, 255), (255, 240, 230), 90)

def sword_mekan(ph):
    im = canvas()
    grip(im, -150, -70)
    pommel(im, -160, (255, 130, 100), (140, 20, 36), 17)
    gpoly(im, [(-66, -46), (-22, -76), (22, -76), (66, -46), (46, -30), (0, -50), (-46, -30)], (255, 232, 130), (176, 120, 30), 90)
    gpoly(im, [(-66, -46), (-22, -76), (0, -76), (0, -50), (-46, -30)], (255, 245, 170), (220, 160, 50), 90)
    line(im, [(-60, -46), (-20, -71), (20, -71), (60, -46)], (255, 250, 200, 255), 3)
    gem(im, 0, -58, 11, (255, 130, 90), (150, 14, 30))
    blade(im, -42, 132, 27, (255, 150, 140), (206, 40, 58), (104, 8, 36), 62)
    k = pulse(ph)
    def runes(g):
        for y in (-6, 42, 90):
            gpoly(g, [(-7, y), (0, y + 20), (7, y), (0, y + 7)], (255, int(150 + 80 * k), int(40 + 40 * k)), (255, 220, 120), 90)
    glow(im, runes, 8, 0.9 * k + 0.2)
    return finish(im, sc=0.78, shine_ph=ph)

def sword_simsek(ph):
    im = canvas()
    grip(im, -148, -68, 8)
    pommel(im, -156, (255, 244, 150), (214, 150, 20), 14)
    gpoly(im, [(-54, -56), (54, -56), (38, -36), (-38, -36)], (255, 240, 130), (214, 150, 24), 90)
    gpoly(im, [(-54, -56), (0, -56), (0, -36), (-38, -36)], (255, 252, 190), (240, 190, 60), 90)
    blade(im, -32, 128, 23, (255, 255, 215), (255, 226, 70), (214, 150, 24), 58)
    k = pulse(ph, 0.35)
    bolt = [(7, 112), (-12, 42), (3, 46), (-11, -12), (14, 54), (0, 50), (13, 112)]
    inner = [(4, 104), (-8, 44), (3, 48), (-6, 4), (9, 50), (-1, 47), (8, 104)]
    def lightning(g):
        gpoly(g, bolt, (int(70 + 60 * k), int(60 + 40 * k), 255), (110, 90, 255), 90)
    glow(im, lightning, 9, 0.5 + 0.7 * k)
    gpoly(im, inner, (215, 225, 255), (140, 170, 255), 90)
    # kıvılcımlar
    for j, (sx, sy) in enumerate(((-30, 70), (32, 20), (-26, -6), (30, 96))):
        r = 3 + 3 * pulse((ph + j * 0.25) % 1.0, 0.0)
        gell(im, sx, sy, r, r, (255, 255, 255), (150, 170, 255))
    return finish(im, sc=0.78, shine_ph=ph)

def axe_mekan(ph):
    im = canvas()
    grect(im, -8, -150, 8, 124, (62, 34, 22), (146, 90, 56), 0)
    for k in range(7):
        yy = -136 + k * 22
        gpoly(im, [(-8, yy), (8, yy + 8), (8, yy + 13), (-8, yy + 5)], (40, 20, 16), (90, 52, 34), 90)
    pommel(im, -158, (255, 130, 100), (140, 20, 36), 15)
    # balta başı
    gpoly(im, [(8, 122), (92, 146), (116, 98), (98, 28), (58, 2), (8, 28)], (214, 222, 240), (96, 106, 128), 70)
    gpoly(im, [(8, 122), (92, 146), (116, 98), (62, 86), (8, 98)], (240, 246, 255), (176, 188, 212), 90)
    gpoly(im, [(98, 28), (58, 2), (8, 28), (30, 46), (72, 52)], (110, 120, 142), (60, 68, 88), 90)
    line(im, [(10, 120), (90, 143), (113, 98), (97, 30)], (255, 255, 255, 255), 3)
    k = pulse(ph)
    def crystal(g):
        gpoly(g, [(30, 80), (60, 96), (84, 78), (60, 52)], (255, int(110 + 60 * k), int(100 + 40 * k)), (190, 20, 40), 60)
    glow(im, crystal, 8, 0.4 + 0.7 * k)
    gpoly(im, [(-32, 112), (-8, 128), (-8, 42), (-32, 52)], (255, 90, 90), (140, 24, 36), 90)
    return finish(im, sc=0.72, shine_ph=ph)

def bow(pull):
    im = canvas()
    n = 44
    po, pi_ = [], []
    for i in range(n + 1):
        t = -math.pi / 2.6 + (math.pi / 1.3) * i / n
        po.append((72 * math.cos(t) + 40, 172 * math.sin(t)))
        pi_.append((58 * math.cos(t) + 40, 172 * math.sin(t)))
    gpoly(im, po + pi_[::-1], (150, 90, 52), (84, 44, 24), 0)
    half = n // 2 + 1
    gpoly(im, po[:half] + pi_[:half][::-1], (200, 130, 76), (140, 80, 44), 0)
    line(im, po[3:n - 2], (230, 170, 110, 255), 3)
    for yy in (-34, 0, 34):
        grect(im, 80, yy - 10, 120, yy + 10, (255, 238, 140), (190, 140, 40), 90)
    gem(im, 112, 0, 14, (140, 235, 255), (24, 100, 200))
    top, bot = po[-1], po[0]
    pull_x = 40 - 20 - pull * 54
    pts = [(top[0] - 30, top[1]), (pull_x, 0), (bot[0] - 30, bot[1])]
    line(im, pts, (244, 244, 244, 255), 5)
    if pull > 0:
        grect(im, pull_x, -3.5, 214, 3.5, (120, 84, 52), (190, 150, 100), 90)
        gpoly(im, [(210, -13), (254, 0), (210, 13)], (236, 240, 250), (150, 158, 176), 90)
        gpoly(im, [(pull_x, 0), (pull_x + 20, -15), (pull_x + 20, 15)], (255, 110, 120), (190, 30, 50), 90)
    return finish(im, sc=0.68)

def head_pick(im, ph):
    n = 34
    top, bot = [], []
    for i in range(n + 1):
        t = math.pi * (0.14 + 0.72 * i / n)
        x = 128 * math.cos(t)
        y = 92 + 62 * math.sin(t)
        top.append((x, y))
        bot.append((x * 0.9, y - 36 + 12 * math.cos(t) ** 2))
    gpoly(im, top + bot[::-1], (130, 255, 245), (18, 120, 140), 90)
    half = n // 2
    gpoly(im, top[:half] + bot[:half][::-1], (190, 255, 250), (40, 170, 180), 90)
    line(im, top[1:-1], (235, 255, 255, 255), 3)
    gpoly(im, [(-24, 156), (24, 156), (24, 78), (-24, 78)], (255, 236, 140), (190, 130, 30), 0)
    line(im, [(-22, 154), (-22, 80)], (255, 250, 210, 255), 3)
    for gx in (-18, 0, 18):
        for gy in (96, 112, 128):
            gell(im, gx, gy, 5, 5, (255, 255, 235), (255, 214, 120))

def pickaxe3(ph):
    im = canvas()
    grect(im, -8, -150, 8, 112, (62, 34, 22), (146, 90, 56), 0)
    for k in range(6):
        yy = -136 + k * 22
        gpoly(im, [(-8, yy), (8, yy + 8), (8, yy + 13), (-8, yy + 5)], (40, 20, 16), (90, 52, 34), 90)
    pommel(im, -158, (255, 232, 140), (200, 130, 20), 15)
    head_pick(im, ph)
    return finish(im, sc=0.58, shine_ph=ph)

def shovel3(ph):
    im = canvas()
    grect(im, -8, -150, 8, 40, (62, 34, 22), (146, 90, 56), 0)
    for k in range(5):
        yy = -136 + k * 22
        gpoly(im, [(-8, yy), (8, yy + 8), (8, yy + 13), (-8, yy + 5)], (40, 20, 16), (90, 52, 34), 90)
    pommel(im, -158, (255, 232, 140), (200, 130, 20), 15)
    gpoly(im, [(-14, 34), (14, 34), (14, 56), (-14, 56)], (255, 236, 140), (190, 130, 30), 0)
    gpoly(im, [(-58, 62), (58, 62), (62, 142), (32, 198), (0, 214), (-32, 198), (-62, 142)], (130, 255, 245), (18, 120, 140), 90)
    gpoly(im, [(-58, 62), (0, 62), (0, 214), (-32, 198), (-62, 142)], (190, 255, 250), (40, 170, 180), 90)
    line(im, [(-56, 64), (-60, 142), (-30, 196)], (235, 255, 255, 255), 3)
    for gx in (-26, 0, 26):
        for gy in (94, 130, 166):
            gell(im, gx, gy, 7, 7, (20, 110, 130), (110, 230, 230), hl=(0.3, -0.3))
    return finish(im, sc=0.68, shine_ph=ph)

STATIC_FRAMES = {'mekan_yayi': 0.0, 'mekan_yayi_pulling_0': 0.35, 'mekan_yayi_pulling_1': 0.7, 'mekan_yayi_pulling_2': 1.0}
ANIM = {'mekan_kilici': sword_mekan, 'simsek_kilici': sword_simsek, 'mekan_baltasi': axe_mekan,
        'kazma3': pickaxe3, 'kurek3': shovel3}

def jdump(o):
    return json.dumps(o, indent=2, ensure_ascii=False)

def model_entry(m):
    return {"type": "minecraft:model", "model": m}

def override(base_model, custom_model, extra=None):
    return {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "fallback": extra or model_entry(base_model),
        "entries": [{"threshold": CMD, "model": custom_model}]}}

def bow_def(prefix):
    return {"type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": model_entry(prefix + "bow"),
        "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
            "entries": [{"threshold": 0.65, "model": model_entry(prefix + "bow_pulling_1")},
                        {"threshold": 0.9, "model": model_entry(prefix + "bow_pulling_2")}],
            "fallback": model_entry(prefix + "bow_pulling_0")}}

def main():
    files = {}

    def put(path, data):
        files[path] = data

    def png(im):
        b = io.BytesIO(); im.save(b, 'PNG', optimize=True); return b.getvalue()

    put('pack.mcmeta', jdump({"pack": {
        "pack_format": 75, "description": "§6Mahir'in Mekan §7özel silah ve aletler",
        "supported_formats": {"min_inclusive": 46, "max_inclusive": 99}}}).encode('utf8'))
    strips = {}
    for name, fn in ANIM.items():
        frames = [fn(i / FR) for i in range(FR)]
        strip = Image.new('RGBA', (64, 64 * FR))
        for i, f in enumerate(frames):
            strip.alpha_composite(f, (0, 64 * i))
        strips[name] = (frames, strip)
        put(f'assets/mekan/textures/item/{name}.png', png(strip))
        put(f'assets/mekan/textures/item/{name}.png.mcmeta',
            jdump({"animation": {"frametime": 3, "interpolate": True}}).encode())
        put(f'assets/mekan/models/item/{name}.json',
            jdump({"parent": "minecraft:item/handheld", "textures": {"layer0": f"mekan:item/{name}"}}).encode())
    bows = {}
    for nm, pv in STATIC_FRAMES.items():
        bows[nm] = bow(pv)
        put(f'assets/mekan/textures/item/{nm}.png', png(bows[nm]))
        put(f'assets/mekan/models/item/{nm}.json',
            jdump({"parent": "minecraft:item/generated", "textures": {"layer0": f"mekan:item/{nm}"}}).encode())
    # pack.png
    bg = Image.new('RGBA', (64, 64), (34, 20, 44, 255)); bg.alpha_composite(strips['mekan_kilici'][0][0])
    put('pack.png', png(bg))
    # vanilla eşya tanımları: yalnızca özel model verisi olanları değiştirir, diğerleri aynen kalır
    ov = {}   # eşya -> [(eşik, model)]
    for vanilla, cmdv, mine in (('netherite_sword', CMD, 'mekan_kilici'), ('diamond_sword', CMD, 'simsek_kilici'),
                                ('netherite_axe', CMD, 'mekan_baltasi'), ('netherite_pickaxe', CMD, 'kazma3'),
                                ('netherite_shovel', CMD, 'kurek3')):
        ov.setdefault(vanilla, []).append((cmdv, f'mekan:item/{mine}'))
    kinds = {}
    lines = []
    for i, (key, mat, label, glyph, c1, c2, kind) in enumerate(ic.ICONS):
        put(f'assets/mekan/textures/item/icon_{key}.png', png(ic.badge(glyph, c1, c2)))
        put(f'assets/mekan/models/item/icon_{key}.json',
            jdump({"parent": "minecraft:item/generated", "textures": {"layer0": f"mekan:item/icon_{key}"}}).encode())
        ov.setdefault(mat.lower(), []).append((ic.cmd(i), f'mekan:item/icon_{key}'))
        kinds[mat.lower()] = kind
        lines.append(f'{mat}|{label}|{ic.cmd(i)}')
    open(ICON_FILE, 'w', encoding='utf8').write('\n'.join(lines) + '\n')
    for vanilla, entries in ov.items():
        base = f"minecraft:{'block' if kinds.get(vanilla) == 'block' else 'item'}/{vanilla}"
        entries.sort()
        put(f'assets/minecraft/items/{vanilla}.json', jdump({"model": {
            "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
            "fallback": model_entry(base),
            "entries": [{"threshold": t, "model": model_entry(m)} for t, m in entries]}}).encode())
    custom_bow = {"type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": model_entry("mekan:item/mekan_yayi"),
        "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
            "entries": [{"threshold": 0.65, "model": model_entry("mekan:item/mekan_yayi_pulling_1")},
                        {"threshold": 0.9, "model": model_entry("mekan:item/mekan_yayi_pulling_2")}],
            "fallback": model_entry("mekan:item/mekan_yayi_pulling_0")}}
    put('assets/minecraft/items/bow.json', jdump(override(None, custom_bow, extra=bow_def('minecraft:item/'))).encode())
    with zipfile.ZipFile(OUT_ZIP, 'w', zipfile.ZIP_DEFLATED) as z:
        for pth in sorted(files):
            zi = zipfile.ZipInfo(pth, (2026, 1, 1, 0, 0, 0)); zi.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(zi, files[pth])
    sha = hashlib.sha1(open(OUT_ZIP, 'rb').read()).hexdigest()
    open(SHA_FILE, 'w').write(sha + '\n')
    if os.environ.get('PREVIEW'):
        names = list(ANIM)
        sheet = Image.new('RGBA', (192 * 5, 192 * 3), (58, 58, 72, 255))
        for c, nm in enumerate(names):
            for r, fi in enumerate((0, 4)):
                sheet.alpha_composite(strips[nm][0][fi].resize((192, 192), Image.NEAREST), (c * 192, r * 192))
        for c, nm in enumerate(STATIC_FRAMES):
            sheet.alpha_composite(bows[nm].resize((192, 192), Image.NEAREST), (c * 192, 384))
        sheet.save(os.path.join(os.environ['PREVIEW'], 'preview.png'))
    print('zip', OUT_ZIP, 'sha1', sha, 'files', len(files), 'size', os.path.getsize(OUT_ZIP))


if __name__ == '__main__':
    main()
