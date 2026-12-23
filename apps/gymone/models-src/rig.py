"""One body for every exercise: pose by targets (IK), muscle masks, gym equipment, camera and lights. Floor is z=0, he faces -Y, his left is +X."""
import os
import scene as s0
from scene import *
from mathutils import Matrix, Vector
HC=np.array([0,0.,.05]); OFF=.831; STAND=HC[2]+OFF; ANK=.084
def xf(P,n,x): return P.pt(n,x)
GOFF={}
_P,_g,_w=pose(1)
for s in 'LR':
    pts=[_P.pt(f'finger{i}-{j}.{s}',hd(f'finger{i}-{j}.{s}')) for i in(2,3,4,5) for j in(1,2,3)]
    GOFF[s]=_w['wrist.'+s].T@(np.mean(pts,0)-_P.pt('wrist.'+s,hd('wrist.'+s)))
AR={s:armrest(s) for s in 'LR'}
LEG={s:(hd('upperleg01.'+s),hd('lowerleg01.'+s),hd('foot.'+s)) for s in 'LR'}
def V3(*a): return np.array(a,float)
def lerp(a,b,t): return np.asarray(a,float)*(1-t)+np.asarray(b,float)*t
def swing(a,b):
    a,b=unit(a),unit(b); ax=np.cross(a,b); n=np.linalg.norm(ax)
    return np.eye(3) if n<1e-6 else rot(ax,np.degrees(np.arctan2(n,a@b)))
def bone2(A,T,l1,l2,pole):
    d=T-A; D=np.linalg.norm(d); e=d/max(D,1e-9); D=np.clip(D,abs(l1-l2)+.03,(l1+l2)*.9985)
    k=np.asarray(pole,float); k=unit(k-e*(k@e)); a=(l1*l1-l2*l2+D*D)/(2*D); b=np.sqrt(max(l1*l1-a*a,0))
    J=A+e*a+k*b; W2=A+e*D; return J,W2,unit(np.cross(k,e))
