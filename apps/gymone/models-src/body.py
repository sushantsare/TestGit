import numpy as np, json, os
D='/home/claude/dl/makehuman/makehuman/data/'
def conv(v): return np.stack([v[:,0],-v[:,2],v[:,1]],1)*0.1
def load():
    V=[];F=[];g=''
    for l in open(D+'3dobjs/base.obj'):
        if l.startswith('v '): V.append([float(x) for x in l.split()[1:4]])
        elif l.startswith('g '): g=l.split()[1]
        elif l.startswith('f ') and g in('body','helper-l-eye','helper-r-eye'):
            q=[int(x.split('/')[0])-1 for x in l.split()[1:]]
            if len(q)==4 and q[3]==q[0]: q=q[:3]
            F.append((g,q))
    V=np.array(V)
    def T(n,w):
        for l in open(D+'targets/macrodetails/'+n+'.target'):
            if l[0]=='#' or not l.strip(): continue
            a=l.split(); V[int(a[0])]+=w*np.array([float(x) for x in a[1:4]])
    for r in('african','asian','caucasian'): T(r+'-male-young',1/3)
    T('universal-male-young-maxmuscle-averageweight',1.0); T('universal-male-young-maxmuscle-maxweight',.30); T('universal-male-young-averagemuscle-averageweight',-.30)
    T('proportions/male-young-maxmuscle-averageweight-idealproportions',.8)
    return conv(V),F
def skel(V):
    r=json.load(open(D+'rigs/default.mhskel')); J={k:V[i].mean(0) for k,i in r['joints'].items()}
    B={n:(b['parent'],J[b['head']],J[b['tail']]) for n,b in r['bones'].items()}
    order=[];
    while len(order)<len(B):
        for n in B:
            if n not in order and (B[n][0] is None or B[n][0] in order): order.append(n)
    w=json.load(open(D+'rigs/default_weights.mhw'))['weights']
    W=np.zeros((len(V),len(B)))
    for i,n in enumerate(order):
        for a in w.get(n,[]): W[a[0],i]=a[1]
    s=W.sum(1); W[s==0,order.index('head')]=1; W/=W.sum(1,keepdims=True)
    return B,order,W
def unit(v): v=np.asarray(v,float); return v/np.linalg.norm(v)
def rot(ax,deg):
    a=unit(ax); t=np.radians(deg); K=np.array([[0,-a[2],a[1]],[a[2],0,-a[0]],[-a[1],a[0],0]])
    return np.eye(3)+np.sin(t)*K+(1-np.cos(t))*K@K
def frame(d,s):
    d=unit(d); s=np.asarray(s,float); s=unit(s-d*(s@d)); return np.stack([d,s,np.cross(d,s)],1)
def align(d0,s0,d1,s1): return frame(d1,s1)@frame(d0,s0).T
def mquat(R):
    t=np.trace(R)
    if t>0: s=np.sqrt(t+1)*2; q=[s/4,(R[2,1]-R[1,2])/s,(R[0,2]-R[2,0])/s,(R[1,0]-R[0,1])/s]
    else:
        i=np.argmax(np.diag(R)); j=(i+1)%3;k=(i+2)%3
        s=np.sqrt(max(1e-12,1+R[i,i]-R[j,j]-R[k,k]))*2; q=[0]*4
        q[0]=(R[k,j]-R[j,k])/s;q[i+1]=s/4;q[j+1]=(R[j,i]+R[i,j])/s;q[k+1]=(R[k,i]+R[i,k])/s
    return np.array(q)
def slerpR(A,B,t):
    R=B@A.T; q=mquat(R); q=q if q[0]>0 else -q
    a=2*np.arccos(min(1,q[0])); 
    return A if a<1e-5 else rot(q[1:],np.degrees(a)*t)@A
def qmul(a,b):
    w,x,y,z=np.moveaxis(a,-1,0);W,X,Y,Z=np.moveaxis(b,-1,0)
    return np.stack([w*W-x*X-y*Y-z*Z,w*X+x*W+y*Z-z*Y,w*Y-x*Z+y*W+z*X,w*Z+x*Y-y*X+z*W],-1)
class Pose:
    """world: bone->3x3 absolute rotation; others inherit parent (optional local extra rot, world axis)"""
    def __init__(s,B,order): s.B=B;s.o=order;s.R={};s.T={}
    def solve(s,world,local,root=np.zeros(3)):
        for n in s.o:
            p,h,t=s.B[n]
            Rp=s.R[p] if p else np.eye(3); Tp=s.T[p] if p else root
            R=world[n] if n in world else Rp
            if n in local: R=R@local[n]
            s.R[n]=R; s.T[n]=(Rp@h+Tp)-R@h
        return s
    def pt(s,n,x): return s.R[n]@x+s.T[n]
    def skin(s,V,W):
        Q=np.array([mquat(s.R[n]) for n in s.o]); T=np.array([s.T[n] for n in s.o])
        QD=.5*qmul(np.c_[np.zeros(len(T)),T],Q)
        piv=Q[W.argmax(1)]; sg=np.sign(piv@Q.T); sg[sg==0]=1
        q=(W*sg)@Q; d=(W*sg)@QD; l=np.linalg.norm(q,axis=1,keepdims=True); q/=l; d/=l
        c=q*[1,-1,-1,-1]; t=2*qmul(d,c)[:,1:]
        return qmul(qmul(q,np.c_[np.zeros(len(V)),V]),c)[:,1:]+t
