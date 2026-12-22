"""ChatOne icon options batch (6 ideas), each symbol one solid filleted shape.
Usage: python3 icons.py <out_dir>"""
import sys, math, pathlib
from shapely.geometry import Point, Polygon, box, LineString
from shapely.ops import unary_union
from shapely import affinity
from playwright.sync_api import sync_playwright

def smooth(g, r=1.6):
    return g.buffer(r, join_style=1).buffer(-2 * r, join_style=1).buffer(r, join_style=1)

def to_path(g):
    polys = [g] if g.geom_type == 'Polygon' else list(g.geoms)
    d = []
    for p in polys:
        for ring in [p.exterior, *p.interiors]:
            pts = list(ring.coords)
            d.append('M' + ' L'.join(f'{x:.2f},{y:.2f}' for x, y in pts) + 'Z')
    return ' '.join(d)

def rrect(x0, y0, x1, y1, r):
    return box(x0 + r, y0 + r, x1 - r, y1 - r).buffer(r, join_style=1)

def bubble_round(cx=54, cy=51, r=25):
    c = Point(cx, cy).buffer(r, 128)
    tail = Polygon([(cx - 18, cy + 8), (cx - 4, cy + 22), (cx - 24, cy + 31)])
    return smooth(unary_union([c, tail]), 1.4)

def bubble_square():
    b = rrect(28, 28, 80, 72, 16)
    tail = Polygon([(32, 62), (46, 70), (30, 82)])
    return smooth(unary_union([b, tail]), 1.4)

def digit_one(cx, cy, h=26, w=6.5):
    stem = rrect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, w / 2)
    flag = LineString([(cx + w / 4, cy - h / 2 + 2), (cx - 8, cy - h / 2 + 9)]).buffer(w / 2, cap_style=1)
    return smooth(unary_union([stem, flag]), 0.8)

def dots(cx, cy, gap=11, r=4):
    return unary_union([Point(cx + i * gap, cy).buffer(r, 64) for i in (-1, 0, 1)])

def cookie(cx=54, cy=52, R=25, lobes=9, amp=2.6):
    pts = []
    for i in range(360):
        a = math.radians(i)
        rr = R + amp * math.cos(lobes * a)
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return Polygon(pts)

def options():
    o = []
    # 1 Bubble with a "1"
    g = bubble_round().difference(digit_one(55, 51))
    o.append(dict(label='Bubble with a 1', bg='#D9E2FF', fg='#2B5CB8', path=to_path(g)))
    # 2 C-shaped bubble on blue gradient
    ring = Point(54, 51).buffer(25, 128).difference(Point(54, 51).buffer(14, 128))
    cut = Polygon([(54, 51), (90, 33), (90, 69)])
    tail = Polygon([(36, 60), (46, 70), (28, 80)])
    g = smooth(unary_union([ring.difference(cut), tail]), 1.2)
    o.append(dict(label='Open C bubble', bg='grad', fg='#FFFFFF', path=to_path(g)))
    # 3 Keyhole bubble (private)
    hole = smooth(unary_union([Point(54, 46).buffer(6.5, 64), Polygon([(50.5, 48), (57.5, 48), (59.5, 62), (48.5, 62)])]), 0.8)
    g = bubble_square().difference(hole)
    o.append(dict(label='Private bubble', bg='#001A43', fg='#AFC6FF', path=to_path(g)))
    # 4 Expressive cookie shape with three dots
    tail = Polygon([(36, 64), (46, 72), (29, 82)])
    g = smooth(unary_union([cookie(), tail]), 1.0).difference(dots(54, 52))
    o.append(dict(label='Cookie bubble', bg='#FFD6F8', fg='#6B2D6E', path=to_path(g)))
    # 5 Smiling bubble
    smile = LineString([(43 + i * 0.5, 54 + 7 * math.sin(math.pi * i / 44)) for i in range(45)]).buffer(2.6, cap_style=1)
    eyes = unary_union([Point(46, 45).buffer(3.2, 64), Point(62, 45).buffer(3.2, 64)])
    g = bubble_round().difference(unary_union([smile, eyes]))
    o.append(dict(label='Friendly smile', bg='#FFFFFF', fg='#2B5CB8', path=to_path(g)))
    # 6 Two-tone ring on black
    ring = Point(54, 51).buffer(25, 128).difference(Point(54, 51).buffer(17, 128))
    tail = Polygon([(36, 64), (44, 70), (28, 82)])
    g = smooth(unary_union([ring, tail]), 1.0)
    o.append(dict(label='Glow ring', bg='#000000', fg='grad2', path=to_path(g)))
    return o

