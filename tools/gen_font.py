"""Writes the mods' HUD font: hud.fnt (AngelCode BMFont text format, read by libGDX BitmapFont) + hud.png.

Rendered from DejaVu Sans Bold (Bitstream Vera / DejaVu licence: free to use, embed and redistribute,
see CREDITS-LICENSE.txt). White glyphs with a soft dark outline baked in, so text stays readable on bright
sky or snow; the code tints the white part. Nothing from the game is used.
Usage: python3 gen_font.py <out folder> [ttf]
"""
import sys, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT = sys.argv[1] if len(sys.argv) > 1 else '.'
TTF = sys.argv[2] if len(sys.argv) > 2 else '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
SIZE = 30            # px; code scales it (h / 1080 based) - drawn at ~0.5..0.8 scale it stays crisp
PAD = 3              # outline room around each glyph
os.makedirs(OUT, exist_ok=True)
chars = [chr(c) for c in range(32, 127)] + list('\u00b0\u00d7\u00e6\u00f8\u00e5\u00c6\u00d8\u00c5\u00e9\u00e8\u00e4\u00f6\u00fc\u00c4\u00d6\u00dc\u00df\u2013\u2014\u2022\u2191\u2193\u2190\u2192\u2194\u00b7\u2026')
font = ImageFont.truetype(TTF, SIZE)
asc, desc = font.getmetrics()
line_h = asc + desc + 2
W, H = 512, 512
img = Image.new('L', (W, H), 0)          # glyph coverage
x = y = 1; row_h = 0
entries = []
for ch in chars:
    if ch != ' ' and font.getbbox(ch) == (0, 0, 0, 0):
        continue
    adv = int(round(font.getlength(ch)))
    l, t, r, b = font.getbbox(ch) if ch != ' ' else (0, 0, 0, 0)
    gw, gh = (r - l) + 2 * PAD, (b - t) + 2 * PAD
    if ch == " ": gw = gh = 0; l = t = PAD
    if x + gw + 1 > W: x = 1; y += row_h + 1; row_h = 0
    if gw and gh:
        ImageDraw.Draw(img).text((x + PAD - l, y + PAD - t), ch, font=font, fill=255)
    entries.append((ord(ch), x, y, gw, gh, l - PAD, t - PAD, adv))
    x += gw + 1; row_h = max(row_h, gh)
used_h = y + row_h + 2
H = 1 << (used_h - 1).bit_length()
img = img.crop((0, 0, W, H))
# outline: dilated + blurred coverage, dark, under the white glyph
halo = img.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(1.0))
rgba = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px, hp, gp = rgba.load(), halo.load(), img.load()
for j in range(H):
    for i in range(W):
        g = gp[i, j] / 255.0; a_h = min(1.0, hp[i, j] / 255.0 * 1.3) * 0.85
        a = g + a_h * (1 - g)
        if a <= 0: continue
        c = int(round(255 * g / a))       # white over dark halo (premultiplied mix, un-premultiplied)
        px[i, j] = (c, c, c, int(round(255 * a)))
rgba.save(os.path.join(OUT, 'hud.png'))
with open(os.path.join(OUT, 'hud.fnt'), 'w', encoding='utf-8', newline='\n') as f:
    f.write(f'info face="DejaVu Sans Bold" size={SIZE} bold=1 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\n')
    f.write(f'common lineHeight={line_h} base={asc} scaleW={W} scaleH={H} pages=1 packed=0\n')
    f.write('page id=0 file="hud.png"\n')
    f.write(f'chars count={len(entries)}\n')
    for cid, gx, gy, gw, gh, xo, yo, adv in entries:
        f.write(f'char id={cid} x={gx} y={gy} width={gw} height={gh} xoffset={xo} yoffset={yo} xadvance={adv} page=0 chnl=0\n')
print('font:', len(entries), 'glyphs,', f'{W}x{H}', 'line', line_h)
