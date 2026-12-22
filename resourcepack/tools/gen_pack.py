#!/usr/bin/env python3
"""Mahir'in Mekan kaynak paketini üretir: 3D modeller, animasyonlu doku, sesler, menü ikonları, zip + sha1.
Kullanım: python3 resourcepack/tools/gen_pack.py   (repo kökünden)."""
import hashlib, io, json, os, sys, zipfile
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import icons as ic
import models
import furniture
import sounds

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT_ZIP = os.path.join(ROOT, 'MahirinMekanPack.zip')
ICON_FILE = os.path.join(ROOT, '..', 'plugin', 'src', 'main', 'resources', 'icons.txt')
SHA_FILE = os.path.join(ROOT, '..', 'plugin', 'src', 'main', 'resources', 'pack.sha1')
CMD = 7351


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
    # 3D modeller + ortak animasyonlu doku
    put('assets/mekan/textures/item/atlas.png', png(models.atlas_strip()))
    put('assets/mekan/textures/item/atlas.png.mcmeta',
        jdump({"animation": {"frametime": 3, "interpolate": True}}).encode())
    for name in models.ITEMS:
        put(f'assets/mekan/models/item/{name}.json', json.dumps(models.model_json(name), separators=(',', ':')).encode())
    # mobilyalar
    put('assets/mekan/textures/item/deco.png', png(furniture.atlas()))
    for name in furniture.ITEMS:
        put(f'assets/mekan/models/item/{name}.json', json.dumps(furniture.model_json(name), separators=(',', ':')).encode())
    # sesler (çok çeşitli olanlarda Minecraft rastgele seçer)
    ev = {}
    for name, (fn, variants) in sounds.SOUNDS.items():
        names = []
        for v in range(variants):
            put(f'assets/mekan/sounds/{name}{v}.ogg', sounds.ogg(sounds.render(fn, v)))
            names.append(f"mekan:{name}{v}")
        ev[name] = {"sounds": names}
    put('assets/mekan/sounds.json', jdump(ev).encode())
    # pack.png
    bg = Image.new('RGBA', (128, 128), (34, 20, 44, 255)); bg.alpha_composite(models.render('mekan_kilici', 128))
    put('pack.png', png(bg))
    # vanilla eşya tanımları: yalnızca özel model verisi olanları değiştirir, diğerleri aynen kalır
    ov = {}   # eşya -> [(eşik, model)]
    for vanilla, cmdv, mine in (('netherite_sword', CMD, 'mekan_kilici'), ('diamond_sword', CMD, 'simsek_kilici'),
                                ('netherite_axe', CMD, 'mekan_baltasi'), ('netherite_pickaxe', CMD, 'kazma3'),
                                ('netherite_shovel', CMD, 'kurek3')):
        ov.setdefault(vanilla, []).append((cmdv, f'mekan:item/{mine}'))
    for i, name in enumerate(furniture.ITEMS):        # eşik 7360+i, plugindeki FURNITURE sırasıyla aynı
        ov.setdefault('paper', []).append((7360 + i, f'mekan:item/{name}'))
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
    print('zip', OUT_ZIP, 'sha1', sha, 'files', len(files), 'size', os.path.getsize(OUT_ZIP))


if __name__ == '__main__':
    main()
