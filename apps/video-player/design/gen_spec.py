import re,asyncio,sys
G=re.search(r'pathData="([^"]+)"',open('/home/claude/vp_sym/xml/ic_video_library.xml').read()).group(1)
kt=open('/home/claude/vp/apps/video-player/app/src/main/java/com/sushant/vidone/ui/theme/Color.kt').read()
def roles(n):
    b=kt[kt.index('val '+n):]; b=b[:b.index('\n)')]
    return {k:'#'+v[2:] for k,v in re.findall(r'(\w+) = Color\(0x([0-9A-F]{8})\)',b)}
L=roles('LightColors'); D=roles('DarkColors'); B=dict(D); B.update({k:'#000000' for k in ['background','surface','surfaceContainerLowest']}); B.update(roles('BlackColors'))
L.update(surfaceContainerLow='#E8F0EA',surfaceContainer='#E2EAE4',surfaceContainerHigh='#DAE5DE',surfaceContainerHighest='#D2DDD5')
D.update(surfaceContainerLow='#141B18',surfaceContainer='#19211D',surfaceContainerHigh='#1E2823',surfaceContainerHighest='#252E29')
B.update(surfaceContainerLow='#1A1A1A',surfaceContainer='#262626',surfaceContainerHigh='#313131',surfaceContainerHighest='#3A3A3A')
import os
if os.environ.get('SWAP'): L.update(background='#E2EAE4',surface='#E2EAE4',surfaceContainer='#F6FAF6',surfaceContainerHigh='#F6FAF6')
def var(r): return ';'.join(f'--{k}:{v}' for k,v in r.items())
CSS='''@font-face{font-family:GS;src:url(google_sans.ttf);font-weight:100 900}@font-face{font-family:GF;src:url(google_sans_flex.ttf);font-weight:100 900}@font-face{font-family:Sym;src:url(sym.woff2);font-weight:100 700}
*{box-sizing:border-box;margin:0;padding:0}body{font-family:GS;overflow:hidden}
.i{font-family:Sym;font-weight:400;font-size:24px;line-height:1;font-feature-settings:'liga';font-variation-settings:'FILL' 0,'wght' 500,'opsz' 24,'GRAD' 0;display:inline-block;white-space:nowrap;flex:none;width:1em;height:1em;overflow:hidden}
.i.f{font-variation-settings:'FILL' 1,'wght' 500,'opsz' 24,'GRAD' 0}
.s{position:relative;overflow:hidden;background:var(--background);color:var(--onSurface)}
.st{position:absolute;top:0;left:0;right:0;height:40px;display:flex;align-items:center;justify-content:space-between;padding:0 24px;font:500 14px GS;z-index:9}.st .i{font-size:17px;margin-left:4px}.st span.r{display:flex}
.h{position:absolute;bottom:8px;left:50%;width:108px;height:4px;margin-left:-54px;border-radius:2px;background:currentColor;opacity:.6;z-index:9}
.bar{height:56px;display:flex;align-items:center;padding:0 4px}.ib{width:48px;height:48px;display:flex;align-items:center;justify-content:center;flex:none;color:var(--onSurfaceVariant)}.ib.o{color:var(--onSurface)}
.sp{flex:1}.con{display:flex;gap:2px;margin:4px 16px 0}.con div{flex:1;height:40px;display:flex;align-items:center;justify-content:center;font:500 14px GS;background:var(--surfaceContainer);color:var(--onSurfaceVariant);border-radius:8px}
.con div:first-child{border-radius:20px 8px 8px 20px}.con div:last-child{border-radius:8px 20px 20px 8px}.con .on{background:var(--primary);color:var(--onPrimary);border-radius:20px!important}
.cnt{display:flex;align-items:center;height:42px;padding:0 10px 0 20px;margin:2px 0 4px;font:400 13px GS;color:var(--onSurfaceVariant)}.cnt .ib{height:42px;width:44px;color:var(--onSurface)}
.g{margin:0 16px;display:flex;flex-direction:column;gap:2px}.r1{background:var(--surfaceContainer);border-radius:4px;display:flex;align-items:center;gap:12px;padding:10px 16px;min-height:72px}
.g .r1:first-child{border-top-left-radius:16px;border-top-right-radius:16px}.g .r1:last-child{border-bottom-left-radius:16px;border-bottom-right-radius:16px}
.t{font:400 16px/22px GS;color:var(--onSurface);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.u{font:400 13px/18px GS;color:var(--onSurfaceVariant)}.m{flex:1;min-width:0}.v{font:500 14px GS;color:var(--primary);white-space:nowrap}
.fi{width:56px;height:56px;border-radius:8px;background-size:cover;background-position:center;flex:none}
.th{width:114px;height:64px;border-radius:8px;background-size:cover;background-position:center;flex:none;position:relative;overflow:hidden}
.du{position:absolute;right:7px;bottom:7px;background:rgba(0,0,0,.72);color:#fff;font:500 11px/16px GS;padding:0 6px;border-radius:6px}.pr{position:absolute;left:8px;right:8px;bottom:5px;height:4px;border-radius:2px;background:rgba(255,255,255,.45);overflow:hidden}.pr b{display:block;height:4px;border-radius:2px;background:var(--pg,#A1D1BB)}
.fab{position:absolute;right:20px;bottom:36px;width:64px;height:64px;border-radius:32px;background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center;box-shadow:0 4px 10px rgba(0,0,0,.28)}.fab .i{font-size:32px}
.hd{font:400 32px/40px GF;padding:14px 20px 8px}.gt{font:500 14px GS;color:var(--primary);padding:18px 28px 8px}
.sw{width:52px;height:32px;border-radius:16px;background:var(--primary);position:relative;flex:none}.sw:after{content:'check';font:500 16px/24px Sym;text-align:center;color:var(--primary);position:absolute;right:4px;top:4px;width:24px;height:24px;border-radius:12px;background:var(--onPrimary)}
.sw.x{background:var(--surfaceContainerHighest);border:2px solid var(--outline)}.sw.x:after{content:'';width:16px;height:16px;left:6px;top:6px;background:var(--outline)}
.chips{display:flex;gap:8px;padding:0 16px 12px}.chip{height:32px;border-radius:8px;border:1px solid var(--outlineVariant);padding:0 14px;font:500 13px/30px GS;color:var(--onSurfaceVariant);white-space:nowrap}.chip.on{background:var(--secondaryContainer);border-color:transparent;color:var(--onSecondaryContainer)}
.scr{position:absolute;inset:0;background:rgba(0,0,0,.42)}.sheet{position:absolute;left:0;right:0;bottom:0;background:var(--surfaceContainerLow);border-radius:28px 28px 0 0;padding:10px 0 34px}.grab{width:32px;height:4px;border-radius:2px;background:var(--onSurfaceVariant);opacity:.4;margin:4px auto 14px}.mi{display:flex;align-items:center;gap:18px;height:52px;padding:0 26px;font:400 16px GS}.mi .i{color:var(--onSurfaceVariant)}
.pl{background:#000;color:#fff}.pl .fr{position:absolute;inset:0;background-size:cover;background-position:center}.pl .sh{position:absolute;inset:0}.pi{width:48px;height:48px;display:flex;align-items:center;justify-content:center;flex:none;color:#fff;filter:drop-shadow(0 1px 3px rgba(0,0,0,.75))}
.pt{font:500 17px/22px GS;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;text-shadow:0 1px 3px rgba(0,0,0,.7)}.ps{font:400 13px/17px GS;opacity:.85;text-shadow:0 1px 3px rgba(0,0,0,.7)}
.sk{display:flex;align-items:center;gap:14px;font:500 14px GS;text-shadow:0 1px 3px rgba(0,0,0,.7)}.ln{flex:1;height:4px;border-radius:2px;background:rgba(255,255,255,.38);position:relative}.ln b{position:absolute;left:0;top:0;height:4px;border-radius:2px;background:#A1D1BB}.ln i{position:absolute;top:-4px;width:12px;height:12px;border-radius:6px;background:#A1D1BB;margin-left:-6px}.ln u{position:absolute;top:-1px;width:6px;height:6px;border-radius:3px;background:#FFD98A}
.tl{background:rgba(255,255,255,.09);border-radius:14px;height:72px;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;font:500 11.5px/13px GS;text-align:center;color:#DDE8E1}
'''
I=lambda n,f=0,s='':f'<span class="i{" f" if f else ""}" style="{s}">{n}</span>'
ib=lambda n,o=1:f'<div class="ib{" o" if o else ""}">{I(n)}</div>'
def st(t='9:41',col=''): return f'<div class="st" style="{col}"><span>{t}</span><span class="r">{I("signal_cellular_alt",1)}{I("wifi",1)}{I("battery_full",1)}</span></div>'
H='<div class="h"></div>'
def page(body,W=412,Hh=915,r=L,cls=''): return W,Hh,f'<html><head><meta charset=utf8><style>{CSS}</style></head><body><div class="s {cls}" style="width:{W}px;height:{Hh}px;{var(r)};--pg:{D["primary"]}">{body}</div></body></html>'
FO=[("STET English Lectures",42,"18.4 GB","physics","4 new"),("Movies",8,"14.2 GB","road",""),("Camera",31,"6.1 GB","fields","2 new"),("Cricket",19,"4.3 GB","cricket",""),("WhatsApp Video",14,"0.9 GB","city",""),("Cooking",6,"2.8 GB","cooking",""),("Trips",5,"1.9 GB","mountains","")]
VI=[("Lecture 12 - Romantic Poetry","physics","48:20",0,"New","FHD · 612 MB"),("Lecture 11 - Hindi Vyakaran","hindi","52:07",.62,"In progress","FHD · 655 MB"),("Himalaya Road Trip","mountains","12:45",0,"New","4K · 1.8 GB"),("India vs Australia Highlights","cricket","22:18",.3,"In progress","HD · 540 MB"),("Village at Sunset","fields","3:12",1,"Watched","4K · 710 MB"),("Paneer Masala","cooking","9:36",0,"","FHD · 280 MB"),("Night City Drive","city","18:02",1,"Watched","HD · 390 MB"),("The Long Road","road","2:04:31",.14,"In progress","FHD · 2.6 GB"),("Forest Walk","forest","6:40",0,"","FHD · 210 MB")]
def frow(f,sel=0):
    n,c,z,p,new=f; return f'<div class="r1" style="{"background:var(--secondaryContainer)" if sel else ""}"><div class="fi" style="background-image:url(t/t_{p}.webp)"></div><div class="m"><div class="t">{n}</div><div class="u">{c} videos · {z}</div></div>{f"<div class=v>{new}</div>" if new else ""}</div>'