def solve(sp):
    pR,tR=sp['pR'],sp['tR']; hR=sp.get('hR',tR); w={'root':pR,'pelvis.L':pR,'pelvis.R':pR}
    for n,t in(('spine05',.15),('spine04',.35),('spine03',.55),('spine02',.8),('spine01',1.)): w[n]=slerpR(pR,tR,t)
    for n,t in(('neck01',.3),('neck02',.55),('neck03',.8),('head',1.)): w[n]=slerpR(tR,hR,t)
    pel=np.asarray(sp['pel'],float); root=pel-pR@HC; h_=hd('root'); fk=root-h_+pR@h_   # joints turn about the root bone's head
    # ---- legs
    for s in 'LR':
        m=side(s); L=sp['leg'][s]; h0,k0,a0=LEG[s]; hip=pR@h0+root; l1=np.linalg.norm(k0-h0); l2=np.linalg.norm(a0-k0)
        if 'a' in L: K,Aa,hx=bone2(hip,np.asarray(L['a'],float),l1,l2,L.get('pole',(m*.25,-1,0))); th=unit(K-hip); sh=unit(Aa-K)
        else:
            th,sh=unit(L['t']),unit(L['s']); hx=L.get('hx'); hx=unit(np.cross(L.get('pole',-pR@Y),th)) if hx is None else hx
        Rt=align(unit(k0-h0),X,th,hx); Rs=align(unit(a0-k0),X,sh,hx); fR=L.get('fR'); fR=Rs@rot(X,L.get('pt',0)) if fR is None else fR
        w['upperleg01.'+s]=slerpR(pR,Rt,.7); w['upperleg02.'+s]=Rt; w['lowerleg01.'+s]=w['lowerleg02.'+s]=Rs; w['foot.'+s]=fR
        if 'toe' in L:
            for n in order:
                if n.startswith('toe') and n.endswith(s) and n.split('-')[1][0]=='1': w[n]=L['toe']
    # ---- arms
    ch=w['spine01']
    for s in 'LR':
        m=side(s); a=sp['arm'][s]; A0,E0,W0,u0,f0,h0,d0,ix0,p0,sg=AR[s]; l1=np.linalg.norm(E0-A0); l2=np.linalg.norm(W0-E0)
        u=unit(a.get('u',ch@V3(m*.2,0,-1))); f=u; Rc=ch; Rsh=ch
        for it in range(6):
            loc=ch.T@u; el=np.degrees(np.arccos(np.clip(-loc[2],-1,1))); cu,cf=a.get('clav',(0,0))
            up=np.clip((el-35)*.27,0,34)+cu; fw=np.clip(-loc[1],-.6,1)*13+cf
            Rc=ch@rot(Z,-m*fw)@rot(Y,-m*up)
            sw=swing(ch@u0,u)@ch; Rsh=slerpR(Rc,sw,.30)
            P=Pose(B,order); # FK along spine to the shoulder
            Rp=np.eye(3);Tp=fk
            for n in chain['upperarm01.'+s]:
                hh=B[n][1]; R=w[n] if n in w and not n.startswith(('clav','shoulder')) else (Rc if n.startswith('clav') else Rsh if n.startswith('shoulder') else Rp)
                if n.startswith('upperarm'): A=Rp@hh+Tp; break
                Tp=(Rp@hh+Tp)-R@hh; Rp=R
            if 'u' in a:
                f=unit(a['f']); hx=np.cross(u,f); hx=unit(hx) if np.linalg.norm(hx)>.08 else unit(-np.cross(unit(l1*u+l2*f),a.get('pole',ch@Y)))
                E_=A+u*l1; Wp=E_+f*l2; th=a['th'](f) if callable(a['th']) else np.asarray(a['th'],float); ho=np.asarray(a.get('ho',f),float); ho=unit(ho-unit(th)*(ho@unit(th))) if 'ho' not in a else unit(ho); th=unit(th-ho*(th@ho)); RH=align(d0,ix0,ho,th); break_=True
            else:
                if 'w' in a: ho=unit(a['ho']); pn=unit(a['pn']); th=unit(np.cross(pn,ho)*sg); RH=align(d0,ix0,ho,th); T=np.asarray(a['w'],float)
                else:
                    G=np.asarray(a['g'],float); th=a['th'](f) if callable(a['th']) else np.asarray(a['th'],float); th=unit(th); ho=a.get('ho'); ho=f if ho is None else ho(f) if callable(ho) else np.asarray(ho,float)
                    ho=unit(ho-th*(ho@th)); RH=align(d0,ix0,ho,th); T=G-RH@GOFF[s]
                E_,Wp,k=bone2(A,T,l1,l2,a['pole']); u=unit(E_-A); f=unit(Wp-E_); hx=-k*-1; hx=-unit(np.cross(unit(Wp-A),np.asarray(a['pole'],float)-0))
        # hinge sign: rest hinge is cross(u,f)
        RU=align(u0,h0,u,hx); RA=align(f0,h0,f,hx); R1=align(f0,ix0,f,th)
        sw=swing(ch@u0,u)@ch
        w['clavicle.'+s]=Rc; w['shoulder01.'+s]=Rsh; w['upperarm01.'+s]=slerpR(sw,RU,.5); w['upperarm02.'+s]=RU
        w['lowerarm01.'+s]=slerpR(RA,R1,.25); w['lowerarm02.'+s]=slerpR(RA,R1,.7); w['wrist.'+s]=RH
        pn=RH@p0; hand=a.get('hand','fist'); ax=np.cross(ho,pn)
        if hand=='fist':
            for i in(2,3,4,5):
                for j,g in((1,58),(2,142),(3,205)): b=f'finger{i}-{j}.{s}'; w[b]=align(tl(b)-hd(b),ix0,rot(ax,g)@ho,th)
            for j,v in((1,(.50,.40,.78)),(2,(.86,.02,.62)),(3,(.95,-.32,.10))): b=f'finger1-{j}.{s}'; w[b]=align(tl(b)-hd(b),p0,v[0]*ho+v[1]*th+v[2]*pn,-ho+pn*.3)
        elif hand=='flat':
            for i in(2,3,4,5):
                sp_=(3.5-i)*.10
                for j in(1,2,3): b=f'finger{i}-{j}.{s}'; w[b]=align(tl(b)-hd(b),ix0,ho+th*sp_,th)
    P=Pose(B,order).solve(w,{},fk); P.w=w
    G={}
    for s in 'LR': G[s]=P.pt('wrist.'+s,hd('wrist.'+s))+w['wrist.'+s]@GOFF[s]; G['ax'+s]=w['wrist.'+s]@AR[s][7]; G['w'+s]=P.pt('wrist.'+s,hd('wrist.'+s)); G['e'+s]=P.pt('lowerarm01.'+s,hd('lowerarm01.'+s)); G['s'+s]=P.pt('upperarm01.'+s,hd('upperarm01.'+s)); G['a'+s]=P.pt('foot.'+s,hd('foot.'+s)); G['k'+s]=P.pt('lowerleg01.'+s,hd('lowerleg01.'+s))
    G['T']=lambda x,b='spine01':P.pt(b,np.asarray(x,float))
    return P,G
