"""Shared tokens, CSS and components for ChatOne mockups (contract: html[data-theme], --font-scale)."""
import json, re, pathlib

HERE = pathlib.Path(__file__).resolve().parent
SCH = json.load(open(HERE / 'scheme.json'))
FONTS = (HERE.parent / 'fonts').as_uri()
AMOLED = {'background': '#000000', 'surface': '#000000', 'surfaceDim': '#000000', 'surfaceContainerLowest': '#000000',
          'surfaceContainerLow': '#0E0E0E', 'surfaceContainer': '#0E0E0E', 'surfaceContainerHigh': '#1A1A1A',
          'surfaceVariant': '#1A1A1A', 'surfaceContainerHighest': '#242424', 'surfaceBright': '#2A2A2A', 'outlineVariant': '#2A2A2A'}

def vars_for(d):
    return ';'.join(f'--{k}:{v}' for k, v in d.items())

THEMES = (f"html[data-theme=light]{{{vars_for(SCH['light'])};--bubbleIn:var(--surfaceContainerHigh);--wall:#F3E6D8}}"
          f"html[data-theme=dark]{{{vars_for(SCH['dark'])};--bubbleIn:var(--surfaceContainerHigh);--wall:#1F1712}}"
          f"html[data-theme=amoled]{{{vars_for({**SCH['dark'], **AMOLED})};--bubbleIn:#1A1A1A;--wall:#000}}")

AVC_L = [('#FFDCC2', '#6E3A12'), ('#D9E2FF', '#1B3F8F'), ('#C9F0D4', '#0F5131'), ('#FFD6F8', '#6B2D6E'), ('#FBE29F', '#4A3B00'), ('#C2EDF4', '#004F58'), ('#F6DCDC', '#7A2420')]
AVC_D = [('#6E3A12', '#FFDCC2'), ('#12448F', '#D9E2FF'), ('#0F5131', '#C9F0D4'), ('#6B2D6E', '#FFD6F8'), ('#564500', '#FBE29F'), ('#004F58', '#C2EDF4'), ('#7A2420', '#F6DCDC')]
AVCSS = ''.join(f'html[data-theme=light] .a{i}{{background:{b};color:{f}}}html:not([data-theme=light]) .a{i}{{background:{AVC_D[i][0]};color:{AVC_D[i][1]}}}' for i, (b, f) in enumerate(AVC_L))
SND = ['#8C4F00', '#1B5FC1', '#0F6B3C', '#8A3A8E', '#6E5A00', '#00697A', '#A0352E']
SNDD = ['#FFB874', '#AFC6FF', '#8FD9A8', '#F5B0F5', '#E8CB6A', '#7FD8E8', '#FFB4A8']
SNDCSS = ''.join(f'html[data-theme=light] .s{i}{{color:{c}}}html:not([data-theme=light]) .s{i}{{color:{SNDD[i]}}}' for i, c in enumerate(SND))

