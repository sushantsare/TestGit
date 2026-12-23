"""prev.py <sheet.jpg> <id...>: 3 small frames per exercise"""
import sys,os,shutil,traceback
from ex import *
from PIL import Image,ImageDraw
out,ids=sys.argv[1],sys.argv[2:]; ids=ids if ids!=['all'] else list(EX)
R=[]
for id in ids:
    d=f'/tmp/pv/{id}'; shutil.rmtree(d,ignore_errors=True)
    try: run(id,d,5,(240,300),4,(0,1,2,3) if EX[id]['kind']=='C' and 0 else (0,2,4) if EX[id]['kind']!='C' else (0,1,3)); R.append((id,[Image.open(f'{d}/{i:02d}.png') for i in((0,2,4) if EX[id]['kind']!='C' else (0,1,3))]))
    except Exception: print('FAIL',id,traceback.format_exc()[-700:],flush=True)
S=Image.new('RGB',(4*730,(len(R)+3)//4*318),(38,49,61)); D=ImageDraw.Draw(S)
for n,(id,im) in enumerate(R):
    x,y=n%4*730,n//4*318; D.text((x+6,y+3),id,fill='white')
    for k,i in enumerate(im): S.paste(i,(x+k*240,y+16),i)
S.save(out,quality=88)