chain={}
for s in 'LR':
    c=[];n='upperarm01.'+s
    while n: c.append(n); n=B[n][0]
    chain['upperarm01.'+s]=c[::-1]
# ------------------------------------------------------------------ muscles (on the rest body)
def musclelib():
    n=N0; x=np.abs(V[:,0]); z=V[:,2]; y=V[:,1]; O=np.zeros(len(V)); M={}
    arm=W[:,[i for i,k in enumerate(order) if any(a in k for a in('upperarm','lowerarm','wrist','finger','metac'))]].sum(1)
    leg=W[:,[i for i,k in enumerate(order) if any(a in k for a in('upperleg','lowerleg','foot','toe'))]].sum(1)
    fr=ss(-.05,.35,-n[:,1]); bk=ss(-.05,.35,n[:,1]); flat=np.c_[x,z*.55,O]; up=np.c_[z,x*.8,O]
    TR,FO,TAC=s0.MP.copy(),s0.MS.copy(),s0.AC.copy()
    bi,df,dm,dr=O.copy(),O.copy(),O.copy(),O.copy(); bac=np.zeros((len(V),3)); dac=np.zeros((len(V),3)); R0=pose(.5)[2]
    for sd in 'LR':
        A,E,_,u,*_r=armrest(sd); L=np.linalg.norm(E-A); t=(V-A)@u/L; r=V-A-np.outer((V-A)@u,u); near=(np.linalg.norm(r,axis=1)<.12)&(V[:,0]*side(sd)>.14)
        b=R0['upperarm02.'+sd].T@Y; b=unit(b-u*(b@u)); la=np.cross(u,b)*1.; ph=np.degrees(np.arctan2(r@la,r@b)); fa=180-np.abs(ph)
        m=ss(-4,10,62*ss(.25,.45,t)*(1-.5*ss(.7,.95,t))-fa)*ss(.27,.36,t)*(1-ss(.86,.95,t))*near; bi=np.maximum(bi,m); bac[near]=np.c_[t*L,np.radians(ph)*.05,O][near]
        rh=r/np.maximum(np.linalg.norm(r,axis=1,keepdims=True),1e-9); od=X*side(sd)+Z*.6; od=unit(od-u*(od@u)); de=ss(-.30,-.12,t)*(1-ss(.34,.52,t))*near*ss(.02,.06,z-.40)*ss(-.62,-.35,rh@od); dac[near]=np.c_[t*L,np.radians(ph)*.06,O][near]
        ny=n[:,1]; df=np.maximum(df,de*ss(.22,.40,-ny)); dr=np.maximum(dr,de*ss(.22,.40,ny)); dm=np.maximum(dm,de*(1-ss(.35,.62,np.abs(ny))))
    de=np.maximum(np.maximum(df,dr),dm)
    q=np.clip((x-.012)/.175,0,1); chest=ss(-.006,.010,z-(.408+.055*q**2.2))*ss(-.004,.012,.575-.012*(1-q)-z)*ss(.004,.014,x)*(1-ss(.165,.195,x))*fr*(1-df)
    uch=chest*ss(.482,.502,z+.10*(x-.09))
    lat=ss(-.01,.012,z-.20)*ss(-.01,.012,.50-.10*x-z)*bk*(1-ss(.17,.20,x))*(arm<.4)*ss(-.01,.02,x-(.13-(z-.20)*1.6))
    trap=ss(-.01,.012,z-(.36+.9*np.maximum(x-.05,0)))*(1-ss(.60,.63,z+.10*x))*bk*(1-ss(.15,.18,x))*(arm<.45)*ss(.003,.009,x)
    lb=ss(.115,.135,z)*(1-ss(.31,.36,z+.5*x))*bk*(1-ss(.055,.07,x))*ss(.004,.011,x)
    lg=(leg>.4)&(z<.12)
    quad=ss(-.325,-.285,z+.25*np.abs(x-.14))*(1-ss(-.0,.05,z))*ss(-.05,.3,-n[:,1])*(arm<.2); quad*=1-.6*np.exp(-((x-.135-.0)/.006)**2)*ss(-.2,-.05,-z-.05)
    ham=ss(-.33,-.28,z)*(1-ss(-.075,-.045,z))*ss(.0,.35,n[:,1])*(arm<.2); ham*=1-.7*np.exp(-((x-.128)/.006)**2)
    glu=ss(-.085,-.055,z)*(1-ss(.095,.13,z-.12*x))*ss(-.05,.3,n[:,1])*(arm<.2)*ss(.004,.012,x)
    cal=ss(-.585,-.54,z)*(1-ss(-.40,-.365,z))*ss(-.05,.3,n[:,1]); cal*=1-.7*np.exp(-((x-.172)/.006)**2)
    row=np.mod((z-.17)/.066,1); core=ss(.14,.16,z)*(1-ss(.385,.40,z))*fr*(1-ss(.066,.076,x))*ss(.003,.008,x)*(1-.8*np.exp(-((row-.02)/.06)**2)-.8*np.exp(-((row-1.02)/.06)**2)).clip(0,1)
    obl=ss(.13,.16,z)*(1-ss(.34,.38,z-.4*(x-.08)))*ss(.080,.092,x)*ss(-.45,-.15,-n[:,1])*(arm<.3)
    hipf=ss(-.03,.0,z)*(1-ss(.09,.12,z))*fr*ss(.03,.05,x)*(arm<.2)
    M=dict(Chest=(chest,flat),UpperChest=(uch,flat),FrontShoulders=(df,dac),SideShoulders=(dm,dac),RearShoulders=(dr,dac),Shoulders=(de,dac),UpperBack=(trap,flat),Lats=(lat,flat),LowerBack=(lb,up),Biceps=(bi,bac),Triceps=(TR,TAC),Forearms=(FO,TAC),Quads=(quad,up),Hamstrings=(ham,up),Glutes=(glu,flat),Calves=(cal,up),Abs=(core,flat),SideAbs=(obl,flat),HipFlexors=(hipf,up))
    return M
