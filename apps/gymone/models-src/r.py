from scene import *
import os
S=build((600,750),20); N=37
for i in [0,36,18]+[k for k in range(N) if k not in(0,18,36)]:
    f=f'/home/claude/work/fr/{i:02d}.png'
    if os.path.exists(f): continue
    setc(S,i/(N-1)); shot(f)
