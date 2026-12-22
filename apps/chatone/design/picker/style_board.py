"""Build the Step 1 style boards for ChatOne: home screen in Warm ledger and M3 Expressive,
light / dark / pure black. Usage: python3 style_board.py <out_dir>"""
import sys, pathlib
from playwright.sync_api import sync_playwright

FONTS = pathlib.Path('/home/claude/handoff/chat-app/design/fonts').as_uri()

CHATS = [
    # initials, avatar hue key, name, preview, time, unread, flags
    ("BT", 0, "BPSC TRE Prep", "Rahul: TRE 4.0 answer key.pdf", "9:42 AM", 12, {"pin": True, "doc": True, "group": True}),
    ("PS", 1, "Priya Sharma", "Kal library chalein? Notes bhi le aana", "9:15 AM", 2, {}),
    ("HG", 2, "Hostel Gang", "Ankit: Photo", "8:50 AM", 0, {"muted": True, "photo": True, "group": True}),
    ("RK", 3, "Rohit Kumar", "Notes bhej diye, check kar lena", "Yesterday", 0, {"read": True}),
    ("AM", 4, "Amit Verma", "Locked chat", "Yesterday", 0, {"locked": True}),
    ("SE", 5, "STET English 2026", "You: Poll: Mock test on Sunday?", "Mon", 0, {"group": True, "sent": True, "poll": True}),
    ("NK", 6, "Neha Kumari", "Voice message (0:42)", "Sun", 0, {"mic": True}),
]