ML=musclelib()
def setmuscles(prim,sec):
    O=np.zeros(len(V)); mp=O.copy();ms=O.copy();ac=np.zeros((len(V),3)); best=O.copy()
    for names,tgt in((prim,mp),(sec,ms)):
        for k in names:
            m,a=ML[k]; np.maximum(tgt,m,out=tgt); b=m>best; ac[b]=a[b]; best=np.maximum(best,m)
    ms*=1-ss(.2,.5,mp); s0.MP[:]=mp; s0.MS[:]=ms; s0.AC[:]=ac
# ------------------------------------------------------------------ world
class Env: pass
def grp(objs,name='g'):
    e=bpy.data.objects.new(name,None); bpy.context.collection.objects.link(e)
    for o in objs: o.parent=e
    e.rotation_mode='QUATERNION'; return e
def setm(e,R,t): e.matrix_world=Matrix.Translation(Vector(t))@Matrix(R.tolist()).to_4x4()
def start(res=(600,750),samples=8,legs=False,exposure=.35):
    """empty scene with the body, shorts, shoes and floor"""
    bpy.ops.wm.read_factory_settings(use_empty=True); S=Env(); sc=bpy.context.scene; S.dyn=[]; S.fit=[]
    S.bm=bodymat(); v=V; ids,fs=sub(faces,V[:,2]>-.738); S.ids=ids
    S.body=mesh('body',v[ids],fs,S.bm,0,dict(mp=s0.MP[ids],ms=s0.MS[ids],ac=s0.AC[ids]))
    arm=W[:,[i for i,n in enumerate(order) if any(k in n for k in('arm','wrist','finger','metac'))]].sum(1)
    kp=(V[:,2]>-.205)&(V[:,2]<.24)&(arm<.05); S.sid,sf=sub(body,kp); sv=V[S.sid]; so=vnorm(sv,sf); S.srest=lap(sv,sf,20)+so*.011; S.srest=np.where(((S.srest-sv)*so).sum(1,keepdims=True)<.006,sv+so*.008,S.srest)
    sm=cutmat('shorts',(.022,.026,.040),-.045 if legs else -.17,.185,.85); S.sh=mesh('shorts',sv,sf,sm,0,dict(rc=sv,mp=s0.MP[S.sid],ms=s0.MS[S.sid]))
    n=sm.node_tree.nodes; b=n['Principled BSDF']; prev=None
    for k,col in(('ms',(.75,.28,.03,1)),('mp',(.62,.018,.02,1))):   # muscles under the shorts show through as a tint
        a=n.new('ShaderNodeAttribute'); a.attribute_name=k; r=n.new('ShaderNodeMapRange'); r.interpolation_type='SMOOTHSTEP'; r.inputs[1].default_value=.25; r.inputs[2].default_value=.62; r.inputs[4].default_value=.75 if k=='mp' else .45; link(sm,a.outputs['Fac'],r.inputs[0])
        x=n.new('ShaderNodeMix'); x.data_type='RGBA'; link(sm,r.outputs[0],x.inputs[0]); x.inputs[6].default_value=(.022,.026,.040,1); x.inputs[7].default_value=col
        if prev: link(sm,prev.outputs[2],x.inputs[6])
        prev=x
    link(sm,prev.outputs[2],b.inputs['Base Color'])
    so2=S.sh.modifiers.new('t','SOLIDIFY'); so2.thickness=.004; so2.offset=1
    kp=V[:,2]<-.60; S.fid,ff=sub(body,kp); fv=V[S.fid]; S.frest=lap(fv,ff,45); S.frest=S.frest+vnorm(S.frest,ff)*.013; S.frest[:,2]=np.maximum(S.frest[:,2],V[:,2].min()-.012); S.fo=mesh('shoes',fv,ff,cutmat('shoes',(.035,.038,.05),-2,-.728,.6),0,dict(rc=fv))
    S.fr=mat('frame',(.055,.062,.080),.42,.25); S.st=mat('steel',(.62,.64,.68),.24,1); S.pl=mat('plate',(.028,.030,.036),.5,.1); S.rub=mat('rub',(.02,.02,.022),.7); S.pad=mat('pad',(.040,.045,.058),.55); S.wall=mat('wall',(.050,.060,.078),1.); S.wall.node_tree.nodes['Principled BSDF'].inputs['Specular IOR Level'].default_value=.05
    bpy.ops.mesh.primitive_plane_add(size=16,location=(0,0,0)); o=bpy.context.object; o.is_shadow_catcher=True; o.name='floor'
    wd=bpy.data.worlds.new('w'); sc.world=wd; wd.use_nodes=True; wd.node_tree.nodes['Background'].inputs[0].default_value=(.8,.85,1,1); wd.node_tree.nodes['Background'].inputs[1].default_value=.16
    c=bpy.data.cameras.new('c'); S.cam=bpy.data.objects.new('c',c); sc.collection.objects.link(S.cam); sc.camera=S.cam; c.lens=76
    sc.render.engine='CYCLES'; cy=sc.cycles; cy.device='CPU'; cy.samples=samples; cy.use_adaptive_sampling=False; cy.use_denoising=True; cy.denoising_quality='FAST'; cy.denoising_prefilter='NONE'; cy.use_light_tree=False
    cy.max_bounces=3; cy.diffuse_bounces=1; cy.glossy_bounces=2; cy.transparent_max_bounces=10
    sc.render.film_transparent=True; sc.render.resolution_x,sc.render.resolution_y=res; sc.render.resolution_percentage=100; sc.render.use_persistent_data=True
    sc.view_settings.view_transform='AgX'; sc.view_settings.look='AgX - High Contrast'; sc.view_settings.exposure=exposure
    sc.render.image_settings.file_format='PNG'; sc.render.image_settings.color_mode='RGBA'; S.sc=sc; return S
