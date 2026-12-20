#!/usr/bin/env python3
"""Mahir'in Mekan kaynak paketini üretir: texture (32x32) + model + item tanımları + zip + sha1.
Kullanım: python3 resourcepack/tools/gen_pack.py   (repo kökünden)"""
import hashlib, json, math, os, zipfile
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = os.path.join(ROOT, 'src')
OUT_ZIP = os.path.join(ROOT, 'MahirinMekanPack.zip')
SHA_FILE = os.path.join(ROOT, '..', 'plugin', 'src', 'main', 'resources', 'pack.sha1')
CMD = 7351
W = 512          # çalışma tuvali
S = 8            # süper örnekleme (32 * 8 = 256)

def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def canvas():
    return Image.new('RGBA', (W, W), (0, 0, 0, 0))

def poly(d, pts, fill):
    d.polygon([(x + 256, 256 - y) for x, y in pts], fill=fill)

def rect(d, x0, y0, x1, y1, fill):
    d.rectangle([x0 + 256, 256 - y1, x1 + 256, 256 - y0], fill=fill)

def ellipse(d, cx, cy, rx, ry, fill):
    d.ellipse([cx + 256 - rx, 256 - cy - ry, cx + 256 + rx, 256 - cy + ry], fill=fill)

def finish(img, rot=-45, outline=(25, 14, 30), sc=1.0, dy=0):
    """küçült, döndür, kenar çizgisi ekle, 32x32'ye indir."""
    if sc != 1.0 or dy:
        n = int(W * sc)
        small = img.resize((n, n), Image.LANCZOS)
        img = canvas()
        img.alpha_composite(small, ((W - n) // 2, (W - n) // 2 - int(dy * sc)))
    if rot:
        img = img.rotate(rot, resample=Image.BICUBIC, center=(256, 256))
    img = img.crop((128, 128, 384, 384))
    a = img.split()[3]
    grow = a.filter(ImageFilter.MaxFilter(11))
    base = Image.new('RGBA', img.size, outline + (0,))
    base.putalpha(grow)
    base.alpha_composite(img)
    return base.resize((32, 32), Image.LANCZOS)

def gem(d, cx, cy, r, c1, c2):
    ellipse(d, cx, cy, r, r, c2)
    ellipse(d, cx - r // 4, cy + r // 4, int(r * .6), int(r * .6), c1)
    ellipse(d, cx - r // 3, cy + r // 3, max(2, r // 4), max(2, r // 4), (255, 255, 255, 255))

def blade(d, y0, y1, hw, light, mid, dark, tip=40):
    """dikey kılıç bıçağı: iki tonlu + orta sırt."""
    poly(d, [(-hw, y0), (0, y0), (0, y1 + tip), (-hw, y1)], light)
    poly(d, [(0, y0), (hw, y0), (hw, y1), (0, y1 + tip)], mid)
    poly(d, [(hw * .35, y0), (hw, y0), (hw, y1), (hw * .35, y1 - 8)], dark)
    poly(d, [(-1, y0), (1, y0), (1, y1 + tip - 6), (-1, y1 + tip - 6)], tuple(min(255, c + 40) for c in light[:3]) + (255,))

def sword_mekan():
    img = canvas(); d = ImageDraw.Draw(img)
    # kabza + sap
    rect(d, -9, -150, 9, -70, (84, 44, 28, 255)); rect(d, -9, -150, -3, -70, (122, 70, 44, 255))
    for k in range(5):
        rect(d, -9, -140 + k * 14, 9, -136 + k * 14, (50, 26, 18, 255))
    # baş parçası
    gem(d, 0, -158, 17, (255, 120, 90, 255), (150, 20, 30, 255))
    # kanatlı siper
    poly(d, [(-60, -50), (-20, -72), (20, -72), (60, -50), (44, -36), (0, -52), (-44, -36)], (214, 168, 54, 255))
    poly(d, [(-60, -50), (-20, -72), (0, -72), (0, -52), (-44, -36)], (252, 214, 96, 255))
    gem(d, 0, -58, 10, (255, 100, 70, 255), (170, 20, 30, 255))
    # bıçak
    blade(d, -46, 130, 26, (255, 120, 120, 255), (200, 38, 54, 255), (122, 14, 40, 255), tip=62)
    # ateş runeleri
    for y in (-10, 40, 90):
        poly(d, [(-6, y), (0, y + 16), (6, y), (0, y + 6)], (255, 196, 70, 255))
    return finish(img, sc=0.86)

def sword_simsek():
    img = canvas(); d = ImageDraw.Draw(img)
    rect(d, -8, -145, 8, -68, (52, 52, 64, 255)); rect(d, -8, -145, -3, -68, (92, 92, 112, 255))
    ellipse(d, 0, -152, 14, 14, (255, 226, 70, 255))
    poly(d, [(-50, -55), (50, -55), (36, -38), (-36, -38)], (255, 214, 60, 255))
    poly(d, [(-50, -55), (0, -55), (0, -38), (-36, -38)], (255, 240, 130, 255))
    blade(d, -34, 128, 22, (255, 255, 200, 255), (255, 222, 60, 255), (214, 150, 20, 255), tip=58)
    # yıldırım oyuğu
    poly(d, [(6, 110), (-12, 40), (2, 44), (-10, -14), (14, 52), (0, 48), (12, 110)], (88, 70, 255, 255))
    poly(d, [(4, 104), (-8, 44), (3, 48), (-5, 6), (9, 50), (-1, 46), (8, 104)], (190, 200, 255, 255))
    return finish(img, sc=0.86)

def axe_mekan():
    img = canvas(); d = ImageDraw.Draw(img)
    rect(d, -8, -150, 8, 120, (92, 52, 32, 255)); rect(d, -8, -150, -2, 120, (134, 82, 52, 255))
    for k in range(6):
        rect(d, -8, -130 + k * 22, 8, -125 + k * 22, (56, 30, 20, 255))
    gem(d, 0, -158, 15, (255, 120, 90, 255), (150, 20, 30, 255))
    # balta başı (yarım ay)
    poly(d, [(8, 118), (90, 140), (112, 96), (96, 30), (58, 4), (8, 30)], (120, 130, 150, 255))
    poly(d, [(8, 118), (90, 140), (112, 96), (60, 84), (8, 96)], (196, 206, 226, 255))
    poly(d, [(96, 30), (58, 4), (8, 30), (30, 44), (70, 50)], (78, 86, 104, 255))
    poly(d, [(112, 96), (96, 30), (84, 40), (96, 92)], (210, 40, 50, 255))
    poly(d, [(-30, 110), (-8, 126), (-8, 40), (-30, 50)], (150, 30, 40, 255))
    poly(d, [(-30, 110), (-8, 126), (-8, 110), (-22, 100)], (220, 70, 70, 255))
    return finish(img, sc=0.8)

def bow(pull):
    img = canvas(); d = ImageDraw.Draw(img)
    # gövde: yay yarım çember (sol-alt -> sağ-üst dik yerleşim), ardından döndür
    wood = [(98, 54, 28), (150, 90, 50)]
    n = 40
    pts_o, pts_i = [], []
    for i in range(n + 1):
        t = -math.pi / 2.6 + (math.pi / 1.3) * i / n
        rx_o, rx_i = 70, 58
        pts_o.append((rx_o * math.cos(t) + 40, 170 * math.sin(t)))
        pts_i.append((rx_i * math.cos(t) + 40, 170 * math.sin(t)))
    poly(d, pts_o + pts_i[::-1], wood[0] + (255,))
    poly(d, pts_o[:n // 2 + 1] + pts_i[:n // 2 + 1][::-1], wood[1] + (255,))
    # altın sarım
    for yy in (-30, 0, 30):
        rect(d, 82, yy - 9, 118, yy + 9, (230, 190, 70, 255)); rect(d, 82, yy - 9, 118, yy - 4, (255, 226, 120, 255))
    gem(d, 112, 0, 13, (120, 230, 255, 255), (30, 110, 200, 255))
    # kiriş
    top, bot = pts_o[-1], pts_o[0]
    pull_x = 40 - 20 - pull * 52
    pts = [(top[0] - 28, top[1]), (pull_x, 0), (bot[0] - 28, bot[1])]
    d.line([(x + 256, 256 - y) for x, y in pts], fill=(236, 236, 236, 255), width=5)
    if pull > 0:
        # ok
        rect(d, pull_x, -3, 210, 3, (150, 110, 70, 255))
        poly(d, [(210, -12), (250, 0), (210, 12)], (210, 214, 226, 255))
        poly(d, [(pull_x, 0), (pull_x + 18, -14), (pull_x + 18, 14)], (220, 60, 70, 255))
    return finish(img, rot=-45, sc=0.62)

def pickaxe3():
    img = canvas(); d = ImageDraw.Draw(img)
    rect(d, -8, -150, 8, 110, (92, 52, 32, 255)); rect(d, -8, -150, -2, 110, (134, 82, 52, 255))
    for k in range(5):
        rect(d, -8, -130 + k * 24, 8, -125 + k * 24, (56, 30, 20, 255))
    gem(d, 0, -158, 15, (255, 220, 120, 255), (200, 130, 20, 255))
    # kavisli baş
    n = 30
    top, bot = [], []
    for i in range(n + 1):
        t = math.pi * (0.12 + 0.76 * i / n)
        x = 150 * math.cos(t)
        top.append((x, 96 + 70 * math.sin(t)))
        bot.append((x * 0.92, 96 + 70 * math.sin(t) - 34 + 8 * math.cos(t) ** 2))
    poly(d, top + bot[::-1], (36, 160, 170, 255))
    poly(d, top[:n // 2] + bot[:n // 2][::-1], (110, 235, 235, 255))
    poly(d, [(-22, 150), (22, 150), (22, 80), (-22, 80)], (230, 190, 70, 255))
    # 3x3 ızgara işareti
    for gx in (-14, 0, 14):
        for gy in (96, 110, 124):
            ellipse(d, gx, gy, 5, 5, (255, 250, 200, 255))
    return finish(img, rot=-45, sc=0.78)

def shovel3():
    img = canvas(); d = ImageDraw.Draw(img)
    rect(d, -8, -150, 8, 40, (92, 52, 32, 255)); rect(d, -8, -150, -2, 40, (134, 82, 52, 255))
    for k in range(4):
        rect(d, -8, -130 + k * 24, 8, -125 + k * 24, (56, 30, 20, 255))
    gem(d, 0, -158, 15, (255, 220, 120, 255), (200, 130, 20, 255))
    poly(d, [(-12, 36), (12, 36), (12, 52), (-12, 52)], (230, 190, 70, 255))
    poly(d, [(-56, 62), (56, 62), (60, 140), (30, 196), (0, 210), (-30, 196), (-60, 140)], (36, 160, 170, 255))
    poly(d, [(-56, 62), (0, 62), (0, 210), (-30, 196), (-60, 140)], (110, 235, 235, 255))
    for gx in (-26, 0, 26):
        for gy in (92, 128, 164):
            ellipse(d, gx, gy, 6, 6, (255, 250, 200, 255))
    return finish(img, rot=-45, sc=0.8)

TEX = {
    'mekan_kilici': sword_mekan, 'simsek_kilici': sword_simsek, 'mekan_baltasi': axe_mekan,
    'kazma3': pickaxe3, 'kurek3': shovel3,
}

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
    put('pack.mcmeta', jdump({"pack": {
        "pack_format": 75, "description": "§6Mahir'in Mekan §7özel silah ve aletler",
        "supported_formats": {"min_inclusive": 46, "max_inclusive": 99}}}).encode('utf8'))
    import io
    def png(im):
        b = io.BytesIO(); im.save(b, 'PNG'); return b.getvalue()
    # pack.png
    ic = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    big = sword_mekan().resize((64, 64), Image.NEAREST)
    bg = Image.new('RGBA', (64, 64), (34, 20, 44, 255)); bg.alpha_composite(big)
    put('pack.png', png(bg))
    for name, fn in TEX.items():
        put(f'assets/mekan/textures/item/{name}.png', png(fn()))
        put(f'assets/mekan/models/item/{name}.json', jdump({"parent": "minecraft:item/handheld", "textures": {"layer0": f"mekan:item/{name}"}}).encode())
    for i, p in enumerate((0, 0.5, 1.0)):
        nm = 'mekan_yayi' if i == 0 else f'mekan_yayi_pulling_{i-1}'
        # 0 çekme = normal; 1,2 çekme kareleri
    frames = {'mekan_yayi': 0.0, 'mekan_yayi_pulling_0': 0.35, 'mekan_yayi_pulling_1': 0.7, 'mekan_yayi_pulling_2': 1.0}
    for nm, pv in frames.items():
        put(f'assets/mekan/textures/item/{nm}.png', png(bow(pv)))
        put(f'assets/mekan/models/item/{nm}.json', jdump({"parent": "minecraft:item/generated", "textures": {"layer0": f"mekan:item/{nm}"}}).encode())
    # vanilla öğelerin üstüne yalnızca özel model verisi olanları değiştiren tanımlar
    simple = {
        'netherite_sword': 'mekan_kilici', 'diamond_sword': 'simsek_kilici', 'netherite_axe': 'mekan_baltasi',
        'netherite_pickaxe': 'kazma3', 'netherite_shovel': 'kurek3'}
    for vanilla, mine in simple.items():
        put(f'assets/minecraft/items/{vanilla}.json',
            jdump(override(f'minecraft:item/{vanilla}', model_entry(f'mekan:item/{mine}'))).encode())
    custom_bow = bow_def('mekan:item/mekan_yayi')
    # yay: parça adları farklı (pulling_0..2) olduğu için elle
    custom_bow = {"type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": model_entry("mekan:item/mekan_yayi"),
        "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
            "entries": [{"threshold": 0.65, "model": model_entry("mekan:item/mekan_yayi_pulling_1")},
                        {"threshold": 0.9, "model": model_entry("mekan:item/mekan_yayi_pulling_2")}],
            "fallback": model_entry("mekan:item/mekan_yayi_pulling_0")}}
    put('assets/minecraft/items/bow.json', jdump(override(None, custom_bow, extra=bow_def('minecraft:item/'))).encode())
    with zipfile.ZipFile(OUT_ZIP, 'w', zipfile.ZIP_DEFLATED) as z:
        for p in sorted(files):
            zi = zipfile.ZipInfo(p, (2026, 1, 1, 0, 0, 0)); zi.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(zi, files[p])
    sha = hashlib.sha1(open(OUT_ZIP, 'rb').read()).hexdigest()
    open(SHA_FILE, 'w').write(sha + '\n')
    # önizleme (repo'ya girmez)
    sheet = Image.new('RGBA', (32 * 9 * 4, 32 * 4), (60, 60, 70, 255))
    x = 0
    for nm in list(TEX) + list(frames):
        im = Image.open(io.BytesIO(files[f'assets/mekan/textures/item/{nm}.png'])).resize((128, 128), Image.NEAREST)
        sheet.alpha_composite(im, (x, 0)); x += 128
    sheet.save(os.path.join(os.path.dirname(OUT_ZIP), 'preview.png')) if os.environ.get('PREVIEW') else None
    print('zip', OUT_ZIP, 'sha1', sha, 'files', len(files))

if __name__ == '__main__':
    main()
