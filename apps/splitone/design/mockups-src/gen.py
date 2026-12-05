"""SplitOne full mockups (Step 4). Warm ledger, picks: Home B, Setup A, Detail A."""
import pathlib, sys
HERE = pathlib.Path(__file__).parent
sys.path.insert(0, str(HERE.parent / "layout-src"))
import importlib.util as _u; _s = _u.spec_from_file_location("layout_gen", HERE.parent / "layout-src" / "gen.py"); L = _u.module_from_spec(_s); _s.loader.exec_module(L)

OUT = HERE / "html"
OUT.mkdir(exist_ok=True)
ICON = (HERE.parent / "icon" / "app-icon.svg").read_text()

CSS = L.CSS + """
.sheetbg{position:absolute;inset:0;background:rgba(0,0,0,.38)}
.sheet{position:absolute;left:0;right:0;bottom:0;background:var(--card);border-radius:28px 28px 0 0;padding:10px 20px 40px;border-top:1px solid var(--border)}
.handle{width:32px;height:4px;border-radius:2px;background:var(--border);margin:0 auto 16px}
.sh-t{font-size:calc(19px*var(--font-scale,1));font-weight:800;margin-bottom:6px}
.sh-s{font-size:calc(13.5px*var(--font-scale,1));color:var(--on-surface-variant);font-weight:500;line-height:1.45}
.opt{display:flex;align-items:center;gap:14px;height:56px;padding:0 4px;font-size:calc(15px*var(--font-scale,1));font-weight:700}
.opt .ic{color:var(--on-surface-variant)}
.radio{width:20px;height:20px;border-radius:50%;border:2px solid var(--on-surface-variant);margin-left:auto}
.radio.on{border-color:var(--primary);box-shadow:inset 0 0 0 4px var(--card);background:var(--primary)}
.dialog{position:absolute;left:24px;right:24px;top:240px;background:var(--card);border-radius:28px;padding:24px}
.dlg-a{display:flex;justify-content:flex-end;gap:8px;margin-top:20px}
.set-h{font-size:calc(13px*var(--font-scale,1));font-weight:800;color:var(--primary);margin:18px 20px 6px}
.set{display:flex;align-items:center;gap:16px;padding:12px 20px;min-height:64px}
.set .ic{color:var(--on-surface-variant)}
.set .tx{flex:1}
.set .t1{font-size:calc(15.5px*var(--font-scale,1));font-weight:700}
.set .t2{font-size:calc(13px*var(--font-scale,1));color:var(--on-surface-variant);font-weight:500;margin-top:2px}
.swon{width:52px;height:32px;border-radius:16px;background:var(--primary);position:relative;flex:none}
.swon:after{content:'';position:absolute;right:4px;top:4px;width:24px;height:24px;border-radius:50%;background:var(--on-primary)}
.segbtn{display:flex;border:1px solid var(--border);border-radius:20px;overflow:hidden;height:40px;margin:4px 20px 0}
.segbtn div{flex:1;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:calc(13.5px*var(--font-scale,1));border-right:1px solid var(--border)}
.segbtn div:last-child{border-right:0}
.segbtn .on{background:var(--sec-c);color:var(--on-sec-c)}
.guide{display:flex;flex-direction:column;align-items:center;text-align:center;padding:0 28px}
.g-ill{width:240px;height:240px;border-radius:40px;background:var(--card);border:1px solid var(--border);display:flex;align-items:center;justify-content:center;margin:56px 0 32px}
.g-t{font-size:calc(26px*var(--font-scale,1));font-weight:800;letter-spacing:-.4px;line-height:1.15}
.g-s{font-size:calc(15px*var(--font-scale,1));color:var(--on-surface-variant);font-weight:500;line-height:1.5;margin-top:12px}
.dots{display:flex;gap:6px;justify-content:center}
.dots i{width:8px;height:8px;border-radius:4px;background:var(--border)}
.dots i.on{width:24px;background:var(--primary)}
.gbot{position:absolute;left:0;right:0;bottom:40px;padding:0 20px;display:flex;flex-direction:column;gap:18px}
.player{position:absolute;inset:0;background:#000}
.ctrl{position:absolute;left:0;right:0;bottom:24px;padding:16px 16px 20px;background:linear-gradient(transparent,rgba(0,0,0,.75))}
.scrub{height:4px;border-radius:2px;background:rgba(255,255,255,.3);margin:10px 0}
.scrub i{display:block;height:4px;width:38%;border-radius:2px;background:var(--accent)}
.step{display:flex;gap:14px;align-items:center;text-align:left;width:100%;padding:12px 14px;background:var(--card);border:1px solid var(--border);border-radius:16px;margin-top:10px}
.num{width:32px;height:32px;border-radius:50%;background:var(--sec-c);color:var(--on-sec-c);font-weight:800;display:flex;align-items:center;justify-content:center;flex:none;font-size:calc(15px*var(--font-scale,1))}
html[data-theme=light] .pbrow{display:none}
html[data-theme=light] .segbtn .od{background:transparent;color:inherit}
html:not([data-theme=light]) .segbtn .ol{background:transparent;color:inherit}
html[data-theme=amoled] .pbrow .sw{background:var(--primary)}
html[data-theme=amoled] .pbrow .sw:after{left:auto;right:4px;top:4px;width:24px;height:24px;background:var(--on-primary)}
.banner{display:flex;gap:10px;align-items:flex-start;padding:12px 14px;border-radius:16px;background:var(--info-c);color:var(--on-info-c);font-size:calc(13px*var(--font-scale,1));font-weight:600;margin-bottom:12px}
"""

