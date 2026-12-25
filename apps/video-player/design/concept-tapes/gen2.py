import asyncio,sys,math
LT=dict(bg='#E7EAEE',ink='#14171C',mut='#59616C',line='#C3C9D1',card='#F7F8FA',acc='#1D47D8',onacc='#FFFFFF')
DK=dict(bg='#0D0F13',ink='#EEF1F5',mut='#A0A9B5',line='#2C323B',card='#1A1E25',acc='#9DB4FF',onacc='#0B1B57')
CSS='''@font-face{font-family:GS;src:url(google_sans.ttf);font-weight:100 900}@font-face{font-family:GF;src:url(google_sans_flex.ttf);font-weight:1 1000;font-stretch:25% 151%}@font-face{font-family:Sym;src:url(sym.woff2);font-weight:100 700}
*{box-sizing:border-box;margin:0;padding:0}body{font-family:GS;overflow:hidden}
.i{font-family:Sym;font-size:24px;line-height:1;font-feature-settings:'liga';font-variation-settings:'FILL' 0,'wght' 500,'opsz' 24,'GRAD' 0;display:inline-block;white-space:nowrap;flex:none;width:1em;height:1em;overflow:hidden}.i.f{font-variation-settings:'FILL' 1,'wght' 500,'opsz' 24,'GRAD' 0}
.s{position:relative;overflow:hidden;background:var(--bg);color:var(--ink)}
.st{position:absolute;top:0;left:0;right:0;height:40px;display:flex;align-items:center;justify-content:space-between;padding:0 24px;font:500 14px GS;z-index:9}.st .i{font-size:17px;margin-left:4px}.st span.r{display:flex}
.h{position:absolute;bottom:8px;left:50%;width:108px;height:4px;margin-left:-54px;border-radius:2px;background:currentColor;opacity:.55;z-index:12}
.ib{width:48px;height:48px;display:flex;align-items:center;justify-content:center;flex:none}
.top{position:absolute;top:40px;left:0;right:0;height:52px;display:flex;align-items:center;padding:0 4px 0 20px}.sp{flex:1}
.tabs{position:absolute;top:92px;left:20px;right:16px;height:48px;display:flex;align-items:baseline;gap:18px;font:400 24px/48px GF;color:var(--mut);white-space:nowrap}.tabs b{font-weight:750;font-size:33px;font-stretch:112%;color:var(--ink);letter-spacing:-.5px}.tabs span{font-stretch:78%}
.tape{position:absolute;border-radius:7px;overflow:hidden;padding:0 14px;box-shadow:inset 0 -3px 0 rgba(0,0,0,.2),inset 0 2px 0 rgba(255,255,255,.2)}
.tape .tr{display:flex;align-items:center;justify-content:space-between;white-space:nowrap}.tape .n{font-family:GF;letter-spacing:-.3px}.tape .q{font:500 13px GS;text-align:right}
.film{display:flex;gap:3px;height:46px;border-radius:5px;overflow:hidden}.film div{width:78px;flex:none;background-size:cover;background-position:center}
.base{position:absolute;left:0;right:0;display:flex;align-items:center;padding:0 16px 0 20px;height:64px}.go{width:64px;height:64px;border-radius:50%;background:var(--acc);color:var(--onacc);display:flex;align-items:center;justify-content:center;flex:none;margin-left:6px}.go .i{font-size:34px}
.vr{padding:0 4px 0 20px;height:91px;position:relative}.vr .a{display:flex;align-items:center;height:31px;padding-right:0}.vr .n{font:500 16px GS;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;flex:1}.vr .q{font:400 13px GS;color:var(--mut);white-space:nowrap}
.strip{height:46px;position:relative;border-radius:5px;overflow:hidden}.strip>div{position:absolute;inset:0;background-size:auto 46px;background-repeat:repeat-x}.strip .bw{filter:grayscale(1) contrast(.9) brightness(1.02);opacity:.78}
.pl{background:#000;color:#fff}.fr{position:absolute;inset:0;background-size:cover;background-position:center}.pi{width:48px;height:48px;display:flex;align-items:center;justify-content:center;flex:none;color:#fff;filter:drop-shadow(0 1px 3px rgba(0,0,0,.75))}.shd{text-shadow:0 1px 4px rgba(0,0,0,.75)}
.se{font:400 23px/33px GF;font-stretch:92%;padding:7px 20px}.se b{font-weight:650;color:var(--acc);border-bottom:2px solid var(--acc);padding-bottom:1px}.sh2{font:500 13px GS;color:var(--mut);padding:16px 20px 2px}
'''
I=lambda n,f=0,s='':f'<span class="i{" f" if f else ""}" style="{s}">{n}</span>'
ib=lambda n,s='':f'<div class="ib" style="{s}">{I(n)}</div>'
st=lambda x='':f'<div class="st" style="{x}"><span>9:41</span><span class="r">{I("signal_cellular_alt",1)}{I("wifi",1)}{I("battery_full",1)}</span></div>'
H='<div class="h"></div>'
def page(b,r=LT,W=412,Hh=915,c=''): return W,Hh,f'<html><head><meta charset=utf8><style>{CSS}</style></head><body><div class="s {c}" style="width:{W}px;height:{Hh}px;{";".join(f"--{k}:{v}" for k,v in r.items())}">{b}</div></body></html>'
# name,count,GB,frames,colour,ink,x offset,right inset   (smallest on top, biggest at the bottom, like a real pile)
T=[("WhatsApp Video",14,.9,["city"],"#232C4D","#E8ECFF",34,22),("Trips",5,1.9,["mountains"],"#6B45C4","#FFFFFF",18,40),("Cooking",6,2.8,["cooking"],"#B8321F","#FFFFFF",28,14),("Cricket",19,4.3,["cricket"],"#2453D6","#FFFFFF",12,30),("Camera",31,6.1,["fields","beach","forest"],"#F5B82E","#2B1D00",24,18),("Movies",8,14.2,["road","space","aurora","concert","road"],"#EE7434","#2B1000",14,26),("STET English Lectures",42,18.4,["physics","hindi","physics","hindi","physics"],"#17563F","#EAFFF4",20,16)]
NEW={"STET English Lectures":"4 new","Camera":"2 new"}
def film(fs): return '<div class="film">'+''.join(f'<div style="background-image:url(t/t_{f}.webp)"></div>' for f in fs+fs[1:4])+'</div>'
def pile(bottom,W=412,k=5.35,b0=47,sel=None):
    o='';y=bottom
    for n,c,g,fs,col,ink,l,r in reversed(T):
        h=b0+k*g; y-=h
        fsz=17+min(g,16)*.55; st_=88+min(g,16)*1.9; wt=560+min(g,16)*12
        big=h>108; dx=0
        if sel: l,r=(0,0) if n==sel else (l,r)
        rr=f'<div class="q">{NEW[n]+" · " if n in NEW else ""}{c} videos · {g} GB</div>'
        nm=f'<div class="n" style="font-size:{fsz}px;font-stretch:{st_}%;font-weight:{wt:.0f}">{n}</div>'
        if big: inner=f'<div style="padding-top:{(h-3-105)/2:.0f}px"><div class="tr">{nm}</div><div class="q" style="text-align:left;margin:1px 0 7px">{rr[15:]}{film(fs)}</div>'
        else: inner=f'<div class="tr" style="height:{h}px">{nm}{rr}</div>'
        o+=f'<div class="tape" style="left:{l}px;top:{y:.1f}px;width:{W-l-r}px;height:{h-3:.1f}px;background:{col};color:{ink}">{inner}</div>'
    return o,y