def put(o,a): o.data.vertices.foreach_set('co',a.astype(np.float32).ravel()); o.data.update()
def apply(S,sp,con):
    P,G=solve(sp); v=V+N0*(s0.MP*(.001+.0065*con**1.5))[:,None]; full=P.skin(v,W)
    put(S.body,full[S.ids]); put(S.sh,P.skin(S.srest,W[S.sid])); fo=P.skin(S.frest,W[S.fid]); put(S.fo,fo)
    n=S.bm.node_tree.nodes; k=con**1.3; n['PI'].inputs[1].default_value=.62+.38*k; n['EM'].inputs[1].default_value=.03+.14*k; n['SI'].inputs[1].default_value=.45+.2*k
    G['full']=full; G['foot']=fo; return P,G
def aim(S,az,el,pts,margin=.90,dx=0,dy=0,lens=76):
    """camera at azimuth az (0 front, 90 his right side, 180 behind), fitted so every point is inside; lights turn with it"""
    a,e=np.radians(az),np.radians(el); d=V3(-np.sin(a)*np.cos(e),-np.cos(a)*np.cos(e),np.sin(e)); r=unit(np.cross(-d,Z)); u=np.cross(r,-d); th=18/lens; tw=th*600/750
    c=pts.mean(0); D=4.
    for _ in range(12):
        q=pts-(c+d*D); z=q@-d; sx=(q@r)/z/tw; sy=(q@u)/z/th
        cx,cy=(sx.max()+sx.min())/2,(sy.max()+sy.min())/2; c=c+r*cx*tw*D+u*cy*th*D; D*=max((sx.max()-sx.min())/2,(sy.max()-sy.min())/2)/margin
    c=c-r*dx*tw*D-u*dy*th*D; loc=c+d*D; S.cam.data.lens=lens; S.cam.location=loc; S.cam.rotation_euler=Vector(-d).to_track_quat('-Z','Y').to_euler()
    q=rot(Z,-(az-132)); k=1.
    for loc,to,size,en,col in(((-2.4,-1.6,2.6),(0,0,.3),.7,62,(1,.97,.93)),((-2.6,2.6,1.2),(0,0,.2),2.,16,(.90,.94,1)),((1.8,2.,2.2),(0,0,.4),.9,95,(.86,.92,1)),((.5,-3,2.4),(0,0,.4),1,22,(1,1,1))):
        L=q@V3(*loc)+V3(c[0],c[1],OFF*min(1,c[2]+.15)); T=q@V3(*to)+V3(c[0],c[1],OFF*min(1,c[2]+.15))
        l=bpy.data.lights.new('a','AREA'); l.energy=en; l.size=size; l.color=col; o=bpy.data.objects.new('a',l); S.sc.collection.objects.link(o); o.location=L; o.rotation_euler=(Vector(T)-Vector(L)).to_track_quat('-Z','Y').to_euler()
