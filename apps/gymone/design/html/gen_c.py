exec(open('gen_b.py').read().split("for n,(sd")[0])
from materialyoucolor.hct import Hct
sd,_,_,_,_,_,ol,od=O['4-graphite']
STEP={'light':-2.0,'dark':5.0,'amoled':5.5}
def tone(hx,dt):
    h=Hct.from_int(int('ff'+hx[1:],16)); return '#%06x'%(Hct.from_hct(h.hue,h.chroma,max(0,min(100,h.tone+dt))).to_int()&0xffffff)
def T(mode): return dict(x.split(':') for x in st(sd,int(mode!='light'),int(mode=='amoled'),ol if mode=='light' else od).replace('--','').split(';'))
def lv(mode,n):
    t=T(mode); d=STEP[mode]*.25*(n-1)
    for k in('surfaceContainerLow','surfaceContainer','surfaceContainerHigh','surfaceContainerHighest'): t[k]=tone(t[k],d)
    return t
if __name__=='__main__':
    ch=lambda n,on:f'<div class="t" style="--s:14;font-weight:600;height:40px;padding:0 16px;border-radius:{12 if on else 20}px;display:grid;place-items:center;background:var(--{"secondaryContainer" if on else "surfaceContainerHigh"});color:var(--{"onSecondaryContainer" if on else "onSurfaceVariant"})">{n}</div>'
    L=[('Lat pulldown','Back, machine','Tue'),('Barbell row','Back, barbell','Tue'),('Seated cable row','Back, cable','Tue'),('Pull-up','Back, bodyweight','Thu')]
    b='<div style="height:14px"></div><div class="t" style="--s:22;font-weight:600;padding:0 16px 12px">Exercises</div><div style="margin:0 16px 12px;height:56px;border-radius:28px;background:var(--surfaceContainerHigh);display:flex;align-items:center;gap:12px;padding:0 16px;color:var(--onSurfaceVariant)"><span class="ms">search</span><span class="t" style="--s:16">Search exercises</span></div><div style="display:flex;gap:8px;padding:0 16px 12px">'+ch('All',0)+ch('Chest',0)+ch('Back',1)+ch('Legs',0)+'</div><div class="list">'
    for i,(a,m,dy) in enumerate(L):
        r=f'{28 if i==0 else 8}px {28 if i==0 else 8}px {28 if i==3 else 8}px {28 if i==3 else 8}px'
        b+=f'<div class="row" style="height:72px;margin-bottom:3px;border-radius:{r};padding-right:12px"><div><b class="t">{a}</b><span class="t mut">{m}, {dy}</span></div><div style="width:48px;height:48px;border-radius:24px;background:var(--surfaceContainerHigh);display:grid;place-items:center"><span class="ms">add</span></div></div>'
    b+='</div>'+nav.replace('class="on"','class="q"').replace('class="nav"','class="nav" style="background:var(--surfaceContainerHigh)"')
    for n in range(1,11):
        v=''.join(f'html[data-theme={m}]{{'+';'.join(f'--{k}:{x}' for k,x in lv(m,n).items())+'}' for m in STEP)
        open(f'c/{n:02d}.html','w').write(f'<!DOCTYPE html><html data-theme="light"><meta charset=utf-8><style>{CSS}{v}body{{height:640px}}</style><body>{b}')
    for m in STEP: print(m,[ (lv(m,n)['surfaceContainer'],lv(m,n)['surfaceContainerHigh']) for n in(1,5,10)])
