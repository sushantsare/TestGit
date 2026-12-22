import sys
from PIL import Image,ImageDraw,ImageFont
# board.py out label|sub:img ... per column; rows = themes
def board(out,cols,w=540,pad=36,font='/tmp/gsb.ttf'):
    f1=ImageFont.truetype(font,44); f2=ImageFont.truetype(font,25)
    try: f1.set_variation_by_axes and None
    except: pass
    n=len(cols[0][2]); h=int(w*20/9); H=130+n*(h+pad); W=pad+len(cols)*(w+pad); o=Image.new('RGB',(W,H),(206,208,216)); d=ImageDraw.Draw(o)
    for i,(a,b,ims) in enumerate(cols):
        x=pad+i*(w+pad); d.text((x+4,24),a,font=f1,fill=(20,22,30)); d.text((x+4,80),b,font=f2,fill=(60,62,74))
        for j,p in enumerate(ims):
            m=Image.new('L',(w,h),0); ImageDraw.Draw(m).rounded_rectangle((0,0,w-1,h-1),44,fill=255); o.paste(Image.open(p).convert('RGB').resize((w,h),Image.LANCZOS),(x,130+j*(h+pad)),m)
    o.save(out)