# ------------------------------------------------------------------ equipment
def rbox(S,c,s,m=None,rx=0,ry=0,rz=0,bev=.012):
    o=box('b',c,s,m or S.fr,bev); o.rotation_euler=(np.radians(rx),np.radians(ry),np.radians(rz)); return o
def bar(S,L,plates=(),r=.0145,collar=True,knurl=0):
    """axis X, centre at origin; plates: (x, radius, thick)"""
    O=[cyl('bar',(-L/2,0,0),(L/2,0,0),r,S.st,.003)]
    for x,R,t in plates:
        for m in(-1,1):
            O.append(cyl('plate',(m*x,0,0),(m*(x+t),0,0),R,S.pl,.008,72)); O.append(cyl('hub',(m*(x-.004),0,0),(m*(x+t+.004),0,0),R*.30,S.fr,.003,48)); O.append(cyl('rim',(m*(x-.003),0,0),(m*(x+t+.003),0,0),.035,S.st,.003))
    return grp(O)
def dumbbell(S,R=.055,t=.075,h=.066):
    O=[cyl('h',(-h-.01,0,0),(h+.01,0,0),.014,S.st)]
    for m in(-1,1): O.append(cyl('w',(m*h,0,0),(m*(h+t),0,0),R,S.pl,.010,6)); O.append(cyl('c',(m*(h+t-.002),0,0),(m*(h+t+.003),0,0),R*.45,S.st,.002))
    return grp(O)
