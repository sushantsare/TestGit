import scene as s
from scene import *
# chest (primary) + front deltoid (secondary) mask on the rest body
n=N0; x=np.abs(V[:,0]); z=V[:,2]
arm=W[:,[i for i,k in enumerate(order) if 'upperarm' in k or 'lowerarm' in k or 'wrist' in k or 'finger' in k]].sum(1)
front=ss(-.05,.35,-n[:,1])
u=np.clip((x-.012)/.175,0,1)
lo=.408+.055*u**2.2; hi=.575-.012*(1-u)
ch=ss(-.006,.010,z-lo)*ss(-.004,.012,hi-z)*ss(.004,.014,x)*(1-ss(.165,.195,x))*front
A=armrest('R')[0]; 
d=np.zeros(len(V))
for sd in 'LR':
    A,E,_,uu,*_r=armrest(sd); t=(V-A)@uu/np.linalg.norm(E-A); near=np.linalg.norm(V-A-np.outer((V-A)@uu,uu),axis=1)<.12
    dd=ss(-.28,-.08,t)*(1-ss(.36,.52,t))*ss(-.1,.35,-n[:,1])*near*(V[:,0]*side(sd)>.15); d=np.maximum(d,dd)
s.MP[:]=np.maximum(ch*(1-d),0); s.MS[:]=d
s.AC[:]=np.c_[x*1.0+0*z, z*.55, np.zeros(len(V))]
S=build((700,900),32); setc(S,1)
for o in bpy.data.objects:
    if o.type=='MESH' and o.name not in('body','shorts','shoes'): o.hide_render=True
b=S.bm.node_tree.nodes; b['PI'].inputs[1].default_value=.95; b['SI'].inputs[1].default_value=.8
bpy.context.scene.view_settings.exposure=.95; S.look((-1.5,-3.6,.45),(0,-.05,.46),140); shot('/tmp/h1.png')