S, H = L.STATUS, L.HOMEBAR
TOP, BACK, VID, CHIPS, BADGE, TARGET = L.TOP, L.BACK, L.VID, L.CHIPS, L.BADGE, L.TARGET


def page(body, extra_body_style=""):
    st = S.replace('class="status"', 'class="status" style="color:#fff"') if "#000" in extra_body_style else S
    return f'<!DOCTYPE html><html data-theme="light"><head><meta charset="utf-8"><style>{CSS}</style></head><body style="position:relative;{extra_body_style}">{st}{body}{H}</body></html>'


def up_next(name="Diwali at home", part="Post part 4 of 6"):
    return f'''<div class="next"><div class="thumb th1" style="width:72px;height:96px;border-radius:12px"><span class="dur">8:42</span></div>
  <div style="flex:1;min-width:0"><div class="meta" style="color:var(--on-sec-c);font-weight:700">Up next</div><div class="h1" style="font-size:calc(18px*var(--font-scale,1))">{name}</div>
  <div class="seg" style="height:10px"><i class="p"></i><i class="p"></i><i class="p"></i><i class="n"></i><i class="r"></i><i class="r"></i></div>
  <div class="tonal" style="margin-top:10px;justify-content:center"><span class="ic">send</span>{part}</div></div></div>'''


CARD_STET = L.split_card("th2", "51:06", "STET English lecture – Unit 1", "34 parts · 90 sec each", 64, '<span class="meta">Splitting… part 22 of 34</span>', '<span class="chipinfo">64%</span>')
CARD_WED = L.split_card("th3", "5:20", "Rahul's wedding dance", "4 parts · 90 sec each", 100, '<span class="ok"><span class="ic fill">check_circle</span>All posted</span>', '<span class="txtbtn">Delete parts</span>')
FAB = '<div class="fab"><span class="ic">add</span>Pick a video</div>'
P = {}

# 01 launch animation (key frame)
P["01-launch"] = page(f'''<div style="position:absolute;inset:0;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:18px">
 <div style="width:120px;height:120px;border-radius:32px;overflow:hidden;box-shadow:0 6px 20px rgba(0,0,0,.12)"><div style="width:120px;height:120px">{ICON.replace('<svg ', '<svg width="120" height="120" ')}</div></div>
 <div class="title" style="font-size:calc(30px*var(--font-scale,1))">Split<b>One</b></div>
 <div class="meta">Long videos, Status-ready</div></div>''')