def vrow(v):
    n,p,d,pr,s,z=v
    a={'New':'<span style="color:var(--primary);font-weight:500">New</span> · ','In progress':'In progress · ','Watched':I("check_circle",1,"font-size:14px;color:var(--primary);vertical-align:-2px;margin-right:4px")+'Watched · ','':''}[s]
    bar=f'<div class="pr"><b style="width:{pr*100}%"></b></div>' if 0<pr<1 else ''
    return f'<div class="r1" style="min-height:84px;padding-right:4px"><div class="th" style="background-image:url(t/t_{p}.webp)"><span class="du" style="{"bottom:13px" if bar else ""}">{d}</span>{bar}</div><div class="m"><div class="t" style="white-space:normal;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;font-size:16px;line-height:20px">{n}</div><div class="u" style="white-space:nowrap">{a}{z}</div></div>{ib("more_vert",0)}</div>'
def top(): return f'<div style="height:40px"></div><div class="bar" style="padding-left:20px"><div style="font:500 24px GF">VidOne</div><div class="sp"></div>{ib("search")}{ib("settings")}</div>'
def con(k,o=("Folders","All videos","Recent")): return '<div class="con">'+''.join(f'<div class="{"on" if i==k else ""}">{t}</div>' for i,t in enumerate(o))+'</div>'
def cnt(t,ic="grid_view"): return f'<div class="cnt"><div class="sp">{t}</div>{ib("sort")}{ib(ic)}</div>'
USB=f'<div class="g" style="margin-bottom:10px"><div class="r1" style="background:var(--secondaryContainer);border-radius:16px"><div class="fi" style="background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center">{I("usb")}</div><div class="m"><div class="t" style="color:var(--onSecondaryContainer);font-weight:500">SanDisk USB</div><div class="u" style="color:var(--onSecondaryContainer)">USB drive · 21.4 GB free of 64 GB</div></div>{I("chevron_right",0,"color:var(--onSecondaryContainer)")}</div></div>'
FAB=f'<div class="fab">{I("play_arrow",1)}</div>'
CT="7 folders · 125 videos · 48.6 GB"
def home(usb=0): return st()+top()+con(0)+cnt(CT)+(USB if usb else '')+'<div class="g">'+''.join(map(frow,FO))+'</div>'+FAB+H
def inner(t,acts=''): return f'<div style="height:40px"></div><div class="bar">{ib("arrow_back")}<div class="sp"></div>{acts}</div><div class="hd">{t}</div>'
def row(i,t,u='',v='',chev=0,sw=None): return f'<div class="r1" style="padding:10px 16px;gap:12px;min-height:{72 if u else 56}px">{I(i,0,"color:var(--onSurfaceVariant);font-size:20px")}<div class="m"><div class="t">{t}</div>{f"<div class=u>{u}</div>" if u else ""}</div>{f"<div class=v>{v}</div>" if v else ""}{I("chevron_right",0,"color:var(--onSurfaceVariant);font-size:20px") if chev else ""}{"" if sw is None else f"<div class=\'sw{chr(32)+chr(120) if not sw else str()}\'></div>"}</div>'
folder=st()+f'<div style="height:40px"></div><div class="bar">{ib("arrow_back")}<div class="sp"></div>{ib("search")}{ib("shuffle")}{ib("more_vert")}</div><div class="hd" style="font-size:28px;padding-bottom:0">STET English Lectures</div><div class="u" style="padding:2px 20px 10px">42 videos · 18.4 GB</div>'
LE=[("Lecture 12 - Romantic Poetry","physics","48:20",0,"New","FHD · 612 MB"),("Lecture 11 - Hindi Vyakaran","hindi","52:07",.62,"In progress","FHD · 655 MB"),("Lecture 10 - Practice Set","physics","41:15",.2,"In progress","FHD · 498 MB"),("Lecture 9 - Sangya aur Sarvanam","hindi","55:48",1,"Watched","FHD · 701 MB"),("Lecture 8 - Prose and Essays","physics","46:02",1,"Watched","HD · 402 MB"),("Lecture 7 - Visheshan","hindi","50:33",1,"Watched","HD · 455 MB"),("Lecture 6 - Drama","physics","44:19",1,"Watched","HD · 388 MB"),("Lecture 5 - Kriya aur Kaal","hindi","47:10",1,"Watched","HD · 410 MB")]
folder+='<div class="g">'+''.join(map(vrow,LE))+'</div>'
S={}
S['01-home-light']=page(home())
S['02-home-with-usb-drive']=page(home(1))
S['03-all-videos']=page(st()+top()+con(1)+cnt("125 videos · 48.6 GB")+'<div class="chips"><div class="chip on">All</div><div class="chip">Unwatched</div><div class="chip">In progress</div><div class="chip">HD and above</div></div><div class="g">'+''.join(map(vrow,VI))+'</div>'+FAB+H)
REC=[VI[7],VI[1],VI[3],VI[4],VI[6]]
S['04-recent']=page(st()+top()+con(2)+cnt("5 videos · 4.9 GB")+'<div class="g">'+''.join(map(vrow,REC))+'</div>'+FAB+H)
S['05-folder']=page(folder+FAB+H)
MI=[("play_arrow","Play"),("share","Share"),("done_all","Mark as watched"),("edit","Rename"),("drive_file_move","Move to folder"),("visibility_off","Hide in Private folder"),("info","Details"),("delete","Delete")]
S['06-video-menu']=page(folder+f'<div class="scr" style="z-index:10"></div><div class="sheet" style="z-index:11"><div class="grab"></div><div style="display:flex;gap:14px;align-items:center;padding:0 22px 12px"><div class="th" style="width:96px;height:54px;background-image:url(t/t_physics.webp)"></div><div class="m"><div class="t" style="font-weight:500">Lecture 12 - Romantic Poetry</div><div class="u">48:20 · FHD · 612 MB</div></div></div>'+''.join(f'<div class="mi" style="{"color:var(--error)" if t=="Delete" else ""}">{I(i,0,"color:var(--error)" if t=="Delete" else "")}{t}</div>' for i,t in MI)+'</div><div class="h" style="z-index:12"></div>')
UF=[("Web Series",12,"9.6 GB","concert",""),("Documentaries",7,"5.2 GB","space","")]
UV=[("Old Family Video","beach","14:22",0,"","SD · 320 MB"),("Space Journey","space","1:32:10",.45,"In progress","FHD · 2.1 GB"),("Northern Lights","aurora","8:05",0,"","4K · 940 MB"),("Live Concert","concert","1:04:51",0,"","SD · 410 MB")]
S['07-usb-drive-open']=page(st()+inner("SanDisk USB",ib("search")).replace('padding:14px 20px 8px','')+'<div class="u" style="padding:0 20px 0">USB drive · 21.4 GB free of 64 GB</div>'+cnt("2 folders · 4 videos")+'<div class="g" style="margin-bottom:14px">'+''.join(map(frow,UF))+'</div><div class="g">'+''.join(map(vrow,UV))+'</div>'+H)
sett=inner("Settings")+'<div class="gt" style="padding-top:8px">Appearance</div>'+con(1,("System","Light","Dark"))
sett+='<div class="gt">Home screen</div><div class="g">'+row("play_circle","Floating play button","Resume your last video from the home screen",sw=1)+row("lan","Network","Play a link, computers on Wi-Fi",chev=1)+'</div><div class="gt">Player</div><div class="g">'+row("dashboard_customize","Player layout",v="Clean + Tools")+row("swipe","Gestures","Brightness, volume, seek, double-tap, zoom",chev=1)+row("forward_10","Double-tap skips",v="10 s")+row("speed","Default speed",v="1.0×")+row("history","Resume where you stopped","Each video starts from where you left it",sw=1)+row("picture_in_picture_alt","Pop-up when leaving the app","Picture-in-picture when you go Home",sw=1)+row("headphones","Keep playing in background","Sound continues with the screen off",sw=0)+'</div>'
S['08-settings']=page(st()+sett+H)
S['09-network']=page(st()+inner("Network",ib("help"))+f'<div style="display:flex;gap:8px;margin:8px 16px 0"><div style="flex:1;height:56px;border-radius:28px;background:var(--surfaceContainerHigh);display:flex;align-items:center;gap:14px;padding:0 20px" class="u">{I("link")}<span style="font-size:16px">Type a video link</span></div><div style="width:80px;height:56px;border-radius:28px;background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center;font:500 15px GS">Play</div></div><div class="gt">Recent links</div><div class="g">'+row("movie","lecture-stream.m3u8","example.com")+row("movie","village-fair.mp4","example.org")+'</div><div class="gt">Computers on Wi-Fi (shared folders)</div><div class="g">'+row("computer","HP Laptop","192.168.1.12",chev=1)+row("add","Add a computer")+'</div>'+H)
S['10-home-dark']=page(home(1),r=D)
S['11-home-pure-black']=page(home(),r=B)
def ctl(title,sub,pos,tot,frac,W,Hh,land,extra='',pic='mountains',hide=0):
    px=36 if land else 8
    sh='linear-gradient(rgba(0,0,0,.62),transparent 34%,transparent 52%,rgba(0,0,0,.72))'
    fr=f'<div class="fr" style="background-image:url(t/t_{pic}.webp)"></div>' if land else f'<div class="fr" style="inset:auto 0;top:{(Hh-232)//2}px;height:232px;background-image:url(t/t_{pic}.webp)"></div>'
    b=fr+f'<div class="sh" style="background:{sh}"></div>'+st('9:41',f'height:{26 if land else 40}px;padding:0 {px+12 if land else 24}px')
    b+=f'<div style="position:absolute;top:{26 if land else 40}px;left:{px}px;right:{px}px;display:flex;align-items:center;height:56px"><div class="pi">{I("arrow_back")}</div><div class="m" style="padding:0 6px"><div class="pt">{title}</div><div class="ps">{sub}</div></div><div class="pi">{I("bookmark_add")}</div><div class="pi">{I("tune")}</div></div>'
    b+=f'<div class="sk" style="position:absolute;left:{px+14}px;right:{px+14}px;bottom:{86 if land else 116}px"><span>{pos}</span><div class="ln"><b style="width:{frac*100}%"></b><u style="left:22%"></u><u style="left:71%"></u><i style="left:{frac*100}%"></i></div><span>{tot}</span></div>'
    b+=f'<div style="position:absolute;left:{px}px;right:{px}px;bottom:{22 if land else 44}px;height:56px;display:flex;align-items:center"><div class="pi">{I("lock_open")}</div><div class="sp"></div><div class="pi">{I("aspect_ratio")}</div><div class="pi">{I("screen_rotation")}</div><div class="pi">{I("picture_in_picture_alt")}</div><div class="pi" style="position:absolute;left:50%;margin-left:-28px;width:56px;height:56px">{I("pause",1,"font-size:42px")}</div></div>'
    return b+extra+H
