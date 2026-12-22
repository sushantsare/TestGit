"""Step 3 layout options for ChatOne (Home and Chat), warm Expressive scheme, light mode.
Usage: python3 layouts.py <out_dir>"""
import sys, json, pathlib
from playwright.sync_api import sync_playwright

HERE = pathlib.Path(__file__).resolve().parent
S = json.load(open(HERE / 'scheme.json'))['light']
FONTS = (HERE.parent / 'fonts').as_uri()

def css():
    v = ';'.join(f'--{k}:{c}' for k, c in S.items())
    return f"""
@font-face{{font-family:RF;src:url({FONTS}/roboto-flex-latin-wght-normal.woff2);font-weight:100 1000}}
@font-face{{font-family:'Material Symbols Outlined';src:url({FONTS}/material-symbols-outlined.woff2)}}
:root{{{v}}}
*{{box-sizing:border-box;margin:0;padding:0}}
body{{background:#EFE7DF;font-family:RF;padding:24px;width:1176px;color:var(--onSurface)}}
h1{{font-size:26px;font-weight:750;margin:0 0 4px 4px}} .sub{{font-size:15px;color:var(--onSurfaceVariant);margin:0 0 18px 4px}}
.row{{display:flex;gap:24px}} .cap{{font-size:16px;font-weight:750;margin-top:10px;text-align:center}} .cap2{{font-size:13px;color:var(--onSurfaceVariant);text-align:center;margin-top:2px;width:360px}}
.ico{{font-family:'Material Symbols Outlined';font-size:24px;line-height:1;display:inline-block;font-variation-settings:'FILL' 0,'wght' 400}}
.fill{{font-variation-settings:'FILL' 1,'wght' 500}}
.phone{{width:360px;height:800px;border-radius:28px;overflow:hidden;position:relative;background:var(--background);box-shadow:0 2px 10px rgba(0,0,0,.18);display:flex;flex-direction:column}}
.status{{height:28px;flex:none;display:flex;justify-content:space-between;align-items:center;padding:0 20px;font-size:13px;font-weight:600}} .status .ico{{font-size:16px}}
.ib{{width:48px;height:48px;border-radius:50%;display:flex;align-items:center;justify-content:center;color:var(--onSurfaceVariant);flex:none}}
.av{{border-radius:50%;flex:none;display:flex;align-items:center;justify-content:center;font-weight:700}}
.chip{{height:32px;padding:0 14px;display:flex;align-items:center;font-size:14px;font-weight:600;border:1px solid var(--outlineVariant);color:var(--onSurfaceVariant);border-radius:8px;flex:none}}
.chip.sel{{background:var(--secondaryContainer);color:var(--onSecondaryContainer);border-color:var(--secondaryContainer)}}
.chip .n{{margin-left:6px;font-size:12px;font-weight:750}}
.chat{{display:flex;align-items:center;gap:14px;padding:0 16px;height:72px}}
.mid{{flex:1;min-width:0}} .nm{{font-size:16px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;display:flex;gap:4px;align-items:center}}
.pv{{font-size:14px;color:var(--onSurfaceVariant);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;margin-top:2px;display:flex;gap:3px;align-items:center}} .pv .ico{{font-size:17px}}
.unread .nm{{font-weight:800}} .unread .pv{{color:var(--onSurface);font-weight:600}}
.rt{{display:flex;flex-direction:column;align-items:flex-end;gap:6px;flex:none}} .tm{{font-size:12px;color:var(--onSurfaceVariant)}} .unread .tm{{color:var(--primary);font-weight:750}}
.badge{{min-width:22px;height:22px;border-radius:9px;background:var(--primary);color:var(--onPrimary);font-size:12px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 6px}}
.meta .ico{{font-size:18px;color:var(--onSurfaceVariant)}}
.fab{{position:absolute;right:16px;bottom:96px;height:64px;padding:0 22px 0 18px;display:flex;align-items:center;gap:10px;background:var(--primaryContainer);color:var(--onPrimaryContainer);font-weight:750;font-size:16px;border-radius:22px;box-shadow:0 3px 8px rgba(0,0,0,.22)}}
.nav{{position:absolute;left:0;right:0;bottom:0;height:80px;background:var(--surfaceContainer);display:flex}}
.ni{{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;font-size:12px;font-weight:600;color:var(--onSurfaceVariant)}}
.ni .pill{{width:64px;height:32px;border-radius:16px;display:flex;align-items:center;justify-content:center;position:relative}}
.ni.sel{{color:var(--onSurface);font-weight:800}} .ni.sel .pill{{background:var(--secondaryContainer);color:var(--onSecondaryContainer)}}
.dot{{position:absolute;top:2px;right:12px;min-width:16px;height:16px;border-radius:8px;background:var(--error);color:var(--onError);font-size:10px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 4px}}
.sys{{display:flex;align-items:center;gap:14px;padding:0 14px;height:56px}} .sys .si{{width:40px;height:40px;border-radius:14px;background:var(--secondaryContainer);color:var(--onSecondaryContainer);display:flex;align-items:center;justify-content:center}}
.sys .t{{flex:1;font-size:15px;font-weight:700}} .sys .c{{font-size:13px;font-weight:750;color:var(--onSurfaceVariant)}}
.grp{{margin:0 12px 10px;display:flex;flex-direction:column;gap:3px}} .grp>div{{background:var(--surfaceContainerLowest);border-radius:6px}}
.grp>div:first-child{{border-radius:22px 22px 6px 6px}} .grp>div:last-child{{border-radius:6px 6px 22px 22px}}
/* chat screen */
.cbar{{height:64px;flex:none;display:flex;align-items:center;padding:0 4px;gap:6px;background:var(--surfaceContainer)}}
.cbar .who{{flex:1;min-width:0}} .cbar .t1{{font-size:17px;font-weight:750}} .cbar .t2{{font-size:13px;color:var(--primary);font-weight:600}}
.msgs{{flex:1;overflow:hidden;padding:8px 12px;display:flex;flex-direction:column;gap:6px}}
.date{{align-self:center;font-size:12px;font-weight:700;color:var(--onSurfaceVariant);background:var(--surfaceContainerHigh);padding:4px 12px;border-radius:10px;margin:4px 0}}
.b{{max-width:78%;padding:8px 12px 6px;border-radius:20px;font-size:15px;line-height:1.35;position:relative}}
.in{{align-self:flex-start;background:var(--surfaceContainerHigh);color:var(--onSurface)}}
.out{{align-self:flex-end;background:var(--primaryContainer);color:var(--onPrimaryContainer)}}
.snd{{font-size:13px;font-weight:750;margin-bottom:2px}}
.ft{{font-size:11px;opacity:.8;text-align:right;margin-top:2px;display:flex;justify-content:flex-end;gap:3px;align-items:center}} .ft .ico{{font-size:15px}}
.q{{border-left:3px solid var(--primary);background:rgba(0,0,0,.05);border-radius:8px;padding:4px 8px;margin-bottom:4px;font-size:13px}}
.out .q{{border-color:var(--onPrimaryContainer)}}
.react{{position:absolute;bottom:-12px;left:12px;background:var(--surfaceContainerLowest);border:1px solid var(--outlineVariant);border-radius:12px;font-size:12px;padding:1px 7px;font-weight:700}}
.doc{{display:flex;gap:10px;align-items:center;background:rgba(0,0,0,.05);border-radius:14px;padding:8px}}
.doc .di{{width:40px;height:40px;border-radius:12px;background:var(--error);color:var(--onError);display:flex;align-items:center;justify-content:center;font-size:11px;font-weight:800}}
.img{{width:210px;height:150px;border-radius:14px;background:repeating-linear-gradient(0deg,#F6EFE3 0 17px,#C9D6EA 17px 18px);position:relative;overflow:hidden}}
.img:after{{content:'';position:absolute;left:28px;top:0;bottom:0;width:1px;background:#E58C8C}}
.vn{{display:flex;align-items:center;gap:8px;width:200px}} .vn .pb{{width:34px;height:34px;border-radius:50%;background:var(--onPrimaryContainer);color:var(--primaryContainer);display:flex;align-items:center;justify-content:center}}
.wave{{flex:1;height:24px;display:flex;align-items:center;gap:2px}} .wave i{{flex:1;background:currentColor;border-radius:2px;opacity:.75}}
.typing{{font-size:13px;color:var(--onSurfaceVariant);font-style:italic;padding:2px 4px}}
"""

