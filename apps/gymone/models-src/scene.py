import sys; sys.path.insert(0,'/home/claude/work')
from body import *
import bpy, time
V,F=load(); B,order,W=skel(V)
def refine(V,F,W):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    qs=[q for g,q in F]; ids=np.unique(np.concatenate(qs)); mp={a:i for i,a in enumerate(ids)}
    me=bpy.data.meshes.new('r'); me.from_pydata(V[ids].tolist(),[],[[mp[i] for i in q] for q in qs]); w=W[ids]; use=np.where(w.max(0)>0)[0]
    for k in use: me.attributes.new(f'w{k}','FLOAT','POINT').data.foreach_set('value',w[:,k].astype(np.float32))
    for nm in('body','eye'): me.materials.append(bpy.data.materials.new(nm))
    me.polygons.foreach_set('material_index',[0 if g=='body' else 1 for g,q in F])
    o=bpy.data.objects.new('r',me); bpy.context.collection.objects.link(o); m=o.modifiers.new('s','SUBSURF'); m.levels=1
    e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()).to_mesh(); n=len(e.vertices)
    v=np.empty(n*3,np.float32); e.vertices.foreach_get('co',v); nw=np.zeros((n,W.shape[1])); t=np.empty(n,np.float32)
    for k in use: e.attributes[f'w{k}'].data.foreach_get('value',t); nw[:,k]=t
    nw=np.maximum(nw,0); nw/=nw.sum(1,keepdims=True)
    return v.reshape(-1,3).astype(float),[('body' if p.material_index==0 else 'eye',list(p.vertices)) for p in e.polygons],nw
V,F,W=refine(V,F,W); print(len(V))
X=np.array([1.,0,0]);Y=np.array([0,1.,0]);Z=np.array([0,0,1.])
FL,EX=112.,6.   # elbow flexion at top / lockout
def side(s): return -1 if s=='R' else 1
def hd(n): return B[n][1]
def tl(n): return B[n][2]
def armrest(s):
    A,E,Wr=hd('upperarm01.'+s),hd('lowerarm01.'+s),hd('wrist.'+s)
    u=unit(E-A); f=unit(Wr-E); h=unit(np.cross(u,f))
    k=[hd(f'finger{i}-1.'+s) for i in(2,3,4,5)]
    d=unit(np.mean(k,0)-Wr); ix=k[0]-k[3]; ix=unit(ix-d*(ix@d))
    p=np.cross(d,ix); tip=tl('finger3-3.'+s)-k[1]; sg=np.sign(p@tip)
    return A,E,Wr,u,f,h,d,ix,p*sg,sg
