"""Build the clickable SplitOne prototype from the mockup HTML files."""
import pathlib, re
HERE = pathlib.Path(__file__).parent
H = HERE / "html"
OUT = HERE.parent.parent / "blueprint" / "prototype.html"

def body(name):
    s = (H / f"{name}.html").read_text()
    b = re.search(r"<body[^>]*>(.*)</body>", s, re.S).group(1)
    st = re.search(r'<body style="([^"]*)"', s).group(1)
    return b, st

css = re.search(r"<style>(.*?)</style>", (H / "05-home.html").read_text(), re.S).group(1)
css = re.sub(r"@font-face\{[^}]*\}", "", css)
css = css.replace("html,body{width:360px;height:800px;overflow:hidden}", "")
css = css.replace("html[data-theme=", ".ph[data-theme=").replace("html:not([data-theme=light])", ".ph:not([data-theme=light])")
css = css.replace("body{background:var(--bg);color:var(--on-surface);font-family:var(--font);-webkit-font-smoothing:antialiased}",
                  ".scr{background:var(--bg);color:var(--on-surface);font-family:var(--font);-webkit-font-smoothing:antialiased}")
css = css.replace(":root{--font:Manrope,sans-serif;--icons:MSO}", ".ph{--font:Manrope,sans-serif;--icons:'Material Symbols Outlined'}")
css = css.replace("font-family=\"MSO\"", "")

# (screen, list of (substring, target)) — first occurrence of substring gets data-go
links = {
 "01-launch": [],
 "02-guide-1": [('<div class="btn">Next</div>', "03-guide-2"), ('<div class="txtbtn" style="position:absolute;right:12px;top:36px">Skip</div>', "04-guide-3")],
 "03-guide-2": [('<div class="btn">Next</div>', "04-guide-3"), ('<div class="txtbtn" style="position:absolute;right:12px;top:36px">Skip</div>', "04-guide-3")],
 "04-guide-3": [('<div class="btn">Allow notifications</div>', "05-home"), ('<div class="txtbtn" style="justify-content:center">Not now</div>', "05-home")],
 "05-home": [('<div class="tonal" style="margin-top:10px;justify-content:center">', "13-did-it-post"), ('<div class="next">', "12-detail"),
             ('<div class="card"><div class="thumb th2">', "11-splitting"), ('<div class="card"><div class="thumb th3">', "14-all-posted"),
             ('<div class="fab">', "07-setup"), ('<div class="icbtn"><span class="ic">settings</span></div>', "16-settings")],
 "06-home-empty": [('<div class="fab">', "07-setup"), ('<div class="icbtn"><span class="ic">settings</span></div>', "16-settings")],
 "07-setup": [('<div class="icbtn"><span class="ic">arrow_back</span></div>', "05-home"), ('<div class="chip">Custom</div>', "08-custom-length"),
              ('<div class="lrow" style="margin-top:10px"><span class="ic">send</span>', "09-post-to"), ('<div class="btn"><span class="ic">content_cut</span>', "11-splitting"),
              ('<div class="vid th1"', "15-preview")],
 "08-custom-length": [('<div class="sheetbg"></div>', "07-setup"), ('<div class="txtbtn">Cancel</div>', "07-setup"), ('<div class="pbtn">Use 45 sec</div>', "07-setup")],
 "09-post-to": [('<div class="sheetbg"></div>', "07-setup"), ('<div class="opt">', "07-setup")],
 "10-low-storage": [('<div class="sheetbg"></div>', "07-setup"), ('<div class="txtbtn">Cancel</div>', "07-setup"), ('<div class="pbtn">Split anyway</div>', "11-splitting")],
 "11-splitting": [('<div class="icbtn"><span class="ic">arrow_back</span></div>', "05-home"), ('<div class="obtn" style="flex:1">Cancel</div>', "05-home")],
 "12-detail": [('<div class="icbtn"><span class="ic">arrow_back</span></div>', "05-home"), ('<div class="btn"><span class="ic">send</span>', "13-did-it-post"),
               ('<span class="txtbtn" style="height:auto;padding:0">Share all</span>', "14-all-posted"), ('<div class="part">', "15-preview")],
 "13-did-it-post": [('<div class="sheetbg"></div>', "12-detail"), ('<div class="obtn">Not yet</div>', "12-detail"), ('<div class="pbtn">Yes, posted</div>', "12-detail")],
 "14-all-posted": [('<div class="txtbtn">Keep</div>', "05-home"), ('<div class="pbtn">Delete parts</div>', "06-home-empty")],
 "15-preview": [('<div class="icbtn"><span class="ic" style="color:#fff">close</span></div>', "12-detail"), ('<div class="btn" style="margin-top:14px">', "13-did-it-post")],
 "16-settings": [('<div class="icbtn"><span class="ic">arrow_back</span></div>', "05-home"), ('<div class="set"><span class="ic">info</span>', "17-about")],
 "17-about": [('<div class="icbtn"><span class="ic">arrow_back</span></div>', "16-settings")],
}

