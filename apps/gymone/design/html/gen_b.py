exec(open('gen_a.py').read().split("for n,h in((")[0])
# name: seed, hero bg, hero text, start bg, start text, blob, overrides light, overrides dark
O={'1-cobalt':('2457D6','#2457d6','#ffffff','#ffffff','#00287b','#ffffff',{},{}),
'2-teal':('006B5F','#00594f','#ffffff','#b8f5e6','#00382f','#ffffff',dict(primary='#00594f',secondaryContainer='#b5ebdf',onSecondaryContainer='#00201b'),dict(primary='#7fd9c6',onPrimary='#00382f',secondaryContainer='#1f4f47',onSecondaryContainer='#cdf7ec')),
'3-lime':('A9CF2B','#c9f04a','#171d00','#171d00','#d6f96a','#171d00',dict(primary='#4a6200',secondaryContainer='#d3f16f',onSecondaryContainer='#171d00'),dict(primary='#c9f04a',onPrimary='#263500',secondaryContainer='#3f5200',onSecondaryContainer='#e2ff94')),
'4-graphite':('4F6B8A','#26313d','#ffffff','#9be4ff','#00344a','#9be4ff',dict(primary='#1f5d78',secondaryContainer='#c3e8f8',onSecondaryContainer='#001f2b'),dict(primary='#9be4ff',onPrimary='#00344a',secondaryContainer='#274a5a',onSecondaryContainer='#d3f2ff'))}
def st(sd,d,am,ov):
    s=scheme(sd,d,SchemeTonalSpot if sd!='2457D6' else SchemeFidelity)
    s['onSecondaryContainer']='#dde2ff' if d else '#0d1f55'
    if am: s.update(surface='#000000',surfaceContainerLow='#121212',surfaceContainer='#1a1a1a',surfaceContainerHigh='#262626',surfaceContainerHighest='#303030',outlineVariant='#333333')
    s.update(ov); return ';'.join(f'--{k}:{s[k]}' for k in R)
from pal import SchemeTonalSpot,SchemeFidelity
for n,(sd,bg,tx,sb,stx,bl,ol,od) in O.items():
    h=C.replace('background:var(--primaryContainer)',f'background:{bg}').replace('fill="#fff"',f'fill="{bl}"').replace('position:relative;color:#fff',f'position:relative;color:{tx}').replace('background:#fff;color:#00287b',f'background:{sb};color:{stx}')
    v=f'html{{{st(sd,0,0,ol)}}}html[data-theme=dark]{{{st(sd,1,0,od)}}}html[data-theme=amoled]{{{st(sd,1,1,od)}}}'
    open(f'b/{n}.html','w').write(f'<!DOCTYPE html><html data-theme="light"><meta charset=utf-8><style>{CSS}{v}</style><body>{h}')