AVC = [('#FFDCC2', '#6E3A12'), ('#D9E2FF', '#1B3F8F'), ('#C9F0D4', '#0F5131'), ('#FFD6F8', '#6B2D6E'), ('#FBE29F', '#4A3B00'), ('#C2EDF4', '#004F58'), ('#F6DCDC', '#7A2420')]
CHATS = [
    ("BT", 0, "BPSC TRE Prep", "description", "Rahul: TRE 4.0 answer key.pdf", "9:42 AM", 12, "keep"),
    ("PS", 1, "Priya Sharma", "", "Kal library chalein? Notes bhi le aana", "9:15 AM", 2, ""),
    ("HG", 2, "Hostel Gang", "photo_camera", "Ankit: Photo", "8:50 AM", 0, "notifications_off"),
    ("RK", 3, "Rohit Kumar", "done_all", "Notes bhej diye, check kar lena", "Yesterday", 0, ""),
    ("AM", 4, "Amit Verma", "lock", "Locked chat", "Yesterday", 0, ""),
    ("SE", 5, "STET English 2026", "ballot", "You: Poll: Mock test on Sunday?", "Mon", 0, ""),
    ("NK", 6, "Neha Kumari", "mic", "Voice message (0:42)", "Sun", 0, ""),
]

def status():
    return '<div class="status"><span>9:41</span><span><span class="ico">signal_cellular_alt</span> <span class="ico">wifi</span> <span class="ico">battery_full</span></span></div>'