def pose(c):
    """c: 0 = hands high (stretch), 1 = locked out"""
    fl=FL+(EX-FL)*c; w={};l={}
    w['root']=rot(X,9); w['pelvis.L']=w['pelvis.R']=rot(X,9)
    for n,a in(('spine05',9),('spine04',10),('spine03',12),('spine02',14),('spine01',15),('neck01',12),('neck02',10),('neck03',8),('head',9)): w[n]=rot(X,a)
    for s in'LR':
        m=side(s)
        # legs: soft knees
        th0=unit(hd('lowerleg01.'+s)-hd('upperleg01.'+s)); sh0=unit(hd('foot.'+s)-hd('lowerleg01.'+s))
        Rt=align(th0,X,[m*.10,-.27,-1],X); Rs=align(sh0,X,[m*.075,.19,-1],X)
        w['upperleg01.'+s]=slerpR(rot(X,9),Rt,.7); w['upperleg02.'+s]=Rt; w['lowerleg01.'+s]=Rs;w['lowerleg02.'+s]=Rs
        w['foot.'+s]=np.eye(3)
        A,E,Wr,u,f,h,d,ix,p,sg=armrest(s); ch=w['spine01']
        up=unit([m*.10,-.10-.05*(1-c)+.07*c,-1])
        RU=align(u,h,up,-X)
        w['clavicle.'+s]=ch@rot(Y,m*3); 
        sw=align(u,Y,up,Y)
        w['shoulder01.'+s]=slerpR(ch,sw,.38); w['upperarm01.'+s]=slerpR(sw,RU,.5); w['upperarm02.'+s]=RU
        fo=rot(X,-fl)@unit([0,up[1],up[2]]); 
        fo=unit(fo+np.array([-m*.13,0,0]))
        ho=fo.copy(); ho[0]*=.2; ho=rot(X,8-14*c)@unit(ho); ixn=-m*X
        RA=align(f,h,fo,-X); RH=align(d,ix,ho,ixn)
        w['lowerarm01.'+s]=slerpR(RA,align(f,ix,fo,ixn),.25); w['lowerarm02.'+s]=slerpR(RA,align(f,ix,fo,ixn),.7); w['wrist.'+s]=RH
        pn=RH@p; a=np.cross(ho,pn)
        for i in(2,3,4,5):
            for j,g in((1,58),(2,142),(3,205)):
                b=f'finger{i}-{j}.{s}'; w[b]=align(tl(b)-hd(b),ix,rot(a,g)@ho,ixn)
        for j,v in((1,(.50,.40,.78)),(2,(.86,.02,.62)),(3,(.95,-.32,.10))):
            b=f'finger1-{j}.{s}'; w[b]=align(tl(b)-hd(b),p,v[0]*ho+v[1]*ixn+v[2]*pn,-ho+pn*.3)
    P=Pose(B,order).solve(w,l)
    an=np.mean([P.pt('foot.'+s,hd('foot.'+s))-hd('foot.'+s) for s in'LR'],0); an[0]=0
    P=Pose(B,order).solve(w,l,-an)
    g=[]
    for s in'LR':
        for i in(2,3,4,5): g+=[P.pt(f'finger{i}-{j}.{s}',hd(f'finger{i}-{j}.{s}')) for j in(1,2,3)]+[P.pt(f'finger{i}-3.{s}',tl(f'finger{i}-3.{s}'))]
    return P,np.mean(g,0),w
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def masks():
    P,_,w=pose(.5); n=len(V); mp=np.zeros(n);ms=np.zeros(n);ac=np.zeros((n,3))
    for s in'LR':
        A,E,Wr,u,f,h,d,ix,p,sg=armrest(s); L=np.linalg.norm(E-A)
        ua=W[:,[order.index(k+s) for k in('upperarm01.','upperarm02.','shoulder01.','lowerarm01.')]].sum(1)
        t=(V-A)@u/L; r=V-A-np.outer((V-A)@u,u)
        R=w['upperarm02.'+s]; bk=R.T@Y; bk=unit(bk-u*(bk@u)); lat=np.cross(u,bk); lat*=np.sign(lat@(R.T@(X*side(s))))
        ph=np.degrees(np.arctan2(r@lat,r@bk))   # + = outer side
        ok=(ua>.35)&(np.linalg.norm(r,axis=1)<.11)&(t>-.1)&(t<1.05)
        half_o=78*ss(.10,.34,t)*(1-.55*ss(.62,.98,t)); half_i=80*ss(.02,.25,t)*(1-.5*ss(.7,1,t))
        e=np.where(ph>0,half_o-ph,half_i+ph)
        t0=.09+.17*((ph+12)/75)**2; m=ss(-4,9,e)*ss(t0-.03,t0+.05,t)*(1-ss(.9,.97,t))
        ten=(1-ss(11,19,abs(ph-2)))*ss(.56,.68,t)      # central tendon
        m*=1-.93*ten; m*=1-.52*np.exp(-((ph-2)/4.5)**2)*ss(.25,.45,t)
        mp[ok]=np.maximum(mp,m)[ok]; ac[ok]=np.stack([t*L,np.radians(ph)*.05,np.zeros(n)],1)[ok]
        # forearm
        fw=W[:,[order.index(k+s) for k in('lowerarm01.','lowerarm02.')]].sum(1); Lf=np.linalg.norm(Wr-E); tf=(V-E)@f/Lf
        m2=ss(.5,.9,fw)*ss(.06,.22,tf)*(1-ss(.48,.95,tf)); ms=np.maximum(ms,m2); k=m2>.01
        rr=V-E-np.outer((V-E)@f,f); hh=h; bb=np.cross(f,h)
        ac[k]=np.stack([tf*Lf,np.arctan2(rr@bb,rr@hh)*.045,np.ones(n)],1)[k]
    return mp,ms,ac
