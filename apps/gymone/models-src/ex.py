from rig import *
I=np.eye(3); EX={}
def ex(id,prim,sec,kind,az,el,say=('Lift','Lower slowly'),**o):
    def d(f): EX[id]=dict(f=f,prim=prim.split(),sec=sec.split(),kind=kind,az=az,el=el,say=say,**o); return f
    return d
rx=lambda a:rot(X,a)
UNDER=lambda s:V3(side(s),0,0); OVER=lambda s:V3(-side(s),0,0); NEU=lambda s:(lambda f:np.cross(f,X)); FWD=lambda s:V3(0,-1,0); UPT=lambda s:V3(0,0,1)
def palm(s,pn): return lambda f:np.cross(np.asarray(pn,float),f)*AR[s][9]
def both(f): return {s:f(s,side(s)) for s in 'LR'}
def feet(x=.15,y=0,toe=10,z=ANK,k=.3): return both(lambda s,m:dict(a=V3(m*x,y,z),fR=rot(Z,m*toe),pole=(m*k,-1,0)))
def sp(pel,lean=0,chest=None,head=None,leg=None,arm=None,tw=0):
    c=lean if chest is None else chest; h=c*.55 if head is None else head
    return dict(pel=np.asarray(pel,float),pR=rx(lean),tR=rx(c)@rot(Z,tw),hR=rx(h)@rot(Z,tw*.6),leg=leg or feet(),arm=arm or rest())
def rest(): return both(lambda s,m:dict(u=V3(m*.22,.02,-1),f=V3(m*.14,-.22,-1),th=V3(-m*.45,-1,0),hand='open'))
def arms(g,pole,th,**k): return both(lambda s,m:dict(g=V3(m*g[0],g[1],g[2]),pole=V3(m*pole[0],pole[1],pole[2]),th=th(s),**k))
def chestpt(q,x):
    h_=hd('root'); root=np.asarray(q['pel'],float)-q['pR']@HC-h_+q['pR']@h_; Rp=I;Tp=root; w={'root':q['pR']}
    for n,t in(('spine05',.15),('spine04',.35),('spine03',.55),('spine02',.8),('spine01',1.)): w[n]=slerpR(q['pR'],q['tR'],t)
    for n in('root','spine05','spine04','spine03','spine02','spine01'): R=w[n]; Tp=(Rp@B[n][1]+Tp)-R@B[n][1]; Rp=R
    return Rp@np.asarray(x,float)+Tp
def curlf(m,fl,x=.06): a=np.radians(fl); return V3(m*x,-np.sin(a),-np.cos(a))
BIG=((.52,.21,.045),); 
def dbs(S,**k): return {s:dumbbell(S,**k) for s in 'LR'}
def dbput(D,G,ref=(0,0,1)):
    for s in 'LR': axput(D[s],G[s],G['ax'+s],ref)
nop=lambda c,G:None
# ================================================================= CHEST
LIE=dict(pel=V3(0,0,.545),lean=-90,chest=-87,head=-95)
LEGB=lambda:both(lambda s,m:dict(a=V3(m*.27,-.40,ANK),fR=rot(Z,m*14),pole=(m*.5,-.6,1)))
def bench(S,lo,hi,pole,th,kit='bar',**k):
    flatbench(S,-.14,.98); e=bar(S,1.36,BIG) if kit=='bar' else dbs(S)
    f=lambda c:sp(**LIE,leg=LEGB(),arm=arms(lerp(lo,hi,c),pole,th,clav=(0,-10),**k))
    return f,(lambda c,G:barput(e,G)) if kit=='bar' else (lambda c,G:dbput(e,G))
@ex('barbell_bench_press','Chest','FrontShoulders Triceps','B',42,26,('Lower slowly','Push up'))
def _(S): return bench(S,(.33,.36,.725),(.33,.50,1.205),(1,-.75,-.5),OVER)
@ex('flat_dumbbell_press','Chest','FrontShoulders Triceps','B',42,26,('Lower slowly','Push up'))
def _(S): return bench(S,(.37,.41,.76),(.17,.50,1.215),(1,-.6,-.5),OVER,'db')
@ex('dumbbell_fly','Chest','FrontShoulders','B',36,26,('Open slowly','Close and squeeze'))
def _(S): 
    flatbench(S,-.14,.98); d=dbs(S)
    def g(c): a=np.radians(lerp(84,-11,c)); r=lerp(.545,.60,c); return V3(.20+r*np.sin(a),.48,.585+r*np.cos(a))
    return (lambda c:sp(**LIE,leg=LEGB(),arm=arms(g(c),(.5,-.35,-1),lambda s:V3(0,1,0),clav=(0,lerp(-14,6,c))))),lambda c,G:dbput(d,G)
@ex('close_grip_bench','Triceps','Chest FrontShoulders','B',62,16,('Lower slowly','Push up'))
def _(S): return bench(S,(.17,.32,.725),(.17,.50,1.215),(.55,-1,-.4),OVER)
def incl(S,lo,hi,pole,th,kit,a=35,**k):
    incline(S,0,a); e=bar(S,1.36,BIG) if kit=='bar' else dbs(S)
    f=lambda c:sp((0,-.05,.52),a-90,a-88,a-88,LEGS(),arms(lerp(lo,hi,c),pole,th,clav=(0,-8),**k))
    return f,(lambda c,G:barput(e,G)) if kit=='bar' else (lambda c,G:dbput(e,G))
LEGS=lambda:both(lambda s,m:dict(a=V3(m*.25,-.47,ANK),fR=rot(Z,m*12),pole=(m*.4,-.8,1)))
@ex('incline_dumbbell_press','UpperChest','FrontShoulders Triceps','B',40,10,('Lower slowly','Push up'))
def _(S): return incl(S,(.37,.17,.93),(.17,.22,1.50),(1,-.2,-.9),OVER,'db')
@ex('incline_barbell_press','UpperChest','FrontShoulders Triceps','B',40,10,('Lower slowly','Push up'))
def _(S): return incl(S,(.33,.11,.90),(.33,.22,1.485),(1,-.2,-.9),OVER,'bar')
@ex('cable_fly','Chest','FrontShoulders','A',24,6,('Bring together','Open slowly'))
def _(S):
    T={'L':Tower(S,1.05,.12,90,1.78,.12),'R':Tower(S,-1.05,.12,-90,1.78,.12)}; h={s:handle(S) for s in 'LR'}
    lg={'L':dict(a=V3(.13,-.20,ANK),fR=I,pole=(.2,-1,0)),'R':dict(a=V3(-.13,.24,.115),fR=rx(14),toe=I,pole=(-.2,-1,0))}
    f=lambda c:sp((0,.03,.855),10,14,8,lg,arms((lambda a,k:V3(.20+k*np.sin(a),-.08-k*np.cos(a)*.93,1.33-.30*c-.06*(1-c)))(np.radians(lerp(84,-14,c)),lerp(.575,.55,c)),(1,.7,.1),UPT,clav=(0,lerp(-10,8,c))))
    def p(c,G):
        for s in 'LR': T[s].put(h[s](G[s],G['ax'+s],T[s].p0))
    return f,p
# push-up family
def plankb(zs,A0=(.80,.175),bend=0):
    y0,z0=A0; L=1.312; sb=np.clip((zs-z0)/L,-.95,.95); b=np.degrees(np.arcsin(sb)); ax=V3(0,-np.cos(np.radians(b)),sb); pel=V3(0,y0,z0)+ax*.795; R=90-b
    q=sp(pel+V3(0,0,bend),R,R,R-14,both(lambda s,m:dict(a=V3(m*.10,y0,z0),fR=rx(R-4),toe=I,pole=(0,-.2,-1)))); return q
def floorh(x,y,ho=(0,-1,0),z=.062): return lambda s,m:dict(w=V3(m*x,y,z),ho=V3(m*ho[0],ho[1],ho[2]),pn=V3(0,0,-1),hand='flat')
def push(hx,hy,pole,ho=(0,-1,0),lo=.235,hi=.555,**k):
    def f(c):
        q=plankb(lo+(hi-lo)*c,**k); q['arm']=both(lambda s,m:dict(floorh(hx,hy,ho)(s,m),pole=V3(m*pole[0],pole[1],pole[2]))); return q
    return f,nop