screens = ""
for name, ls in links.items():
    b, st = body(name)
    for sub, tgt in ls:
        if sub not in b:
            raise SystemExit(f"missing hotspot in {name}: {sub[:50]}")
        # all part rows link to preview
        rep = re.sub(r"^<(\w+)", lambda m: f'<{m.group(1)} data-go="{tgt}"', sub)
        b = b.replace(sub, rep) if sub == '<div class="part">' else b.replace(sub, rep, 1)
    st = st.replace("position:relative;", "")
    screens += f'<section class="scr" id="{name}" style="{st}">{b}</section>\n'

tb = re.search(r"<body[^>]*>(.*)</body>", (H / "tablet-01-home.html").read_text(), re.S).group(1)
tcss = re.search(r"html,body\{width:1280px;height:800px\}(.*?)</style>", (H / "tablet-01-home.html").read_text(), re.S).group(1)

LABELS = {"01-launch": "Launch", "02-guide-1": "Guide 1", "03-guide-2": "Guide 2", "04-guide-3": "Guide 3", "05-home": "Home",
          "06-home-empty": "Home · empty", "07-setup": "Split setup", "08-custom-length": "Custom length", "09-post-to": "Post to",
          "10-low-storage": "Low storage", "11-splitting": "Splitting", "12-detail": "Split detail", "13-did-it-post": "Did it post?",
          "14-all-posted": "All posted", "15-preview": "Part preview", "16-settings": "Settings", "17-about": "About"}
nav = "".join(f'<button data-go="{k}">{v}</button>' for k, v in LABELS.items())