CSS = f"""
@font-face{{font-family:RF;src:url({FONTS}/roboto-flex-latin-wght-normal.woff2);font-weight:100 1000}}
@font-face{{font-family:'Material Symbols Outlined';src:url({FONTS}/material-symbols-outlined.woff2)}}
{THEMES}{AVCSS}{SNDCSS}
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:100%;height:100%;overflow:hidden}}
body{{font-family:RF;background:var(--background);color:var(--onSurface);font-size:16px;display:flex;flex-direction:column;position:relative}}
.ico{{font-family:'Material Symbols Outlined';font-size:24px;line-height:1;display:inline-block;font-variation-settings:'FILL' 0,'wght' 400;flex:none}}
.fill{{font-variation-settings:'FILL' 1,'wght' 500}}
.status{{height:28px;flex:none;display:flex;justify-content:space-between;align-items:center;padding:0 20px;font-size:13px;font-weight:600}} .status .ico{{font-size:16px}}
.gest{{height:16px;flex:none;display:flex;justify-content:center;align-items:center}} .gest:after{{content:'';width:108px;height:4px;border-radius:2px;background:var(--onSurface);opacity:.35}}
.ib{{width:48px;height:48px;border-radius:50%;display:flex;align-items:center;justify-content:center;color:var(--onSurfaceVariant);flex:none}}
.av{{border-radius:50%;flex:none;display:flex;align-items:center;justify-content:center;font-weight:700}}
.tbar{{height:64px;flex:none;display:flex;align-items:center;padding:0 4px;gap:4px}} .tbar .tt{{flex:1;font-size:22px;font-weight:650;padding-left:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}}
.big{{font-size:34px;font-weight:760;letter-spacing:-.8px}}
.chip{{height:32px;padding:0 14px;display:flex;align-items:center;font-size:14px;font-weight:600;border:1px solid var(--outlineVariant);color:var(--onSurfaceVariant);border-radius:8px;flex:none;white-space:nowrap}}
.chip.sel{{background:var(--secondaryContainer);color:var(--onSecondaryContainer);border-color:var(--secondaryContainer)}}
.chip .n{{margin-left:6px;font-size:12px;font-weight:750}}
.row{{display:flex;align-items:center;gap:16px;padding:0 16px;min-height:56px}}
.row .lead{{width:40px;display:flex;justify-content:center;color:var(--onSurfaceVariant)}}
.row .tx{{flex:1;min-width:0;padding:10px 0}} .row .t1{{font-size:16px;font-weight:600}} .row .t2{{font-size:14px;color:var(--onSurfaceVariant);margin-top:2px}}
.row .trail{{color:var(--onSurfaceVariant);font-size:14px;font-weight:600}}
.sect{{font-size:14px;font-weight:750;color:var(--primary);padding:16px 16px 6px}}
.card{{background:var(--surfaceContainerLow);border-radius:24px;margin:0 12px 10px;overflow:hidden}}
.sw{{width:52px;height:32px;border-radius:16px;background:var(--surfaceContainerHighest);border:2px solid var(--outline);position:relative;flex:none}}
.sw:after{{content:'';position:absolute;width:16px;height:16px;border-radius:50%;background:var(--outline);top:6px;left:6px}}
.sw.on{{background:var(--primary);border-color:var(--primary)}} .sw.on:after{{width:24px;height:24px;top:2px;left:22px;background:var(--onPrimary)}}
.btn{{height:48px;border-radius:24px;display:flex;align-items:center;justify-content:center;gap:8px;font-size:15px;font-weight:700;padding:0 24px}}
.btn.f{{background:var(--primary);color:var(--onPrimary)}} .btn.t{{background:var(--secondaryContainer);color:var(--onSecondaryContainer)}} .btn.o{{border:1px solid var(--outline);color:var(--primary)}} .btn.x{{color:var(--primary)}}
.field{{height:56px;border:1px solid var(--outline);border-radius:12px;display:flex;align-items:center;padding:0 16px;gap:10px;font-size:16px;color:var(--onSurfaceVariant);position:relative}}
.field .lb{{position:absolute;top:-9px;left:12px;background:var(--background);padding:0 4px;font-size:12px;color:var(--primary);font-weight:600}}
.field.foc{{border:2px solid var(--primary);color:var(--onSurface)}}
.badge{{min-width:22px;height:22px;border-radius:9px;background:var(--primary);color:var(--onPrimary);font-size:12px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 6px}}
.fab{{position:absolute;right:16px;bottom:112px;height:64px;padding:0 22px 0 18px;display:flex;align-items:center;gap:10px;background:var(--primaryContainer);color:var(--onPrimaryContainer);font-weight:750;font-size:16px;border-radius:22px;box-shadow:0 3px 8px rgba(0,0,0,.22)}}
.nav{{height:80px;background:var(--surfaceContainer);display:flex;flex:none}}
.ni{{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px;font-size:12px;font-weight:600;color:var(--onSurfaceVariant)}}
.ni .pill{{width:64px;height:32px;border-radius:16px;display:flex;align-items:center;justify-content:center;position:relative}}
.ni.sel{{color:var(--onSurface);font-weight:800}} .ni.sel .pill{{background:var(--secondaryContainer);color:var(--onSecondaryContainer)}}
.dot{{position:absolute;top:2px;right:12px;min-width:16px;height:16px;border-radius:8px;background:var(--error);color:var(--onError);font-size:10px;font-weight:800;display:flex;align-items:center;justify-content:center;padding:0 4px}}
.chat{{display:flex;align-items:center;gap:14px;padding:0 16px;height:72px}}
.mid{{flex:1;min-width:0}} .nm{{font-size:16px;font-weight:650;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;display:flex;gap:4px;align-items:center}}
.pv{{font-size:14px;color:var(--onSurfaceVariant);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;margin-top:2px;display:flex;gap:3px;align-items:center}} .pv .ico{{font-size:17px}}
.unread .nm{{font-weight:800}} .unread .pv{{color:var(--onSurface);font-weight:600}}
.rt{{display:flex;flex-direction:column;align-items:flex-end;gap:6px;flex:none}} .tm{{font-size:12px;color:var(--onSurfaceVariant)}} .unread .tm{{color:var(--primary);font-weight:750}}
.meta .ico{{font-size:18px;color:var(--onSurfaceVariant)}}
.cbar{{height:64px;flex:none;display:flex;align-items:center;padding:0 4px;gap:6px;background:var(--surfaceContainer)}}
.cbar .who{{flex:1;min-width:0}} .cbar .t1{{font-size:17px;font-weight:750;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}} .cbar .t2{{font-size:13px;color:var(--primary);font-weight:600}}
.msgs{{flex:1;overflow:hidden;padding:8px 12px;display:flex;flex-direction:column;gap:6px}}
.date{{align-self:center;font-size:12px;font-weight:700;color:var(--onSurfaceVariant);background:var(--surfaceContainerHigh);padding:4px 12px;border-radius:10px;margin:4px 0}}
.sysmsg{{align-self:center;font-size:12px;color:var(--onSurfaceVariant);background:var(--surfaceContainerLow);padding:6px 12px;border-radius:10px;text-align:center;max-width:85%}}
.b{{max-width:78%;padding:8px 12px 6px;border-radius:20px;font-size:15px;line-height:1.35;position:relative}}
.in{{align-self:flex-start;background:var(--bubbleIn);color:var(--onSurface)}}
.out{{align-self:flex-end;background:var(--primaryContainer);color:var(--onPrimaryContainer)}}
.snd{{font-size:13px;font-weight:750;margin-bottom:2px}}
.ft{{font-size:11px;opacity:.8;text-align:right;margin-top:2px;display:flex;justify-content:flex-end;gap:3px;align-items:center}} .ft .ico{{font-size:15px}}
.q{{border-left:3px solid var(--primary);background:rgba(0,0,0,.06);border-radius:8px;padding:4px 8px;margin-bottom:4px;font-size:13px}}
.out .q{{border-color:var(--onPrimaryContainer)}}
.react{{position:absolute;bottom:-12px;left:12px;background:var(--surfaceContainerLowest);border:1px solid var(--outlineVariant);border-radius:12px;font-size:12px;padding:1px 7px;font-weight:700;color:var(--onSurface)}}
.doc{{display:flex;gap:10px;align-items:center;background:rgba(0,0,0,.06);border-radius:14px;padding:8px}}
.doc .di{{width:40px;height:40px;border-radius:12px;background:var(--error);color:var(--onError);display:flex;align-items:center;justify-content:center;font-size:11px;font-weight:800;flex:none}}
.img{{border-radius:14px;background:repeating-linear-gradient(0deg,#F6EFE3 0 17px,#C9D6EA 17px 18px);position:relative;overflow:hidden}}
.img:after{{content:'';position:absolute;left:28px;top:0;bottom:0;width:1px;background:#E58C8C}}
.vn{{display:flex;align-items:center;gap:8px;width:200px}} .vn .pb{{width:34px;height:34px;border-radius:50%;background:var(--onPrimaryContainer);color:var(--primaryContainer);display:flex;align-items:center;justify-content:center;flex:none}}
.wave{{flex:1;height:24px;display:flex;align-items:center;gap:2px}} .wave i{{flex:1;background:currentColor;border-radius:2px;opacity:.75}}
.sheet{{position:absolute;left:0;right:0;bottom:0;background:var(--surfaceContainerLow);border-radius:28px 28px 0 0;padding:8px 0 24px;box-shadow:0 -2px 12px rgba(0,0,0,.18)}}
.sheet .hd{{width:32px;height:4px;border-radius:2px;background:var(--onSurfaceVariant);opacity:.4;margin:6px auto 14px}}
.scrim{{position:absolute;inset:0;background:rgba(0,0,0,.35)}}
.empty{{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:12px;padding:32px;text-align:center}}
.empty .ill{{width:120px;height:120px;border-radius:40px;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center}} .empty .ill .ico{{font-size:56px}}
.empty .h{{font-size:22px;font-weight:700}} .empty .p{{font-size:15px;color:var(--onSurfaceVariant);line-height:1.45}}
.banner{{display:flex;align-items:center;gap:10px;padding:10px 16px;font-size:14px;background:var(--surfaceContainerHigh);flex:none}}
"""