@ex('push_up','Chest','Triceps FrontShoulders Abs','B',38,5,('Lower slowly','Push up'))
def _(S): return push(.30,-.40,(.8,.9,.1))
@ex('diamond_push_up','Triceps','Chest','B',62,8,('Lower slowly','Push up'))
def _(S): return push(.085,-.42,(.45,1,.1),(-.75,-1,0))
@ex('decline_push_up','UpperChest','Triceps FrontShoulders','B',42,6,('Lower slowly','Push up'))
def _(S):
    rbox(S,(0,.86,.40),(.9,.34,.08),S.pad,bev=.02); [rbox(S,(x,.86,.18),(.06,.28,.36)) for x in(-.36,.36)]
    return push(.30,-.40,(.8,.9,.1),A0=(.82,.62),lo=.27)
@ex('chest_dip','Chest','Triceps FrontShoulders','B',38,4,('Lower slowly','Push up'))
def _(S):
    for x in(-.31,.31): cyl('dip',(x,-.42,1.15),(x,.34,1.15),.021,S.st,.004); [rbox(S,(x*1.0,y,.57),(.055,.055,1.13)) for y in(-.38,.30)]; rbox(S,(x,-.04,.03),(.07,1.0,.06))
    rbox(S,(0,.30,.10),(.62,.05,.05))
    lg=both(lambda s,m:dict(t=V3(m*.10,-.22,-1),s=V3(-m*.03,1,-.45),pt=30))
    def f(c): l=lerp(30,12,c); return sp((0,lerp(.17,.10,c),lerp(.955,1.225,c)),l,l,l*.3,lg,arms((.31,-.04,1.168),(.45,1,.1),FWD))
    return f,nop
# ================================================================= BACK
def pulld(S,lo,hi,pole,th,wide):
    t=Tower(S,0,-.74,0,2.08,.44,H=2.12); rbox(S,(0,.04,.405),(.34,.40,.07),S.pad,bev=.02); rbox(S,(0,.04,.19),(.07,.07,.37)); rbox(S,(0,-.30,.03),(.09,.9,.05))
    rbox(S,(0,-.44,.40),(.06,.06,.75)); cyl('thp',(-.24,-.27,.70),(.24,-.27,.70),.055,S.pad,.012); rbox(S,(0,-.36,.72),(.05,.20,.04))
    if wide: b=bar(S,1.06,r=.014); ends=0
    else: b=None; h={s:handle(S) for s in 'LR'}
    ck=cyl('ck',(0,0,0),(0,0,1),.010,S.st,.002)
    def f(c): return sp((0,.02,.535),lerp(-4,-11,c),lerp(-6,-20,c),-7,both(lambda s,m:dict(a=V3(m*.18,-.33,ANK),fR=I,pole=(m*.3,-1,.6))),arms(lerp(lo,hi,c),pole,th))
    def p(c,G):
        m=(G['L']+G['R'])/2
        if wide: barput(b,G); top=m+V3(0,0,.09); place(ck,m,top)
        else: top=m+unit(t.p0-m)*.17; [h[s](G[s],G['ax'+s],top) for s in 'LR']; place(ck,top-V3(0,0,.03),top+V3(0,0,.03))
        t.put(top)
    return f,p
@ex('lat_pulldown','Lats','Biceps UpperBack','A',146,8,('Pull down','Let it rise slowly'))
def _(S): return pulld(S,(.43,-.25,1.60),(.43,-.27,1.17),(.55,.35,-1),OVER,True)
@ex('close_grip_pulldown','Lats','Biceps','A',142,8,('Pull down','Let it rise slowly'))
def _(S): return pulld(S,(.065,-.24,1.62),(.065,-.25,1.10),(.5,.5,-1),NEU,False)
def hinge(l,pz,py,g,pole,th,chest=None,head=None,x=.15,**k): return sp((0,py,pz),l,l if chest is None else chest,l*.55 if head is None else head,feet(x),arms(g,pole,th,**k))
@ex('barbell_row','UpperBack Lats','Biceps LowerBack','A',122,20,('Pull up','Lower slowly'))
def _(S):
    e=bar(S,1.36,BIG); return (lambda c:hinge(56,.79,.17,lerp((.28,-.26,.52),(.28,-.115,.795),c),(.45,1,.7),OVER,52,30)),(lambda c,G:barput(e,G))
@ex('one_arm_dumbbell_row','Lats UpperBack','Biceps','A',112,20,('Pull up','Lower slowly'))
def _(S):
    o=rbox(S,(.16,.06,.415),(.28,1.24,.07),S.pad,bev=.02); [rbox(S,(.16,y,.19),(.06,.06,.37)) for y in(-.40,.52)]; [rbox(S,(.16,y,.025),(.40,.06,.05)) for y in(-.40,.52)]
    d=dumbbell(S); lg={'R':dict(a=V3(-.24,.36,ANK),fR=rot(Z,-10),pole=(-.3,-1,0)),'L':dict(t=V3(.10,-.10,-1),s=V3(-.05,1,.02),pt=55)}
    def f(c):
        q=sp((0,.27,.835),70,74,56,lg,None,tw=-6*c); q['arm']={'L':dict(w=V3(.17,-.28,.512),ho=(0,-1,0),pn=(0,0,-1),hand='flat',pole=(1,.4,0)),'R':dict(g=lerp((-.22,-.24,.42),(-.25,.02,.80),c),pole=(-.35,.8,1),th=V3(0,-1,0))}; return q
    return f,lambda c,G:axput(d,G['R'],G['axR'])
@ex('chest_supported_row','UpperBack Lats','Biceps','A',128,24,('Pull up','Lower slowly'))
def _(S):
    d=dbs(S); ax=V3(0,-np.cos(np.radians(38)),np.sin(np.radians(38))); fr=V3(0,-np.sin(np.radians(38)),-np.cos(np.radians(38))); pel=V3(0,.36,.76)
    c0=pel+ax*.27+fr*.185; rbox(S,c0,(.27,.66,.07),S.pad,rx=-38,bev=.02); b=c0+fr*.05; cyl('st',(0,b[1],b[2]),(0,b[1]+.05,.05),.028,S.fr); rbox(S,(0,.0,.03),(.08,.95,.05)); [rbox(S,(0,y,.03),(.5,.07,.05)) for y in(-.44,.44)]
    lg=both(lambda s,m:dict(a=V3(m*.17,.74,.12),fR=rx(24),toe=I,pole=(m*.2,-1,-.2)))
    f=lambda c:sp(pel,52,52,40,lg,arms(lerp((.23,-.12,.52),(.30,.10,.86),c),(.5,.8,1),FWD)); return f,lambda c,G:dbput(d,G)
@ex('seated_cable_row','UpperBack Lats','Biceps','A',138,12,('Pull in','Reach forward slowly'))
def _(S):
    t=Tower(S,0,-1.22,0,.62,.14); rbox(S,(0,.10,.27),(.30,.66,.07),S.pad,bev=.02); rbox(S,(0,-.42,.12),(.08,1.5,.06)); [rbox(S,(0,y,.12),(.07,.07,.24)) for y in(-.1,.33)]; [rbox(S,(x,-.70,.36),(.14,.03,.26),S.pl,rx=-14) for x in(-.13,.13)]; rbox(S,(0,-.73,.25),(.34,.05,.05))
    h={s:handle(S) for s in 'LR'}; lg=both(lambda s,m:dict(a=V3(m*.13,-.60,.35),fR=rx(-76),pole=(m*.25,0,1)))
    f=lambda c:sp((0,.10,.41),lerp(6,-4,c),lerp(16,-6,c),lerp(4,-2,c),lg,arms(lerp((.07,-.52,.80),(.07,-.21,.66),c),(.45,.9,-.8),UPT,clav=(0,lerp(8,-16,c))))
    def p(c,G): m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*.16; [h[s](G[s],G['ax'+s],top) for s in 'LR']; t.put(top)
    return f,p
def rig_(S):
    for x in(-.66,.66): rbox(S,(x,0,1.09),(.07,.07,2.18)); rbox(S,(x,0,.03),(.09,.9,.06))
    cyl('pb',(-.66,0,2.15),(.66,0,2.15),.017,S.st)