# 02-04 setup guide
def guide(n, ill, t, s, btn, skip=True):
    dots = "".join(f'<i class="{"on" if i == n else ""}"></i>' for i in range(3))
    sk = '<div class="txtbtn" style="position:absolute;right:12px;top:36px">Skip</div>' if skip else ""
    return page(f'''{sk}<div class="guide"><div class="g-ill">{ill}</div><div class="g-t">{t}</div><div class="g-s">{s}</div></div>
 <div class="gbot"><div class="dots">{dots}</div>{btn}</div>''')

big_icon = ICON.replace('<svg ', '<svg width="200" height="200" style="border-radius:32px" ')
P["02-guide-1"] = guide(0, big_icon, "Post long videos on Status",
    "SplitOne cuts any video into parts of up to 90 seconds, at full quality, so you can post all of it in order.",
    '<div class="btn">Next</div>')
P["03-guide-2"] = guide(1, '<div style="width:100%;padding:0 20px">'
    '<div class="step"><div class="num">1</div><div><div class="pn">Pick a video</div><div class="meta">From the gallery, or share it here</div></div></div>'
    '<div class="step"><div class="num">2</div><div><div class="pn">Split</div><div class="meta">90, 60, 30 sec or your own</div></div></div>'
    '<div class="step"><div class="num">3</div><div><div class="pn">Post part by part</div><div class="meta">SplitOne remembers what\'s next</div></div></div></div>',
    "Three steps", "Each tap on Post opens WhatsApp with the next part ready. Just send it and come back.",
    '<div class="btn">Next</div>').replace('class="g-ill"', 'class="g-ill" style="background:transparent;border:0;width:100%;height:auto;margin:40px 0 24px"')
P["04-guide-3"] = guide(2, '<span class="ic" style="font-size:96px;color:var(--accent)">notifications_active</span>',
    "Know when it's ready",
    "Allow notifications to see splitting progress for long videos and a reminder when parts are waiting to be posted.",
    '<div class="btn">Allow notifications</div><div class="txtbtn" style="justify-content:center">Not now</div>', skip=False)

# 05 home, 06 empty
P["05-home"] = page(TOP + f'''<div class="wrap">{up_next()}
 <div class="sect"><h2>All splits</h2><span>3</span></div>{CARD_STET}{CARD_WED}</div>{FAB}''')
P["06-home-empty"] = page(TOP + '''<div class="wrap" style="display:flex;flex-direction:column;align-items:center;text-align:center;padding-top:70px">
 <div style="width:180px;height:180px;border-radius:36px;background:var(--card);border:1px solid var(--border);display:flex;align-items:center;justify-content:center"><span class="ic" style="font-size:80px;color:var(--accent)">movie</span></div>
 <div class="h1" style="margin-top:28px">No splits yet</div>
 <div class="sub" style="max-width:280px;margin-top:8px;line-height:1.5">Pick a long video and SplitOne will cut it into Status-sized parts.</div>
 <div class="hint" style="margin-top:20px"><span class="ic">ios_share</span>You can also share a video to SplitOne from any app</div></div>''' + FAB)

# 07 setup, 08 custom sheet, 09 post-to sheet, 10 low storage
SETUP = BACK.format(t="Diwali at home") + f'''<div class="wrap">{VID.format(h=200)}
 <div class="lbl">Part length</div>{CHIPS}{BADGE}{TARGET}</div>
 <div class="bottom" style="flex-direction:column;gap:6px"><div class="meta" style="text-align:center">6 parts · 5 × 90 sec + 1 × 72 sec</div><div class="btn"><span class="ic">content_cut</span>Split into 6 parts</div></div>'''
