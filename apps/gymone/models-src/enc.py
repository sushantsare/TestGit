import sys,os,math,subprocess,json
from PIL import Image,ImageDraw
W,H=600,750; S=3
def bg():
    m=Image.new('L',(W*S,H*S),0); r=W*.485*S; cx,cy=W*S/2,H*S*.5; k=lambda i:r*(1-.05+.05*math.cos(12*math.radians(i/2)))
    ImageDraw.Draw(m).polygon([(cx+k(i)*math.sin(math.radians(i/2)),cy-k(i)*math.cos(math.radians(i/2))) for i in range(720)],fill=255)
    b=Image.new('RGB',(W,H),(0x26,0x31,0x3d)); b.paste((0x35,0x48,0x55),(0,0,W,H),m.resize((W,H),Image.LANCZOS)); return b.convert('RGBA')
BG=bg(); e=lambda x:x*x*(3-2*x)
def timeline(kind,N,T):
    if kind=='A': seg=[(1.2,lambda x:e(x)),(.4,lambda x:1),(2.0,lambda x:1-e(x)),(.3,lambda x:0)]
    elif kind=='B': seg=[(.3,lambda x:1),(1.9,lambda x:1-e(x)),(.2,lambda x:0),(1.2,lambda x:e(x)),(.3,lambda x:1)]
    elif kind=='D': seg=[(1.6,lambda x:e(x)),(1.6,lambda x:1-e(x))]
    else: n=round(T*30); return [int(i*N/n)%N for i in range(n)]
    return [min(N-1,round(f(i/round(d*30))*(N-1))) for d,f in seg for i in range(round(d*30))]
def phases(kind,say):
    if kind=='A': return [[.31,say[0]],[.41,'Squeeze'],[1,say[1]]]
    if kind=='B': return [[.58,say[0]],[1,say[1]]]
    return [[1,say[0]]]
def encode(src,out,kind,T=0):
    P=[]
    for f in sorted(x for x in os.listdir(src) if x.endswith('.png')): a=Image.open(f'{src}/{f}').convert('RGBA'); b=BG.copy(); b.alpha_composite(a); P.append(b.convert('RGB').tobytes())
    import smooth,numpy as np
    A=[np.frombuffer(x,np.uint8).reshape(H,W,3) for x in P]
    for _ in range({'C':0,'D':2}.get(kind,1)): # twice as many pictures, so slow parts stay smooth; the nonstop moves are too fast for it
        nx=A[1:]+(A[:1] if kind=='C' else []); B=[q for a,b in zip(A,nx) for q in(a,smooth.mid(a,b))]; A=B if kind=='C' else B+[A[-1]]
    P=[x.tobytes() for x in A]
    p=subprocess.Popen(['ffmpeg','-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r','30','-i','-','-vf','scale=out_color_matrix=bt709:out_range=tv','-c:v','libx264','-crf','18','-g','5','-bf','0','-pix_fmt','yuv420p','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-movflags','+faststart',out],stdin=subprocess.PIPE)
    for i in timeline(kind,len(P),T): p.stdin.write(P[i])
    p.stdin.close(); p.wait(); return os.path.getsize(out)//1024