@ex('pull_up','Lats','Biceps UpperBack','A',150,0,('Pull up','Lower slowly'))
def _(S):
    rig_(S); lg=both(lambda s,m:dict(t=V3(m*.10,.12,-1),s=V3(-m*.02,.62,-1),pt=25))
    f=lambda c:sp((0,lerp(.06,.26,ss(0,.6,c)),lerp(1.045,1.42,c)),lerp(0,-9,c),lerp(-3,-15,c),-7,lg,arms((.37,0,2.15),(.7,.35,-1),OVER)); return f,nop
@ex('superman','LowerBack','Glutes UpperBack','A',104,26,('Lift','Lower slowly'))
def _(S):
    def f(c):
        q=sp((0,0,.150-.005*c),90,lerp(90,64,c),lerp(84,52,c),both(lambda s,m:dict(t=V3(m*.10,1,lerp(-.04,.24,c)),s=V3(m*.02,1,lerp(.0,.30,c)),hx=X,pt=55)))
        e=lerp(-.02,.34,c); q['arm']=both(lambda s,m:dict(u=V3(m*.25,-1,e),f=V3(m*.05,-1,e*.8),th=palm(s,(0,0,-1)),hand='flat')); return q
    return f,nop
@ex('reverse_snow_angel','UpperBack','RearShoulders','A',150,34,('Sweep up','Sweep back slowly'))
def _(S):
    def f(c):
        q=sp((0,0,.135),90,82,80,both(lambda s,m:dict(t=V3(m*.08,1,-.04),s=V3(m*.02,1,0),hx=X,pt=55))); a=np.radians(lerp(14,140,c))
        q['arm']=both(lambda s,m:dict(u=V3(m*np.sin(a),np.cos(a),.10),f=V3(m*np.sin(a+.04),np.cos(a+.04),.06),th=palm(s,(0,0,-1)),hand='flat',pole=(0,0,1))); return q
    return f,nop
# ================================================================= SHOULDERS
@ex('seated_dumbbell_press','Shoulders','Triceps','A',32,6,('Push up','Lower slowly'))
def _(S):
    incline(S,.0,80); d=dbs(S)
    return (lambda c:sp((0,-.055,.545),-10,-9,-4,LEGS(),arms(lerp((.37,-.10,1.20),(.17,-.05,1.725),c),(1,-.35,-1),OVER))),lambda c,G:dbput(d,G)
@ex('overhead_barbell_press','Shoulders','Triceps Abs','A',30,4,('Push up','Lower slowly'))
def _(S):
    e=bar(S,1.36,BIG); return (lambda c:sp((0,.02,STAND-.004),lerp(-4,0,c),lerp(-6,0,c),lerp(-10,0,c),feet(.16),arms(lerp((.31,-.20,1.42),(.31,-.02,1.99),c)+V3(0,-.03*np.sin(np.pi*c),0),(.5,-.5,-1),OVER))),lambda c,G:barput(e,G)
def raisea(a,s,m,fw=.12): a=np.radians(a); b=a-np.radians(9); return dict(u=V3(m*np.sin(a),-fw,-np.cos(a)),f=V3(m*np.sin(b),-fw-.12,-np.cos(b)),th=V3(0,-1,0))
@ex('dumbbell_lateral_raise','SideShoulders','UpperBack','A',24,5,('Lift','Lower slowly'))
def _(S):
    d=dbs(S,R=.048); return (lambda c:sp((0,.01,STAND-.006),3,4,2,feet(.13),both(lambda s,m:raisea(lerp(10,86,c),s,m)))),lambda c,G:dbput(d,G)
@ex('cable_lateral_raise','SideShoulders','UpperBack','A',20,5,('Lift','Lower slowly'))
def _(S):
    t=Tower(S,.98,-.20,90,.20,.14); h=handle(S)
    def f(c): q=sp((0,.01,STAND-.006),2,3,2,feet(.13)); q['arm']={'R':raisea(lerp(8,86,c),'R',-1,.20),'L':dict(w=V3(.20,-.02,1.02),ho=(-.5,-.7,-.45),pn=(-.8,.5,0),hand='flat',pole=(1,.6,0))}; return q
    return f,lambda c,G:t.put(h(G['R'],G['axR'],t.p0))
@ex('rear_delt_raise','RearShoulders','UpperBack','A',146,22,('Lift','Lower slowly'))
def _(S):
    d=dbs(S,R=.045)
    def f(c): q=hinge(66,.79,.20,(.2,0,1),(1,0,0),FWD,64,44); q['arm']=both(lambda s,m:raisea(lerp(6,80,c),s,m,.16)); return q
    return f,lambda c,G:dbput(d,G)
@ex('face_pull','RearShoulders','UpperBack','A',142,10,('Pull to your face','Return slowly'))
def _(S):
    t=Tower(S,0,-1.18,0,1.58,.30); r=rope(S)
    f=lambda c:sp((0,.04,STAND-.02),-4,-5,-2,both(lambda s,m:dict(a=V3(m*.14,-.10 if s=='L' else .14,ANK),fR=rot(Z,m*10),pole=(m*.3,-1,0))),arms(lerp((.07,-.56,1.45),(.23,-.17,1.52),c),(1,.35,.10),lambda s:V3(side(s)*.12,.75,.66),clav=(0,lerp(6,-14,c))))
    def p(c,G): m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*lerp(.17,.13,c); r(top,G); t.put(top)
    return f,p
@ex('pike_push_up','Shoulders','Triceps','B',62,8,('Lower slowly','Push up'))
def _(S):
    def f(c):
        Sh=lerp((0,-.52,.30),(0,-.25,.44),c); th=lerp(130,141,c); a=np.radians(th); ax=V3(0,-np.sin(a),np.cos(a)); pel=Sh-ax*.505
        q=sp(pel,th-12,th,lerp(156,150,c),both(lambda s,m:dict(a=V3(m*.11,.46,.17),fR=rx(58),toe=I,pole=(0,-1,-.3)))); q['arm']=both(lambda s,m:dict(floorh(.27,-.55)(s,m),pole=V3(m*1,.5,.5))); return q
    return f,nop
# ================================================================= BICEPS
def curl(S,th,kit,up=130,**k):
    e=bar(S,1.12,((.40,.14,.04),)) if kit=='bar' else dbs(S)
    lo,uy=(24,-.04) if kit=='bar' else (26,-.03) if th is UNDER else (10,.04)
    f=lambda c:sp((0,.01,STAND-.006),0,lerp(0,-2,c),0,feet(.14),both(lambda s,m:dict(u=V3(m*.12,lerp(uy,-.20,c),-1),f=curlf(m,lerp(lo,up,c),.10),th=th(s)(curlf(m,lerp(lo,up,c))) if kit!='bar' and callable(th(s)) else th(s))))
    return f,(lambda c,G:barput(e,G)) if kit=='bar' else (lambda c,G:dbput(e,G))
@ex('barbell_curl','Biceps','Forearms','A',34,5,('Curl up','Lower slowly'))
def _(S): return curl(S,UNDER,'bar')
@ex('dumbbell_curl','Biceps','Forearms','A',38,5,('Curl up','Lower slowly'))
def _(S): return curl(S,UNDER,'db')
@ex('hammer_curl','Biceps Forearms','','A',46,5,('Curl up','Lower slowly'))
def _(S): return curl(S,NEU,'db',124)
def ccurl(S,rp):
    t=Tower(S,0,-1.0,0,.22,.14); e=None if rp else bar(S,.56,r=.0145); r=rope(S) if rp else None; ck=None if rp else cyl('ck',(0,0,0),(0,0,1),.010,S.st,.002)
    lo=18 if rp else 28
    f=lambda c:sp((0,.03,STAND-.012),-2,-3,0,feet(.14),both(lambda s,m:dict(u=V3(m*.10,lerp(-.02,-.20,c),-1),f=curlf(m,lerp(lo,128,c),-.10 if rp else .06),th=(np.cross(curlf(m,lerp(lo,128,c)),X)) if rp else V3(m,0,0))))
    def p(c,G):
        m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*(.17 if rp else .07)
        if rp: r(top,G)
        else: barput(e,G); place(ck,m,top)
        t.put(top)
    return f,p