def top(): return f'<div class="top"><div style="font:600 21px GF">VidOne</div><div class="sp"></div>{ib("search")}{ib("settings")}</div>'
def tabs(k): return '<div class="tabs">'+''.join(f'<b>{t}</b>' if i==k else f'<span>{t}</span>' for i,t in enumerate(("Folders","All videos","Recent")))+'</div>'
def base(a,b,y=812,pad=''): return f'<div style="position:absolute;left:0;right:0;top:{y-6}px;bottom:0;background:var(--card)"></div><div class="base" style="top:{y+4}px;{pad}"><div class="sp"><div style="font:600 16px GS">{a}</div><div style="font:400 13px/18px GS;color:var(--mut)">{b}</div></div>{ib("sort")}{ib("grid_view")}<div class="go">{I("play_arrow",1)}</div></div>'
def usb(y,W=412): return f'<div style="position:absolute;left:52px;top:{y}px;width:{W-52-44}px;height:60px;border-radius:14px 4px 4px 14px;background:var(--ink);color:var(--bg);display:flex;align-items:center;gap:14px;padding:0 16px">{I("usb")}<div><div style="font:600 17px GF;font-stretch:104%">SanDisk USB</div><div style="font:400 13px GS;opacity:.8">21.4 GB free of 64 GB</div></div></div><div style="position:absolute;left:{W-44}px;top:{y+11}px;width:44px;height:38px;background:linear-gradient(#D9DEE5,#9AA3AF);box-shadow:inset 0 0 0 1.5px #7C8592"><div style="position:absolute;left:14px;top:8px;width:9px;height:8px;background:#4A525D"></div><div style="position:absolute;left:14px;bottom:8px;width:9px;height:8px;background:#4A525D"></div></div>'
S={}
def home(u=0):
    p,y=pile(806,k=6.45 if not u else 5.45,b0=47 if not u else 44)
    return st()+top()+tabs(0)+(usb(150) if u else '')+p+base("125 videos","7 folders · 48.6 GB")+H