CSS = """
@font-face{font-family:Manrope;src:url(FONTS/manrope-latin-wght-normal.woff2) format('woff2');font-weight:200 800}
@font-face{font-family:RobotoFlex;src:url(FONTS/roboto-flex-latin-wght-normal.woff2) format('woff2');font-weight:100 1000}
@font-face{font-family:'Material Symbols Rounded';src:url(FONTS/material-symbols-rounded.woff2) format('woff2')}
@font-face{font-family:'Material Symbols Outlined';src:url(FONTS/material-symbols-outlined.woff2) format('woff2')}
*{box-sizing:border-box;margin:0;padding:0}
body{background:#ECE9E4;font-family:Manrope;padding:24px;width:1176px}
h1{font:800 26px Manrope;color:#1E1B16;margin:0 0 4px 4px}
.sub{font:500 15px Manrope;color:#5B5249;margin:0 0 18px 4px}
.row{display:flex;gap:24px}
.cap{font:700 15px Manrope;color:#1E1B16;text-align:center;margin-top:10px}
.ico{font-family:'Material Symbols Outlined';font-weight:normal;font-style:normal;font-size:24px;line-height:1;display:inline-block;font-variation-settings:'FILL' 0,'wght' 400}
.fill{font-variation-settings:'FILL' 1,'wght' 500}
.phone{width:360px;height:800px;border-radius:28px;overflow:hidden;position:relative;background:var(--bg);color:var(--on);box-shadow:0 2px 10px rgba(0,0,0,.18)}
.status{height:28px;display:flex;justify-content:space-between;align-items:center;padding:0 20px;font-size:13px;font-weight:600;color:var(--on)}
.status .ico{font-size:16px}
.top{height:64px;display:flex;align-items:center;padding:0 8px 0 20px}
.title{flex:1;font-size:24px;font-weight:800;letter-spacing:-.3px}
.ib{width:48px;height:48px;border-radius:50%;display:flex;align-items:center;justify-content:center;color:var(--onv)}
.chips{display:flex;gap:8px;padding:4px 16px 10px}
.chip{height:32px;padding:0 14px;display:flex;align-items:center;font-size:14px;font-weight:600;border:1px solid var(--outline);color:var(--onv);border-radius:var(--chipr)}
.chip.sel{background:var(--secc);color:var(--onsecc);border-color:var(--secc)}
.chip .n{margin-left:6px;font-size:12px;font-weight:700}
.av{width:48px;height:48px;border-radius:50%;flex:none;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:16px}
.chat{display:flex;align-items:center;gap:14px;padding:0 16px;height:72px}
.mid{flex:1;min-width:0}
.nm{font-size:16px;font-weight:700;display:flex;align-items:center;gap:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.pv{font-size:14px;color:var(--onv);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;display:flex;align-items:center;gap:3px;margin-top:2px}
.pv .ico{font-size:17px}
.unread .nm{font-weight:800}.unread .pv{color:var(--on);font-weight:600}
.rt{display:flex;flex-direction:column;align-items:flex-end;gap:6px;flex:none}
.tm{font-size:12px;color:var(--onv);font-weight:500}
.unread .tm{color:var(--pri);font-weight:700}
.badge{min-width:22px;height:22px;border-radius:11px;background:var(--pri);color:var(--onpri);font-size:12px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 6px}
.meta{display:flex;gap:2px;color:var(--onv)}.meta .ico{font-size:18px}
.fab{position:absolute;right:16px;bottom:96px;height:56px;padding:0 20px 0 16px;display:flex;align-items:center;gap:10px;background:var(--fab);color:var(--onfab);font-weight:700;font-size:15px;border-radius:var(--fabr);box-shadow:0 3px 8px rgba(0,0,0,.25)}
.nav{position:absolute;left:0;right:0;bottom:0;height:80px;background:var(--navbg);display:flex;border-top:var(--navborder)}
.ni{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;font-size:12px;font-weight:600;color:var(--onv)}
.ni .pill{width:64px;height:32px;border-radius:16px;display:flex;align-items:center;justify-content:center;position:relative}
.ni.sel{color:var(--on);font-weight:800}.ni.sel .pill{background:var(--secc);color:var(--onsecc)}
.dot{position:absolute;top:2px;right:12px;min-width:16px;height:16px;border-radius:8px;background:var(--err);color:var(--onerr);font-size:10px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 4px}
.sys{display:flex;align-items:center;gap:14px;padding:0 16px;height:56px}
.sys .si{width:48px;height:40px;display:flex;align-items:center;justify-content:center;color:var(--pri)}
.sys .t{flex:1;font-size:15px;font-weight:700}
.sys .c{font-size:13px;font-weight:700;color:var(--onv)}
/* ---------- WARM LEDGER ---------- */
.wl{--chipr:10px;--fabr:18px}
.wl.light{--bg:#FBF6EE;--card:#FFFDF8;--border:#E6DACA;--on:#1E1B16;--onv:#5B5249;--outline:#D6C9B6;--pri:#2C3E8C;--onpri:#FFFFFF;--secc:#FCE3C2;--onsecc:#5A3300;--fab:#E68A1E;--onfab:#1E1B16;--navbg:#FFFDF8;--navborder:1px solid #E6DACA;--err:#B3261E;--onerr:#fff}
.wl.dark{--bg:#16130F;--card:#211D18;--border:#3A342C;--on:#EDE1D4;--onv:#CFC5B8;--outline:#4D453B;--pri:#B9C4FF;--onpri:#0F1D5A;--secc:#5A3A12;--onsecc:#FFDDB5;--fab:#E68A1E;--onfab:#1E1B16;--navbg:#211D18;--navborder:1px solid #3A342C;--err:#FFB4AB;--onerr:#690005}
.wl.amoled{--bg:#000000;--card:#0E0E0E;--border:#262626;--on:#EDE1D4;--onv:#CFC5B8;--outline:#3A3A3A;--pri:#B9C4FF;--onpri:#0F1D5A;--secc:#5A3A12;--onsecc:#FFDDB5;--fab:#E68A1E;--onfab:#1E1B16;--navbg:#0E0E0E;--navborder:1px solid #262626;--err:#FFB4AB;--onerr:#690005}
.wl .card{margin:0 16px 8px;background:var(--card);border:1px solid var(--border);border-radius:16px}
.wl .card .sys+.sys{border-top:1px solid var(--border)}
/* ---------- M3 EXPRESSIVE ---------- */
.ex{font-family:RobotoFlex;--chipr:8px;--fabr:20px}
.ex .title{font-size:30px;font-weight:700;letter-spacing:-.6px;font-variation-settings:'wdth' 110}
.ex.light{--bg:#F9F9FF;--seg:#FFFFFF;--on:#191C20;--onv:#44474E;--outline:#C4C6D0;--pri:#2B5CB8;--onpri:#FFFFFF;--secc:#DCE2F9;--onsecc:#141B2C;--fab:#FFD6F8;--onfab:#36003A;--navbg:#ECEEF6;--navborder:none;--err:#BA1A1A;--onerr:#fff;--prc:#D9E2FF;--onprc:#001A43}
.ex.dark{--bg:#111318;--seg:#1D2024;--on:#E2E2E9;--onv:#C4C6D0;--outline:#44474E;--pri:#AFC6FF;--onpri:#002D6D;--secc:#3E4759;--onsecc:#DCE2F9;--fab:#6B2D6E;--onfab:#FFD6F8;--navbg:#1D2024;--navborder:none;--err:#FFB4AB;--onerr:#690005;--prc:#12448F;--onprc:#D9E2FF}
.ex.amoled{--bg:#000000;--seg:#0E0E0E;--on:#E2E2E9;--onv:#C4C6D0;--outline:#2A2A2A;--pri:#AFC6FF;--onpri:#002D6D;--secc:#3E4759;--onsecc:#DCE2F9;--fab:#6B2D6E;--onfab:#FFD6F8;--navbg:#0E0E0E;--navborder:none;--err:#FFB4AB;--onerr:#690005;--prc:#12448F;--onprc:#D9E2FF}
.ex .grp{margin:0 12px 10px;display:flex;flex-direction:column;gap:3px}
.ex .grp>div{background:var(--seg);border-radius:6px}
.ex .grp>div:first-child{border-radius:22px 22px 6px 6px}
.ex .grp>div:last-child{border-radius:6px 6px 22px 22px}
.ex .grp>div:only-child{border-radius:22px}
.ex .chat{padding:0 14px}
.ex .unread .badge{border-radius:9px}
.ex .fab{height:64px;padding:0 22px 0 18px;font-size:16px;border-radius:22px;bottom:100px}
.ex .ni.sel .pill{background:var(--secc)}
.ex .sys .si{color:var(--onprc);background:var(--prc);border-radius:14px;width:40px}
"""