@ex('cable_curl','Biceps','Forearms','A',58,6,('Curl up','Lower slowly'))
def _(S): return ccurl(S,False)
@ex('rope_hammer_curl','Biceps Forearms','','A',58,6,('Curl up','Lower slowly'))
def _(S): return ccurl(S,True)
@ex('incline_dumbbell_curl','Biceps','Forearms','A',52,8,('Curl up','Lower slowly'))
def _(S):
    incline(S,0,58); d=dbs(S); f=lambda c:sp((0,-.053,.53),-32,-31,-28,LEGS(),both(lambda s,m:dict(u=V3(m*.30,lerp(.10,-.06,c),-1),f=curlf(m,lerp(6,128,c),.12+.24*np.sin(np.pi*c)),th=V3(m,0,0)))); return f,lambda c,G:dbput(d,G)
@ex('preacher_curl','Biceps','Forearms','A',52,8,('Curl up','Lower slowly'))
def _(S):
    e=bar(S,.86,((.29,.105,.035),)); u0=V3(0,-.70,-.72); n=V3(0,-.72,.70)
    f=lambda c:sp((0,.20,.545),8,16,10,both(lambda s,m:dict(a=V3(m*.24,-.12,ANK),fR=rot(Z,m*10),pole=(m*.6,-1,.6))),both(lambda s,m:dict(u=V3(m*-.02,-.70,-.72),f=rot(X,-lerp(10,118,c))@V3(m*.02,-.70,-.72),th=V3(m,0,0))))
    P,G=solve(f(0)); mid=(G['sL']+G['sR'])/2+unit(u0)*.17-n*.085; rbox(S,mid,(.52,.05,.36),S.pad,rx=-(90-44)+90-90+0,bev=.018) if 0 else None
    o=rbox(S,mid,(.52,.36,.05),S.pad,rx=45.8,bev=.018); rbox(S,(0,mid[1]+.02,mid[2]/2-.05),(.07,.07,mid[2]-.10)); rbox(S,(0,.0,.03),(.08,.95,.05)); [rbox(S,(0,y,.03),(.48,.07,.05)) for y in(-.42,.42)]; rbox(S,(0,.24,.405),(.32,.30,.07),S.pad,bev=.02); rbox(S,(0,.26,.2),(.06,.06,.36))
    return f,lambda c,G:barput(e,G)
@ex('concentration_curl','Biceps','','A',14,6,('Curl up','Lower slowly'))
def _(S):
    flatbench(S,-.12,.62); d=dumbbell(S)
    def f(c):
        q=sp((0,.02,.555),22,42,30,both(lambda s,m:dict(a=V3(m*.36,-.30,ANK),fR=rot(Z,m*24),pole=(m*.8,-.7,1))),tw=8); fl=np.radians(lerp(6,122,c))
        q['arm']={'R':dict(u=V3(.16,-.04,-1),f=V3(.42*np.sin(fl),-.85*np.sin(fl),-np.cos(fl)),th=V3(-.9,-.45,0)),'L':dict(w=V3(.30,-.33,.60),ho=(-.2,-1,-.35),pn=(0,.1,-1),hand='flat',pole=(1,.6,.2))}; return q
    return f,lambda c,G:axput(d,G['R'],G['axR'])
# ================================================================= TRICEPS
@ex('rope_pushdown','Triceps','Forearms','A',132,7,('Push down','Return slowly'))
def _(S):
    t=Tower(S,0,-.92,0,2.0,.30); r=rope(S)
    def f(c): fl=lerp(106,8,c); return sp((0,.02,STAND-.02),9,13,9,feet(.14),both(lambda s,m:dict(u=V3(m*.10,lerp(-.16,-.04,c),-1),f=curlf(m,fl,lerp(-.16,.18,c)),th=np.cross(curlf(m,fl),X))))
    def p(c,G): m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*lerp(.20,.17,c); r(top,G); t.put(top)
    return f,p
@ex('overhead_cable_extension','Triceps','','A',118,6,('Straighten','Return slowly'))
def _(S):
    t=Tower(S,0,1.05,180,1.62,.20); r=rope(S); lg={'L':dict(a=V3(.12,-.30,ANK),fR=I,pole=(.2,-1,0)),'R':dict(a=V3(-.12,.26,.12),fR=rx(18),toe=I,pole=(-.2,-1,0))}
    def f(c):
        u=unit(V3(0,-.62,.78)); g=rot(X,-lerp(112,10,c))@u
        return sp((0,.0,.83),18,28,20,lg,both(lambda s,m:dict(u=u+V3(m*-.02,0,0),f=g+V3(m*-.16*(1-c)-m*.05,0,0),th=np.cross(g,X))))
    def p(c,G): m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*.18; r(top,G); t.put(top)
    return f,p
@ex('overhead_dumbbell_extension','Triceps','','A',126,6,('Straighten','Lower slowly'))
def _(S):
    d=dumbbell(S,R=.062,t=.075,h=.08)
    def f(c):
        u=unit(V3(0,-.20,1)); g=rot(X,-lerp(122,8,c))@u; return sp((0,.01,STAND-.006),-2,-3,4,feet(.15),both(lambda s,m:dict(u=u+V3(m*-.05,0,0),f=g+V3(m*-.30,0,0),th=np.cross(g,X))))
    return f,lambda c,G:axput(d,(G['L']+G['R'])/2,G['axL']+G['axR'])
@ex('skull_crusher','Triceps','','A',60,12,('Straighten','Lower slowly'))
def _(S):
    flatbench(S,-.14,.98); e=bar(S,.86,((.29,.105,.035),)); u=unit(V3(0,.18,1))
    f=lambda c:sp(**LIE,leg=LEGB(),arm=both(lambda s,m:dict(u=u+V3(m*-.02,0,0),f=rot(X,-lerp(100,5,c))@u,th=V3(-m,0,0)))); return f,lambda c,G:barput(e,G)
# ================================================================= LEGS
def sq(c,y1=.20,z1=.475,l=36,t=30,x=.18): return dict(pel=(0,lerp(y1,.01,c),lerp(z1,STAND-.012,c)),lean=lerp(l,3,c),chest=lerp(t,3,c),head=lerp(8,0,c),leg=feet(x,0,18,k=.55))
@ex('squat','Quads Glutes','Hamstrings Abs','B',48,5,('Sit down slowly','Stand up'),legs=1)
def _(S):
    e=bar(S,1.36,BIG)
    def f(c): q=sp(**sq(c)); b=chestpt(q,(0,.120,.600)); q['bar']=b; q['arm']=both(lambda s,m:dict(g=b+V3(m*.40,-.012,0),pole=V3(m*.35,.8,-1),th=V3(-m,0,0),ho=unit(q['tR']@V3(-m*.25,.25,1)))); return q
    return f,lambda c,G:axput(e,G['sp']['bar'],X)
@ex('goblet_squat','Quads Glutes','Abs','B',44,5,('Sit down slowly','Stand up'),legs=1)
def _(S):
    d=dumbbell(S,R=.062,t=.07,h=.075)
    def f(c): q=sp(**sq(c,l=28,t=20)); b=chestpt(q,(0,-.255,.47)); q['b']=b; q['arm']=both(lambda s,m:dict(g=b+q['tR']@V3(m*.035,0,.01),pole=V3(m*.5,.2,-1),th=q['tR']@V3(0,0,1))); return q
    return f,lambda c,G:axput(d,G['sp']['b'],G['sp']['tR']@Z,X)
@ex('bodyweight_squat','Quads Glutes','Hamstrings','B',48,5,('Sit down slowly','Stand up'),legs=1)
def _(S):
    def f(c): q=sp(**sq(c)); q['arm']=both(lambda s,m:dict(u=lerp(V3(m*.10,-1,-.10),V3(m*.20,-.05,-1),c**1.5),f=lerp(V3(-m*.02,-1,.02),V3(m*.10,-.25,-1),c**1.5),th=lerp(V3(0,0,1),V3(-m*.3,-1,0),c),hand='flat')); return q
    return f,nop