def axput(e,c,ax,ref=(0,0,1)):
    ax=unit(ax); r=np.asarray(ref,float); r=r-ax*(r@ax); r=unit(r) if np.linalg.norm(r)>.05 else unit(np.cross(ax,Y)); setm(e,np.stack([ax,np.cross(r,ax),r],1),c)
def barput(e,G,ref=(0,0,1)): axput(e,(G['L']+G['R'])/2,G['L']-G['R'],ref)
def flatbench(S,y0,y1,h=.45,w=.28):
    rbox(S,(0,(y0+y1)/2,h-.035),(w,y1-y0,.07),S.pad,bev=.02); rbox(S,(0,(y0+y1)/2,h-.10),(.07,y1-y0-.25,.05))
    for y in(y0+.16,y1-.16): rbox(S,(0,y,(h-.1)/2),(.06,.06,h-.1)); rbox(S,(0,y,.025),(.44,.06,.05))
def incline(S,y,ang,h=.45,L=.80,seat=.34,w=.28,sd=1):
    """seat at y going to -Y, back pad rising towards +Y at ang degrees from the floor"""
    rbox(S,(0,y-seat/2,h-.035),(w,seat,.07),S.pad,bev=.02); a=np.radians(ang); c=V3(0,y+np.cos(a)*L/2+.02+np.sin(a)*.035,h-.0+np.sin(a)*L/2-np.cos(a)*.035)
    rbox(S,c,(w,L,.07),S.pad,rx=ang,bev=.02); rbox(S,(0,y+.02,h-.10),(.07,.75,.05)); rbox(S,(0,y-.24,(h-.1)/2),(.06,.06,h-.1)); rbox(S,(0,y+.36,(h-.1)/2),(.06,.06,h-.1)); 
    for q in(y-.24,y+.36): rbox(S,(0,q,.025),(.44,.06,.05))
    b=c-V3(0,np.sin(a)*-.05,np.cos(a)*.05); cyl('strut',(0,y+.36,h-.1),b,.02,S.fr)