def chat_row(c, size=48):
    ini, k, name, ic, pv, tm, un, meta = c
    bg, fg = AVC[k]
    i = f'<span class="ico">{ic}</span>' if ic else ''
    m = f'<span class="meta"><span class="ico">{meta}</span></span>' if meta else ''
    b = f'<div class="badge">{un}</div>' if un else ''
    lock = '<span class="ico" style="font-size:16px;color:var(--onSurfaceVariant)">lock</span>' if ic == 'lock' else ''
    return (f'<div class="chat {"unread" if un else ""}"><div class="av" style="width:{size}px;height:{size}px;background:{bg};color:{fg};font-size:16px">{ini}</div>'
            f'<div class="mid"><div class="nm">{name}{lock}</div><div class="pv">{i}<span style="overflow:hidden;text-overflow:ellipsis">{pv}</span></div></div>'
            f'<div class="rt"><div class="tm">{tm}</div><div style="display:flex;gap:4px;align-items:center;height:22px">{m}{b}</div></div></div>')

CHIPS = '<div style="display:flex;gap:8px;padding:4px 16px 10px;flex:none"><div class="chip sel">All</div><div class="chip">Unread<span class="n">3</span></div><div class="chip">Groups</div><div class="chip">Personal</div></div>'
NAV = ('<div class="nav"><div class="ni sel"><div class="pill"><span class="ico fill">chat</span><span class="dot">3</span></div>Chats</div>'
       '<div class="ni"><div class="pill"><span class="ico">star</span></div>Starred</div><div class="ni"><div class="pill"><span class="ico">settings</span></div>Settings</div></div>')
FAB = '<div class="fab"><span class="ico">edit_square</span>New chat</div>'
SYS = [('person_add', 'Message requests', '2'), ('archive', 'Archived', '4')]