def rdl(c,e,l=66): return hinge(lerp(l,2,c),lerp(.80,STAND-.01,c),lerp(.21,.01,c),lerp((.27,-.160,.46),(.27,-.158,.80),c),(.3,1,0),OVER,lerp(l-4,1,c),lerp(l*.6,0,c),.13)
@ex('romanian_deadlift','Hamstrings Glutes','LowerBack','B',118,8,('Push your hips back','Stand tall'),legs=1)
def _(S): e=bar(S,1.36,BIG); return (lambda c:rdl(c,e)),lambda c,G:barput(e,G)
@ex('dumbbell_romanian_deadlift','Hamstrings Glutes','LowerBack','B',118,8,('Push your hips back','Stand tall'),legs=1)
def _(S): d=dbs(S); return (lambda c:rdl(c,d)),lambda c,G:dbput(d,G)
def sled(S,ang,seat=True):
    d=V3(0,-np.cos(np.radians(ang)),np.sin(np.radians(ang))); th=-(90+ang); R=rx(th)
    rbox(S,(0,.30,.33),(.40,.42,.09),S.pad,rx=-18,bev=.02); a=42; rbox(S,V3(0,.62,.60),(.42,.72,.09),S.pad,rx=a,bev=.02); rbox(S,(0,.45,.04),(.55,1.3,.07)); rbox(S,(0,.80,.32),(.07,.07,.55)); rbox(S,(0,.40,.17),(.07,.07,.28))
    for x in(-.37,.37): a0=V3(x,-.02,.13); cyl('rail',a0,a0+d*1.35,.024,S.st); rbox(S,a0-V3(0,-.03,.05),(.08,.16,.12)); e=a0+d*1.30; rbox(S,(x,e[1],e[2]/2),(.06,.06,e[2])); rbox(S,(x,e[1]/2,.035),(.06,abs(e[1])+.1,.05))
    pl=rbox(S,(0,0,0),(.60,.46,.03),S.fr); pins=[cyl('pin',(m*.24,-.12,-.13),(m*.52,-.12,-.13),.02,S.st) for m in(-1,1)]; ds=[cyl('pd',(m*(.38+.05*k),-.12,-.13),(m*(.42+.05*k),-.12,-.13),.15,S.pl,.008,72) for m in(-1,1) for k in(0,1)]
    br=[box('br',(m*.26,-.12,-.07),(.05,.07,.13),S.fr) for m in(-1,1)]; g=grp([pl]+pins+ds+br); return d,R,g
def lp(S,ang,dist,foot,ball):
    d,R,g=sled(S,ang); pel=V3(0,.27,.475); hip=pel+V3(0,-.03,-.01)
    def f(c):
        FR=R@rx(foot(c)); D=dist(c)
        if ball: B_=hip+d*ball; a=lambda m:B_+V3(m*.13,0,0)-FR@V3(0,-.135,-.075); q={'pl':B_+d*.03}
        else: a=lambda m:hip+d*D+V3(m*.15,0,0); q={'pl':hip+d*(D+.10)}
        r=sp(pel,-44,-46,-36,both(lambda s,m:dict(a=a(m),fR=FR@rot(Z,m*8),pole=(m*.30,0,1),**({'toe':R} if ball else {}))),arms((.27,.20,.42),(1,.8,.1),FWD)); r.update(q); return r
    def p(c,G): setm(g,np.stack([X,np.cross(-d,X)*1.,-d],1),G['sp']['pl'])
    for x in(-.27,.27): cyl('hd',(x,.12,.42),(x,.28,.42),.016,S.rub,.003); rbox(S,(x*.93,.27,.38),(.05,.04,.08))
    return f,p
@ex('leg_press','Quads Glutes','Hamstrings','B',62,8,('Lower slowly','Push'),legs=1)
def _(S): return lp(S,42,lambda c:lerp(.42,.755,c),lambda c:0,0)
@ex('calf_press','Calves','','A',112,6,('Push with your toes','Let your heels come back'),legs=1)
def _(S):
    f,p=lp(S,42,lambda c:.76,lambda c:0,0); d=V3(0,-np.cos(np.radians(42)),np.sin(np.radians(42)))
    def g(c):
        q=f(1); th=lerp(-16,34,c); R=rx(-132)@rx(th); hip=V3(0,.24,.465); A=hip+d*.765
        b=A+R@V3(0,-.135,-.075); 
        for s in 'LR': m=side(s); q['leg'][s]=dict(a=A+V3(m*.12,0,0),fR=R,toe=rx(-132),pole=(m*.2,0,1))
        q['pl']=A+d*((b-A)@d+.035); return q
    return g,p
@ex('leg_curl','Hamstrings','Calves','A',128,22,('Curl up','Lower slowly'),legs=1)
def _(S):
    H=.55; rbox(S,(0,-.10,H-.035),(.40,1.02,.07),S.pad,bev=.02); rbox(S,(0,-.05,H-.10),(.08,.95,.05)); [rbox(S,(0,y,(H-.1)/2),(.07,.07,H-.1)) for y in(-.48,.30)]; [rbox(S,(0,y,.03),(.52,.07,.05)) for y in(-.48,.30)]; rbox(S,(0,-.09,.03),(.07,.85,.05))
    ro=cyl('ro',(0,0,0),(0,0,1),.052,S.pad,.012); lv=[cyl('lv',(0,0,0),(0,0,1),.017,S.fr) for _ in(0,1)]; pv=[cyl('pv',(m*.24,.335,H-.02),(m*.31,.335,H-.02),.045,S.st,.004) for m in(-1,1)]; [rbox(S,(m*.27,.335,.27),(.05,.06,.50)) for m in(-1,1)]; [cyl('hg',(m*.17,-.66,H-.12),(m*.30,-.66,H-.12),.016,S.rub) for m in(-1,1)]; cyl('hc',(-.17,-.66,H-.12),(.17,-.66,H-.12),.014,S.st); rbox(S,(0,-.58,H-.10),(.05,.18,.04))
    def f(c): a=np.radians(lerp(6,112,c)); return sp((0,.02,H+.135),90,87,70,both(lambda s,m:dict(t=V3(m*.05,1,-.05),s=V3(m*.0,np.cos(a),np.sin(a)),hx=X)),arms((.235,-.66,H-.12),(1,.2,-.1),OVER))
    def p(c,G):
        an=(G['aL']+G['aR'])/2; k=V3(0,.335,H-.02); R=G['P'].w['lowerleg02.L']; o=an+R@V3(0,.085,.075); o[0]=0; place(ro,o-V3(.21,0,0),o+V3(.21,0,0)); [place(l,k+V3(m*.255,0,0),o+V3(m*.255,0,0)) for l,m in zip(lv,(-1,1))]
    return f,p
@ex('leg_extension','Quads','','A',50,7,('Straighten your legs','Lower slowly'),legs=1)
def _(S):
    H=.54; rbox(S,(0,-.10,H-.035),(.42,.46,.08),S.pad,bev=.02); rbox(S,(0,.20,H+.33),(.40,.08,.66),S.pad,rx=-12,bev=.02); rbox(S,(0,.02,H-.10),(.08,.65,.05)); rbox(S,(0,.20,.24),(.07,.07,.46)); rbox(S,(0,-.22,.22),(.07,.07,.42)); [rbox(S,(0,y,.03),(.55,.07,.05)) for y in(-.22,.30)]; rbox(S,(0,.04,.03),(.07,.6,.05))
    ro=cyl('ro',(0,0,0),(0,0,1),.050,S.pad,.012); lv=[cyl('lv',(0,0,0),(0,0,1),.017,S.fr) for _ in(0,1)]; [cyl('pv',(m*.235,-.34,H+.03),(m*.30,-.34,H+.03),.045,S.st,.004) for m in(-1,1)]; [rbox(S,(m*.265,-.26,H-.03),(.05,.20,.05)) for m in(-1,1)]
    [cyl('hg',(m*.265,-.12,H+.02),(m*.265,.06,H+.02),.016,S.rub,.003) for m in(-1,1)]
    def f(c): a=np.radians(lerp(-14,80,c)); return sp((0,-.02,H+.115),-10,-11,-4,both(lambda s,m:dict(t=V3(m*.06,-1,.02),s=V3(m*.0,-np.sin(a),-np.cos(a)),hx=X,pt=-6)),arms((.265,-.03,H+.02),(1,.9,.2),FWD))
    def p(c,G):
        an=(G['aL']+G['aR'])/2; k=V3(0,-.34,H+.03); R=G['P'].w['lowerleg02.L']; o=an+R@V3(0,-.082,.085); o[0]=0; place(ro,o-V3(.20,0,0),o+V3(.20,0,0)); [place(l,k+V3(m*.245,0,0),o+V3(m*.245,0,0)) for l,m in zip(lv,(-1,1))]
    return f,p
def calf(c,x,Bz,lo=-17,hi=36,y=-.06):
    R=rx(lerp(lo,hi,c)); return lambda m:dict(a=V3(m*x,y,Bz+.012)-R@V3(0,-.135,-.077),fR=R,toe=I,pole=(m*.2,-1,0))