S['01-home-light']=page(home()); S['02-home-usb-dark']=page(home(1),DK)
V=[("Himalaya Road Trip","mountains",12.75,"12:45",0,"4K · 1.8 GB"),("Lecture 11 - Hindi Vyakaran","hindi",52,"52:07",.62,"FHD · 655 MB"),("The Long Road","road",124,"2:04:31",.14,"FHD · 2.6 GB"),("India vs Australia Highlights","cricket",22.3,"22:18",.3,"HD · 540 MB"),("Village at Sunset","fields",3.2,"3:12",1,"4K · 710 MB"),("Night City Drive","city",18,"18:02",1,"HD · 390 MB"),("Lecture 12 - Romantic Poetry","physics",48,"48:20",0,"FHD · 612 MB")]
def vr(v,mx,W=412,maxm=124):
    n,p,m,d,pr,z=v; w=max(92,(mx)*min(1,(m/maxm)**.5))
    stt='New · ' if pr==0 else ('Watched · ' if pr==1 else '')
    tick=I("check_circle",1,"font-size:16px;margin-right:6px;color:var(--acc)") if pr==1 else ''
    u=f'url(t/t_{p}.webp)'
    return f'<div class="vr"><div class="a">{tick}<div class="n">{n}</div><div class="ib" style="height:31px;color:var(--mut)">{I("more_vert")}</div></div><div style="display:flex;align-items:center;gap:10px"><div class="strip" style="width:{w:.0f}px"><div class="bw" style="background-image:{u}"></div><div style="background-image:{u};clip-path:inset(0 {100-pr*100:.1f}% 0 0)"></div>{f"<div style=\'left:{pr*100}%;right:auto;width:2px;background:var(--acc)\'></div>" if 0<pr<1 else ""}</div>{"" if w>250 else f"<div class=q>{d}<br>{stt}{z.split(chr(32))[0]}</div>"}</div></div>'