P["07-setup"] = page(SETUP)
P["08-custom-length"] = page(SETUP + '''<div class="sheetbg"></div><div class="sheet"><div class="handle"></div>
 <div class="sh-t">Custom part length</div><div class="sh-s">Between 5 and 90 seconds.</div>
 <div style="text-align:center;margin:22px 0 4px"><span class="big">45</span><span class="h1" style="margin-left:6px">sec</span></div>
 <div class="slider"><i style="width:47%"></i><b style="left:calc(47% - 12px)"></b></div>
 <div class="row meta"><span>5 sec</span><span>12 parts</span><span>90 sec</span></div>
 <div class="dlg-a"><div class="txtbtn">Cancel</div><div class="pbtn">Use 45 sec</div></div></div>''')
P["09-post-to"] = page(SETUP + '''<div class="sheetbg"></div><div class="sheet"><div class="handle"></div>
 <div class="sh-t">Post to</div><div class="sh-s">Where “Post part” sends each part.</div>
 <div class="opt"><span class="ic">chat</span>WhatsApp<div class="radio on"></div></div>
 <div class="opt"><span class="ic">storefront</span>WhatsApp Business<div class="radio"></div></div>
 <div class="opt"><span class="ic">apps</span>Ask every time<div class="radio"></div></div>
 <div class="sh-s" style="margin-top:6px">“Ask every time” also shows a second WhatsApp from Dual Apps and any other app.</div></div>''')
P["10-low-storage"] = page(SETUP + '''<div class="sheetbg"></div><div class="sheet"><div class="handle"></div>
 <div style="display:flex;gap:12px;align-items:center"><span class="ic" style="color:#B3261E;font-size:28px">sd_card_alert</span><div class="sh-t" style="margin:0">Not enough space</div></div>
 <div class="sh-s" style="margin-top:10px">The parts need about <b>186 MB</b>. Your phone has <b>94 MB</b> free.</div>
 <div class="lrow" style="margin-top:16px"><div class="thumb th3" style="width:40px;height:52px;border-radius:8px"></div><div class="tx"><div class="t1">Rahul's wedding dance</div><div class="t2">All posted · 118 MB</div></div><div class="obtn" style="height:40px;padding:0 14px">Delete</div></div>
 <div class="dlg-a"><div class="txtbtn">Cancel</div><div class="pbtn">Split anyway</div></div></div>''')

# 11 splitting
P["11-splitting"] = page(BACK.format(t="Diwali at home") + '''<div class="wrap" style="display:flex;flex-direction:column;align-items:center;text-align:center;padding-top:40px">
 <svg width="200" height="200" viewBox="0 0 200 200"><circle cx="100" cy="100" r="84" fill="none" stroke="var(--track)" stroke-width="14"/>
 <circle cx="100" cy="100" r="84" fill="none" stroke="var(--primary)" stroke-width="14" stroke-linecap="round" stroke-dasharray="527.8" stroke-dashoffset="263.9" transform="rotate(-90 100 100)"/>
 <text x="100" y="112" text-anchor="middle" font-family="Manrope" font-weight="800" font-size="40" fill="var(--on-surface)">50%</text></svg>
 <div class="h1" style="margin-top:24px">Splitting… part 3 of 6</div>
 <div class="sub" style="margin-top:6px">Full quality · about 10 seconds left</div>
 <div class="banner" style="margin-top:28px;text-align:left"><span class="ic" style="font-size:20px">info</span>You can leave this screen. Splitting keeps going and you'll get a notification when it's done.</div></div>
 <div class="bottom"><div class="obtn" style="flex:1">Cancel</div></div>''')

# 12 detail, 13 did it post, 14 all posted
def parts(n=6, posted=3):
    out = ""
    for i in range(1, n + 1):
        on = i <= posted
        ln = "1:12" if i == n else "1:30"
        lab = '<span class="ok" style="font-size:calc(12px*var(--font-scale,1))">Posted</span>' if on else ('<span class="chipinfo">Next</span>' if i == posted + 1 else "")
        out += (f'<div class="part"><div class="thumb th1"><span class="ic fill" style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;color:#fff;font-size:20px">play_arrow</span></div><div class="tx"><div class="pn">Part {i}</div><div class="meta">{ln}</div></div>{lab}'
                f'<div class="tick {"on" if on else ""}"><span class="ic {"fill" if on else ""}">{"check_circle" if on else "radio_button_unchecked"}</span></div></div>')
    return out