@ex('standing_calf_raise','Calves','','A',136,4,('Rise up','Lower your heels'),legs=1)
def _(S):
    rbox(S,(0,-.10,.07),(.62,.20,.14),bev=.014); rbox(S,(0,-.62,.95),(.09,.09,1.9)); rbox(S,(0,-.36,.03),(.10,.6,.05)); rbox(S,(0,-.62,.03),(.6,.09,.05))
    pads=[rbox(S,(0,0,0),(.12,.24,.075),S.pad,bev=.02) for _ in 'LR']; hs=[cyl('hn',(0,0,0),(0,0,1),.015,S.rub,.003) for _ in 'LR']; lv=[cyl('lv',(0,0,0),(0,0,1),.022,S.fr) for _ in 'LR']; pi=cyl('pi',(-.2,-.62,1.55),(.2,-.62,1.55),.025,S.st)
    def f(c): L=both(lambda s,m:calf(c,.10,.14)(m)); z=L['L']['a'][2]+STAND-ANK-.004; q=sp((0,.02,z),0,0,0,L,arms((.17,-.27,z+.50),(.8,.1,-1),lambda s:V3(0,-.25,1))); q['z']=z; return q
    def p(c,G):
        for k,m in enumerate((1,-1)): q=V3(m*.145,-.02,G['sp']['z']+.625); pads[k].location=q; g=G['L' if m>0 else 'R']; place(hs[k],g-V3(0,0,.07),g+V3(0,0,.09)); place(lv[k],(m*.17,-.62,1.55),q+V3(m*.025,-.06,.055))
    return f,p
@ex('single_leg_calf_raise','Calves','','A',134,4,('Rise up','Lower your heel'),legs=1)
def _(S):
    rbox(S,(0,-.10,.07),(.62,.20,.14),bev=.014); rbox(S,(0,-.66,1.0),(1.25,.05,2.0),S.wall,bev=.01)
    def f(c): L={'R':calf(c,.05,.14)(-1)}; z=L['R']['a'][2]+STAND-ANK-.004; L['L']=dict(t=V3(.10,-.10,-1),s=V3(-.02,1,-.55),pt=30); q=sp((.03,.02,z),2,3,0,L,both(lambda s,m:dict(w=V3(m*.24,-.605,1.42),ho=(0,-.05,1),pn=(0,-1,0),hand='flat',pole=(m*.7,.1,-1)))); return q
    return f,nop
HANG=lambda s,m,x=.27:dict(u=V3(m*.10,.02,-1),f=V3(m*.04,-.06,-1),th=V3(0,-1,0))
@ex('bulgarian_split_squat','Quads Glutes','Hamstrings','B',64,5,('Lower slowly','Push up'),legs=1)
def _(S):
    rbox(S,(0,.74,.375),(.70,.30,.07),S.pad,bev=.02); [rbox(S,(x,.74,.17),(.06,.24,.34)) for x in(-.26,.26)]; d=dbs(S)
    lg={'R':dict(a=V3(-.10,-.24,ANK),fR=I,pole=(-.2,-1,0)),'L':dict(a=V3(.10,.66,.475),fR=rx(150),pole=(.1,-.6,-1))}
    f=lambda c:sp((0,lerp(.10,.04,c),lerp(.525,.80,c)),lerp(14,8,c),lerp(20,10,c),6,lg,both(HANG)); return f,lambda c,G:dbput(d,G)
@ex('reverse_lunge','Quads Glutes','Hamstrings','B',62,5,('Step back and lower','Push back up'),legs=1)
def _(S):
    def f(c):
        k=ss(0,1,c); a=lerp((.10,.66,.18),(.10,.0,ANK),k)+V3(0,0,.10*np.sin(np.pi*k)); fa=lerp(62,0,k)
        lg={'R':dict(a=V3(-.10,-.0,ANK),fR=I,pole=(-.15,-1,0)),'L':dict(a=a,fR=rx(fa),pole=(.1,-1,-.3),toe=rx(fa*.25))}
        return sp((0,lerp(.24,.01,k),lerp(.50,STAND-.01,k)),lerp(8,1,k),lerp(10,1,k),2,lg,both(lambda s,m:dict(w=V3(m*.185,-.05+.23*(1-k)-.02,lerp(.62,1.0,k)),ho=(-m*.55,-.75,-.35),pn=(-m*.8,.5,.0),hand='flat',pole=(m,.7,0))))
    return f,nop
@ex('wall_sit','Quads','Glutes','D',58,6,('Hold and breathe',''),legs=1)
def _(S):
    rbox(S,(0,.165,.95),(1.1,.05,1.9),S.wall,bev=.01)
    f=lambda c:sp((0,.015,.525+.004*c),0,-1.5*c,0,feet(.14,-.36,6),both(lambda s,m:dict(w=V3(m*.165,-.20,.615),ho=(-m*.1,-1,.0),pn=(0,0,-1),hand='flat',pole=(m,.6,0)))); return f,nop
@ex('hip_thrust','Glutes','Hamstrings','A',70,7,('Lift your hips','Lower slowly'),legs=1)
def _(S):
    rbox(S,(0,.56,.375),(1.15,.32,.09),S.pad,bev=.025); [rbox(S,(x,.56,.165),(.07,.26,.33)) for x in(-.45,.45)]; e=bar(S,1.36,BIG); pad=cyl('hp',(0,0,0),(0,0,1),.05,S.pad,.012)
    def f(c):
        a=lerp(38,-1,c); r=np.radians(a); up=V3(0,np.cos(r),np.sin(r)); piv=V3(0,.45,.475); pel=piv-up*.37; q=sp(pel,-(90-a)+lerp(12,0,c),-(90-a),lerp(-38,-62,c),both(lambda s,m:dict(a=V3(m*.17,-.46,ANK),fR=rot(Z,m*10),pole=(m*.25,-.3,1)))); b=pel+q['pR']@V3(0,-.165,.035); q['b']=b
        q['arm']=both(lambda s,m:dict(g=b+V3(m*.33,0,0),pole=(m*.8,.6,-.2),th=V3(-m,0,0))); return q
    def p(c,G): b=G['sp']['b']; axput(e,b,X); place(pad,b-V3(.2,0,0),b+V3(.2,0,0))
    return f,p
def arms_floor(y=.12): return both(lambda s,m:dict(w=V3(m*.33,y,.075),ho=(0,-1,0),pn=(0,0,-1),hand='flat',pole=(m,.2,.2)))
@ex('glute_bridge','Glutes','Hamstrings','A',70,9,('Lift your hips','Lower slowly'),legs=1)
def _(S):
    def f(c):
        a=lerp(0,-34,c); r=np.radians(-a); up=V3(0,np.cos(r),-np.sin(r)); piv=V3(0,.46,.110); pel=piv-up*.42; return sp(pel,-(90-a)+0,-(90-a*.75),-86,both(lambda s,m:dict(a=V3(m*.15,-.36,ANK),fR=rot(Z,m*8),pole=(m*.2,-.3,1))),arms_floor(.10))
    return f,nop
def wl(ph,S=None):
    """in-place walking lunge: each half cycle one leg steps forward, he sinks, and the other leg comes up beside it"""
    h=(ph*2)%1; fr='R' if ph<.5 else 'L'; bk='L' if fr=='R' else 'R'; st=.62
    # world moves back under him by st per half cycle; front foot plants at -st/2
    t=h; y=lambda o:o+st*t
    F=V3(side(fr)*.10,0,ANK); q=ss(0,.42,h); F[1]=lerp(0,-st,q)+st*t; F[2]+= .13*np.sin(np.pi*q); Bk=V3(side(bk)*.10,st*t,ANK); lift=ss(.0,.45,h); Bk[2]=lerp(ANK,.17,lift); fb=lerp(0,58,lift)
    # second part of the back foot's life happens in the next half cycle as the new front foot's start: bring it up
    up=ss(.62,1,h); Bk=lerp(Bk,V3(side(bk)*.10,0,ANK+.0),up)+V3(0,0,.12*np.sin(np.pi*up)); fb*=1-up; F=lerp(F,V3(F[0],0,ANK),0)
    dep=np.sin(np.pi*np.clip((h-.10)/.85,0,1))**1.3; pz=lerp(STAND-.012,.535,dep); py=(F[1]+Bk[1])/2*.9+.02
    return fr,bk,F,Bk,fb,dep,pz,py
