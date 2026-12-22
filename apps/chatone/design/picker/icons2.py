"""ChatOne icon batch 2 (6 new ideas). Usage: python3 icons2.py <out_dir>"""
import sys, math, pathlib
from shapely.geometry import Point, Polygon, LineString
from shapely.ops import unary_union
from shapely import affinity
from playwright.sync_api import sync_playwright
import icons
from icons import smooth, to_path, rrect, bubble_round, bubble_square

GRADS = ('<linearGradient id="g3" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2B5CB8"/><stop offset="1" stop-color="#B0479F"/></linearGradient>'
         '<linearGradient id="g4" x1="0" y1="1" x2="1" y2="0"><stop offset="0" stop-color="#1B3F8F"/><stop offset="1" stop-color="#4E8CF0"/></linearGradient>')

def heart(cx, cy, s):
    pts = []
    for i in range(200):
        t = 2 * math.pi * i / 200
        x = 16 * math.sin(t) ** 3
        y = -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))
        pts.append((cx + x * s, cy + y * s))
    return Polygon(pts)

def sparkle(cx, cy, R, r):
    pts = []
    for i in range(8):
        a = math.pi / 4 * i - math.pi / 2
        rr = R if i % 2 == 0 else r
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return smooth(Polygon(pts), 0.6)

def options():
    o = []
    # 7 Twin bubbles (one shape, split by a cut line)
    a = smooth(unary_union([icons.rrect(25, 30, 63, 60, 13), Polygon([(30, 52), (40, 58), (26, 68)])]), 1.2)
    b = smooth(unary_union([icons.rrect(47, 46, 83, 74, 13), Polygon([(76, 66), (68, 72), (82, 82)])]), 1.2)
    cut = b.buffer(3.2).difference(b)
    g = smooth(unary_union([a.difference(cut), b]), 0.4)
    o.append(dict(label='Two friends talking', bg='#FFD6F8', fg='#2B5CB8', path=to_path(g)))
    # 8 @ bubble
    ring = Point(54, 51).buffer(25, 128).difference(Point(54, 51).buffer(17.5, 128))
    gap = Polygon([(54, 51), (92, 47), (92, 92), (78, 92)])
    inner = Point(53, 51).buffer(8.6, 96).difference(Point(53, 51).buffer(3.4, 64))
    stem = LineString([(61.4, 43.5), (61.4, 55), (63.5, 58.5), (67.5, 59.5), (71.8, 57), (74.8, 51.5)]).buffer(3.6, cap_style=1, join_style=1)
    tail = Polygon([(34, 62), (44, 70), (28, 82)])
    g = smooth(unary_union([ring.difference(gap), inner, stem, tail]), 0.8)
    o.append(dict(label='@ username bubble', bg='grad4', fg='#FFFFFF', path=to_path(g)))
    # 9 Voice wave bubble
    hs = [8, 16, 24, 14, 20, 10]
    bars = unary_union([LineString([(37 + i * 6.8, 51 - h / 2), (37 + i * 6.8, 51 + h / 2)]).buffer(2.4, cap_style=1) for i, h in enumerate(hs)])
    g = bubble_round(54, 51, 26).difference(bars)
    o.append(dict(label='Voice wave bubble', bg='#C9F0D4', fg='#0F5131', path=to_path(g)))
    # 10 Sparkle bubble
    g = bubble_square().difference(sparkle(54, 50, 13, 4.2))
    o.append(dict(label='Sparkle bubble', bg='#FFFFFF', fg='url(#g3)', path=to_path(g)))
    # 11 Heart bubble
    g = bubble_round().difference(heart(54, 50, 0.78))
    o.append(dict(label='Heart bubble', bg='grad3', fg='#FFFFFF', path=to_path(g)))
    # 12 Tilted bubble with text lines
    base = bubble_square()
    lines = unary_union([LineString([(38, 43), (70, 43)]).buffer(3, cap_style=1), LineString([(38, 55), (60, 55)]).buffer(3, cap_style=1)])
    g = affinity.rotate(base.difference(lines), -10, origin=(54, 54))
    o.append(dict(label='Tilted note bubble', bg='#FBE29F', fg='#3A3000', path=to_path(g)))
    return o

def svg(opt, size=108):
    bg = {'grad3': 'url(#g3)', 'grad4': 'url(#g4)'}.get(opt['bg'], opt['bg'])
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}"><defs>{GRADS}</defs>'
            f'<rect width="108" height="108" fill="{bg}"/><path d="{opt["path"]}" fill="{opt["fg"]}" fill-rule="evenodd"/></svg>')

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]).resolve()
    icons.svg = svg
    opts = options()
    for i, o in enumerate(opts, 7):
        (out / f'icon-option-{i}.svg').write_text(svg(o))
    html = icons.grid(opts)
    for i in range(6, 0, -1):
        html = html.replace(f'<div class="lbl">{i} · ', f'<div class="lbl">{i + 6} · ')
    html = html.replace('app icon options', 'app icon options · batch 2')
    f = out / 'icon-options-2.html'; f.write_text(html)
    with sync_playwright() as p:
        b = p.chromium.launch(); pg = b.new_page(viewport={'width': 800, 'height': 900}, device_scale_factor=2)
        pg.goto(f.as_uri()); pg.wait_for_timeout(400)
        pg.screenshot(path=str(out / 'icon-options-2.png'), full_page=True); b.close()
    print('ok')
