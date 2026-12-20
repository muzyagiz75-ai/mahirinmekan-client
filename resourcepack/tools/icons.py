"""Menü ikonları: renkli rozet + sembol. gen_pack.py tarafından kullanılır."""
import glob, os
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont, ImageFilter

# (anahtar, vanilla eşya, etiket, sembol, üst renk, alt renk, tür)   etiket: menü öğesi adının başı ("perk:..." = yetenek)
ICONS = [
    ('shop', 'EMERALD', 'Mağaza', '✪', (90, 220, 120), (20, 120, 60), 'item'),
    ('bal1', 'GOLD_INGOT', 'Bakiyem', '$', (255, 220, 90), (190, 120, 20), 'item'),
    ('bal2', 'GOLD_INGOT', 'Bakiyen', '$', (255, 220, 90), (190, 120, 20), 'item'),
    ('bal3', 'GOLD_INGOT', 'Senin bakiyen', '$', (255, 220, 90), (190, 120, 20), 'item'),
    ('baltop', 'NETHER_STAR', 'En Zenginler', '♛', (255, 230, 120), (200, 120, 20), 'item'),
    ('cat_perks', 'NETHER_STAR', 'Yetenekler', '✦', (120, 200, 255), (40, 70, 200), 'item'),
    ('prices', 'BOOK', 'Fiyatlar', '≡', (230, 150, 255), (110, 40, 170), 'item'),
    ('sell', 'BARREL', 'Eşya Sat', '⇄', (255, 190, 90), (180, 90, 20), 'block'),
    ('active', 'ENDER_EYE', 'Yeteneklerim', '◉', (190, 130, 255), (80, 30, 170), 'item'),
    ('pay', 'PAPER', 'Para Gönder', '➤', (240, 240, 250), (120, 130, 170), 'item'),
    ('pack', 'MAP', 'Kaynak Paketi', '▣', (110, 210, 230), (20, 100, 140), 'item'),
    ('admin', 'COMMAND_BLOCK', 'Yönetici Paneli', '⚙', (255, 120, 110), (150, 20, 40), 'block'),
    ('daily', 'PRISMARINE_CRYSTALS', 'Günlük Ödül', '☀', (255, 235, 110), (230, 130, 20), 'item'),
    ('quests', 'WRITABLE_BOOK', 'Günlük Görevler', '✔', (120, 230, 190), (20, 130, 110), 'item'),
    ('market', 'HOPPER', 'Oyuncu Pazarı', '⚖', (255, 200, 110), (160, 90, 30), 'item'),
    ('decor', 'SEA_LANTERN', 'Dekorasyon', '❖', (150, 240, 245), (30, 130, 160), 'block'),
    ('weapons', 'NETHERITE_SWORD', 'Özel Silahlar', '⚔', (255, 130, 130), (150, 20, 40), 'item'),
    ('tools', 'NETHERITE_PICKAXE', 'Aletler', '⚒', (120, 240, 235), (20, 120, 140), 'item'),
    ('extras', 'TOTEM_OF_UNDYING', 'Özel Eşyalar', '✿', (255, 160, 220), (160, 40, 120), 'item'),
    ('prev', 'ARROW', '« Önceki', '◀', (220, 225, 235), (100, 110, 135), 'item'),
    ('next', 'ARROW', 'Sonraki »', '▶', (220, 225, 235), (100, 110, 135), 'item'),
    ('back', 'ARROW', '', '↩', (220, 225, 235), (100, 110, 135), 'item'),
    # yetenekler (kod bunları id ile çağırır)
    ('p_xray', 'DIAMOND', 'perk:xray', '◎', (130, 240, 255), (20, 110, 170), 'item'),
    ('p_reach', 'STICK', 'perk:reach', '↔', (255, 140, 120), (160, 30, 40), 'item'),
    ('p_fly', 'FEATHER', 'perk:fly', '✈', (220, 170, 255), (110, 50, 190), 'item'),
    ('p_speed', 'SUGAR', 'perk:speed', '≫', (120, 240, 150), (20, 140, 70), 'item'),
    ('p_haste', 'GOLDEN_PICKAXE', 'perk:haste', '⚒', (255, 215, 100), (190, 120, 20), 'item'),
    ('p_jump', 'RABBIT_FOOT', 'perk:jump', '▲', (150, 240, 130), (40, 140, 50), 'item'),
    ('p_strength', 'IRON_SWORD', 'perk:strength', '⚔', (255, 120, 100), (140, 20, 30), 'item'),
    ('p_resist', 'NAUTILUS_SHELL', 'perk:resist', '⬢', (130, 170, 255), (30, 60, 170), 'item'),
    ('p_nofall', 'SLIME_BALL', 'perk:nofall', '⇩', (190, 255, 150), (60, 150, 40), 'item'),
    ('p_magnet', 'IRON_INGOT', 'perk:magnet', '∩', (255, 150, 150), (150, 30, 60), 'item'),
]
BASE = 7400
FONTS = [f'/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'] + \
    sorted(glob.glob('/usr/share/fonts/truetype/freefont/*.ttf')) + ['/usr/share/fonts/truetype/dejavu/DejaVuSansMono-Bold.ttf']
_cmaps = {}

def _font_for(ch):
    for f in FONTS:
        if not os.path.exists(f):
            continue
        if f not in _cmaps:
            _cmaps[f] = TTFont(f, fontNumber=0).getBestCmap()
        if ord(ch) in _cmaps[f]:
            return f
    return None

def cmd(i):
    return BASE + i

def badge(glyph, c1, c2):
    S = 4
    N = 64 * S
    im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    m = Image.new('L', (N, N), 0)
    ImageDraw.Draw(m).rounded_rectangle([5 * S, 5 * S, 59 * S, 59 * S], radius=13 * S, fill=255)
    grad = Image.new('RGBA', (N, N))
    gp = grad.load()
    for y in range(N):
        t = y / (N - 1)
        c = tuple(int(c1[i] * (1 - t) + c2[i] * t) for i in range(3)) + (255,)
        for x in range(N):
            gp[x, y] = c
    im.paste(grad, (0, 0), m)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([5 * S, 5 * S, 59 * S, 59 * S], radius=13 * S, outline=(255, 255, 255, 190), width=2 * S)
    d.rounded_rectangle([3 * S, 3 * S, 61 * S, 61 * S], radius=15 * S, outline=(20, 12, 28, 255), width=2 * S)
    # üst parlama
    hl = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(hl).ellipse([10 * S, -18 * S, 54 * S, 24 * S], fill=(255, 255, 255, 70))
    hl2 = Image.new('RGBA', (N, N), (0, 0, 0, 0)); hl2.paste(hl, (0, 0), m)
    im.alpha_composite(hl2)
    f = _font_for(glyph)
    if f is None:
        raise SystemExit(f'sembol yok: {glyph}')
    font = ImageFont.truetype(f, 36 * S if len(glyph) == 1 else 30 * S)
    sh = Image.new('RGBA', (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(sh).text((32 * S + 2 * S, 33 * S + 3 * S), glyph, font=font, fill=(0, 0, 0, 140), anchor='mm')
    im.alpha_composite(sh.filter(ImageFilter.GaussianBlur(S)))
    ImageDraw.Draw(im).text((32 * S, 33 * S), glyph, font=font, fill=(255, 255, 255, 255), anchor='mm')
    return im.resize((64, 64), Image.LANCZOS)