def home_a():
    sys_ = '<div class="grp">' + ''.join(f'<div><div class="sys"><div class="si"><span class="ico">{i}</span></div><div class="t">{t}</div><div class="c">{c}</div></div></div>' for i, t, c in SYS) + '</div>'
    lst = '<div class="grp">' + ''.join(f'<div>{chat_row(c)}</div>' for c in CHATS) + '</div>'
    return (f'<div class="phone">{status()}<div style="height:64px;display:flex;align-items:center;padding:0 8px 0 20px;flex:none"><div style="flex:1;font-size:30px;font-weight:720;letter-spacing:-.6px">ChatOne</div>'
            f'<div class="ib"><span class="ico">search</span></div><div class="ib"><span class="ico">qr_code_scanner</span></div></div>{CHIPS}'
            f'<div style="flex:1;overflow:hidden;padding-bottom:80px">{sys_}{lst}</div>{FAB}{NAV}</div>')

def home_b():
    search = ('<div style="margin:6px 16px 10px;height:56px;border-radius:28px;background:var(--surfaceContainerHigh);display:flex;align-items:center;padding:0 6px 0 18px;gap:10px;flex:none">'
              '<span class="ico" style="color:var(--onSurfaceVariant)">search</span><span style="flex:1;font-size:16px;color:var(--onSurfaceVariant)">Search chats</span>'
              '<div class="ib"><span class="ico">qr_code_scanner</span></div><div class="av" style="width:34px;height:34px;background:#FFDCC2;color:#6E3A12;font-size:13px;margin-right:6px">SK</div></div>')
    sys_ = ''.join(f'<div class="sys" style="height:52px"><div class="ib" style="width:48px;height:40px;color:var(--primary)"><span class="ico">{i}</span></div><div class="t">{t}</div><div class="c">{c}</div></div>' for i, t, c in SYS)
    lst = ''.join(chat_row(c) for c in CHATS)
    return (f'<div class="phone">{status()}{search}{CHIPS}<div style="flex:1;overflow:hidden">{sys_}<div style="height:1px;background:var(--outlineVariant);margin:4px 16px"></div>{lst}</div>{FAB}{NAV}</div>')

def home_c():
    pins = [("BT", 0, "TRE Prep", 12), ("PS", 1, "Priya", 2), ("HG", 2, "Hostel", 0), ("RK", 3, "Rohit", 0), ("NK", 6, "Neha", 0)]
    pinrow = '<div style="display:flex;gap:12px;padding:4px 16px 14px;flex:none">' + ''.join(
        f'<div style="display:flex;flex-direction:column;align-items:center;gap:6px;width:56px;position:relative"><div class="av" style="width:56px;height:56px;background:{AVC[k][0]};color:{AVC[k][1]};font-size:18px;border-radius:20px">{i}</div>'
        f'{f"<div class=badge style=position:absolute;top:-4px;right:-6px>{u}</div>" if u else ""}<div style="font-size:12px;font-weight:600">{n}</div></div>' for i, k, n, u in pins) + '</div>'
    sys_ = ('<div style="display:flex;gap:8px;padding:0 16px 10px;flex:none">' + ''.join(
        f'<div style="flex:1;height:48px;border-radius:16px;background:var(--surfaceContainerHigh);display:flex;align-items:center;gap:8px;padding:0 12px;font-size:14px;font-weight:700"><span class="ico" style="color:var(--primary)">{i}</span>{t.split()[-1].capitalize()}<span style="margin-left:auto;color:var(--onSurfaceVariant)">{c}</span></div>' for i, t, c in SYS) + '</div>')
    lst = ''.join(chat_row(c) for c in CHATS[2:])
    return (f'<div class="phone">{status()}<div style="padding:8px 8px 0 20px;display:flex;align-items:center;flex:none"><div style="flex:1;font-size:34px;font-weight:760;letter-spacing:-.8px">Chats</div>'
            f'<div class="ib"><span class="ico">search</span></div><div class="ib"><span class="ico">qr_code_scanner</span></div></div>'
            f'<div style="font-size:13px;font-weight:750;color:var(--onSurfaceVariant);padding:6px 20px 8px">PINNED</div>{pinrow}{sys_}{CHIPS}<div style="flex:1;overflow:hidden">{lst}</div>{FAB}{NAV}</div>')