MP,MS,AC=masks()
faces=[q for g,q in F]; body=[q for g,q in F if g=='body']
def vnorm(v,fs):
    n=np.zeros_like(v)
    q=np.array([a if len(a)==4 else a+[a[2]] for a in fs]); fn=np.cross(v[q[:,2]]-v[q[:,0]],v[q[:,3]]-v[q[:,1]])
    for i in range(4): np.add.at(n,q[:,i],fn)
    return n/np.maximum(np.linalg.norm(n,axis=1,keepdims=True),1e-12)
N0=vnorm(V,faces)
def deform(c):
    P,g,_=pose(c); con=c**1.5
    v=V+N0*(MP*(.001+.0065*con))[:,None]
    return P.skin(v,W),g,P
# ---------- blender ----------
def mat(name,col,rough=.5,metal=0,**k):
    m=bpy.data.materials.new(name); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value=(*col,1);b.inputs['Roughness'].default_value=rough;b.inputs['Metallic'].default_value=metal
    for a,v in k.items(): b.inputs[a].default_value=v
    return m
def mesh(name,v,fs,m,sub=0,attrs={}):
    me=bpy.data.meshes.new(name); me.from_pydata(v.tolist(),[],fs); me.shade_smooth()
    for k,a in attrs.items():
        ty='FLOAT_VECTOR' if a.ndim==2 else 'FLOAT'; at=me.attributes.new(k,ty,'POINT'); at.data.foreach_set('vector' if a.ndim==2 else 'value',a.astype(np.float32).ravel())
    ob=bpy.data.objects.new(name,me); bpy.context.collection.objects.link(ob); me.materials.append(m)
    if sub: s=ob.modifiers.new('s','SUBSURF'); s.levels=0; s.render_levels=sub
    return ob
def sub(fs,keep):
    fs=[q for q in fs if all(keep[i] for i in q)]; ids=np.unique(np.concatenate(fs)); mp={a:i for i,a in enumerate(ids)}
    return ids,[[mp[i] for i in q] for q in fs]
def link(m,a,b): m.node_tree.links.new(a,b)
def bodymat():
    m=mat('body',(.36,.315,.285),.48); m.node_tree.nodes['Principled BSDF'].inputs['Specular IOR Level'].default_value=.35
    n=m.node_tree.nodes; b=n['Principled BSDF']
    def at(k): a=n.new('ShaderNodeAttribute'); a.attribute_name=k; return a
    p0,s,ac=at('mp'),at('ms'),at('ac')
    p=n.new('ShaderNodeMapRange'); p.interpolation_type='SMOOTHSTEP'; p.inputs[1].default_value=.25; p.inputs[2].default_value=.62; link(m,p0.outputs['Fac'],p.inputs[0])
    mp=n.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value=(14,520,1); link(m,ac.outputs['Vector'],mp.inputs['Vector'])
    no=n.new('ShaderNodeTexNoise'); no.inputs['Scale'].default_value=1; no.inputs['Detail'].default_value=3; link(m,mp.outputs[0],no.inputs['Vector'])
    def ramp(x,cols):
        r=n.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].position=.3; r.color_ramp.elements[1].position=.7
        r.color_ramp.elements[0].color=(*cols[0],1); r.color_ramp.elements[1].color=(*cols[1],1); link(m,x,r.inputs[0]); return r
    red=ramp(no.outputs[0],((.42,.006,.010),(.80,.030,.028))); am=ramp(no.outputs[0],((.60,.20,.02),(.85,.36,.05)))
    def mix(f,a,bb):
        x=n.new('ShaderNodeMix'); x.data_type='RGBA'; link(m,f,x.inputs[0]); link(m,a,x.inputs[6]) if a is not None else None; link(m,bb,x.inputs[7]); return x
    def mul(a,k):
        x=n.new('ShaderNodeMath'); x.operation='MULTIPLY'; link(m,a,x.inputs[0]); x.inputs[1].default_value=k; return x
    pi=mul(p.outputs[0],1); pi.name='PI'; si=mul(s.outputs['Fac'],.6); si.name='SI'
    x1=mix(si.outputs[0],None,am.outputs[0]); x1.inputs[6].default_value=(.36,.315,.285,1)
    x2=mix(pi.outputs[0],x1.outputs[2],red.outputs[0]); link(m,x2.outputs[2],b.inputs['Base Color'])
    em=mul(p.outputs[0],.3); em.name='EM'; link(m,red.outputs[0],b.inputs['Emission Color']); link(m,em.outputs[0],b.inputs['Emission Strength'])
    mx=n.new('ShaderNodeMath'); mx.operation='MAXIMUM'; link(m,p.outputs[0],mx.inputs[0]); link(m,s.outputs['Fac'],mx.inputs[1])
    hh=n.new('ShaderNodeMath'); hh.operation='MULTIPLY'; link(m,mx.outputs[0],hh.inputs[0]); link(m,no.outputs[0],hh.inputs[1])
    bu=n.new('ShaderNodeBump'); bu.inputs['Distance'].default_value=.0016; bu.inputs['Strength'].default_value=.55; link(m,hh.outputs[0],bu.inputs['Height']); link(m,bu.outputs[0],b.inputs['Normal'])
    return m