class Tower:
    """weight stack like the pushdown sample: stands at (x,y), its front looks along `yaw` (0 = towards +Y); pulley at height ph and reach out"""
    def __init__(t,S,x,y,yaw,ph,out=.30,H=2.05,arm=True,nsel=6):
        t.S=S; t.R=rot(Z,yaw); t.o=V3(x,y,0); w=lambda *a: t.R@V3(*a)+t.o; t.w=w; O=[]
        def b(c,s,m=None,bev=.012): return rbox(S,w(*c),s,m,rz=yaw,bev=bev)
        for q in(-.23,.23): b((q,0,H/2),(.06,.09,H))
        b((0,0,H+.03),(.52,.10,.09)); b((0,.02,.035),(.60,.42,.07))
        for q in(-.12,.12): cyl('rod',w(q,0,.07),w(q,0,H),.0085,S.st)
        t.pl=[]; ht=.052; n=15
        for i in range(n): p=b((0,0,.10+(i+.5)*ht),(.34,.085,ht-.006),S.pl,.004); t.pl.append((p,i>=n-nsel,p.location.z))
        t.top=H; t.wt=cyl('sc',w(0,0,1),w(0,0,2),.0045,S.rub); r=.052
        if out>.05: b((0,out/2,ph+.035 if ph>1 else ph-.02),(.05,out+.04,.045))
        t.p0=w(0,out+r*.6,ph); pc=w(0,out,ph); q=t.R@X
        cyl('pul',pc-q*.013,pc+q*.013,r,S.rub,.004,64); cyl('pulc',pc-q*.019,pc+q*.019,r*.38,S.st,.002)
        for s in(-1,1): p=b((s*.026,out,ph+(.03 if ph>1 else -.03)),(.008,.06,.095),None,.004)
        t.cab=cyl('cable',(0,0,0),(0,0,1),.0042,S.rub); t.L0=None
    def put(t,h):
        """cable to point h; the first call (c=0) sets the stack at rest"""
        L=np.linalg.norm(h-t.p0); t.L0=L if t.L0 is None else t.L0; lift=max(L-t.L0,0)+.03; place(t.cab,t.p0,h); tz=0
        for o,sel,z in t.pl: o.location.z=z+(lift if sel else 0); tz=max(tz,o.location.z)
        place(t.wt,t.w(0,0,tz),t.w(0,0,t.top))
def rope(S):
    """two rope ends: returns update(top, gripL, gripR)"""
    a=[cyl('rope',(0,0,0),(0,0,1),.0125,S.rub) for _ in(0,1)]; b=[cyl('knob',(0,0,0),(0,0,1),.023,S.rub,.006) for _ in(0,1)]; c=cyl('clip',(0,0,0),(0,0,1),.011,S.st,.003)
    def up(top,G):
        for o,k,s in zip(a,b,'LR'):
            ax=G['ax'+s]; ax=ax*np.sign(ax@(top-G[s])) if abs(ax@(top-G[s]))>1e-6 else ax; e=G[s]-ax*.055; place(o,e,G[s]+ax*.05); place(k,e-ax*.035,e)
        for o,s in zip(up.x,'LR'): ax=G['ax'+s]; ax=ax*np.sign(ax@(top-G[s])); place(o,G[s]+ax*.045,top)
        m=(G['L']+G['R'])/2; place(c,top,top+unit(top-m)*.05)
    up.x=[cyl('rope2',(0,0,0),(0,0,1),.0115,S.rub) for _ in(0,1)]; return up
def handle(S):
    """single stirrup handle: update(grip, axis, cable point)"""
    g=cyl('hg',(0,0,0),(0,0,1),.016,S.rub,.003); a=[cyl('hs',(0,0,0),(0,0,1),.005,S.st) for _ in(0,1)]
    def up(c,ax,to):
        ax=unit(ax); u=unit(to-c); t=c+u*.12; place(g,c-ax*.062,c+ax*.062); [place(o,c+ax*k*.060,t) for o,k in zip(a,(-1,1))]; return t
    return up