@ex('walking_lunge','Quads Glutes','Hamstrings','C',58,5,('Step and lower','Push into the next step'),legs=1,T=3.6)
def _(S):
    d=dbs(S)
    def f(ph):
        fr,bk,F,Bk,fb,dep,pz,py=wl(ph); lg={fr:dict(a=F,fR=I,pole=(side(fr)*.12,-1,0)),bk:dict(a=Bk,fR=rx(fb),toe=rx(fb*.2),pole=(side(bk)*.1,-1,-.35))}
        return sp((0,py,pz),2+4*dep,3+5*dep,1,lg,both(HANG))
    return f,lambda c,G:dbput(d,G)
# ================================================================= CORE
@ex('hanging_leg_raise','Abs','HipFlexors','A',58,2,('Lift your legs','Lower slowly'))
def _(S):
    rig_(S)
    def f(c): a=np.radians(lerp(2,98,c)); b=np.radians(lerp(-4,88,c)); return sp((0,lerp(.02,.10,c),1.05),lerp(0,-30,c),lerp(-1,-8,c),0,both(lambda s,m:dict(t=V3(m*.05,-np.sin(a),-np.cos(a)),s=V3(0,-np.sin(b),-np.cos(b)),hx=X,pt=34)),arms((.29,0,2.15),(.6,.3,-1),OVER))
    return f,nop
@ex('cable_crunch','Abs','','A',56,7,('Curl down','Return slowly'))
def _(S):
    t=Tower(S,0,-.98,0,1.98,.34); r=rope(S); rbox(S,(0,.24,.012),(.55,.95,.024),S.pad,bev=.008)
    def f(c):
        q=sp((0,lerp(.10,.20,c),.455),lerp(6,20,c),lerp(18,84,c),lerp(26,112,c),both(lambda s,m:dict(t=V3(m*.10,lerp(-.12,-.42,c),-1),s=V3(-m*.02,1,-.08),pt=62)))
        H=q['hR']; k=chestpt(q,(0,-.02,.68)); q['k']=k
        q['arm']=both(lambda s,m:dict(g=k+H@V3(m*.115,-.13,.09),pole=q['tR']@V3(m*.6,-.7,-.8),th=H@V3(-m*.25,.05,1))); return q
    def p(c,G): m=(G['L']+G['R'])/2; top=m+unit(t.p0-m)*.17; r(top,G); t.put(top)
    return f,p
@ex('plank','Abs','Shoulders Glutes','D',58,6,('Hold and breathe',''))
def _(S):
    def f(c): q=plankb(.315,bend=.012*c); q['arm']=both(lambda s,m:dict(w=V3(m*.15,-.75,.050),ho=(-m*.15,-1,0),pn=(-m,0,0),pole=(m*.15,.2,-1))); return q
    return f,nop
@ex('russian_twist','SideAbs','Abs','C',30,12,('Turn left and right',''),T=2.8)
def _(S):
    rbox(S,(0,-.05,.010),(.62,1.5,.020),S.pad,bev=.006)
    def f(ph):
        w=np.sin(2*np.pi*ph); q=sp((0,.10,.062),-34,-40,-18,both(lambda s,m:dict(a=V3(m*.09,-.52,.20),fR=rx(-22),pole=(m*.15,-.2,1)))); q['tR']=rx(-38)@rot(Z,42*w); q['hR']=rx(-14)@rot(Z,34*w)
        b=chestpt(q,(0,-.40,.34)); q['arm']=both(lambda s,m:dict(g=b+q['tR']@V3(m*.036,0,0),pole=q['tR']@V3(m*.9,.2,-.5),th=q['tR']@V3(-m*.2,0,1))); return q
    return f,nop
SUP=lambda y,**k:sp((0,y,.127),-90,-89,-88,**k)
@ex('lying_leg_raise','Abs','HipFlexors','A',68,10,('Lift your legs','Lower slowly'))
def _(S):
    rbox(S,(0,.10,.010),(.66,1.95,.020),S.pad,bev=.006)
    def f(c): a=np.radians(lerp(7,88,c)); return SUP(0,leg=both(lambda s,m:dict(t=V3(m*.05,-np.cos(a),np.sin(a)),s=V3(0,-np.cos(a*.97),np.sin(a*.97)),hx=X,pt=30)),arm=arms_floor(.06))
    return f,nop
@ex('bicycle_crunch','Abs SideAbs','','C',58,14,('Elbow to the other knee',''),T=2.6)
def _(S):
    rbox(S,(0,.10,.010),(.66,1.95,.020),S.pad,bev=.006)
    def f(ph):
        w=np.sin(2*np.pi*ph); q=sp((0,0,.108),-88,-62,-40); q['tR']=rx(-60)@rot(Z,30*w); q['hR']=rx(-36)@rot(Z,22*w)
        # w>0: turned to his left, left knee in
        def lg(s,m): k=(1+m*w)/2; a=np.radians(lerp(22,104,k)); b=np.radians(lerp(16,-22,k)); return dict(t=V3(m*.06,-np.cos(a),np.sin(a)),s=V3(0,-np.cos(b),np.sin(b)),hx=X,pt=26)
        q['leg']=both(lg); H=q['hR']; k=chestpt(q,(0,-.02,.68)); q['arm']=both(lambda s,m:dict(w=k+H@V3(m*.135,.035,.115),ho=H@V3(-m*.8,.45,.25),pn=H@V3(-m*.45,-.9,0),hand='flat',pole=q['tR']@V3(m*1,-.15,.1))); return q
    return f,nop
@ex('mountain_climber','Abs','Shoulders Quads','C',62,8,('Knees to your chest, one by one',''),T=1.3)
def _(S):
    def f(ph):
        w=np.cos(2*np.pi*ph); q=plankb(.555,bend=.03); q['arm']=both(lambda s,m:dict(floorh(.22,-.47)(s,m),pole=V3(m*.5,1,0)))
        def lg(s,m): k=ss(0,1,(1+m*w)/2); return dict(a=lerp((m*.10,.80,.175),(m*.10,.17,.20),k)+V3(0,0,.09*np.sin(np.pi*k)),fR=rx(lerp(66,56,k)),toe=rx(lerp(0,20,k)),pole=(m*.15,-1,-.5))
        q['leg']=both(lg); return q
    return f,nop
def mixs(a,b,t):
    if isinstance(a,dict): return {k:mixs(a[k],b[k],t) if k in b else a[k] for k in a}
    if callable(a) or isinstance(a,str): return a if t<.5 else b
    a,b=np.asarray(a,float),np.asarray(b,float)
    return slerpR(a,b,t) if a.shape==(3,3) else a*(1-t)+b*t
@ex('burpee','Chest Quads Abs Shoulders Glutes','Triceps Calves','C',60,6,('Squat, push-up, jump',''),legs=0,T=3.6)
def _(S):
    A=lambda w,ho,pn,pole:both(lambda s,m:dict(w=V3(m*w[0],w[1],w[2]),ho=V3(m*ho[0],ho[1],ho[2]),pn=V3(m*pn[0],pn[1],pn[2]),pole=V3(m*pole[0],pole[1],pole[2]),hand='flat'))
    L=lambda y,z,fr,toe,p=(.3,-1,0):both(lambda s,m:dict(a=V3(m*.13,y,z),fR=rx(fr),toe=rx(toe),pole=V3(m*p[0],p[1],p[2])))
    y0=.0
    stand=sp((0,.05,STAND-.01),0,0,0,L(.05,ANK,0,0),A((.36,.02,.98),(.05,-.15,-1),(-1,0,0),(.6,1,0)))
    squat=sp((0,.17,.44),52,62,30,L(.05,.115,14,0,(.5,-1,.1)),A((.24,-.42,.062),(0,-1,0),(0,0,-1),(.6,.9,0)))
    def pl(zs): q=plankb(zs,A0=(.86,.175)); q['leg']=L(.86,.175,84,0,(.1,-.2,-1)); q['arm']=A((.29,-.42,.062),(0,-1,0),(0,0,-1),(.8,.9,.1)); return q
    air=sp((0,.05,STAND+.19),-2,-3,-8,L(.05,ANK+.185,38,30),A((.23,-.10,2.14),(0,-.05,1),(0,-1,0),(1,-.3,0)))
    dip=sp((0,.13,.72),26,24,4,L(.05,ANK,0,0,(.4,-1,0)),A((.34,.22,.80),(.05,.2,-1),(-1,0,0),(.6,1,0)))
    fw=sp((0,.08,STAND+.02),10,8,0,L(.05,ANK+.03,18,14),A((.24,-.52,1.40),(0,-1,.2),(0,-.2,-1),(1,.1,-.5)))
    fd=sp((0,.09,STAND-.04),8,8,0,L(.05,ANK,0,0),A((.26,-.50,1.20),(0,-1,-.1),(0,.1,-1),(1,.1,-.5)))
    K=[(0,stand),(.14,squat),(.28,pl(.555)),(.41,pl(.25)),(.54,pl(.555)),(.68,squat),(.765,dip),(.82,fw),(.87,air),(.915,air),(.96,fd),(1,stand)]
    def f(ph):
        for (a,p),(b,q) in zip(K,K[1:]):
            if a<=ph<=b: return mixs(p,q,ss(0,1,(ph-a)/(b-a)))
    return f,nop