def vlist(vs,y,mx=372,maxm=124,W=412): return f'<div style="position:absolute;top:{y}px;left:0;right:0">'+''.join(vr(v,mx,W,maxm) for v in vs)+'</div>'
chips=lambda y:f'<div style="position:absolute;top:{y}px;left:20px;display:flex;gap:20px;font:500 14px/32px GS;color:var(--mut)"><span style="color:var(--acc);box-shadow:inset 0 -2px var(--acc)">All</span><span>Unwatched</span><span>In progress</span><span>HD and above</span></div>'
S['03-all-videos']=page(st()+top()+tabs(1)+chips(144)+vlist(V,184)+base("125 videos","48.6 GB")+H)
R=[("Night City Drive","city","Watched",1,"#232C4D","#E8ECFF"),("Village at Sunset","fields","Watched",1,"#F5B82E","#2B1D00"),("India vs Australia Highlights","cricket","16 min left",.3,"#2453D6","#fff"),("Lecture 11 - Hindi Vyakaran","hindi","20 min left",.62,"#17563F","#EAFFF4"),("The Long Road","road","1 h 47 min left",.14,"#EE7434","#2B1000")]
b=''
ys=[156,234,322,422,536]; ws=[236,274,312,350,384]
for (n,p,l,pr,c,ink),y,w in zip(R,ys,ws):
    x=(412-w)/2; hh=36+w/1000*20; u=f'background-image:url(t/t_{p}.webp);background-size:cover'
    ih=w*9/16
    b+=f'<div style="position:absolute;left:{x}px;top:{y}px;width:{w}px;height:{hh+ih}px;border-radius:12px;overflow:hidden;background:{c};box-shadow:0 -6px 18px rgba(0,0,0,.28)"><div style="height:{hh}px;display:flex;align-items:center;justify-content:space-between;padding:0 14px;color:{ink};white-space:nowrap;gap:10px"><span style="font:600 {11.5+w/90:.1f}px GF;overflow:hidden;text-overflow:ellipsis">{n}</span><span style="font:500 {10.5+w/170:.1f}px GS">{l}</span></div><div style="position:relative;height:{ih}px;overflow:hidden"><div style="position:absolute;inset:0;{u};filter:grayscale(1);"></div><div style="position:absolute;inset:0;{u};clip-path:inset(0 {100-pr*100}% 0 0)"></div>{f"<div style=\'position:absolute;top:0;bottom:0;left:{pr*100}%;width:2px;background:#fff\'></div>" if pr<1 else ""}</div></div>'
S['04-recent']=page(st()+top()+tabs(2)+b+base("5 videos","4.9 GB")+H)
LE=[("Lecture 12 - Romantic Poetry","physics",48.3,"48:20",0,"FHD"),("Lecture 11 - Hindi Vyakaran","hindi",52,"52:07",.62,"FHD"),("Lecture 10 - Practice Set","physics",41,"41:15",.2,"FHD"),("Lecture 9 - Sangya aur Sarvanam","hindi",55.8,"55:48",1,"FHD"),("Lecture 8 - Prose and Essays","physics",46,"46:02",1,"HD"),("Lecture 7 - Visheshan","hindi",50.5,"50:33",1,"HD"),("Lecture 6 - Drama","physics",44.3,"44:19",1,"HD")]
def lr(v,mx=300):
    global vr
    n,p,m,d,pr,z=v; w=mx*(m/56); u=f'url(t/t_{p}.webp)'
    s='New' if pr==0 else ('Watched' if pr==1 else f'{round(m*(1-pr))} min left'); tick=I("check_circle",1,"font-size:16px;margin-right:6px;color:var(--acc)") if pr==1 else ''
    return f'<div class="vr"><div class="a">{tick}<div class="n">{n}</div><div class="ib" style="height:31px;color:var(--mut)">{I("more_vert")}</div></div><div style="display:flex;align-items:center;gap:10px"><div class="strip" style="width:{w:.0f}px"><div class="bw" style="background-image:{u}"></div><div style="background-image:{u};clip-path:inset(0 {100-pr*100:.1f}% 0 0)"></div>{f"<div style=\'left:{pr*100}%;right:auto;width:2px;background:var(--acc)\'></div>" if 0<pr<1 else ""}</div><div class="q" style="line-height:18px"><span style="color:var(--ink);font-weight:500">{d}</span><br>{s}</div></div></div>'
