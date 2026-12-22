import sys,math; sys.path.insert(0,'/home/claude/work')
from pal import scheme
from PIL import Image
im=Image.open('/tmp/h1.png'); im=im.crop(im.getbbox()); print(im.size); im.save('img/push.webp',quality=92)
R=['surface','surfaceContainerLow','surfaceContainer','surfaceContainerHigh','surfaceContainerHighest','onSurface','onSurfaceVariant','outlineVariant','primary','onPrimary','primaryContainer','onPrimaryContainer','secondaryContainer','onSecondaryContainer']
def vars(d,am=0):
    s=scheme('2457D6',d)
    s['onSecondaryContainer']='#dde2ff' if d else '#0d1f55'
    if am: s.update(surface='#000000',surfaceContainerLow='#121212',surfaceContainer='#1a1a1a',surfaceContainerHigh='#262626',surfaceContainerHighest='#303030',outlineVariant='#333333')
    return ';'.join(f'--{k}:{s[k]}' for k in R)
CSS=f'''@font-face{{font-family:GS;src:url(../fonts/gs.woff2);font-weight:1 1000}}@font-face{{font-family:MS;src:url(../fonts/ms.woff2);font-weight:100 700}}
html{{{vars(0)}}}html[data-theme=dark]{{{vars(1)}}}html[data-theme=amoled]{{{vars(1,1)}}}
*{{box-sizing:border-box;margin:0}}body{{width:360px;height:800px;overflow:hidden;background:var(--surface);color:var(--onSurface);font-family:GS;position:relative}}
.t{{font-size:calc(var(--s)*1px*var(--font-scale,1))}}
.ms{{font-family:MS;font-size:24px;line-height:24px;width:24px;height:24px;overflow:hidden;font-feature-settings:"liga";font-variation-settings:"FILL" 0,"wght" 500;flex:none;display:block}}.f{{font-variation-settings:"FILL" 1,"wght" 500}}
.sb{{height:28px;display:flex;justify-content:space-between;align-items:center;padding:0 20px;font-weight:600}}.sb .ms{{font-size:16px;width:16px;height:16px;line-height:16px}}
.bar{{height:60px;display:flex;align-items:center;justify-content:space-between;padding:0 8px 0 16px}}.ib{{width:48px;height:48px;display:grid;place-items:center}}
.wk{{margin:0 16px 12px;background:var(--surfaceContainer);display:flex;flex-direction:column;gap:10px;padding:14px 16px}}
.wk .r{{display:flex;gap:8px}}.b{{height:40px;border-radius:20px;display:grid;place-items:center;font-weight:600;flex:1;--s:14}}
.ton{{background:var(--secondaryContainer);color:var(--onSecondaryContainer)}}.out{{border:1px solid var(--outlineVariant);color:var(--primary)}}
.start{{background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center;gap:8px;font-weight:600}}
.nav{{position:absolute;bottom:0;left:0;right:0;height:88px;background:var(--surfaceContainer);display:flex;padding:6px 8px 24px}}.nav>div{{flex:1;display:flex;flex-direction:column;align-items:center;gap:2px;--s:12;font-weight:500;color:var(--onSurfaceVariant)}}.nav .p{{width:56px;height:32px;border-radius:16px;display:grid;place-items:center}}.nav .on{{color:var(--onSurface);font-weight:700}}.nav .on .p{{background:var(--secondaryContainer);color:var(--onSecondaryContainer)}}
.gh{{position:absolute;bottom:8px;left:126px;width:108px;height:4px;border-radius:2px;background:var(--onSurface)}}
.list{{margin:0 16px;display:flex;flex-direction:column}}.row{{background:var(--surfaceContainer);height:64px;padding:0 16px;display:flex;align-items:center;justify-content:space-between}}.row b{{font-weight:600;display:block;--s:16}}.mut{{color:var(--onSurfaceVariant);--s:14}}
.hd{{margin:14px 16px 8px;font-weight:600;--s:16}}'''
def cookie(n,a,r=50):
    p=[]
    for i in range(361):
        t=math.radians(i); q=r*(1-a+a*math.cos(n*t)); p.append(f'{50+q*math.sin(t):.2f},{50-q*math.cos(t):.2f}')
    return 'M'+'L'.join(p)+'Z'
rows=[('Barbell bench press','3 sets, 6 to 8 reps','50 kg'),('Incline dumbbell press','3 sets, 8 to 10 reps','18 kg'),('Cable fly','3 sets, 12 reps','15 kg'),('Seated dumbbell press','3 sets, 8 to 10 reps','16 kg')]
def rowh(rad,gap,inner): 
    h=''
    for i,(a,b,c) in enumerate(rows):
        br=f'{rad if i==0 else inner}px {rad if i==0 else inner}px {inner}px {inner}px'
        h+=f'<div class="row" style="border-radius:{br};margin-bottom:{gap}px"><div><b class="t">{a}</b><span class="t mut">{b}</span></div><span class="t mut" style="font-variant-numeric:tabular-nums">Last {c}</span></div>'
    return h