def cutmat(name,col,lo,hi,rough):
    m=mat(name,col,rough); n=m.node_tree.nodes; a=n.new('ShaderNodeAttribute'); a.attribute_name='rc'
    s=n.new('ShaderNodeSeparateXYZ'); link(m,a.outputs['Vector'],s.inputs[0])
    g=n.new('ShaderNodeMath'); g.operation='GREATER_THAN'; g.inputs[1].default_value=lo; link(m,s.outputs[2],g.inputs[0])
    l=n.new('ShaderNodeMath'); l.operation='LESS_THAN'; l.inputs[1].default_value=hi; link(m,s.outputs[2],l.inputs[0])
    x=n.new('ShaderNodeMath'); x.operation='MULTIPLY'; link(m,g.outputs[0],x.inputs[0]); link(m,l.outputs[0],x.inputs[1]); link(m,x.outputs[0],n['Principled BSDF'].inputs['Alpha']); return m
def box(name,c,s,m,bev=.008):
    bpy.ops.mesh.primitive_cube_add(size=1,location=c); o=bpy.context.object; o.scale=s; bpy.ops.object.transform_apply(location=False,scale=True)
    b=o.modifiers.new('b','BEVEL'); b.width=bev; b.segments=4; o.data.materials.append(m); o.data.shade_smooth(); o.name=name; return o
def cyl(name,a,b,r,m,bev=0,vs=40):
    a,b=np.array(a,float),np.array(b,float); bpy.ops.mesh.primitive_cylinder_add(radius=r,depth=1,vertices=vs); o=bpy.context.object; o.data.materials.append(m); o.name=name
    o.data.shade_auto_smooth() if hasattr(o.data,'shade_auto_smooth') else bpy.ops.object.shade_auto_smooth()
    if bev: q=o.modifiers.new('b','BEVEL'); q.width=bev; q.segments=3
    place(o,a,b); return o
def place(o,a,b):
    from mathutils import Vector
    d=Vector(b)-Vector(a); o.location=(Vector(a)+Vector(b))/2; o.rotation_mode='QUATERNION'; o.rotation_quaternion=Vector((0,0,1)).rotation_difference(d); o.scale=(1,1,d.length)
def lap(v,fs,it):
    q=np.array([a if len(a)==4 else a+[a[2]] for a in fs]); e=np.concatenate([q[:,[0,1]],q[:,[1,2]],q[:,[2,3]],q[:,[3,0]]]); e=np.r_[e,e[:,::-1]]
    d=np.bincount(e[:,0],minlength=len(v))[:,None]
    for _ in range(it):
        s=np.zeros_like(v); np.add.at(s,e[:,0],v[e[:,1]]); v=.5*v+.5*s/d
    return v
