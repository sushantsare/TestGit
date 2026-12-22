import json, pathlib
from playwright.sync_api import sync_playwright
S=json.load(open('scheme.json'))
AM={'background':'#000000','surface':'#000000','surfaceContainerLowest':'#000000','surfaceContainerLow':'#121212','surfaceContainer':'#1A1A1A','surfaceContainerHigh':'#262626','surfaceContainerHighest':'#303030'}
def h2r(h): h=h.lstrip('#'); return [int(h[i:i+2],16) for i in (0,2,4)]
def r2h(r): return '#%02X%02X%02X'%tuple(max(0,min(255,round(x))) for x in r)
def lerp(a,b,t): return [x+(y-x)*t for x,y in zip(a,b)]
def ladder(sc,level):
    L=[h2r(sc[k]) for k in ('surfaceContainerLow','surfaceContainer','surfaceContainerHigh','surfaceContainerHighest')]
    steps=(level-1)/4; whole=int(steps); frac=steps-whole
    def shift(l):
        hi=[l[3][i]+(l[2][i]-l[1][i]) for i in range(3)]
        return [l[1],l[2],l[3],hi]
    for _ in range(whole): L=shift(L)
    if frac: N=shift(L); L=[lerp(a,b,frac) for a,b in zip(L,N)]
    return [r2h(x) for x in L]
def snippet(sc,level):
    low,cont,high,hst=ladder(sc,level)
    bg=sc['background']; on=sc['onSurface']; onv=sc['onSurfaceVariant']; pri=sc['primary']
    return f'''<div style="background:{bg};width:200px;padding:12px;border-radius:18px;font-family:sans-serif">
<div style="display:flex;gap:6px;margin-bottom:8px"><div style="flex:1;height:34px;border-radius:12px;background:{high};color:{on};font-size:12px;font-weight:700;display:flex;align-items:center;padding-left:8px">Requests</div><div style="flex:1;height:34px;border-radius:12px;background:{high};color:{on};font-size:12px;font-weight:700;display:flex;align-items:center;padding-left:8px">Archived</div></div>
<div style="background:{cont};border-radius:18px;padding:10px">
<div style="color:{on};font-size:13px;font-weight:700">Privacy & security</div><div style="color:{onv};font-size:11px;margin-bottom:8px">App lock, blocked</div>
<div style="color:{on};font-size:13px;font-weight:700">Backup</div><div style="color:{onv};font-size:11px">Last backup: today</div></div>
<div style="margin-top:8px;height:30px;border-radius:15px;background:{high};color:{pri};font-size:12px;font-weight:700;display:flex;align-items:center;justify-content:center">Back up now</div></div>'''
modes=[('Light',S['light']),('Dark',S['dark']),('Pure black',{**S['dark'],**AM})]
rows=''.join(f'<div style="display:flex;gap:10px;align-items:center;margin-bottom:12px"><div style="width:80px;font-weight:700">{n}</div>'+''.join(f'<div>{snippet(sc,l)}</div>' for l in range(1,11))+'</div>' for n,sc in modes)
head='<div style="display:flex;gap:10px;margin-left:90px;margin-bottom:6px">'+''.join(f'<div style="width:224px;text-align:center;font-weight:800;font-size:18px">{l}{" (norm)" if l==1 else ""}</div>' for l in range(1,11))+'</div>'
html=f'<html><body style="margin:0;padding:20px;background:#ddd;font-family:sans-serif;width:2450px"><h1 style="margin:0 0 12px">ChatOne · card contrast levels 1–10</h1>{head}{rows}</body></html>'
f=pathlib.Path('contrast.html').resolve(); f.write_text(html)
with sync_playwright() as p:
    b=p.chromium.launch(); pg=b.new_page(viewport={'width':2500,'height':900},device_scale_factor=1)
    pg.goto(f.as_uri()); pg.screenshot(path='card-contrast-levels.png',full_page=True); b.close()