WAVE = '<div class="wave">' + ''.join(f'<i style="height:{h}px"></i>' for h in [6, 12, 18, 10, 22, 14, 8, 16, 20, 9, 13, 6, 11, 17, 7]) + '</div>'

def messages(style):
    av = lambda i, k: f'<div class="av" style="width:28px;height:28px;background:{AVC[k][0]};color:{AVC[k][1]};font-size:11px">{i}</div>' if style == 'b' else ''
    wrap = (lambda html, i, k: f'<div style="display:flex;gap:6px;align-items:flex-end;align-self:flex-start;max-width:86%">{av(i, k)}{html.replace("class=\"b in\"", "class=\"b in\" style=\"max-width:100%\"").replace('style="margin-bottom:12px"','').replace('style="max-width:100%">\x3cdiv class="snd" style="color:#6B2D6E"','style="max-width:100%;margin-bottom:12px">\x3cdiv class="snd" style="color:#6B2D6E"')}</div>') if style == 'b' else (lambda html, i, k: html)
    tick = '<span class="ico" style="color:#1B5FC1">done_all</span>'
    m = ['<div class="date">Today</div>',
         wrap('<div class="b in"><div class="snd" style="color:#1B3F8F">Rahul</div>Kal ka mock test kaisa gaya sabka?<div class="ft">9:30</div></div>', 'RK', 1),
         wrap('<div class="b in" style="margin-bottom:12px"><div class="snd" style="color:#6B2D6E">Priya</div><div class="q"><b>Rahul</b><br>Kal ka mock test kaisa gaya…</div>Theek tha, English section tough tha<div class="ft">9:32</div><div class="react">👍 2</div></div>', 'PS', 3),
         wrap('<div class="b in"><div class="snd" style="color:#1B3F8F">Rahul</div><div class="doc"><div class="di">PDF</div><div><div style="font-weight:700;font-size:14px">TRE 4.0 answer key.pdf</div><div style="font-size:12px;opacity:.75">12 pages · 2.4 MB</div></div></div><div class="ft">9:42</div></div>', 'RK', 1),
         f'<div class="b out">Thanks! Download kar liya<div class="ft">9:44 {tick}</div></div>',
         f'<div class="b out"><div class="vn"><div class="pb"><span class="ico fill">play_arrow</span></div>{WAVE}</div><div class="ft">0:18 · 9:45 {tick}</div></div>',
         wrap('<div class="b in" style="padding:6px"><div class="snd" style="color:#0F5131;padding:2px 6px">Ankit</div><div class="img"></div><div style="padding:4px 6px 0;font-size:15px">Library notes</div><div class="ft" style="padding:0 6px">9:47</div></div>', 'AN', 2),
         '<div class="typing">Priya is typing…</div>']
    return ''.join(m)

def chat_top():
    return ('<div class="cbar"><div class="ib"><span class="ico">arrow_back</span></div><div class="av" style="width:40px;height:40px;background:#FFDCC2;color:#6E3A12;font-size:14px">BT</div>'
            '<div class="who"><div class="t1">BPSC TRE Prep</div><div class="t2">Priya is typing…</div></div><div class="ib"><span class="ico">search</span></div><div class="ib"><span class="ico">more_vert</span></div></div>'
            '<div style="display:flex;align-items:center;gap:10px;padding:8px 16px;background:var(--surfaceContainerLow);font-size:13px;flex:none"><span class="ico" style="font-size:18px;color:var(--primary)">keep</span><div style="flex:1;min-width:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis"><b>Pinned:</b> Mock test every Sunday 10 AM</div></div>')