HDR = '<div class="back"><div class="icbtn"><span class="ic">arrow_back</span></div><div class="t">{t}</div><div class="icbtn"><span class="ic">more_vert</span></div></div>'
def detail(posted=3, n=6, btn=None):
    btn = btn or f'<div class="btn"><span class="ic">send</span>Post part {posted + 1}</div>'
    return HDR.format(t="Diwali at home") + f'''<div class="wrap">
 <div class="hero" style="gap:10px"><div class="row"><span class="meta">{posted} of {n} posted · WhatsApp</span><span class="txtbtn" style="height:auto;padding:0">Share all</span></div>
  <div class="bar"><i style="width:{posted*100//n}%"></i></div>{btn}</div>
 <div style="margin-top:8px">{parts(n, posted)}</div></div>'''
P["12-detail"] = page(detail())
P["13-did-it-post"] = page(detail() + '''<div class="sheetbg"></div><div class="sheet"><div class="handle"></div>
 <div class="sh-t">Did part 4 post?</div><div class="sh-s">SplitOne couldn't tell if you sent it in WhatsApp.</div>
 <div class="dlg-a" style="margin-top:22px"><div class="obtn">Not yet</div><div class="pbtn">Yes, posted</div></div></div>''')
P["14-all-posted"] = page(detail(6, 6, '<div class="ok" style="justify-content:center;height:48px;font-size:calc(15px*var(--font-scale,1))"><span class="ic fill">check_circle</span>All 6 parts posted</div>') + '''<div class="sheetbg"></div>
 <div class="dialog"><span class="ic" style="color:var(--success);font-size:32px">task_alt</span><div class="sh-t" style="margin-top:12px">All parts posted</div>
 <div class="sh-s">Delete the 6 parts from SplitOne to free 182 MB? Your original video stays in your gallery.</div>
 <div class="dlg-a"><div class="txtbtn">Keep</div><div class="pbtn">Delete parts</div></div></div>''')

# 15 part preview
P["15-preview"] = page('''<div class="player"><div class="th1" style="position:absolute;left:0;right:0;top:200px;height:400px"></div></div>
 <div style="position:absolute;top:28px;left:0;right:0;display:flex;align-items:center;padding:0 8px;color:#fff"><div class="icbtn"><span class="ic" style="color:#fff">close</span></div>
 <div style="flex:1;font-weight:800;font-size:calc(16px*var(--font-scale,1))">Part 4 of 6</div></div>
 <div class="ctrl"><div class="row" style="color:#fff;font-weight:700;font-size:calc(12.5px*var(--font-scale,1))"><span>0:34</span><span>1:30</span></div><div class="scrub"><i></i></div>
 <div class="row" style="margin-top:6px"><div class="icbtn"><span class="ic" style="color:#fff;font-size:32px">skip_previous</span></div>
 <div class="icbtn" style="width:64px;height:64px;background:rgba(255,255,255,.18)"><span class="ic fill" style="color:#fff;font-size:36px">pause</span></div>
 <div class="icbtn"><span class="ic" style="color:#fff;font-size:32px">skip_next</span></div></div>
 <div class="btn" style="margin-top:14px"><span class="ic">send</span>Post this part</div></div>''', "background:#000;color:#fff")