AV = {
 'wl': [("#FCE3C2","#5A3300"),("#E3E7F7","#2C3E8C"),("#D7EFDF","#1F5A35"),("#F6DCDC","#7A2420"),("#E9E1F3","#4B3170"),("#DDEFF2","#1E5560"),("#F2E6C9","#5C4512")],
 'wld': [("#5A3A12","#FFDDB5"),("#26304F","#C7D0FF"),("#1E3B2A","#A6E3BD"),("#4A2422","#FFC9C3"),("#382B4D","#DCCBF5"),("#1F3A40","#B4E3EB"),("#45391A","#EED9A4")],
 'ex': [("#D9E2FF","#001A43"),("#FFD6F8","#36003A"),("#C9F0D4","#00391C"),("#FFDBCB","#3A0B00"),("#E5DEFF","#21005D"),("#C2EDF4","#002025"),("#FBE29F","#241A00")],
 'exd': [("#12448F","#D9E2FF"),("#6B2D6E","#FFD6F8"),("#0F5131","#C9F0D4"),("#6E2E0E","#FFDBCB"),("#4A3B8C","#E5DEFF"),("#004F58","#C2EDF4"),("#564500","#FBE29F")],
}

def chat_html(c, pal):
    ini, k, name, pv, tm, un, f = c
    bg, fg = pal[k]
    icons = ''
    if f.get('sent'): icons += '<span class="ico">done</span>'
    if f.get('read'): icons += '<span class="ico" style="color:var(--pri)">done_all</span>'
    if f.get('doc'): icons += '<span class="ico">description</span>'
    if f.get('photo'): icons += '<span class="ico">photo_camera</span>'
    if f.get('poll'): icons += '<span class="ico">ballot</span>'
    if f.get('mic'): icons += '<span class="ico" style="color:var(--pri)">mic</span>'
    if f.get('locked'): icons += '<span class="ico">lock</span>'
    nmicon = '<span class="ico" style="font-size:16px;color:var(--onv)">lock</span>' if f.get('locked') else ''
    meta = ''
    if f.get('pin'): meta += '<span class="ico">keep</span>'
    if f.get('muted'): meta += '<span class="ico">notifications_off</span>'
    badge = f'<div class="badge">{un}</div>' if un else ''
    right = f'<div class="rt"><div class="tm">{tm}</div><div style="display:flex;gap:4px;align-items:center;height:22px"><div class="meta">{meta}</div>{badge}</div></div>'
    return f'<div class="chat {"unread" if un else ""}"><div class="av" style="background:{bg};color:{fg}">{ini}</div><div class="mid"><div class="nm">{name}{nmicon}</div><div class="pv">{icons}<span style="overflow:hidden;text-overflow:ellipsis">{pv}</span></div></div>{right}</div>'