def fs(html):
    return re.sub(r'font-size:(\d+(?:\.\d+)?)px', r'font-size:calc(\1px*var(--font-scale,1))', html)

def page(body):
    return fs(f'<!DOCTYPE html><html data-theme="light"><head><meta charset="utf-8"><style>{CSS}</style></head><body>{body}</body></html>')

def status():
    return '<div class="status"><span>9:41</span><span><span class="ico">signal_cellular_alt</span> <span class="ico">wifi</span> <span class="ico">battery_full</span></span></div>'

def av(ini, k, size=48, radius='50%', fsz=16):
    return f'<div class="av a{k}" style="width:{size}px;height:{size}px;border-radius:{radius};font-size:{fsz}px">{ini}</div>'

def ico(n, fill=False, style=''):
    return f'<span class="ico{" fill" if fill else ""}" style="{style}">{n}</span>'

def nav(sel='Chats'):
    items = [('chat', 'Chats', '3'), ('star', 'Starred', ''), ('settings', 'Settings', '')]
    h = ''
    for i, l, d in items:
        s = l == sel
        h += f'<div class="ni {"sel" if s else ""}"><div class="pill">{ico(i, s)}{f"<span class=dot>{d}</span>" if d else ""}</div>{l}</div>'
    return f'<div class="nav">{h}</div><div class="gest" style="background:var(--surfaceContainer)"></div>'

def row(icon, t1, t2='', trail='', lead_style=''):
    lead = f'<div class="lead" style="{lead_style}">{ico(icon)}</div>' if icon else ''
    return f'<div class="row">{lead}<div class="tx"><div class="t1">{t1}</div>{f"<div class=t2>{t2}</div>" if t2 else ""}</div>{f"<div class=trail>{trail}</div>" if trail else ""}</div>'

def sw(on=True):
    return f'<div class="sw {"on" if on else ""}"></div>'

def tbar(title, back=True, actions=()):
    b = f'<div class="ib">{ico("arrow_back")}</div>' if back else '<div style="width:12px"></div>'
    a = ''.join(f'<div class="ib">{ico(x)}</div>' for x in actions)
    return f'<div class="tbar">{b}<div class="tt">{title}</div>{a}</div>'

WAVE = '<div class="wave">' + ''.join(f'<i style="height:{h}px"></i>' for h in [6, 12, 18, 10, 22, 14, 8, 16, 20, 9, 13, 6, 11, 17, 7]) + '</div>'
TICK = '<span class="ico" style="color:var(--onTertiaryContainer)">done_all</span>'
