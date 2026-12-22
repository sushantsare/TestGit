"""Build the clickable ChatOne prototype from the screen functions. Output: ../../blueprint/prototype/index.html"""
import re, pathlib, json, shutil
import mock_base
from mock_screens import SCREENS

OUT = pathlib.Path(__file__).resolve().parents[2] / 'blueprint' / 'prototype'
OUT.mkdir(parents=True, exist_ok=True)
shutil.copy(pathlib.Path(__file__).resolve().parents[1] / 'icon' / 'app-icon.svg', OUT / 'app-icon.svg')
F = pathlib.Path(__file__).resolve().parents[1] / 'fonts'
shutil.copy(F / 'roboto-flex-latin-wght-normal.woff2', OUT / 'roboto-flex.woff2')
shutil.copy(F / 'material-symbols-outlined.woff2', OUT / 'symbols-outlined.woff2')

css = mock_base.CSS
css = re.sub(r'@font-face\{[^}]*\}', '', css)
css = css.replace('html,body{width:100%;height:100%;overflow:hidden}', '')
css = css.replace('body{font-family:RF;', '.screen{font-family:"Roboto Flex",system-ui,sans-serif;')
css = css.replace("font-family:'Material Symbols Outlined';", "font-family:'Material Symbols Outlined';font-weight:normal;font-style:normal;letter-spacing:normal;text-transform:none;white-space:nowrap;direction:ltr;-webkit-font-smoothing:antialiased;")
css = mock_base.fs(css)

def body_of(html):
    b = html.split('<body>', 1)[1].rsplit('</body>', 1)[0]
    return b.replace('../../icon/app-icon.svg', 'app-icon.svg')

screens = ''.join(f'<div class="screen" id="{n}" data-title="{n[3:].replace("-", " ")}">{body_of(f())}</div>' for n, f in SCREENS.items())

NAV = {
    '01-welcome': {'Get started': '02-setup-notifications'},
    '02-setup-notifications': {'Allow notifications': '03-setup-battery'},
    '03-setup-battery': {'Allow background use': '04-setup-backup', 'Skip': '04-setup-backup'},
    '04-setup-backup': {'Turn on daily backup': '05-sign-in', 'Skip': '05-sign-in'},
    '05-sign-in': {'Continue with Google': '06-create-profile', 'Sign in': '06-create-profile', 'Email me a code': '06-create-profile', 'Create account': '06-create-profile'},
    '06-create-profile': {'Continue': '07-restore-backup'},
    '07-restore-backup': {'Restore': '10-home', 'Skip, start fresh': '10-home'},
    '10-home': {'TRE Prep': '11-chat-group', 'Priya': '12-chat-personal', 'Amit Verma': '23-locked-chat', 'Requests': '19-message-requests', 'Archived': '10-home',
                'New chat': '15-new-chat', 'search': '18-search', 'qr_code_scanner': '22-qr-code', '*chat': '11-chat-group',
                'Find friends': '15-new-chat', 'Scan QR code': '22-qr-code'},
    '11-chat-group': {'add': '14-attach', 'BPSC TRE Prep': '21-group-info', 'more_vert': '21-group-info', '*b': '13-message-actions'},
    '12-chat-personal': {'Priya Sharma': '20-chat-info', 'more_vert': '20-chat-info', 'add': '14-attach', '*img': '24-media-viewer'},
    '13-message-actions': {'*': 'back'},
    '14-attach': {'Poll': '17-poll', '*': 'back'},
    '15-new-chat': {'New group': '16-new-group', 'Scan QR code': '22-qr-code', 'My QR & invite link': '22-qr-code', '*row': '12-chat-personal'},
    '16-new-group': {'Next': '11-chat-group'},
    '17-poll': {'Send poll': '11-chat-group'},
    '18-search': {'Priya Sharma': '12-chat-personal', 'BPSC TRE Prep': '11-chat-group'},
    '19-message-requests': {'Accept': '12-chat-personal'},
    '23-locked-chat': {'fingerprint': '12-chat-personal', 'Use phone PIN': '12-chat-personal'},
    '40-settings': {'Sushant Kumar': '06-create-profile', 'Profile': '06-create-profile', 'Privacy & security': '44-privacy', 'Chats & appearance': '41-appearance',
                    'Storage & data': '42-storage-data', 'Backup': '45-backup', 'Notification check': '46-notification-check', 'About': '47-about'},
    '42-storage-data': {'Manage storage': '43-storage-manager'},
    '44-privacy': {'Locked chats': '23-locked-chat'},
    '20-chat-info': {'Lock this chat': '23-locked-chat'},
}
STATES = {'10-home': ['10-home', '10-home-empty', '10-home-offline'], '30-starred': ['30-starred', '30-starred-empty']}