html = f'''<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>SplitOne prototype</title>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Manrope:wght@400..800&display=swap">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Material+Symbols+Outlined:opsz,wght,FILL,GRAD@24,400..500,0..1,0&display=block">
<style>
/* VOICE calm product prototype · IDEA a phone on a desk · PICTURE the live phone screen · COLOUR Warm ledger cream/indigo/saffron · TYPE Manrope · LAYOUT phone left, controls right, stacks on phones */
:root{{color-scheme:light dark}}
*{{box-sizing:border-box}}
body{{margin:0;background:#E9E2D6;font-family:Manrope,sans-serif;color:#1E1B16;min-height:100vh}}
:root[data-theme=dark] body{{background:#0d0b09;color:#EDE6DC}}
@media (prefers-color-scheme:dark){{:root:not([data-theme=light]) body{{background:#0d0b09;color:#EDE6DC}}}}
.stage{{display:flex;gap:32px;justify-content:center;align-items:flex-start;padding:24px 16px;flex-wrap:wrap}}
.ph{{width:360px;height:800px;position:relative;overflow:hidden;border-radius:36px;box-shadow:0 0 0 10px #1b1915,0 20px 50px rgba(0,0,0,.35);flex:none;background:var(--bg)}}
.scr{{position:absolute;inset:0;display:none;overflow:hidden}} .scr.on{{display:block;animation:f .25s .05s both}}
@keyframes f{{from{{opacity:0}}to{{opacity:1}}}}
[data-go]{{cursor:pointer}} [data-go]:hover{{filter:brightness(.96)}}
.panel{{max-width:340px;display:flex;flex-direction:column;gap:16px}}
.panel h1{{font-size:32px;line-height:1.05;margin:4px 0 0}} .panel p{{margin:0;font-size:15px;opacity:.8}}
.grp{{display:flex;flex-wrap:wrap;gap:8px}}
.grp button{{font:600 14px Manrope;min-height:44px;padding:0 14px;border-radius:22px;border:1px solid #cdbfa9;background:#FFFDF8;color:#1E1B16;cursor:pointer}}
.grp button.sel{{background:#2C3E8C;color:#fff;border-color:#2C3E8C}}
.lbl2{{font-size:13px;font-weight:800;opacity:.7}}
.tab{{display:none;width:min(1280px,96vw);aspect-ratio:1280/800;position:relative;overflow:hidden;border-radius:24px;box-shadow:0 0 0 10px #1b1915}}
.tab .inner{{width:1280px;height:800px;transform-origin:0 0;position:absolute;left:0;top:0;background:var(--bg)}}
.ph *, .tab *{{min-width:revert}}
@media (prefers-reduced-motion:reduce){{*,*::before,*::after{{animation:none!important;transition:none!important}}}}
{css}
.ph .status, .tab .status{{font-family:Manrope}}
.tab .pane{{position:absolute;top:28px;bottom:0;overflow:hidden}} {tcss}
</style></head><body>
<div class="stage">
<div class="ph" id="ph" data-theme="light">{screens}</div>
<div class="tab" id="tab"><div class="inner ph" style="width:1280px;height:800px;border-radius:0;box-shadow:none" data-theme="light" id="tabin">{tb}</div></div>
<div class="panel">
<h1>SplitOne</h1><p>Clickable prototype. Tap buttons, cards and parts on the phone to move around. Sample videos and numbers are made up.</p>
<div class="lbl2">Theme</div><div class="grp" id="th"><button data-t="light" class="sel">Light</button><button data-t="dark">Dark</button><button data-t="amoled">Pure black</button></div>
<div class="lbl2">Device</div><div class="grp" id="dv"><button data-d="phone" class="sel">Phone</button><button data-d="tablet">Tablet</button></div>
<div class="lbl2">Jump to a screen or state</div><div class="grp" id="nav">{nav}</div>
</div></div>
<script>{{
const ph=document.getElementById('ph'),tab=document.getElementById('tab'),tabin=document.getElementById('tabin');
let cur='';const hist=[];
function show(id,back){{const n=document.getElementById(id);if(!n)return;
 if(cur&&!back)hist.push(cur);
 document.querySelectorAll('.scr').forEach(s=>s.classList.toggle('on',s===n));cur=id;
 document.querySelectorAll('#nav button').forEach(b=>b.classList.toggle('sel',b.dataset.go===id));
 clearTimeout(window._t);
 if(id==='01-launch')window._t=setTimeout(()=>show('02-guide-1'),1400);
 if(id==='11-splitting')window._t=setTimeout(()=>show('12-detail'),2200);}}
document.addEventListener('click',e=>{{const g=e.target.closest('[data-go]');if(!g)return;e.preventDefault();
 if(g.closest('#nav')){{document.querySelector('#dv [data-d=phone]').click();}}show(g.dataset.go);}});
document.getElementById('th').addEventListener('click',e=>{{const b=e.target.closest('button');if(!b)return;
 ph.dataset.theme=b.dataset.t;tabin.dataset.theme=b.dataset.t;
 document.querySelectorAll('#th button').forEach(x=>x.classList.toggle('sel',x===b));}});
function fit(){{tabin.style.transform='scale('+(tab.clientWidth/1280)+')';}}
const ro=new ResizeObserver(fit);ro.observe(tab);
document.getElementById('dv').addEventListener('click',e=>{{const b=e.target.closest('button');if(!b)return;
 const t=b.dataset.d==='tablet';tab.style.display=t?'block':'none';ph.style.display=t?'none':'block';fit();
 document.querySelectorAll('#dv button').forEach(x=>x.classList.toggle('sel',x===b));}});
document.addEventListener('keydown',e=>{{if(e.key==='Escape'&&hist.length)show(hist.pop(),true);}});
show('01-launch');
}}</script></body></html>'''
OUT.write_text(html)
print("ok", len(html))