def phone(style, theme):
    dark = theme != 'light'
    pal = AV[style + ('d' if dark else '')] if style in ('wl','ex') else None
    sysrows = ('<div class="sys"><div class="si"><span class="ico">person_add</span></div><div class="t">Message requests</div><div class="c">2</div></div>'
               '<div class="sys"><div class="si"><span class="ico">archive</span></div><div class="t">Archived</div><div class="c">4</div></div>')
    chats = [chat_html(c, pal) for c in CHATS]
    if style == 'wl':
        body = f'<div class="card">{sysrows}</div>' + ''.join(chats)
    else:
        sr = '<div class="grp">' + ''.join(f'<div>{s}</div>' for s in sysrows.replace('</div><div class="sys"', '</div>|<div class="sys"').split('|')) + '</div>'
        body = sr + '<div class="grp">' + ''.join(f'<div>{c}</div>' for c in chats) + '</div>'
    chips = ('<div class="chips"><div class="chip sel">All</div><div class="chip">Unread<span class="n">3</span></div>'
             '<div class="chip">Groups</div><div class="chip">Personal</div></div>')
    nav = ('<div class="nav"><div class="ni sel"><div class="pill"><span class="ico fill">chat</span><span class="dot">3</span></div>Chats</div>'
           '<div class="ni"><div class="pill"><span class="ico">star</span></div>Starred</div>'
           '<div class="ni"><div class="pill"><span class="ico">settings</span></div>Settings</div></div>')
    return (f'<div class="phone {style} {theme}"><div class="status"><span>9:41</span><span><span class="ico">signal_cellular_alt</span> <span class="ico">wifi</span> <span class="ico">battery_full</span></span></div>'
            f'<div class="top"><div class="title">ChatOne</div><div class="ib"><span class="ico">search</span></div><div class="ib"><span class="ico">qr_code_scanner</span></div></div>'
            f'{chips}<div style="height:calc(800px - 28px - 64px - 46px - 80px);overflow:hidden">{body}</div>'
            f'<div class="fab"><span class="ico">edit_square</span>New chat</div>{nav}</div>')

def board(style, title, sub):
    caps = {'light':'Light','dark':'Dark','amoled':'Pure black'}
    cells = ''.join(f'<div>{phone(style,t)}<div class="cap">{caps[t]}</div></div>' for t in ('light','dark','amoled'))
    return f'<html><head><style>{CSS.replace("FONTS", FONTS)}</style></head><body><h1>{title}</h1><div class="sub">{sub}</div><div class="row">{cells}</div></body></html>'

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
    boards = {
        'style-1-warm-ledger': board('wl', 'Style 1 · Warm ledger', 'Calm paper colours, deep blue ink, saffron button. Same look as Bahi Khata.'),
        'style-2-m3-expressive': board('ex', 'Style 2 · Material 3 Expressive', 'Google Messages-like: bold title, rounded grouped list, springy shapes.'),
    }
    with sync_playwright() as p:
        b = p.chromium.launch()
        for name, html in boards.items():
            f = out / f'{name}.html'; f.write_text(html)
            pg = b.new_page(viewport={'width': 1224, 'height': 940}, device_scale_factor=2)
            pg.goto(f.as_uri()); pg.wait_for_timeout(600)
            pg.screenshot(path=str(out / f'{name}.png'), full_page=True)
        b.close()
    print('ok')