html = f'''<!DOCTYPE html><html lang="en" data-theme="light"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>ChatOne prototype</title>
<style>
@font-face{{font-family:"Roboto Flex";src:url(roboto-flex.woff2) format("woff2");font-weight:100 1000}}
@font-face{{font-family:"Material Symbols Outlined";src:url(symbols-outlined.woff2) format("woff2");font-display:block}}
/* VOICE: a shipped Android app you can tap through
   IDEA: the phone itself; nothing around it but a slim control strip
   PICTURE: the live ChatOne screen, real size
   COLOUR and TYPE: the app's own saffron Material scheme, Roboto Flex
   LAYOUT: phone centred; wide windows show list and chat side by side */
{css}
html,body{{margin:0;min-height:100%;background:#E9E2DA;font-family:"Roboto Flex",system-ui,sans-serif}}
html:not([data-theme=light]) body{{background:#0B0806}}
html[data-theme=amoled] body{{background:#111}}
.bar{{display:flex;flex-wrap:wrap;gap:8px;justify-content:center;align-items:center;padding:12px 12px 4px}}
.bar button{{height:40px;padding:0 16px;border-radius:20px;border:1px solid #9A8B7E;background:transparent;color:inherit;font:600 14px "Roboto Flex",sans-serif;cursor:pointer}}
.bar button[aria-pressed=true]{{background:#E68A1E;border-color:#E68A1E;color:#2A1600}}
.bar{{color:#2A1F17}} html:not([data-theme=light]) .bar{{color:#F0DFD3}}
.where{{text-align:center;font:500 13px "Roboto Flex",sans-serif;color:#6E5D50;padding:2px 0 10px}} html:not([data-theme=light]) .where{{color:#BFA998}}
.stage{{display:flex;justify-content:center;gap:0;padding:0 8px 24px}}
.pane{{width:360px;height:800px;border-radius:28px;overflow:hidden;box-shadow:0 6px 24px rgba(0,0,0,.25);position:relative;flex:none}}
.pane .screen{{display:none;position:relative;width:360px;height:800px}} .pane .screen.on{{display:flex}}
#left{{display:none}}
@media(min-width:840px){{.stage.two #left{{display:block;border-radius:28px 0 0 28px;box-shadow:0 6px 24px rgba(0,0,0,.25)}} .stage.two #right{{width:560px;border-radius:0 28px 28px 0}} .stage.two #right .screen{{width:560px}}
 .stage.two #left .nav,.stage.two #left .gest{{}} }}
@media(max-width:380px){{.pane{{transform:scale(calc((100vw - 16px)/360px));transform-origin:top center}}}}
.screen [data-go]{{cursor:pointer}}
@media (prefers-reduced-motion:reduce){{*,*::before,*::after{{animation:none!important;transition:none!important}}}}
.pane .screen.on{{animation:fade .25s linear}} @keyframes fade{{from{{opacity:0}}to{{opacity:1}}}}
</style></head><body>
<div class="bar" role="toolbar" aria-label="Prototype controls">
<button data-theme-btn="light" aria-pressed="true">Light</button><button data-theme-btn="dark" aria-pressed="false">Dark</button><button data-theme-btn="amoled" aria-pressed="false">Pure black</button>
<button id="states" aria-pressed="false">Show states</button><button id="restart">Start from welcome</button></div>
<div class="where" id="where">Tap anything that looks tappable. Back arrows go back.</div>
<div class="stage" id="stage"><div class="pane" id="left"></div><div class="pane" id="right">{screens}</div></div>
<script>
{{
const NAV={json.dumps(NAV)};
const STATES={json.dumps(STATES)};
const right=document.getElementById('right'),left=document.getElementById('left'),stage=document.getElementById('stage'),where=document.getElementById('where');
const all={{}};right.querySelectorAll('.screen').forEach(s=>all[s.id]=s);
const homeClone=all['10-home'].cloneNode(true);homeClone.id='left-home';homeClone.classList.add('on');left.appendChild(homeClone);
let stack=[],cur='01-welcome',showStates=false,stateIdx={{}};
const wide=()=>window.matchMedia('(min-width:840px)').matches;
const TOP=['10-home','30-starred','40-settings'];
function variant(id){{const v=STATES[id];if(!v||!showStates)return id;return v[(stateIdx[id]||0)%v.length]}}
function show(id,push=true){{
  if(push&&id!==cur)stack.push(cur);cur=id;
  const vid=variant(id);
  for(const k in all)all[k].classList.toggle('on',k===vid);
  const twoPane=wide()&&!['01','02','03','04','05','06','07'].includes(id.slice(0,2))&&!TOP.includes(id);
  stage.classList.toggle('two',twoPane);
  where.textContent='Screen: '+all[vid].dataset.title+(STATES[id]?' · tap "Show states" to see empty and offline':'');
  try{{localStorage.setItem('chatone-proto',id)}}catch(e){{}}
}}
function back(){{if(stack.length)show(stack.pop(),false)}}
function resolve(screenId,el,root){{
  const map=NAV[screenId]||{{}};
  for(let n=el;n&&n!==root;n=n.parentElement){{
    const lines=(n.innerText||'').trim().split('\\n').map(x=>x.trim()).filter(Boolean);const t=lines[0]||'';
    if(t==='arrow_back')return 'back';
    if(t==='Chats'&&n.classList.contains('ni'))return '10-home';
    if(t==='Starred'&&n.classList.contains('ni'))return '30-starred';
    if(t==='Settings'&&n.classList.contains('ni'))return '40-settings';
    if(lines.length<=4){{for(const l of lines)if(map[l])return map[l]}}
    if(map['*b']&&n.classList.contains('b'))return map['*b'];
    if(map['*img']&&n.classList.contains('img'))return map['*img'];
    if(map['*chat']&&n.classList.contains('chat'))return map['*chat'];
    if(map['*row']&&n.classList.contains('row'))return map['*row'];
  }}
  if(map['*'])return map['*'];
  return null;
}}
right.addEventListener('click',e=>{{const vid=variant(cur);const go=resolve(cur.startsWith('10-home')?'10-home':cur,e.target,all[vid]);if(go==='back')back();else if(go)show(go)}});
left.addEventListener('click',e=>{{const go=resolve('10-home',e.target,homeClone);if(go&&go!=='back')show(go)}});
document.querySelectorAll('[data-theme-btn]').forEach(b=>b.addEventListener('click',()=>{{document.documentElement.dataset.theme=b.dataset.themeBtn;document.querySelectorAll('[data-theme-btn]').forEach(x=>x.setAttribute('aria-pressed',x===b))}}));
document.getElementById('states').addEventListener('click',e=>{{if(!showStates){{showStates=true}}else{{const v=STATES[cur];if(v){{stateIdx[cur]=((stateIdx[cur]||0)+1);if(stateIdx[cur]%v.length===0)showStates=false}}else showStates=false}}e.currentTarget.setAttribute('aria-pressed',showStates);show(cur,false)}});
document.getElementById('restart').addEventListener('click',()=>{{stack=[];show('01-welcome',false)}});
window.addEventListener('resize',()=>show(cur,false));
let start='01-welcome';try{{start=localStorage.getItem('chatone-proto')||start}}catch(e){{}}
show(all[start]?start:'01-welcome',false);
}}
</script></body></html>'''
html = html.replace('<img src="app-icon.svg"', '<img alt="ChatOne icon" src="app-icon.svg"')
(OUT / 'index.html').write_text(html)
print(OUT / 'index.html', len(html))
