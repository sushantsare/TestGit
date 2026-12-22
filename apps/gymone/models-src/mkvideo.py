"""mkvideo.py <frames_dir> <out.mp4>: one full rep (push 1.2s, squeeze .4, return 2.0, reset .3) at 30 fps on the app's fixed hero colour."""
import sys,os,math,subprocess
from PIL import Image,ImageDraw
src,out=sys.argv[1],sys.argv[2]; fs=sorted(f for f in os.listdir(src) if f.endswith('.png')); N=len(fs)
W,H=Image.open(f'{src}/{fs[0]}').size; S=3
m=Image.new('L',(W*S,H*S),0); r=W*.485*S; cx,cy=W*S/2,H*S*.5
ImageDraw.Draw(m).polygon([(cx+r*(1-.05+.05*math.cos(12*math.radians(i/2)))*math.sin(math.radians(i/2)),cy-r*(1-.05+.05*math.cos(12*math.radians(i/2)))*math.cos(math.radians(i/2))) for i in range(720)],fill=255)
bg=Image.new('RGB',(W,H),(0x26,0x31,0x3d)); bg.paste((0x35,0x48,0x55),(0,0,W,H),m.resize((W,H),Image.LANCZOS)); bg=bg.convert('RGBA')
P=[]
for f in fs: a=Image.open(f'{src}/{f}').convert('RGBA'); b=bg.copy(); b.alpha_composite(a); P.append(b.convert('RGB').tobytes())
e=lambda x:x*x*(3-2*x); seg=[(1.2,lambda x:e(x)),(.4,lambda x:1),(2.0,lambda x:1-e(x)),(.3,lambda x:0)]
p=subprocess.Popen(['ffmpeg','-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r','30','-i','-','-vf','scale=out_color_matrix=bt709:out_range=tv','-c:v','libx264','-crf','17','-g','5','-bf','0','-pix_fmt','yuv420p','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-movflags','+faststart',out],stdin=subprocess.PIPE)
for d,fn in seg:
    n=round(d*30)
    for i in range(n): p.stdin.write(P[min(N-1,round(fn(i/n)*(N-1)))])
p.stdin.close(); p.wait(); print(os.path.getsize(out)//1024,'KB')