GR=dict(LT,acc='#17563F',onacc='#EAFFF4')
fold=f'<div style="position:absolute;top:0;left:0;right:0;height:176px;background:#17563F;color:#EAFFF4;box-shadow:inset 0 -4px rgba(0,0,0,.2)"><div style="position:absolute;top:40px;left:4px;right:4px;display:flex">{ib("arrow_back")}<div class="sp"></div>{ib("search")}{ib("shuffle")}{ib("more_vert")}</div><div style="position:absolute;left:20px;top:94px;font:700 31px/38px GF;font-stretch:96%;letter-spacing:-.6px;white-space:nowrap">STET English Lectures</div><div style="position:absolute;left:20px;top:136px;font:500 14px GS">4 new · 42 videos · 18.4 GB</div></div>'
S['05-folder']=page(st('color:#EAFFF4')+fold+'<div style="position:absolute;top:188px;left:0;right:0">'+''.join(map(lr,LE[:7]))+'</div>'+base("42 videos","18.4 GB")+H,GR)
MI=[("play_arrow","Play"),("share","Share"),("done_all","Mark as watched"),("edit","Rename"),("drive_file_move","Move to folder"),("visibility_off","Hide in Private folder"),("info","Details"),("delete","Delete")]
menu=f'<div style="position:absolute;inset:0;background:url(t/t_mountains.webp) center/cover;height:470px"></div><div style="position:absolute;top:0;left:0;right:0;height:470px;background:linear-gradient(rgba(0,0,0,.45),transparent 28%,transparent 50%,rgba(0,0,0,.78))"></div>'+st('color:#fff')+f'<div style="position:absolute;top:40px;left:4px;color:#fff">{ib("close")}</div><div style="position:absolute;left:20px;right:20px;top:352px;color:#fff"><div style="font:700 38px/42px GF;font-stretch:92%;letter-spacing:-1px">Himalaya<br>Road Trip</div><div style="font:500 14px GS;margin-top:6px">12:45 · 4K · 1.8 GB</div></div><div style="position:absolute;top:484px;left:0;right:0">'+''.join(f'<div style="display:flex;align-items:center;height:48px;padding:0 20px;font:500 19px GF;{"color:#B3261E" if t=="Delete" else ""}"><span style="flex:1">{t}</span>{I(i)}</div>' for i,t in MI)+'</div>'
S['06-video-menu']=page(menu+H)
usbp=f'<div style="position:absolute;top:40px;left:4px;right:4px;display:flex">{ib("arrow_back")}<div class="sp"></div>{ib("search")}</div>'+usb(100)
def tp(l,r,y,h,c,ink,n,q,fs): return f'<div class="tape" style="left:{l}px;right:{r}px;top:{y}px;height:{h}px;background:{c};color:{ink}"><div style="padding-top:10px"><div class="n" style="font-size:22px;font-weight:680;font-stretch:104%">{n}</div><div class="q" style="text-align:left;margin:1px 0 7px">{q}</div>{film(fs)}</div></div>'
UV=[("Old Family Video","beach",14.4,"14:22",0,"SD · 320 MB"),("Space Journey","space",92,"1:32:10",.45,"FHD · 2.1 GB"),("Northern Lights","aurora",8,"8:05",0,"4K · 940 MB"),("Live Concert","concert",65,"1:04:51",0,"SD · 410 MB")]
S['07-usb-drive-open']=page(st()+usbp+tp(26,14,182,104,"#6B45C4","#fff","Documentaries","7 videos · 5.2 GB",["space","aurora","space","aurora","space"])+tp(12,24,289,120,"#B8321F","#fff","Web Series","12 videos · 9.6 GB",["concert","city","concert","city","concert"])+vlist(UV,424)+base("4 videos, 2 folders","21.4 GB free")+H)
se=lambda t:f'<div class="se">{t}</div>'
ar=I("arrow_forward",0,"font-size:22px;vertical-align:-3px;margin-left:6px;color:var(--acc)")
S['08-settings']=page(st()+f'<div style="position:absolute;top:40px;left:4px">{ib("arrow_back")}</div><div style="position:absolute;top:92px;left:20px;font:750 38px GF;font-stretch:112%;letter-spacing:-.8px">Settings</div><div style="position:absolute;top:142px;left:0;right:0"><div class="sh2">Appearance</div>'+se('Use the <b>light</b> theme.')+'<div class="sh2">Home screen</div>'+se('<b>Show</b> the floating play button.')+se('Network links and computers'+ar)+'<div class="sh2">Player</div>'+se('Use the <b>Clean + Tools</b> layout.')+se('Start every video at <b>1.0×</b> speed.')+se('Double tap to skip <b>10 seconds</b>.')+se('<b>Resume</b> where I stopped.')+se('<b>Open</b> a pop-up when I leave the app.')+se('<b>Stop</b> sound when the screen is off.')+se('<b>Play</b> the next video by itself.')+se('Gestures'+ar)+'</div>'+f'<div style="position:absolute;left:0;right:0;bottom:0;height:60px;background:linear-gradient(transparent,var(--bg) 60%)"></div>'+H)
def player(W=915,Hh=412,tools=0,fr=.38,pos='4:52',tot='12:45',pic='mountains',title='Himalaya Road Trip',sub='Trips · 1 / 5',port=0):
    px=8 if port else 36; ty=40 if port else 26; ly=Hh-(130 if port else 94)
    im=f'<div class="fr" style="background-image:url(t/t_{pic}.webp)"></div>' if not port else f'<div class="fr" style="inset:0;background-image:url(t/t_{pic}.webp);filter:blur(40px) brightness(.45);transform:scale(1.3)"></div><div class="fr" style="inset:auto 0;top:300px;height:232px;background-image:url(t/t_{pic}.webp)"></div>'
    s=im+f'<div class="fr" style="background:linear-gradient(rgba(0,0,0,.6),transparent 36%,transparent 50%,rgba(0,0,0,.78))"></div>'+st(f'height:{ty}px;padding:0 {px+14 if not port else 24}px')
    s+=f'<div style="position:absolute;top:{ty}px;left:{px}px;right:{px}px;display:flex;align-items:center;height:56px"><div class="pi">{I("arrow_back")}</div><div class="shd" style="flex:1;min-width:0;padding-left:6px;white-space:nowrap"><span style="font:650 {18.5 if port else 24}px GF;font-stretch:{82 if port else 104}%;letter-spacing:-.3px">{title}</span>{"<br>" if port else ""}<span style="font:500 13px GS;margin-left:{0 if port else 12}px">{sub}</span></div>'+('' if tools else f'<div class="pi">{I("bookmark_add")}</div>')+f'<div class="pi">{I("close" if tools else "tune")}</div></div>'
    if not tools:
        x=W*fr
        s+=f'<div style="position:absolute;left:0;width:{W}px;top:{ly}px;height:4px;background:rgba(255,255,255,.36)"></div><div style="position:absolute;left:0;width:{x}px;top:{ly}px;height:4px;background:#fff"></div><div style="position:absolute;left:{x-6}px;top:{ly-4}px;width:12px;height:12px;border-radius:50%;background:#fff"></div>'
        for q in (.18,.71): s+=f'<div style="position:absolute;left:{W*q}px;top:{ly-15}px;width:2px;height:19px;background:#F5B82E"></div><div style="position:absolute;left:{W*q}px;top:{ly-15}px;width:10px;height:8px;background:#F5B82E;clip-path:polygon(0 0,100% 50%,0 100%)"></div>'
        s+=f'<div class="shd" style="position:absolute;left:{x-60}px;width:120px;text-align:center;top:{ly-50}px;font:700 30px GF;font-stretch:104%">{pos}</div><div class="shd" style="position:absolute;right:{px+14}px;top:{ly-28}px;font:500 14px GS">{tot}</div>'
        s+=f'<div style="position:absolute;left:{px}px;right:{px}px;bottom:{44 if port else 24}px;height:56px;display:flex;align-items:center"><div class="pi">{I("lock_open")}</div><div class="sp"></div><div class="pi">{I("aspect_ratio")}</div><div class="pi">{I("screen_rotation")}</div><div class="pi">{I("picture_in_picture_alt")}</div><div class="pi" style="position:absolute;left:50%;margin-left:-28px;width:56px;height:56px">{I("pause",1,"font-size:42px")}</div></div>'
    else:
        cx,cy=W-px-24,ty+28
        s+=f'<div style="position:absolute;inset:0;background:radial-gradient(circle at {cx}px {cy}px,rgba(10,12,16,.95) 0,rgba(10,12,16,.92) 330px,rgba(10,12,16,0) 345px)"></div>'
        s+=f'<div style="position:absolute;top:{ty}px;left:{cx-24}px;height:56px;display:flex;align-items:center"><div class="pi">{I("close")}</div></div><div class="st" style="height:{ty}px;padding:0 {px+14}px;justify-content:flex-end"><span class="r">{I("signal_cellular_alt",1)}{I("wifi",1)}{I("battery_full",1)}</span></div>'
        r1=[("subtitles","Subtitles<br>& audio"),("speed","Speed<br>1.0×"),("bookmarks","Bookmarks")]; r2=[("equalizer","Sound"),("photo_camera","Screenshot"),("bedtime","Sleep timer"),("fast_forward","Skip silence"),("headphones","Background"),("open_in_new","Pop-up"),("repeat_one","Repeat one")]
        for its,R_,a0,a1 in ((r1,138,176,92),(r2,268,178,90)):
            s+=f'<div style="position:absolute;left:{cx-R_}px;top:{cy-R_}px;width:{2*R_}px;height:{2*R_}px;border-radius:50%;border:1px solid rgba(255,255,255,.13)"></div>'
            for k,(ic,t) in enumerate(its):
                a=math.radians(a0+(a1-a0)*k/(len(its)-1)); x=cx+R_*math.cos(a); y=cy+R_*math.sin(a)
                s+=f'<div style="position:absolute;left:{x-40}px;top:{y-22}px;width:80px;text-align:center;font:500 12px/14px GS;color:#EEF1F5"><div style="display:inline-flex;background:#0D0F13;border-radius:50%;padding:5px">{I(ic,0,"font-size:26px")}</div><div>{t}</div></div>'
    return s+H
