from playwright.sync_api import sync_playwright
import base64
font=base64.b64encode(open('/home/claude/m13/google_sans_flex.ttf','rb').read()).decode()
def lin(c): return c/12.92 if c<=.04045 else ((c+.055)/1.055)**2.4
def gam(c): c=min(1,max(0,c)); return 12.92*c if c<=.0031308 else 1.055*c**(1/2.4)-.055
def ok(h):
    r,g,b=[lin(int(h[i:i+2],16)/255) for i in(1,3,5)]
    l,m,s=[x**(1/3) for x in(.4122214708*r+.5363325363*g+.0514459929*b,.2119034982*r+.6806995451*g+.1073969566*b,.0883024619*r+.2817188376*g+.6299787005*b)]
    return(.2104542553*l+.793617785*m-.0040720468*s,1.9779984951*l-2.428592205*m+.4505937099*s,.0259040371*l+.7827717662*m-.808675766*s)
def hx(L,a,b):
    l,m,s=(L+.3963377774*a+.2158037573*b)**3,(L-.1055613458*a-.0638541728*b)**3,(L-.0894841775*a-1.291485548*b)**3
    return '#%02X%02X%02X'%tuple(round(255*gam(x)) for x in(4.0767416621*l-3.3077115913*m+.2309699292*s,-1.2684380046*l+2.6097574011*m-.3413193965*s,-.0041960863*l-.7034186147*m+1.707614701*s))
# position on the bar: 0 = bottom, 0.5 = volume 100 % / brightness 50 %, 1 = top
S=[(0,'#4C8DFF'),(.25,'#7CC4FA'),(.5,'#AEE6F0'),(.64,'#FFE08A'),(.76,'#FFB054'),(.88,'#FF7A3D'),(1,'#FF3B30')]
def col(w):
    if w<=0: return S[0][1]
    for (p,c),(q,d) in zip(S,S[1:]):
        if w<=q:
            t=(w-p)/(q-p); return hx(*[x+(y-x)*t for x,y in zip(ok(c),ok(d))])
    return S[-1][1]
G='linear-gradient(to top,'+','.join(f'{col(k/40)} {k*2.5}%' for k in range(41))+')'
def bar(label,frac,c,icon): return f'<div class=h><b style="color:{c}">{label}</b><div class=t><i style="height:{frac*100}%;background:{G};background-size:100% 170px;background-position:bottom"></i></div>{icon}</div>'
sun='<svg viewBox="0 0 24 24"><circle cx=12 cy=12 r=5 fill="#fff"/><g stroke="#fff" stroke-width=2 stroke-linecap=round><path d="M12 1.5v3M12 19.5v3M1.5 12h3M19.5 12h3M4.6 4.6l2 2M17.4 17.4l2 2M4.6 19.4l2-2M17.4 6.6l2-2"/></g></svg>'
vol='<svg viewBox="0 0 24 24"><path fill="#fff" d="M3 9v6h4l5 5V4L7 9z"/><path fill="none" stroke="#fff" stroke-width=2 stroke-linecap=round d="M15.5 8.5a5 5 0 010 7M18 5.5a9 9 0 010 13"/></svg>'
v=''.join(bar(f'{p}%',p/200,col(p/200),vol) for p in(10,50,100,120,140,160,180,200))
d=''.join(bar(f'{p}%',p/100,col(p/100),sun) for p in(5,25,50,60,70,80,90,100))
html=f'''<style>@font-face{{font-family:G;src:url(data:font/ttf;base64,{font})}}*{{box-sizing:border-box}}body{{margin:0;background:#1b2430;font-family:G;color:#fff;padding:28px;width:760px}}
h2{{font-size:24px;font-weight:600;margin:0 0 4px}}p{{margin:0 0 18px;color:#c5ccd3;font-size:17px}}.r{{display:flex;justify-content:space-between;margin-bottom:30px}}
.h{{width:74px;border-radius:28px;background:#0F1512;padding:14px 0;display:flex;flex-direction:column;align-items:center;gap:10px}}.h b{{font-size:17px;font-weight:600}}.t{{width:10px;height:170px;border-radius:5px;background:#ffffff40;display:flex;align-items:flex-end;overflow:hidden}}.t i{{width:100%;display:block}}svg{{width:22px}}</style>
<h2>Volume</h2><p>Coolest at the bottom, light blue at 100%, warmest at the top (200%)</p><div class=r>{v}</div><h2>Brightness</h2><p>Coolest at the bottom, light blue at 50%, warmest at the top (100%)</p><div class=r style="margin:0">{d}</div>'''
with sync_playwright() as p:
    b=p.chromium.launch(); g=b.new_page(viewport=dict(width=760,height=700),device_scale_factor=2); g.set_content(html); g.wait_for_timeout(300); g.screenshot(path='/home/claude/out130/VidOne slider colours.jpg',type='jpeg',quality=92,full_page=True); b.close()
print([col(i/10) for i in range(11)])