nav='<div class="nav">'+''.join(f'<div class="{"on" if i==0 else ""}"><span class="p"><span class="ms {"f" if i==0 else ""}">{ic}</span></span><span class="t">{n}</span></div>' for i,(ic,n) in enumerate([('today','Today'),('calendar_month','Plan'),('exercise','Exercises'),('monitoring','Progress')]))+'</div><div class="gh"></div>'
top=lambda st:f'<div class="sb t" style="--s:13"><span>6:04</span><span style="display:flex;gap:4px"><span class="ms f">wifi</span><span class="ms f">battery_full</span></span></div><div class="bar"><span class="t" style="{st}">Today</span><span class="ib"><span class="ms">settings</span></span></div>'
wk=lambda r,bs='':f'<div class="wk" style="border-radius:{r}px"><div><b class="t" style="--s:16;font-weight:600;display:block">Same plan this week?</b><span class="t mut">Last week: 5 of 6 workouts done</span></div><div class="r"><div class="b ton t" style="{bs}">Continue</div><div class="b out t" style="{bs}">Change</div></div></div>'
fig=lambda st,h:f'<img src="../img/push.webp" style="position:absolute;height:{h}px;{st}">'
A=top('--s:22;font-weight:500')+wk(16)+f'''<div style="margin:0 16px;height:220px;border-radius:16px;background:var(--surfaceContainer);position:relative;overflow:hidden;padding:20px 16px">
<b class="t" style="--s:28;font-weight:600;display:block">Push</b><div class="t mut" style="width:150px;margin-top:4px">Chest, shoulders and triceps</div><div class="t mut" style="margin-top:8px">6 exercises, 60 min</div>{fig("right:-6px;top:14px",250)}
<div class="start t" style="--s:16;position:absolute;left:16px;bottom:16px;height:48px;border-radius:24px;width:150px">Start</div></div><div class="hd t">Exercises</div><div class="list">{rowh(16,1,0)}</div>'''+nav
B=top('--s:28;font-weight:600')+wk(20)+f'''<div style="margin:0 16px;height:248px;border-radius:28px;background:var(--secondaryContainer);color:var(--onSecondaryContainer);position:relative;overflow:hidden;padding:20px">
<svg viewBox="0 0 100 100" style="position:absolute;width:250px;right:-46px;top:6px"><path d="{cookie(9,.07)}" fill="var(--primaryContainer)" opacity=".9"/></svg>{fig("right:-22px;top:14px",290)}
<b class="t" style="--s:45;line-height:1.05;font-weight:700;display:block;position:relative">Push</b><div class="t" style="--s:14;width:128px;margin-top:6px;position:relative">Chest, shoulders and triceps</div><div class="t" style="--s:14;margin-top:8px;position:relative">6 exercises<br>60 min</div>
<div class="start t" style="--s:16;position:absolute;left:20px;bottom:20px;height:56px;border-radius:28px;width:148px"><span class="ms f">play_arrow</span>Start</div></div><div class="hd t">Exercises</div><div class="list">{rowh(20,3,6)}</div>'''+nav
C=f'''<div style="position:absolute;left:0;right:0;top:0;height:416px;background:var(--primaryContainer);border-radius:0 0 48px 48px;overflow:hidden">
<svg viewBox="0 0 100 100" style="position:absolute;width:372px;right:-92px;top:64px"><path d="{cookie(12,.06)}" fill="#fff" opacity=".11"/></svg>{fig("right:-40px;top:92px",400)}</div><div style="position:relative;color:#fff">'''+top('--s:22;font-weight:600')+f'''<div style="padding:6px 20px;height:328px;position:relative;font-variation-settings:'ROND' 100"><b class="t" style="--s:76;line-height:.95;font-weight:900;display:block;letter-spacing:-2px">Push</b><div class="t" style="--s:16;font-weight:500;width:140px;margin-top:10px">Chest, shoulders and triceps</div><div class="t" style="--s:16;font-weight:500;margin-top:10px">6 exercises<br>60 min</div>
<div class="start t" style="--s:24;position:absolute;left:20px;bottom:24px;height:80px;border-radius:28px;width:176px;background:#fff;color:#00287b;font-weight:800"><span class="ms f" style="font-size:32px;width:32px;height:32px;line-height:32px">play_arrow</span>Start</div></div></div>
<div style="height:14px"></div>'''+wk(28,'height:44px;border-radius:14px')+f'<div class="list" style="margin-top:2px">{rowh(28,3,8)}</div>'+nav
for n,h in(('1-calm',A),('2-balanced',B),('3-lively',C)): open(f'a/{n}.html','w').write(f'<!DOCTYPE html><html data-theme="light"><meta charset=utf-8><meta name=viewport content="width=device-width"><style>{CSS}</style><body>{h}')
