import scene as s
from scene import *
TR=MP.copy(); TAC=AC.copy(); n=N0; x=np.abs(V[:,0]); z=V[:,2]; Zr=np.zeros(len(V))
arm=W[:,[i for i,k in enumerate(order) if any(a in k for a in('upperarm','lowerarm','wrist','finger','metac'))]].sum(1)
fr=ss(-.05,.35,-n[:,1]); bk=ss(-.05,.35,n[:,1])
bi=Zr.copy(); de=Zr.copy(); bac=np.zeros((len(V),3))
R0=pose(.5)[2]
for sd in 'LR':
    A,E,_,u,*_r=armrest(sd); L=np.linalg.norm(E-A); t=(V-A)@u/L; r=V-A-np.outer((V-A)@u,u); near=(np.linalg.norm(r,axis=1)<.11)&(V[:,0]*side(sd)>.14)
    b=R0['upperarm02.'+sd].T@Y; b=unit(b-u*(b@u)); la=np.cross(u,b); ph=np.degrees(np.arctan2(r@la,r@b)); fa=180-np.abs(ph)
    m=ss(-4,10,62*ss(.25,.45,t)*(1-.5*ss(.7,.95,t))-fa)*ss(.27,.36,t)*(1-ss(.86,.95,t))*near; bi=np.maximum(bi,m)
    bac[near]=np.c_[t*L,np.radians(ph)*.05,np.zeros(len(V))][near]
    de=np.maximum(de,ss(-.30,-.12,t)*(1-ss(.34,.52,t))*near*ss(.02,.06,(V[:,2]-.40)))
u=np.clip((x-.012)/.175,0,1); chest=ss(-.006,.010,z-(.408+.055*u**2.2))*ss(-.004,.012,.575-.012*(1-u)-z)*ss(.004,.014,x)*(1-ss(.165,.195,x))*fr*(1-de)
lat=ss(-.01,.012,z-(.20+.0*x))*ss(-.01,.012,.50-.10*x-z)*bk*(1-ss(.17,.20,x))*(arm<.4)*ss(.008,.02,x-.35*np.maximum(.27-z,0)*0)*ss(-.01,.02,x-(.13-(z-.20)*1.6))
quad=ss(-.32,-.27,z)*(1-ss(-.02,.02,z))*fr*(arm<.2)
row=(np.mod((z-.17)/.066,1)); core=ss(.17,.18,z)*(1-ss(.385,.40,z))*fr*(1-ss(.066,.076,x))*ss(.003,.008,x)*(1-.8*np.exp(-((row-.02)/.06)**2)-.8*np.exp(-((row-1.02)/.06)**2)).clip(0,1)
flat=np.c_[x,z*.55,Zr]; up=np.c_[z,x*.8,Zr]
S=build((420,420),20); setc(S,.55)
for o in bpy.data.objects:
    if o.type=='MESH' and o.name not in('body','shorts','shoes'): o.hide_render=True
bpy.context.scene.view_settings.exposure=.9; nb=S.bm.node_tree.nodes; nb['PI'].inputs[1].default_value=.95; nb['SI'].inputs[1].default_value=0
def put(k,a): S.body.data.attributes[k].data.foreach_set('vector' if a.ndim==2 else 'value',a[S.ids].astype(np.float32).ravel())
F_=((-1.3,-3.2,.45),); 
J=[('back',lat,flat,(-1.2,3.5,.55),(0,.02,.40),110,1),('shoulders',de,flat,(-2.4,-2.6,.6),(0,-.05,.50),120,.6),('biceps',bi,bac,(-2.6,-2.6,.55),(-.08,-.12,.40),120,.0),('triceps',TR,TAC,(-2.7,2.7,.55),(-.08,-.03,.42),120,.9),('legs',quad,up,(-1.6,-3.4,-.1),(0,-.02,-.22),85,.9),('core',core,flat,(-.9,-3.5,.4),(0,-.03,.30),115,1)]
for k,m,ac,loc,to,ln,c in J:
    setc(S,c); nb['PI'].inputs[1].default_value=.95; nb['EM'].inputs[1].default_value=.1; nb['SI'].inputs[1].default_value=0
    put('mp',m); put('ac',ac); S.body.data.update()
    for q in S.sh.data.materials[0].node_tree.nodes:
        if q.type=='MATH' and q.operation=='GREATER_THAN': q.inputs[1].default_value=-.02 if k=='legs' else -.17
    S.look(loc,to,ln); shot(f'/home/claude/handoff/gymone/design/html/img/{k}.png')
