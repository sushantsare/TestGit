"""Warm colour variations of icon 7 (Two friends talking). Usage: python3 icons3.py <out_dir>"""
import sys, pathlib
from shapely.geometry import Polygon
from shapely.ops import unary_union
from playwright.sync_api import sync_playwright
import icons
from icons import smooth, to_path, rrect

b = smooth(unary_union([rrect(47, 46, 83, 74, 13), Polygon([(76, 66), (68, 72), (82, 82)])]), 1.2)
a = smooth(unary_union([rrect(25, 30, 63, 60, 13), Polygon([(30, 52), (40, 58), (26, 68)])]), 1.2)
a = smooth(a.difference(b.buffer(3.2)), 0.4)
PA, PB = to_path(a), to_path(b)

GR = ('<linearGradient id="w1" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FF9A5C"/><stop offset="1" stop-color="#E0452B"/></linearGradient>'
      '<linearGradient id="w2" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#FFB547"/><stop offset="1" stop-color="#E8577E"/></linearGradient>'
      '<linearGradient id="w3" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFC24B"/><stop offset="1" stop-color="#F08A24"/></linearGradient>')

VARS = [
    dict(label='Saffron on cream', bg='#FFF1DD', fa='#E68A1E', fb='#C4511A'),
    dict(label='Coral glow', bg='url(#w1)', fa='#FFE3D3', fb='#FFFFFF'),
    dict(label='Sunset', bg='url(#w2)', fa='#FFF4E2', fb='#FFFFFF'),
    dict(label='Maroon & gold', bg='#5A1622', fa='#FFB547', fb='#FFD98A'),
    dict(label='Mango', bg='#FFE08A', fa='#D9481C', fb='#8E2A12'),
    dict(label='Terracotta', bg='#B84A2E', fa='#FFC9A8', fb='#FFF3E8'),
]

def svg(v, size=108):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}"><defs>{GR}</defs>'
            f'<rect width="108" height="108" fill="{v["bg"]}"/><path d="{PA}" fill="{v["fa"]}"/><path d="{PB}" fill="{v["fb"]}"/></svg>')

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]).resolve()
    icons.svg = svg
    for i, v in enumerate(VARS):
        (out / f'icon-option-7{"abcdef"[i]}.svg').write_text(svg(v))
    html = icons.grid(VARS)
    for i in range(6, 0, -1):
        html = html.replace(f'<div class="lbl">{i} · ', f'<div class="lbl">7{"abcdef"[i-1]} · ')
    html = html.replace('app icon options', 'icon 7 · warm colours')
    f = out / 'icon-options-7-warm.html'; f.write_text(html)
    with sync_playwright() as p:
        br = p.chromium.launch(); pg = br.new_page(viewport={'width': 800, 'height': 900}, device_scale_factor=2)
        pg.goto(f.as_uri()); pg.wait_for_timeout(400)
        pg.screenshot(path=str(out / 'icon-options-7-warm.png'), full_page=True); br.close()
    print('ok')