# 16 settings, 17 about
P["16-settings"] = page('<div class="back"><div class="icbtn"><span class="ic">arrow_back</span></div><div class="t">Settings</div></div>' + '''
 <div class="set-h">Appearance</div>
 <div class="segbtn"><div>System</div><div class="on ol">Light</div><div class="on od">Dark</div></div>
 <div class="set pbrow"><span class="ic">contrast</span><div class="tx"><div class="t1">Pure black</div><div class="t2">Darker dark mode for OLED screens</div></div><div class="sw"></div></div>
 <div class="set-h">Splitting</div>
 <div class="set"><span class="ic">timer</span><div class="tx"><div class="t1">Default part length</div><div class="t2">Last used (90 sec)</div></div></div>
 <div class="set"><span class="ic">send</span><div class="tx"><div class="t1">Post to</div><div class="t2">WhatsApp</div></div></div>
 <div class="set"><span class="ic">notifications</span><div class="tx"><div class="t1">“Post next part” reminder</div><div class="t2">After 30 minutes</div></div></div>
 <div class="set-h">Security & storage</div>
 <div class="set"><span class="ic">fingerprint</span><div class="tx"><div class="t1">App lock</div><div class="t2">Fingerprint or screen lock</div></div><div class="sw"></div></div>
 <div class="set"><span class="ic">storage</span><div class="tx"><div class="t1">Storage used</div><div class="t2">3 splits · 1.2 GB</div></div><div class="txtbtn" style="color:#B3261E">Delete all</div></div>
 <div class="set"><span class="ic">info</span><div class="tx"><div class="t1">About SplitOne</div></div><span class="ic">chevron_right</span></div>''')
P["17-about"] = page('<div class="back"><div class="icbtn"><span class="ic">arrow_back</span></div><div class="t">About</div></div>' + f'''
 <div style="display:flex;flex-direction:column;align-items:center;margin-top:30px">
 <div style="width:96px;height:96px;border-radius:26px;overflow:hidden">{ICON.replace('<svg ', '<svg width="96" height="96" ')}</div>
 <div class="title" style="margin-top:16px">Split<b>One</b></div><div class="meta" style="margin-top:4px">Version 1.0.0</div></div>
 <div class="set-h" style="margin-top:28px">Developer</div>
 <div class="set"><span class="ic">person</span><div class="tx"><div class="t1">Sushant Kumar</div></div></div>
 <div class="set"><span class="ic">mail</span><div class="tx"><div class="t1">sushant.sare@gmail.com</div><div class="t2">Send feedback or report a problem</div></div></div>
 <div class="set"><span class="ic">description</span><div class="tx"><div class="t1">Open-source licences</div></div><span class="ic">chevron_right</span></div>''')

for k, v in P.items():
    (OUT / f"{k}.html").write_text(v)

# tablet: home two-pane (list | detail); left Up-next card is the selected item, no duplicate Post button
TAB_UP = up_next().replace('<div class="tonal" style="margin-top:10px;justify-content:center"><span class="ic">send</span>Post part 4 of 6</div>', '<div class="meta" style="margin-top:8px;color:var(--on-sec-c);font-weight:700">3 of 6 posted · open on the right</div>').replace('<div class="next">', '<div class="next" style="outline:2px solid var(--primary);outline-offset:2px">')
T = f'''<!DOCTYPE html><html data-theme="light"><head><meta charset="utf-8"><style>{CSS}
html,body{{width:1280px;height:800px}} .pane{{position:absolute;top:28px;bottom:0;overflow:hidden}} .l{{left:0;width:440px;border-right:1px solid var(--border)}} .r{{left:440px;right:0}}
.r .wrap{{max-width:760px}}</style></head><body style="position:relative">{S}
<div class="pane l">{TOP}<div class="wrap">{TAB_UP}<div class="sect"><h2>All splits</h2><span>3</span></div>{CARD_STET}{CARD_WED}</div>
<div class="fab" style="bottom:20px">{'<span class="ic">add</span>Pick a video'}</div></div>
<div class="pane r">{detail().replace('<div class="icbtn"><span class="ic">arrow_back</span></div>', '<div style="width:12px"></div>')}</div></body></html>'''
(OUT / "tablet-01-home.html").write_text(T)
print("ok", len(P) + 1)