def chat_a():
    inp = ('<div style="display:flex;gap:8px;padding:8px 8px 16px;align-items:flex-end;flex:none"><div style="flex:1;min-height:52px;border-radius:26px;background:var(--surfaceContainerHigh);display:flex;align-items:center;padding:0 4px">'
           '<div class="ib"><span class="ico">add_circle</span></div><span style="flex:1;font-size:16px;color:var(--onSurfaceVariant)">Message</span><div class="ib"><span class="ico">photo_camera</span></div></div>'
           '<div style="width:52px;height:52px;border-radius:18px;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center"><span class="ico fill">mic</span></div></div>')
    return f'<div class="phone">{status()}{chat_top()}<div class="msgs">{messages("a")}</div>{inp}</div>'

def chat_b():
    inp = ('<div style="background:var(--surfaceContainer);padding:8px 8px 16px;flex:none"><div style="display:flex;gap:6px;align-items:center">'
           '<div style="width:44px;height:44px;border-radius:50%;background:var(--secondaryContainer);color:var(--onSecondaryContainer);display:flex;align-items:center;justify-content:center"><span class="ico">add</span></div>'
           '<div style="flex:1;height:48px;border-radius:24px;background:var(--surfaceContainerLowest);border:1px solid var(--outlineVariant);display:flex;align-items:center;padding:0 16px;font-size:16px;color:var(--onSurfaceVariant)">Message</div>'
           '<div style="width:48px;height:48px;border-radius:50%;background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center"><span class="ico fill">mic</span></div></div></div>')
    return f'<div class="phone">{status()}{chat_top()}<div class="msgs">{messages("b")}</div>{inp}</div>'

def chat_c():
    wp = 'background-color:#F3E6D8;background-image:radial-gradient(#E3CDB6 1.2px,transparent 1.2px);background-size:18px 18px'
    inp = ('<div style="position:absolute;left:10px;right:10px;bottom:14px;border-radius:28px;background:var(--surfaceContainerLowest);box-shadow:0 2px 10px rgba(0,0,0,.15);display:flex;align-items:center;padding:6px;gap:4px">'
           '<div class="ib"><span class="ico">sentiment_satisfied</span></div><span style="flex:1;font-size:16px;color:var(--onSurfaceVariant)">Message</span><div class="ib"><span class="ico">attach_file</span></div>'
           '<div style="width:48px;height:48px;border-radius:50%;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center"><span class="ico fill">mic</span></div></div>')
    return f'<div class="phone">{status()}{chat_top()}<div class="msgs" style="{wp};padding-bottom:90px">{messages("c").replace("class=\"b in\"", "class=\"b in\" data-x").replace("data-x", "style=\"background:var(--surfaceContainerLowest)\"")}</div>{inp}</div>'

def board(title, sub, items):
    cells = ''.join(f'<div>{h}<div class="cap">{c}</div><div class="cap2">{d}</div></div>' for h, c, d in items)
    return f'<html><head><style>{css()}</style></head><body><h1>{title}</h1><div class="sub">{sub}</div><div class="row">{cells}</div></body></html>'

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]).resolve()
    boards = {
        'layout-home': board('Home screen · 3 layouts', 'Same app, same colours. Pick how the chat list is arranged.', [
            (home_a(), 'A · Rounded groups', 'Big title, chats in soft rounded blocks'),
            (home_b(), 'B · Search bar on top', 'Google Messages-like: big search pill, plain list'),
            (home_c(), 'C · Pinned row', 'Pinned friends as big circles on top')]),
        'layout-chat': board('Chat screen · 3 layouts', 'A group chat with reply, reaction, PDF, voice note and photo.', [
            (chat_a(), 'A · Clean', 'No avatars, + and camera inside the box'),
            (chat_b(), 'B · With faces', 'Small photo beside each friend, + button outside'),
            (chat_c(), 'C · Wallpaper', 'Dotted wallpaper, floating message box')]),
    }
    with sync_playwright() as p:
        b = p.chromium.launch()
        for n, h in boards.items():
            f = out / f'{n}.html'; f.write_text(h)
            pg = b.new_page(viewport={'width': 1224, 'height': 940}, device_scale_factor=2)
            pg.goto(f.as_uri()); pg.wait_for_timeout(500)
            pg.screenshot(path=str(out / f'{n}.png'), full_page=True)
        b.close()
    print('ok')