# ================================================================= WARM-UP
@ex('marching','Quads HipFlexors','Calves Abs','C',46,5,('March on the spot',''),legs=1,T=1.4)
def _(S):
    def f(ph):
        w=np.sin(2*np.pi*ph)
        def lg(s,m): k=ss(0,1,max(0,m*w)); return dict(a=lerp((m*.10,.0,ANK),(m*.10,-.24,.50),k)+V3(0,-.05*np.sin(np.pi*k),0),fR=rx(16*k),pole=(m*.1,-1,.2))
        q=sp((0,.01,STAND-.008+.006*abs(w)),0,2,0,both(lg),tw=-7*w)
        def ar(s,m): g=np.radians(-34*m*w); return dict(u=V3(m*.14,-np.sin(g),-np.cos(g)),f=V3(-m*.05,-np.sin(g+1.35),-np.cos(g+1.35)),th=lambda f:np.cross(f,X))
        q['arm']=both(ar); return q
    return f,nop
@ex('torso_twists','SideAbs','Abs','C',26,6,('Turn left and right',''),T=2.6)
def _(S):
    def f(ph):
        w=np.sin(2*np.pi*ph); q=sp((0,.01,STAND-.012),0,1,0,feet(.17)); q['pR']=rot(Z,10*w); q['tR']=rot(Z,50*w); q['hR']=rot(Z,44*w); R=q['tR']; b=chestpt(q,(0,-.30,.50))
        q['arm']=both(lambda s,m:dict(w=b+R@V3(m*.05,0,m*.025),ho=R@V3(-m,-.05,0),pn=R@V3(0,0,-1),hand='flat',pole=R@V3(m*1,-.3,-.15))); return q
    return f,nop
@ex('arm_circles','Shoulders','UpperBack','C',28,6,('Slow, even circles',''),T=1.6)
def _(S):
    def f(ph):
        a=2*np.pi*ph; q=sp((0,.01,STAND-.006),0,0,0,feet(.15)); q['arm']=both(lambda s,m:dict(u=V3(m,.24*np.cos(a),.05+.26*np.sin(a)),f=V3(m,.24*np.cos(a)-.04,.05+.27*np.sin(a)),th=palm(s,(0,0,-1)),hand='flat',clav=(4*np.sin(a),-4*np.cos(a)),pole=(0,.6,-1))); return q
    return f,nop
@ex('arm_swings','Chest RearShoulders','Shoulders UpperBack','C',30,8,('Cross and open',''),T=1.8)
def _(S):
    def f(ph):
        k=(1-np.cos(2*np.pi*ph))/2; q=sp((0,.01,STAND-.006),0,lerp(4,-5,k),0,feet(.15)); a=np.radians(lerp(-38,100,k)); q['arm']=both(lambda s,m:dict(u=V3(m*np.sin(np.radians(lerp(-22,98,k))),-np.cos(np.radians(lerp(-22,98,k))),-.06+m*.05*(1-k)),f=V3(m*np.sin(a),-np.cos(a),-.02+m*.06*(1-k)),th=palm(s,V3(0,-.15,-1)),hand='flat',clav=(0,lerp(8,-14,k)),pole=(m*.6,.2,-1))); return q
    return f,nop
@ex('leg_swings','Hamstrings HipFlexors','Glutes Quads','C',72,5,('Swing front and back',''),legs=1,T=1.9)
def _(S):
    rbox(S,(.62,0,1.0),(.05,1.3,2.0),S.wall,bev=.01)
    def f(ph):
        w=np.sin(2*np.pi*ph); a=np.radians(18+44*w); b=np.radians(18+44*w-lerp(26,4,(w+1)/2)); q=sp((.0,.01,STAND-.006),-5*w,-2*w,0,{'L':dict(a=V3(.09,0,ANK),fR=I,pole=(.2,-1,0)),'R':dict(t=V3(-.05,-np.sin(a),-np.cos(a)),s=V3(.02,-np.sin(b),-np.cos(b)),hx=X)})
        q['arm']={'L':dict(w=V3(.565,-.06,1.30),ho=(0,-.35,1),pn=(1,0,0),hand='flat',pole=(.2,.7,-1)),'R':dict(w=V3(-.21,-.02,1.02),ho=(.5,-.7,-.45),pn=(.8,.5,0),hand='flat',pole=(-1,.6,0))}; return q
    return f,nop
@ex('hip_circles','Glutes HipFlexors','SideAbs LowerBack','C',28,6,('Big slow circles',''),legs=1,T=2.4)
def _(S):
    def f(ph):
        a=2*np.pi*ph; dx,dy=.105*np.cos(a),.10*np.sin(a); q=sp((dx,dy,STAND-.022),0,0,0,feet(.20)); q['pR']=rx(-dy*110)@rot(Y,-dx*70); q['tR']=rx(dy*85)@rot(Y,-dx*60*-1*-1); q['hR']=I
        q['arm']=both(lambda s,m:dict(w=V3(m*.205+dx,-.03+dy,1.02),ho=(-m*.5,-.7,-.45),pn=(-m*.8,.5,0),hand='flat',pole=(m,.6,0))); return q
    return f,nop
@ex('shoulder_rolls','UpperBack Shoulders','','C',150,8,('Up, back and down',''),T=2.0)
def _(S):
    def f(ph):
        a=2*np.pi*ph; q=sp((0,.01,STAND-.006),0,0,0,feet(.14)); q['arm']=both(lambda s,m:dict(rest()[s],clav=(8+15*np.sin(a),14*np.cos(a)))); return q
    return f,nop
# ================================================================= frames
def cs(e,n):
    k=e['kind']
    if k=='C': return [i/n for i in range(n)]
    if k=='D': return [i/5 for i in range(6)]
    return [i/(n-1) for i in range(n)]
def run(id,out,n=25,res=(600,750),samples=8,only=None):
    e=EX[id]; setmuscles(e['prim'],e['sec']); S=start(res,samples,legs=bool(e.get('legs'))); f,p=e['f'](S)
    def con(c): return {'C':.65,'D':.6+.4*c}.get(e['kind'],c)
    pts=[]
    for c in(np.arange(0,1,1/24) if id=='burpee' else (0,.25,.5,.75) if e['kind']=='C' else (0,.5,1)):
        P,G=solve(f(c)); q=P.skin(V[::23],W[::23]); pts+=[q,np.stack([G['L']+G['axL']*.13,G['L']-G['axL']*.13,G['R']+G['axR']*.13,G['R']-G['axR']*.13])]
    pts=np.concatenate(pts+[np.asarray(e['fit'],float)] if 'fit' in e else pts); aim(S,e['az'],e['el'],pts,e.get('mg',.88))
    os.makedirs(out,exist_ok=True); L=cs(e,n); first=True
    if p is not nop: P,G=solve(f(0)); G['sp']=f(0); G['P']=P; p(0,G)
    for i,c in enumerate(L):
        if only is not None and i not in only: continue
        fn=f'{out}/{i:02d}.png'
        if os.path.exists(fn) and only is None: continue
        q=f(c); P,G=apply(S,q,con(c)); G['sp']=q; G['P']=P; p(c,G); bpy.context.view_layer.update(); S.sc.render.filepath=fn; bpy.ops.render.render(write_still=True)