S['12-player-landscape']=page(ctl("Himalaya Road Trip","Trips · 1 / 5","4:52","12:45",.38,915,412,1),915,412,cls='pl')
TL=[("subtitles","Subtitles<br>& audio"),("speed","Speed 1.0×"),("bookmarks","Bookmarks"),("equalizer","Sound"),("photo_camera","Screenshot"),("bedtime","Sleep timer"),("fast_forward","Skip silence"),("headphones","Background"),("open_in_new","Pop-up"),("repeat_one","Repeat one")]
panel=f'<div style="position:absolute;top:0;right:0;bottom:0;width:330px;background:rgba(15,21,18,.95);border-radius:28px 0 0 28px;padding:30px 18px 0;z-index:8"><div style="display:flex;align-items:center;gap:10px;font:500 17px GS;height:36px;margin-bottom:6px">{I("tune",0,"font-size:22px")}Tools</div><div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:8px">'+''.join(f'<div class="tl">{I(i)}{t}</div>' for i,t in TL)+'</div></div>'
S['13-player-tools']=page(ctl("Himalaya Road Trip","Trips · 1 / 5","4:52","12:45",.38,915,412,1,panel),915,412,cls='pl')
up=f'<div style="position:absolute;right:50px;bottom:112px;width:290px;background:rgba(20,27,24,.96);border-radius:28px;padding:16px 18px"><div style="font:500 13px GS;color:#A3AEA7">Up next in 6 s</div><div style="font:500 16px/24px GS;color:#DDE8E1">The Long Road</div><div style="display:flex;justify-content:flex-end;gap:8px;margin-top:10px"><div style="height:40px;padding:0 16px;font:500 14px/40px GS">Cancel</div><div style="height:40px;padding:0 22px;border-radius:20px;background:#A1D1BB;color:#1A4837;font:500 14px/40px GS">Play now</div></div></div>'
S['14-player-up-next']=page(ctl("Himalaya Road Trip","Trips · 1 / 5","12:39","12:45",.992,915,412,1,up),915,412,cls='pl')
S['15-player-portrait']=page(ctl("Lecture 12 - Romantic Poetry","STET English Lectures · 12 / 42","18:22","48:20",.38,412,915,0,pic='physics'),cls='pl')
ic=lambda s:f'<svg viewBox="80 80 800 800" width="{s}" height="{s}" style="display:block;margin:0 auto"><path fill="var(--icon)" d="{G}"/></svg>'
AB=st()+f'<div style="height:40px"></div><div class="bar">{ib("arrow_back")}<div style="font:400 22px GS;padding-left:4px">About</div></div><div style="height:28px"></div>'+ic(104)+'<div style="text-align:center;font:400 26px GF;margin-top:18px">VidOne</div><div class="u" style="text-align:center;margin:8px 0 30px;font-size:14px">Version 1.3.0</div><div class="g">'+row("person","Developed by","Sushant Kumar")+row("mail","sushant.sare@gmail.com")+row("description","Open-source licences",chev=1)+'</div>'+H
S['16-about']=page(AB,r={**L,'icon':'#000000'})
S['16-about-dark']=page(AB,r={**D,'icon':'#FFFFFF'})
tab=st()+f'<div style="height:36px"></div><div class="bar" style="padding:0 16px 0 28px"><div style="font:500 26px GF">VidOne</div><div class="sp"></div>{ib("search")}{ib("settings")}</div><div style="padding:0 8px">{con(0)}</div><div style="padding:0 8px">{cnt(CT)}</div><div style="display:flex;padding:0 8px"><div style="width:44%">{USB.replace(chr(34)+"margin-bottom:10px"+chr(34),chr(34)+"margin:0 4px 10px 16px"+chr(34))}<div class="g" style="margin-right:4px">'+''.join(frow(f,i==0) for i,f in enumerate(FO))+'</div></div><div style="flex:1"><div style="display:flex;align-items:baseline;gap:10px;padding:2px 24px 12px"><span style="font:500 18px GS">STET English Lectures</span><span class="u">42 videos · 18.4 GB</span></div><div class="g">'+''.join(map(vrow,LE[:6]))+'</div></div></div>'+FAB+H
S['17-tablet-home']=page(tab,1280,800)
S['18-tablet-player']=page(ctl("Himalaya Road Trip","Trips · 1 / 5","4:52","12:45",.38,1280,800,1),1280,800,cls='pl')
from playwright.async_api import async_playwright
async def go():
    only=sys.argv[1:]
    async with async_playwright() as p:
        b=await p.chromium.launch()
        for n,(w,h,html) in S.items():
            if only and n[:2] not in only: continue
            open('page.html','w').write(html)
            pg=await b.new_page(viewport={'width':w,'height':h},device_scale_factor=2 if w==1280 else 2.62)
            await pg.goto('file:///home/claude/m13/page.html'); await pg.evaluate('document.fonts.ready')
            await pg.screenshot(path=f'{os.environ["O"]}/{n}.jpg',type='jpeg',quality=93); await pg.close()
        await b.close()
asyncio.run(go())