class Scene: pass
def build(res=(720,900),samples=48):
    bpy.ops.wm.read_factory_settings(use_empty=True); S=Scene(); sc=bpy.context.scene
    v,g,P=deform(0)
    S.bm=bodymat(); allf=faces; ids,fs=sub(allf,V[:,2]>-.738); S.ids=ids
    S.body=mesh('body',v[ids],fs,S.bm,1,dict(mp=MP[ids],ms=MS[ids],ac=AC[ids]))
    arm=W[:,[i for i,n in enumerate(order) if any(k in n for k in('arm','wrist','finger','metac'))]].sum(1)
    kp=(V[:,2]>-.205)&(V[:,2]<.24)&(arm<.05); S.sid,sf=sub(body,kp)
    sv=V[S.sid]; so=vnorm(sv,sf); S.srest=lap(sv,sf,20)+so*.011; S.srest=np.where(((S.srest-sv)*so).sum(1,keepdims=True)<.006,sv+so*.008,S.srest)
    S.sh=mesh('shorts',sv,sf,cutmat('shorts',(.022,.026,.040),-.17,.165,.85),1,dict(rc=sv))
    so2=S.sh.modifiers.new('t','SOLIDIFY'); so2.thickness=.004; so2.offset=1
    kp=V[:,2]<-.60; S.fid,ff=sub(body,kp); fv=V[S.fid]; fo=vnorm(fv,ff); S.frest=lap(fv,ff,45); S.frest=S.frest+vnorm(S.frest,ff)*.013; S.frest[:,2]=np.maximum(S.frest[:,2],V[:,2].min()-.012)
    S.fo=mesh('shoes',fv,ff,cutmat('shoes',(.035,.038,.05),-2,-.728,.6),1,dict(rc=fv))
    fl=S.floor=V[:,2].min()-.013
    # machine
    fr=mat('frame',(.055,.062,.080),.42,.25); st=mat('steel',(.62,.64,.68),.24,1); pl=mat('plate',(.028,.030,.036),.5,.1); rub=mat('rub',(.02,.02,.022),.7)
    y=-.86; top=fl+2.0; S.y=y; S.top=top
    for x in(-.23,.23): box('post',(x,y,fl+1.02),(.06,.09,2.0),fr,.012)
    box('head',(0,y,top+.03),(.52,.10,.09),fr,.014); box('base',(0,y+.02,fl+.035),(.60,.42,.07),fr,.016)
    for x in(-.12,.12): cyl('rod',(x,y,fl+.07),(x,y,top),.0085,st)
    S.pl=[]; nsel=6; S.stack0=fl+.10; n=15; ht=.052
    for i in range(n):
        o=box('plate',(0,y,S.stack0+(i+.5)*ht),(.34,.085,ht-.006),pl,.004); S.pl.append((o,i>=n-nsel,o.location.z))
    S.wt=cyl('sc',(0,y,1),(0,y,2),.0045,rub)
    py=y+.30; pz=top-.02; S.py=py; r=.052
    box('armb',(0,y+.15,pz+.035),(.05,.34,.045),fr,.01)
    cyl('pul',(-.013,py-.0,pz-r*.4),(.013,py,pz-r*.4),r,rub,.004,64); cyl('pulc',(-.019,py,pz-r*.4),(.019,py,pz-r*.4),r*.38,st,.002)
    for x in(-.026,.026): box('ch',(x,py,pz-.005),(.008,.06,.085),fr,.004)
    S.p0=np.array([0,py+r,pz-r*.4]); S.cab=cyl('cable',(0,0,0),(0,0,1),.0042,rub)
    S.bar=cyl('bar',(-1,0,0),(1,0,0),.0145,st,.003); S.clip=cyl('clip',(0,0,0),(0,0,1),.011,st,.003)
    S.ends=[cyl('end',(0,0,0),(0,0,1),.019,rub,.004) for _ in(0,1)]
    # floor catcher
    bpy.ops.mesh.primitive_plane_add(size=14,location=(0,0,fl)); o=bpy.context.object; o.is_shadow_catcher=True
    def area(loc,to,size,e,col=(1,1,1)):
        from mathutils import Vector
        d=bpy.data.lights.new('a','AREA'); d.energy=e; d.size=size; d.color=col; o=bpy.data.objects.new('a',d); sc.collection.objects.link(o); o.location=loc; o.rotation_euler=(Vector(to)-Vector(loc)).to_track_quat('-Z','Y').to_euler()
    area((-2.4,-1.6,2.6),(0,0,.3),0.7,62,(1,.97,.93)); area((-2.6,2.6,1.2),(0,0,.2),2.0,16,(.90,.94,1)); area((1.8,2.0,2.2),(0,0,.4),.9,95,(.86,.92,1)); area((.5,-3,2.4),(0,0,.4),1,22)
    wd=bpy.data.worlds.new('w'); sc.world=wd; wd.use_nodes=True; wd.node_tree.nodes['Background'].inputs[0].default_value=(.8,.85,1,1); wd.node_tree.nodes['Background'].inputs[1].default_value=.16
    from mathutils import Vector
    c=bpy.data.cameras.new('c'); S.cam=bpy.data.objects.new('c',c); sc.collection.objects.link(S.cam); sc.camera=S.cam; S.look((-3.9,2.0,.75),(0,-.36,.225),62) if 0 else None
    def look(loc,to,lens):
        S.cam.location=loc; c.lens=lens; S.cam.rotation_euler=(Vector(to)-Vector(loc)).to_track_quat('-Z','Y').to_euler()
    S.look=look; look((-3.35,3.05,.80),(0,-.30,.172),76)
    sc.render.engine='CYCLES'; cy=sc.cycles; cy.device='CPU'; cy.samples=samples; cy.use_adaptive_sampling=True; cy.adaptive_threshold=.03; cy.use_denoising=True; cy.max_bounces=4; cy.diffuse_bounces=2; cy.transparent_max_bounces=6
    sc.render.film_transparent=True; sc.render.resolution_x,sc.render.resolution_y=res; sc.render.resolution_percentage=100; sc.render.use_persistent_data=True
    sc.view_settings.view_transform='AgX'; sc.view_settings.look='AgX - High Contrast'; sc.view_settings.exposure=.35
    sc.render.image_settings.file_format='PNG'; sc.render.image_settings.color_mode='RGBA'
    g0=deform(0)[1]; S.g0=np.linalg.norm(S.p0-g0); return S