S['09-player']=page(player(),DK,915,412,'pl'); S['10-player-tools-fan']=page(player(tools=1),DK,915,412,'pl')
S['11-player-portrait']=page(player(412,915,pic='physics',title='Lecture 12 - Romantic Poetry',sub='STET English Lectures · 1 / 42',pos='18:22',tot='48:20',port=1),DK,412,915,'pl')
p,y=pile(712,W=560,k=5.1,b0=45)
tb=st()+f'<div class="top"><div style="font:600 23px GF">VidOne</div><div class="sp"></div>{ib("search")}{ib("settings")}</div>'+tabs(0)+p+f'<div style="position:absolute;left:590px;right:16px;top:104px"><div style="font:700 30px GF;padding-left:20px;letter-spacing:-.5px">STET English Lectures</div><div style="font:500 14px GS;color:var(--mut);padding:2px 20px 10px">4 new · 42 videos · 18.4 GB</div>'+''.join(lr(v,520) for v in LE[:6])+'</div>'+base("125 videos","7 folders · 48.6 GB",716)+H
S['12-tablet-home']=page(tb,GR,1280,800)
from playwright.async_api import async_playwright
async def go():
    only=sys.argv[1:]
    async with async_playwright() as p:
        b=await p.chromium.launch()
        for n,(w,h,html) in S.items():
            if only and n[:2] not in only: continue
            open('page2.html','w').write(html)
            pg=await b.new_page(viewport={'width':w,'height':h},device_scale_factor=2 if w==1280 else 2.62)
            await pg.goto('file:///home/claude/m13/page2.html'); await pg.evaluate('document.fonts.ready')
            await pg.screenshot(path=f'out2/{n}.jpg',type='jpeg',quality=93); await pg.close()
        await b.close()
asyncio.run(go())