def svg(opt, size=108):
    defs = ('<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3F7AE0"/><stop offset="1" stop-color="#1B3F8F"/></linearGradient>'
            '<linearGradient id="g2" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#AFC6FF"/><stop offset="1" stop-color="#FFB0F2"/></linearGradient></defs>')
    bg = 'url(#g)' if opt['bg'] == 'grad' else opt['bg']
    fg = 'url(#g2)' if opt['fg'] == 'grad2' else opt['fg']
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="{size}" height="{size}">{defs}'
            f'<rect width="108" height="108" fill="{bg}"/><path d="{opt["path"]}" fill="{fg}" fill-rule="evenodd"/></svg>')

def grid(opts):
    cells = ''
    for i, o in enumerate(opts, 1):
        s = svg(o)
        cells += f'''<div class="cell"><div class="lbl">{i} · {o["label"]}</div>
<div class="big">{s.replace('width="108" height="108"', 'width="200" height="200"')}</div>
<div class="wall"><div class="pv"><div class="m circ">{s.replace('width="108" height="108"', 'width="108" height="108" style="flex:none"')}</div><span>ChatOne</span></div>
<div class="pv"><div class="m sq">{s.replace('width="108" height="108"', 'width="108" height="108" style="flex:none"')}</div><span>ChatOne</span></div></div></div>'''
    return f'''<html><head><style>
@font-face{{font-family:RF;src:url(file:///home/claude/handoff/chat-app/design/fonts/roboto-flex-latin-wght-normal.woff2)}}
body{{margin:0;padding:20px;background:#F9F9FF;font-family:RF;width:760px}}
h1{{font-size:26px;margin:4px 6px 14px;color:#191C20}}
.g{{display:grid;grid-template-columns:1fr 1fr;gap:16px}}
.cell{{background:#fff;border-radius:24px;padding:16px;border:1px solid #E1E2EC}}
.lbl{{font-size:20px;font-weight:700;color:#191C20;margin-bottom:12px}}
.big{{display:flex;justify-content:center}}.big svg{{border-radius:44px;box-shadow:0 2px 8px rgba(0,0,0,.15)}}
.wall{{margin-top:14px;border-radius:16px;height:150px;background:linear-gradient(135deg,#7FA1C9,#C99AB8);display:flex;justify-content:space-around;align-items:center}}
.pv{{display:flex;flex-direction:column;align-items:center;gap:6px;color:#fff;font-size:14px;font-weight:600;text-shadow:0 1px 2px rgba(0,0,0,.4)}}
.m{{width:72px;height:72px;overflow:hidden;display:flex;align-items:center;justify-content:center}}
.circ{{border-radius:50%}}.sq{{border-radius:20px}}
</style></head><body><h1>ChatOne · app icon options</h1><div class="g">{cells}</div></body></html>'''

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]).resolve(); out.mkdir(parents=True, exist_ok=True)
    opts = options()
    for i, o in enumerate(opts, 1):
        (out / f'icon-option-{i}.svg').write_text(svg(o))
    f = out / 'icon-options.html'; f.write_text(grid(opts))
    with sync_playwright() as p:
        b = p.chromium.launch(); pg = b.new_page(viewport={'width': 800, 'height': 900}, device_scale_factor=2)
        pg.goto(f.as_uri()); pg.wait_for_timeout(400)
        pg.screenshot(path=str(out / 'icon-options.png'), full_page=True); b.close()
    print('ok')