def setc(S,c):
    v,g,P=deform(c)
    def put(o,a): o.data.vertices.foreach_set('co',a.astype(np.float32).ravel()); o.data.update()
    put(S.body,v[S.ids]); put(S.sh,P.skin(S.srest,W[S.sid])); put(S.fo,P.skin(S.frest,W[S.fid]))
    g=g.copy(); g[0]=0; place(S.bar,g-[.27,0,0],g+[.27,0,0])
    for o,x in zip(S.ends,(-.27,.27)): place(o,g+[x-.012,0,0],g+[x+.012,0,0])
    u=unit(S.p0-g); place(S.clip,g+u*.01,g+u*.075); place(S.cab,g+u*.07,S.p0)
    lift=np.linalg.norm(S.p0-g)-S.g0+.03; tz=0
    for o,sel,z in S.pl:
        o.location.z=z+(lift if sel else 0); tz=max(tz,o.location.z)
    place(S.wt,(0,S.y,tz),(0,S.y,S.top))
    n=S.bm.node_tree.nodes; k=c**1.3; n['PI'].inputs[1].default_value=.55+.45*k; n['EM'].inputs[1].default_value=.02+.15*k; n['SI'].inputs[1].default_value=.38+.2*k
def shot(f): bpy.context.scene.render.filepath=f; t=time.time(); bpy.ops.render.render(write_still=True); print(f,round(time.time()-t,1),flush=True)
