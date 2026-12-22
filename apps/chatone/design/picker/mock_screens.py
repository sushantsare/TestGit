"""Every ChatOne phone screen as one HTML file each. Usage: python3 mock_screens.py <html_out_dir>"""
import sys, pathlib
from mock_base import *

CHATS = [
    ("HG", 2, "Hostel Gang", "photo_camera", "Ankit: Photo", "8:50 AM", 0, "notifications_off"),
    ("RK", 3, "Rohit Kumar", "done_all", "Notes bhej diye, check kar lena", "Yesterday", 0, ""),
    ("AM", 4, "Amit Verma", "lock", "Locked chat", "Yesterday", 0, ""),
    ("SE", 5, "STET English 2026", "ballot", "You: Poll: Mock test on Sunday?", "Mon", 0, ""),
    ("DK", 6, "Deepak Yadav", "description", "Syllabus.pdf", "Sat", 0, ""),
    ("MS", 0, "Maths Group", "", "Sunita: Kal 7 baje milte hain", "Fri", 0, "notifications_off"),
]

def chat_row(c):
    ini, k, name, ic, pv, tm, un, meta = c
    i = ico(ic) if ic else ''
    lock = ico('lock', style='font-size:16px;color:var(--onSurfaceVariant)') if ic == 'lock' else ''
    m = f'<span class="meta">{ico(meta)}</span>' if meta else ''
    b = f'<div class="badge">{un}</div>' if un else ''
    return (f'<div class="chat {"unread" if un else ""}">{av(ini, k)}<div class="mid"><div class="nm">{name}{lock}</div>'
            f'<div class="pv">{i}<span style="overflow:hidden;text-overflow:ellipsis">{pv}</span></div></div>'
            f'<div class="rt"><div class="tm">{tm}</div><div style="display:flex;gap:4px;align-items:center;height:22px">{m}{b}</div></div></div>')

CHIPS = ('<div style="display:flex;gap:8px;padding:4px 16px 10px;flex:none"><div class="chip sel">All</div>'
         '<div class="chip">Unread<span class="n">3</span></div><div class="chip">Groups</div><div class="chip">Personal</div></div>')

def home(state='default'):
    head = (f'{status()}<div style="padding:8px 4px 0 20px;display:flex;align-items:center;flex:none"><div class="big" style="flex:1">Chats</div>'
            f'<div class="ib">{ico("search")}</div><div class="ib">{ico("qr_code_scanner")}</div></div>')
    if state == 'empty':
        body = (f'{head}<div class="empty"><div class="ill">{ico("forum")}</div><div class="h">No chats yet</div>'
                f'<div class="p">Find friends by their @username or scan their QR code to start chatting.</div>'
                f'<div style="display:flex;flex-direction:column;gap:10px;margin-top:8px;width:100%"><div class="btn f">{ico("person_search")}Find friends</div><div class="btn t">{ico("qr_code_scanner")}Scan QR code</div></div></div>'
                f'{nav()}')
        return page(body)
    pins = [("BT", 0, "TRE Prep", 12), ("PS", 1, "Priya", 2), ("AK", 2, "Ankit", 0), ("RK", 3, "Rohit", 0), ("NK", 6, "Neha", 1)]
    pinrow = '<div style="display:flex;justify-content:space-between;padding:4px 16px 14px;flex:none">' + ''.join(
        f'<div style="display:flex;flex-direction:column;align-items:center;gap:6px;width:60px;position:relative">{av(i, k, 56, "20px", 18)}'
        f'{f"<div class=badge style=position:absolute;top:-4px;right:-4px>{u}</div>" if u else ""}<div style="font-size:12px;font-weight:{800 if u else 600}">{n}</div></div>' for i, k, n, u in pins) + '</div>'
    tiles = ('<div style="display:flex;gap:8px;padding:0 16px 10px;flex:none">'
             + ''.join(f'<div style="flex:1;height:48px;border-radius:16px;background:var(--surfaceContainerHigh);display:flex;align-items:center;gap:8px;padding:0 12px;font-size:14px;font-weight:700">'
                       f'{ico(i, style="color:var(--primary)")}{t}<span style="margin-left:auto;color:var(--onSurfaceVariant)">{c}</span></div>' for i, t, c in [('person_add', 'Requests', '2'), ('archive', 'Archived', '4')]) + '</div>')
    banner = f'<div class="banner">{ico("cloud_off", style="color:var(--onSurfaceVariant)")}<span style="flex:1">Waiting for network…</span></div>' if state == 'offline' else ''
    lst = ''.join(chat_row(c) for c in CHATS)
    body = (f'{head}{banner}<div style="font-size:13px;font-weight:750;color:var(--onSurfaceVariant);padding:6px 20px 8px;letter-spacing:.4px">Pinned</div>{pinrow}{tiles}{CHIPS}'
            f'<div style="flex:1;overflow:hidden">{lst}</div><div class="fab">{ico("edit_square")}New chat</div>{nav()}')
    return page(body)

def msgs_group():
    def w(html, i, k):
        return f'<div style="display:flex;gap:6px;align-items:flex-end;align-self:flex-start;max-width:86%">{av(i, k, 28, fsz=11)}{html}</div>'
    return ''.join([
        '<div class="date">Today</div>',
        w('<div class="b in" style="max-width:100%"><div class="snd s1">Rahul</div>Kal ka mock test kaisa gaya sabka?<div class="ft">9:30</div></div>', 'RK', 1),
        w('<div class="b in" style="max-width:100%;margin-bottom:14px"><div class="snd s3">Priya</div><div class="q"><b>Rahul</b><br>Kal ka mock test kaisa gaya…</div>Theek tha, English section tough tha<div class="ft">9:32</div><div class="react">👍 2</div></div>', 'PS', 3),
        w('<div class="b in" style="max-width:100%"><div class="snd s1">Rahul</div><div class="doc"><div class="di">PDF</div><div><div style="font-weight:700;font-size:14px">TRE 4.0 answer key.pdf</div><div style="font-size:12px;opacity:.75">12 pages · 2.4 MB</div></div></div><div class="ft">9:42</div></div>', 'RK', 1),
        f'<div class="b out">Thanks! Download kar liya<div class="ft">9:44 {TICK}</div></div>',
        f'<div class="b out"><div class="vn"><div class="pb">{ico("play_arrow", True)}</div>{WAVE}</div><div class="ft">0:18 · 9:45 {TICK}</div></div>',
        w('<div class="b in" style="max-width:100%;padding:6px"><div class="snd s2" style="padding:2px 6px">Ankit</div><div class="img" style="width:210px;height:140px"></div><div style="padding:4px 6px 0;font-size:15px">Library notes</div><div class="ft" style="padding:0 6px">9:47</div></div>', 'AN', 2),
    ])

def chat_top(name='BPSC TRE Prep', sub='Priya is typing…', ini='BT', k=0, pinned=True):
    p = (f'<div style="display:flex;align-items:center;gap:10px;padding:8px 16px;background:var(--surfaceContainerLow);font-size:13px;flex:none">{ico("keep", style="font-size:18px;color:var(--primary)")}'
         '<div style="flex:1;min-width:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis"><b>Pinned:</b> Mock test every Sunday 10 AM</div></div>') if pinned else ''
    return (f'{status()}<div class="cbar"><div class="ib">{ico("arrow_back")}</div>{av(ini, k, 40, fsz=14)}'
            f'<div class="who"><div class="t1">{name}</div><div class="t2">{sub}</div></div><div class="ib">{ico("search")}</div><div class="ib">{ico("more_vert")}</div></div>{p}')

def input_bar(text='', send=False):
    t = f'<span style="color:var(--onSurface)">{text}</span>' if text else 'Message'
    act = 'send' if send else 'mic'
    return (f'<div style="background:var(--surfaceContainer);padding:8px 8px 4px;flex:none"><div style="display:flex;gap:6px;align-items:center">'
            f'<div style="width:48px;height:48px;border-radius:50%;background:var(--secondaryContainer);color:var(--onSecondaryContainer);display:flex;align-items:center;justify-content:center">{ico("add")}</div>'
            f'<div style="flex:1;height:48px;border-radius:24px;background:var(--surfaceContainerLowest);border:1px solid var(--outlineVariant);display:flex;align-items:center;padding:0 6px 0 16px;font-size:16px;color:var(--onSurfaceVariant)"><span style="flex:1">{t}</span>{ico("photo_camera", style="margin-right:6px")}</div>'
            f'<div style="width:48px;height:48px;border-radius:50%;background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center">{ico(act, True)}</div></div></div>'
            f'<div class="gest" style="background:var(--surfaceContainer)"></div>')

def chat():
    return page(f'{chat_top()}<div class="msgs">{msgs_group()}</div>{input_bar()}')

def chat_dm():
    m = ''.join([
        '<div class="date">Yesterday</div>',
        '<div class="b in">Kal library chalein? Notes bhi le aana<div class="ft">9:15</div></div>',
        f'<div class="b out">Haan, 10 baje milte hain<div class="ft">9:20 {TICK}</div></div>',
        '<div class="b in"><div class="q" style="border-color:var(--primary)"><b>You</b><br>Haan, 10 baje milte hain</div>Done 👍<div class="ft">9:21</div></div>',
        '<div class="sysmsg">Disappearing messages turned off</div>',
        '<div class="date">Today</div>',
        f'<div class="b out" style="padding:6px"><div class="img" style="width:220px;height:150px"></div><div style="padding:4px 6px 0">Aaj ka timetable</div><div class="ft" style="padding:0 6px">8:02 {TICK}</div></div>',
        f'<div class="b out">Ye wala dekh lena<div class="ft">8:02 {ico("schedule", style="font-size:14px")}</div></div>',
    ])
    return page(f'{chat_top("Priya Sharma", "online", "PS", 1, False)}<div class="msgs">{m}</div>{input_bar("Kal ke notes", True)}')

def chat_menu():
    base = f'{chat_top()}<div class="msgs">{msgs_group()}</div>{input_bar()}'
    reacts = ''.join(f'<span style="font-size:26px">{e}</span>' for e in ['👍', '❤️', '😂', '😮', '😢', '🙏']) + f'<span class="ico" style="color:var(--onSurfaceVariant)">add</span>'
    items = [('reply', 'Reply'), ('content_copy', 'Copy'), ('forward', 'Forward'), ('star', 'Star'), ('keep', 'Pin'), ('info', 'Info'), ('edit', 'Edit'), ('delete', 'Delete')]
    sheet = (f'<div class="scrim"></div><div style="position:absolute;left:24px;top:330px;display:flex;gap:12px;align-items:center;background:var(--surfaceContainerHigh);padding:8px 14px;border-radius:28px;box-shadow:0 2px 10px rgba(0,0,0,.25)">{reacts}</div>'
             f'<div style="position:absolute;left:16px;top:392px;width:280px">{msgs_group().split("</div><div style=")[0] if False else ""}</div>'
             f'<div class="sheet"><div class="hd"></div><div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;padding:0 16px">'
             + ''.join(f'<div style="height:72px;border-radius:20px;background:var(--surfaceContainerHigh);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;font-size:13px;font-weight:650;{"color:var(--error)" if l == "Delete" else ""}">{ico(i)}{l}</div>' for i, l in items)
             + '</div></div>')
    return page(base + sheet)

def attach():
    items = [('photo_library', 'Gallery'), ('photo_camera', 'Camera'), ('description', 'Document'), ('ballot', 'Poll'), ('schedule_send', 'Schedule'), ('visibility_off', 'View once')]
    grid = ''.join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:8px;font-size:13px;font-weight:600"><div style="width:60px;height:60px;border-radius:22px;background:var(--secondaryContainer);color:var(--onSecondaryContainer);display:flex;align-items:center;justify-content:center">{ico(i)}</div>{l}</div>' for i, l in items)
    return page(f'{chat_top()}<div class="msgs">{msgs_group()}</div>{input_bar()}<div class="scrim"></div>'
                f'<div class="sheet"><div class="hd"></div><div style="display:grid;grid-template-columns:repeat(3,1fr);gap:20px 8px;padding:4px 16px 16px">{grid}</div></div>')

def new_chat():
    ppl = [("PS", 1, "Priya Sharma", "@priya.s"), ("RK", 3, "Rohit Kumar", "@rohitk"), ("AK", 2, "Ankit Raj", "@ankit_raj"), ("NK", 6, "Neha Kumari", "@neha")]
    actions = [('group_add', 'New group'), ('qr_code_scanner', 'Scan QR code'), ('qr_code_2', 'My QR & invite link')]
    a = ''.join(f'<div class="row"><div style="width:40px;height:40px;border-radius:14px;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center">{ico(i)}</div><div class="tx"><div class="t1">{l}</div></div></div>' for i, l in actions)
    p = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1">{n}</div><div class="t2">{u}</div></div></div>' for i, k, n, u in ppl)
    return page(f'{status()}{tbar("New chat")}<div style="padding:0 16px 12px;flex:none"><div class="field foc">{ico("alternate_email", style="color:var(--primary)")}<span style="color:var(--onSurfaceVariant)">Search by username</span></div></div>'
                f'{a}<div class="sect">Recent</div>{p}')

def search():
    res = [("PS", 1, "Priya Sharma", "@priya.s · Contact"), ("PR", 4, "Prakash R", "@prakash.r")]
    p = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1">{n}</div><div class="t2">{u}</div></div></div>' for i, k, n, u in res)
    m = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1" style="display:flex;justify-content:space-between">{n}<span style="font-size:12px;color:var(--onSurfaceVariant);font-weight:500">{t}</span></div><div class="t2">{x}</div></div></div>'
                for i, k, n, t, x in [("BT", 0, "BPSC TRE Prep", "Today", "<b style='color:var(--onSurface)'>Pri</b>ya: Theek tha, English section…"), ("PS", 1, "Priya Sharma", "Yesterday", "Kal library chalein? <b style='color:var(--onSurface)'>Pri</b>nt bhi…")])
    chips = '<div style="display:flex;gap:8px;padding:0 16px 8px;flex:none">' + ''.join(f'<div class="chip {"sel" if i == 0 else ""}">{t}</div>' for i, t in enumerate(['All', 'People', 'Messages', 'Files', 'Links'])) + '</div>'
    return page(f'{status()}<div style="display:flex;align-items:center;gap:4px;padding:6px 8px;flex:none"><div class="ib">{ico("arrow_back")}</div><div style="flex:1;height:52px;border-radius:26px;background:var(--surfaceContainerHigh);display:flex;align-items:center;padding:0 16px;font-size:16px">Pri<span style="border-left:2px solid var(--primary);height:22px;margin-left:1px"></span></div></div>'
                f'{chips}<div class="sect">People</div>{p}<div class="sect">Messages</div>{m}')

def requests():
    rq = [("VS", 5, "Vikash Singh", "@vikash.s · 1 mutual group", "Bhai, TRE ke notes milenge kya?"), ("UN", 4, "Unknown User", "@study_helper99 · No mutual groups", "Join my paid group for 100% selection")]
    cards = ''.join(f'<div class="card" style="padding:14px"><div style="display:flex;gap:12px;align-items:center">{av(i, k, 44, fsz=15)}<div style="flex:1"><div style="font-weight:700">{n}</div><div style="font-size:13px;color:var(--onSurfaceVariant)">{u}</div></div></div>'
                    f'<div style="margin:12px 0;padding:10px 12px;border-radius:16px;background:var(--surfaceContainerHigh);font-size:15px">{m}</div>'
                    f'<div style="display:flex;gap:8px"><div class="btn x" style="flex:1;color:var(--error)">Block</div><div class="btn o" style="flex:1">Delete</div><div class="btn f" style="flex:1">Accept</div></div></div>' for i, k, n, u, m in rq)
    return page(f'{status()}{tbar("Message requests")}<div style="padding:0 20px 12px;font-size:14px;color:var(--onSurfaceVariant);line-height:1.45">They won\'t know you\'ve seen their message until you accept.</div>{cards}')

def chat_info():
    sets = [('notifications_off', 'Mute', 'Off', None), ('lock', 'Lock this chat', 'Fingerprint or phone PIN', True), ('timer', 'Disappearing messages', 'Off', None),
            ('screenshot_monitor', 'Block screenshots', '', False), ('wallpaper', 'Wallpaper', 'Default', None)]
    s = ''.join(f'<div class="row"><div class="lead">{ico(i)}</div><div class="tx"><div class="t1">{t}</div>{f"<div class=t2>{d}</div>" if d else ""}</div>{sw(o) if o is not None else ""}</div>' for i, t, d, o in sets)
    media = '<div style="display:flex;gap:6px;padding:0 16px">' + ''.join(f'<div class="img" style="width:76px;height:76px;border-radius:14px"></div>' for _ in range(3)) + '<div style="width:76px;height:76px;border-radius:14px;background:var(--surfaceContainerHigh);display:flex;align-items:center;justify-content:center;font-weight:700;color:var(--onSurfaceVariant)">+24</div></div>'
    return page(f'{status()}{tbar("", actions=("more_vert",))}<div style="flex:1;overflow:hidden"><div style="display:flex;flex-direction:column;align-items:center;gap:6px;padding:0 0 12px">{av("PS", 1, 96, fsz=32)}'
                f'<div style="font-size:24px;font-weight:750;margin-top:6px">Priya Sharma</div><div style="color:var(--onSurfaceVariant);font-size:14px">@priya.s · Joined Mar 2026</div>'
                f'<div style="font-size:14px;margin-top:4px">Preparing for BPSC TRE 4.0</div></div>'
                f'<div style="display:flex;gap:8px;padding:0 16px 12px"><div class="btn t" style="flex:1">{ico("search")}Search</div><div class="btn t" style="flex:1">{ico("qr_code_2")}QR</div></div>'
                f'<div class="sect" style="display:flex;justify-content:space-between">Media, docs and links<span style="color:var(--onSurfaceVariant)">27</span></div>{media}'
                f'<div class="sect">Chat settings</div>{s}<div class="row" style="color:var(--error)"><div class="lead" style="color:var(--error)">{ico("block")}</div><div class="tx"><div class="t1">Block Priya</div></div></div></div>')

def group_info():
    mem = [("SK", 0, "You", "Admin"), ("RK", 1, "Rahul Kumar", "Admin"), ("PS", 3, "Priya Sharma", ""), ("AN", 2, "Ankit Raj", "")]
    m = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1">{n}</div></div>{f'<div style="height:26px;padding:0 10px;border-radius:8px;background:var(--secondaryContainer);color:var(--onSecondaryContainer);font-size:12px;font-weight:700;display:flex;align-items:center">{r}</div>' if r else ""}</div>' for i, k, n, r in mem)
    return page(f'{status()}{tbar("", actions=("edit", "more_vert"))}<div style="flex:1;overflow:hidden"><div style="display:flex;flex-direction:column;align-items:center;gap:6px;padding:0 0 10px">{av("BT", 0, 88, "30px", 30)}'
                f'<div style="font-size:24px;font-weight:750;margin-top:6px">BPSC TRE Prep</div><div style="color:var(--onSurfaceVariant);font-size:14px">Group · 34 members</div></div>'
                f'<div style="display:flex;gap:8px;padding:0 16px 8px"><div class="btn t" style="flex:1">{ico("person_add")}Add</div><div class="btn t" style="flex:1">{ico("link")}Invite</div><div class="btn t" style="flex:1;padding:0 12px">{ico("search")}</div></div>'
                f'<div class="card" style="margin-top:6px"><div class="row"><div class="lead">{ico("how_to_reg")}</div><div class="tx"><div class="t1">Join requests</div></div><div class="badge">3</div></div>'
                f'<div class="row"><div class="lead">{ico("admin_panel_settings")}</div><div class="tx"><div class="t1">Group settings</div><div class="t2">Who can send, edit info, approve joins</div></div></div></div>'
                f'<div class="sect">34 members</div>{m}</div>')

def my_qr():
    import random
    random.seed(7)
    cells = ''
    for y in range(25):
        for x in range(25):
            finder = (x < 7 and y < 7) or (x > 17 and y < 7) or (x < 7 and y > 17)
            if finder:
                fx, fy = (x if x < 7 else x - 18), (y if y < 7 else y - 18)
                on = fx in (0, 6) or fy in (0, 6) or (2 <= fx <= 4 and 2 <= fy <= 4)
            else:
                on = random.random() < .48 and not (9 <= x <= 15 and 9 <= y <= 15)
            if on:
                cells += f'<rect x="{x}" y="{y}" width="1" height="1" rx=".3"/>'
    qr = f'<svg viewBox="0 0 25 25" width="220" height="220" style="fill:var(--onSurface)">{cells}</svg>'
    logo = '<div style="position:absolute;width:54px;height:54px;border-radius:16px;background:#FFF1DD;display:flex;align-items:center;justify-content:center;border:3px solid var(--surfaceContainerLowest)"><img src="../../icon/app-icon.svg" style="width:48px;height:48px;border-radius:12px"></div>'
    tabs = '<div style="display:flex;margin:0 16px 16px;background:var(--surfaceContainerHigh);border-radius:24px;padding:4px;flex:none"><div style="flex:1;height:40px;border-radius:20px;background:var(--secondaryContainer);color:var(--onSecondaryContainer);display:flex;align-items:center;justify-content:center;font-weight:700;font-size:14px">My code</div><div style="flex:1;height:40px;display:flex;align-items:center;justify-content:center;font-weight:600;font-size:14px;color:var(--onSurfaceVariant)">Scan</div></div>'
    return page(f'{status()}{tbar("QR code")}{tabs}<div style="margin:0 24px;background:var(--surfaceContainerLowest);border-radius:32px;padding:24px;display:flex;flex-direction:column;align-items:center;gap:10px;border:1px solid var(--outlineVariant)">'
                f'{av("SK", 0, 64, fsz=22)}<div style="font-size:20px;font-weight:750">Sushant Kumar</div><div style="color:var(--onSurfaceVariant);font-size:14px">@sushant</div>'
                f'<div style="position:relative;display:flex;align-items:center;justify-content:center;margin-top:6px">{qr}{logo}</div></div>'
                f'<div style="padding:16px 24px;font-size:14px;color:var(--onSurfaceVariant);text-align:center">Friends can scan this code to message you.</div>'
                f'<div style="display:flex;gap:8px;padding:0 24px"><div class="btn t" style="flex:1">{ico("share")}Share invite link</div><div class="btn o" style="padding:0 16px">{ico("refresh")}Reset</div></div>')

def starred():
    items = [("BT", 0, "Rahul → BPSC TRE Prep", "9:42 AM", '<div class="doc" style="background:var(--surfaceContainerHigh)"><div class="di">PDF</div><div><div style="font-weight:700;font-size:14px">TRE 4.0 answer key.pdf</div><div style="font-size:12px;color:var(--onSurfaceVariant)">12 pages · 2.4 MB</div></div></div>'),
             ("PS", 1, "Priya Sharma", "Yesterday", '<div style="font-size:15px">Library ka timing: 9 AM to 8 PM, Sunday closed</div>'),
             ("SE", 5, "Neha → STET English 2026", "Mon", '<div style="font-size:15px">Important poets list: Wordsworth, Keats, Shelley, Byron…</div>')]
    c = ''.join(f'<div class="card" style="padding:14px"><div style="display:flex;gap:10px;align-items:center;margin-bottom:10px">{av(i, k, 32, fsz=12)}<div style="flex:1;font-size:13px;font-weight:700">{n}</div><div style="font-size:12px;color:var(--onSurfaceVariant)">{t}</div>{ico("star", True, "font-size:18px;color:var(--primary)")}</div>{x}</div>' for i, k, n, t, x in items)
    return page(f'{status()}<div style="padding:8px 4px 8px 20px;display:flex;align-items:center;flex:none"><div class="big" style="flex:1">Starred</div><div class="ib">{ico("search")}</div></div><div style="flex:1;overflow:hidden">{c}</div>{nav("Starred")}')

def starred_empty():
    return page(f'{status()}<div style="padding:8px 4px 8px 20px;display:flex;align-items:center;flex:none"><div class="big" style="flex:1">Starred</div></div>'
                f'<div class="empty"><div class="ill">{ico("star")}</div><div class="h">Nothing starred yet</div><div class="p">Long-press any message and tap Star to keep it here.</div></div>{nav("Starred")}')

def settings():
    groups = [[('person', 'Profile', 'Name, photo, username, bio'), ('lock', 'Privacy & security', 'App lock, blocked, screenshots')],
              [('palette', 'Chats & appearance', 'Theme, wallpaper, bubbles, font size'), ('notifications', 'Notifications', 'Sounds, previews'), ('data_usage', 'Storage & data', 'Auto-download, storage manager')],
              [('backup', 'Backup', 'Last backup: today, 2:00 AM'), ('health_and_safety', 'Notification check', '1 issue found'), ('info', 'About', '')]]
    g = ''.join('<div class="card">' + ''.join(f'<div class="row"><div class="lead" style="color:var(--primary)">{ico(i)}</div><div class="tx"><div class="t1">{t}</div>{f"<div class=t2 {chr(39) + "style=color:var(--error)" + chr(39) if "issue" in d else ""}>{d}</div>" if d else ""}</div></div>' for i, t, d in grp) + '</div>' for grp in groups)
    prof = (f'<div class="card" style="padding:14px 16px;display:flex;align-items:center;gap:14px;background:var(--primaryContainer);color:var(--onPrimaryContainer)">{av("SK", 0, 56, fsz=20)}'
            f'<div style="flex:1"><div style="font-size:18px;font-weight:750">Sushant Kumar</div><div style="font-size:14px;opacity:.85">@sushant</div></div><div class="ib" style="color:inherit">{ico("qr_code_2")}</div></div>')
    return page(f'{status()}<div style="padding:8px 20px 12px;flex:none"><div class="big">Settings</div></div><div style="flex:1;overflow:hidden">{prof}{g}</div>{nav("Settings")}')

def appearance():
    seg = '<div style="display:flex;margin:4px 16px 8px;border:1px solid var(--outline);border-radius:20px;overflow:hidden">' + ''.join(
        f'<div style="flex:1;height:40px;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:650;{"background:var(--secondaryContainer);color:var(--onSecondaryContainer)" if i == 2 else ""};{"border-left:1px solid var(--outline)" if i else ""}">{t}</div>' for i, t in enumerate(['Light', 'Dark', 'System'])) + '</div>'
    sw_ = ''.join(f'<div style="width:40px;height:40px;border-radius:50%;background:{c};{"outline:3px solid var(--onSurface);outline-offset:2px" if i == 0 else ""}"></div>' for i, c in enumerate(['#E68A1E', '#2B5CB8', '#0F6B3C', '#8A3A8E', '#A0352E', '#5E6470']))
    prev = (f'<div style="margin:8px 16px;border-radius:24px;padding:14px;background:var(--wall);display:flex;flex-direction:column;gap:6px;background-image:radial-gradient(rgba(0,0,0,.08) 1.2px,transparent 1.2px);background-size:18px 18px">'
            f'<div class="b in" style="font-size:15px">Kal library chalein?</div><div class="b out">Haan, 10 baje<div class="ft">9:20 {TICK}</div></div></div>')
    slider = '<div style="display:flex;align-items:center;gap:12px;padding:4px 16px 8px"><span style="font-size:13px">A</span><div style="flex:1;height:16px;position:relative"><div style="position:absolute;top:6px;left:0;right:0;height:4px;border-radius:2px;background:var(--secondaryContainer)"></div><div style="position:absolute;top:6px;left:0;width:40%;height:4px;border-radius:2px;background:var(--primary)"></div><div style="position:absolute;top:-6px;left:38%;width:4px;height:28px;border-radius:2px;background:var(--primary)"></div></div><span style="font-size:20px">A</span></div>'
    return page(f'{status()}{tbar("Chats & appearance")}<div style="flex:1;overflow:hidden">{prev}<div class="sect">Theme</div>{seg}'
                f'<div class="row"><div class="tx"><div class="t1">Pure black</div><div class="t2">Darker dark mode for OLED screens</div></div>{sw(False)}</div>'
                f'<div class="sect">Bubble colour</div><div style="display:flex;gap:14px;padding:6px 20px 8px">{sw_}</div>'
                f'<div class="sect">Message text size</div>{slider}'
                f'<div class="row"><div class="tx"><div class="t1">Compact mode</div><div class="t2">Tighter bubbles, more messages on screen</div></div>{sw(False)}</div>'
                f'<div class="row"><div class="tx"><div class="t1">Default wallpaper</div><div class="t2">Dots</div></div>{ico("chevron_right", style="color:var(--onSurfaceVariant)")}</div></div>')

def storage_data():
    types = [('photo', 'Photos', True, True), ('mic', 'Voice notes', True, False), ('movie', 'Videos', True, False), ('description', 'Documents', True, False)]
    hdr = '<div style="display:flex;padding:4px 16px;font-size:12px;font-weight:750;color:var(--onSurfaceVariant)"><span style="flex:1"></span><span style="width:76px;text-align:center">Wi-Fi</span><span style="width:76px;text-align:center">Mobile data</span></div>'
    cb = lambda on: f'<div style="width:76px;display:flex;justify-content:center"><div style="width:22px;height:22px;border-radius:6px;{"background:var(--primary);color:var(--onPrimary)" if on else "border:2px solid var(--outline)"};display:flex;align-items:center;justify-content:center">{ico("check", style="font-size:18px") if on else ""}</div></div>'
    rows = ''.join(f'<div style="display:flex;align-items:center;padding:0 16px;height:52px"><div class="lead" style="width:40px;color:var(--onSurfaceVariant)">{ico(i)}</div><span style="flex:1;font-size:16px;font-weight:600;padding-left:12px">{t}</span>{cb(w)}{cb(m)}</div>' for i, t, w, m in types)
    bar = '<div style="display:flex;height:12px;border-radius:6px;overflow:hidden;margin:10px 16px 6px"><div style="width:38%;background:var(--primary)"></div><div style="width:22%;background:#8A3A8E"></div><div style="width:12%;background:#00658C"></div><div style="flex:1;background:var(--surfaceContainerHighest)"></div></div>'
    return page(f'{status()}{tbar("Storage & data")}<div style="flex:1;overflow:hidden"><div class="card" style="padding:14px 0 10px;margin-top:4px"><div style="padding:0 16px;display:flex;justify-content:space-between;align-items:baseline"><span style="font-size:22px;font-weight:750">1.8 GB</span><span style="font-size:13px;color:var(--onSurfaceVariant)">used by ChatOne</span></div>{bar}'
                f'<div style="display:flex;gap:14px;padding:4px 16px;font-size:12px;color:var(--onSurfaceVariant)"><span>● Videos</span><span>● Photos</span><span>● Docs</span></div>'
                f'<div class="row" style="margin-top:4px"><div class="tx"><div class="t1" style="color:var(--primary)">Manage storage</div></div>{ico("chevron_right", style="color:var(--primary)")}</div></div>'
                f'<div class="sect">Auto-download</div>{hdr}{rows}'
                f'<div class="sect">Media</div><div class="row"><div class="tx"><div class="t1">Show media in Gallery</div><div class="t2">Save received photos and videos to Pictures/ChatOne</div></div>{sw(False)}</div>'
                f'<div class="row"><div class="tx"><div class="t1">Photo quality</div><div class="t2">Standard (HD when you choose)</div></div></div></div>')

def storage_manager():
    chats = [("HG", 2, "Hostel Gang", "742 MB"), ("BT", 0, "BPSC TRE Prep", "388 MB"), ("PS", 1, "Priya Sharma", "120 MB"), ("SE", 5, "STET English 2026", "64 MB")]
    big = ''.join(f'<div style="width:100px;flex:none"><div class="img" style="width:100px;height:100px;border-radius:16px;{"background:#3A2A24" if v else ""}">{f"<div style=position:absolute;bottom:6px;left:8px;color:#fff;font-size:12px;font-weight:700;z-index:2>{v}</div>" if v else ""}</div><div style="font-size:12px;color:var(--onSurfaceVariant);margin-top:4px">{s}</div></div>' for v, s in [('1:58', '48 MB'), ('', '12 MB'), ('1:12', '31 MB')])
    c = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1">{n}</div></div><div class="trail">{s}</div></div>' for i, k, n, s in chats)
    return page(f'{status()}{tbar("Manage storage", actions=("search",))}<div class="sect">Larger than 10 MB</div><div style="display:flex;gap:10px;padding:0 16px;overflow:hidden">{big}</div>'
                f'<div class="sect" style="margin-top:6px">Chats</div>{c}')

def privacy():
    items = [('fingerprint', 'App lock', 'Unlock with fingerprint or phone PIN', True), ('timer', 'Lock after', '1 minute', None), ('lock', 'Locked chats', '1 chat', None),
             ('visibility_off', 'Hide me from search', 'Only QR code or invite link can find you', False), ('block', 'Blocked', '2 people', None),
             ('screenshot_monitor', 'Block screenshots by default', 'You can change this in each chat', False), ('timer_off', 'Default disappearing timer', 'Off', None)]
    r = ''.join(f'<div class="row"><div class="lead">{ico(i)}</div><div class="tx"><div class="t1">{t}</div><div class="t2">{d}</div></div>{sw(o) if o is not None else ""}</div>' for i, t, d, o in items)
    return page(f'{status()}{tbar("Privacy & security")}<div style="flex:1;overflow:hidden">{r}<div class="row" style="color:var(--error)"><div class="lead" style="color:var(--error)">{ico("person_remove")}</div><div class="tx"><div class="t1">Delete my account</div></div></div></div>')

def backup():
    seg = '<div style="display:flex;margin:4px 16px 8px;border:1px solid var(--outline);border-radius:20px;overflow:hidden">' + ''.join(
        f'<div style="flex:1;height:40px;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:650;{"background:var(--secondaryContainer);color:var(--onSecondaryContainer)" if i == 1 else ""};{"border-left:1px solid var(--outline)" if i else ""}">{t}</div>' for i, t in enumerate(['Off', 'Daily', 'Weekly', 'Monthly'])) + '</div>'
    return page(f'{status()}{tbar("Backup")}<div style="flex:1;overflow:hidden"><div class="card" style="padding:16px;margin-top:4px"><div style="display:flex;gap:12px;align-items:center">{ico("cloud_done", style="font-size:32px;color:var(--primary)")}'
                f'<div><div style="font-weight:750">Last backup: today, 2:00 AM</div><div style="font-size:13px;color:var(--onSurfaceVariant)">Google Drive · sushant.sare@gmail.com · 46 MB</div></div></div>'
                f'<div style="display:flex;gap:8px;margin-top:14px"><div class="btn f" style="flex:1">{ico("backup")}Back up now</div></div></div>'
                f'<div class="sect">Auto backup to Google Drive</div>{seg}'
                f'<div class="row"><div class="tx"><div class="t1">Include photos, videos and files</div><div class="t2">Bigger backup, uses more data</div></div>{sw(False)}</div>'
                f'<div class="row"><div class="tx"><div class="t1">Back up on mobile data</div></div>{sw(False)}</div>'
                f'<div class="row"><div class="tx"><div class="t1">Backup password</div><div class="t2">Needed to restore on a new phone</div></div>{ico("chevron_right", style="color:var(--onSurfaceVariant)")}</div>'
                f'<div class="sect">Backup file</div><div style="display:flex;gap:8px;padding:4px 16px"><div class="btn o" style="flex:1">{ico("download")}Export</div><div class="btn o" style="flex:1">{ico("upload")}Import</div></div></div>')

def health():
    items = [('check_circle', 'Notifications allowed', 'ChatOne can show notifications', 'ok'), ('error', 'Battery optimisation is on', 'Android may stop ChatOne in the background and delay messages', 'bad'),
             ('check_circle', 'Background data allowed', 'Messages can arrive on mobile data', 'ok'), ('help', 'Auto-start (Xiaomi)', 'Your phone has an extra setting. Turn on Auto-start for ChatOne.', 'warn')]
    col = {'ok': 'var(--primary)', 'bad': 'var(--error)', 'warn': 'var(--onSurfaceVariant)'}
    r = ''.join(f'<div class="card" style="padding:14px 16px;display:flex;gap:14px">{ico(i, True, f"color:{col[s]};font-size:28px")}<div style="flex:1"><div style="font-weight:700">{t}</div><div style="font-size:14px;color:var(--onSurfaceVariant);margin-top:2px;line-height:1.4">{d}</div>'
                f'{"<div class=" + chr(34) + "btn f" + chr(34) + " style=" + chr(34) + "height:40px;margin-top:10px;display:inline-flex" + chr(34) + ">Fix it</div>" if s == "bad" else ""}{"<div class=" + chr(34) + "btn t" + chr(34) + " style=" + chr(34) + "height:40px;margin-top:10px;display:inline-flex" + chr(34) + ">Open setting</div>" if s == "warn" else ""}</div></div>' for i, t, d, s in items)
    return page(f'{status()}{tbar("Notification check")}<div style="padding:0 20px 14px;font-size:15px;color:var(--onSurfaceVariant);line-height:1.45">1 thing may delay your messages. Fix it so notifications arrive on time.</div><div style="flex:1;overflow:hidden">{r}<div class="btn x" style="margin:4px auto">{ico("send")}Send a test notification</div></div>')

def locked():
    return page(f'{status()}<div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:14px;padding:32px;text-align:center">{av("AM", 4, 80, fsz=28)}'
                f'<div style="font-size:22px;font-weight:750">Amit Verma</div><div style="font-size:15px;color:var(--onSurfaceVariant)">This chat is locked</div>'
                f'<div style="width:72px;height:72px;border-radius:50%;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center;margin-top:24px">{ico("fingerprint", style="font-size:40px")}</div>'
                f'<div style="font-size:14px;color:var(--onSurfaceVariant)">Touch the fingerprint sensor</div><div class="btn x">Use phone PIN</div></div><div class="gest"></div>')

def about():
    return page(f'{status()}{tbar("About")}<div style="display:flex;flex-direction:column;align-items:center;gap:8px;padding:24px 0"><img src="../../icon/app-icon.svg" style="width:96px;height:96px;border-radius:28px">'
                f'<div style="font-size:26px;font-weight:760">ChatOne</div><div style="font-size:14px;color:var(--onSurfaceVariant)">Version 1.0.0 (1)</div></div>'
                f'<div class="card">{row("person", "Developer", "Sushant Kumar")}{row("mail", "Email", "sushant.sare@gmail.com")}</div>'
                f'<div class="card">{row("description", "Open-source licences")}{row("policy", "Privacy policy")}</div>')

def welcome():
    return page(f'{status()}<div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:16px;padding:32px;text-align:center">'
                f'<img src="../../icon/app-icon.svg" style="width:140px;height:140px;border-radius:44px;box-shadow:0 6px 20px rgba(230,138,30,.35)">'
                f'<div style="font-size:34px;font-weight:780;letter-spacing:-.6px;margin-top:12px">ChatOne</div><div style="font-size:17px;color:var(--onSurfaceVariant);line-height:1.45">Chats, groups, photos and notes<br>with your friends.</div></div>'
                f'<div style="display:flex;justify-content:center;gap:6px;padding-bottom:20px">' + ''.join(f'<div style="width:{24 if i == 0 else 8}px;height:8px;border-radius:4px;background:{"var(--primary)" if i == 0 else "var(--outlineVariant)"}"></div>' for i in range(4)) + '</div>'
                f'<div style="padding:0 24px 20px"><div class="btn f">Get started</div></div><div class="gest"></div>')

def setup_step(n, icon, title, text, btn, skip=True):
    dots = ''.join(f'<div style="width:{24 if i == n else 8}px;height:8px;border-radius:4px;background:{"var(--primary)" if i == n else "var(--outlineVariant)"}"></div>' for i in range(4))
    return page(f'{status()}<div style="display:flex;justify-content:flex-end;padding:8px 16px;flex:none">{"<div class=" + chr(34) + "btn x" + chr(34) + " style=height:40px>Skip</div>" if skip else "<div style=height:40px></div>"}</div>'
                f'<div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:16px;padding:32px;text-align:center">'
                f'<div style="width:150px;height:150px;border-radius:52px;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center">{ico(icon, style="font-size:72px")}</div>'
                f'<div style="font-size:26px;font-weight:760;margin-top:10px">{title}</div><div style="font-size:16px;color:var(--onSurfaceVariant);line-height:1.5">{text}</div></div>'
                f'<div style="display:flex;justify-content:center;gap:6px;padding-bottom:20px">{dots}</div><div style="padding:0 24px 20px"><div class="btn f">{btn}</div></div><div class="gest"></div>')

def signin():
    return page(f'{status()}<div style="padding:40px 24px 0;flex:1"><img src="../../icon/app-icon.svg" style="width:64px;height:64px;border-radius:20px"><div style="font-size:30px;font-weight:760;margin:20px 0 8px">Sign in</div>'
                f'<div style="font-size:15px;color:var(--onSurfaceVariant);margin-bottom:28px">Use the same account every time to keep your chats.</div>'
                f'<div class="btn" style="border:1px solid var(--outline);color:var(--onSurface);margin-bottom:20px"><svg width="20" height="20" viewBox="0 0 48 48"><path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.4-.4-3.5z"/><path fill="#FF3D00" d="M6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z"/><path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-7.9l-6.5 5C9.5 39.6 16.2 44 24 44z"/><path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5z"/></svg>Continue with Google</div>'
                f'<div style="display:flex;align-items:center;gap:12px;color:var(--onSurfaceVariant);font-size:13px;margin-bottom:20px"><div style="flex:1;height:1px;background:var(--outlineVariant)"></div>or use email<div style="flex:1;height:1px;background:var(--outlineVariant)"></div></div>'
                f'<div class="field foc" style="margin-bottom:16px"><span class="lb">Email</span><span style="color:var(--onSurface)">sushant.sare@gmail.com</span></div>'
                f'<div class="field" style="margin-bottom:20px">Password<span style="margin-left:auto">{ico("visibility")}</span></div>'
                f'<div class="btn f" style="margin-bottom:8px">Sign in</div><div style="display:flex;justify-content:space-between"><div class="btn x" style="padding:0 8px">Email me a code</div><div class="btn x" style="padding:0 8px">Create account</div></div></div><div class="gest"></div>')

def create_profile():
    return page(f'{status()}{tbar("Your profile")}<div style="padding:8px 24px;flex:1"><div style="display:flex;justify-content:center;margin:8px 0 24px"><div style="position:relative">{av("SK", 0, 112, fsz=38)}'
                f'<div style="position:absolute;right:0;bottom:0;width:40px;height:40px;border-radius:50%;background:var(--primary);color:var(--onPrimary);display:flex;align-items:center;justify-content:center;border:3px solid var(--background)">{ico("photo_camera", style="font-size:20px")}</div></div></div>'
                f'<div class="field" style="margin-bottom:20px"><span class="lb">Name</span><span style="color:var(--onSurface)">Sushant Kumar</span></div>'
                f'<div class="field foc" style="margin-bottom:6px"><span class="lb">Username</span>{ico("alternate_email", style="color:var(--primary)")}<span style="color:var(--onSurface)">sushant</span><span style="margin-left:auto;color:var(--primary)">{ico("check_circle", True)}</span></div>'
                f'<div style="font-size:12px;color:var(--primary);margin:0 0 20px 16px">Available. You can change it once every 30 days.</div>'
                f'<div class="field" style="margin-bottom:20px"><span class="lb" style="color:var(--onSurfaceVariant)">Bio (optional)</span><span style="color:var(--onSurface)">Preparing for BPSC TRE</span></div></div>'
                f'<div style="padding:0 24px 20px"><div class="btn f">Continue</div></div><div class="gest"></div>')

def restore():
    return page(f'{status()}<div style="flex:1;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:14px;padding:32px;text-align:center">'
                f'<div style="width:120px;height:120px;border-radius:40px;background:var(--primaryContainer);color:var(--onPrimaryContainer);display:flex;align-items:center;justify-content:center">{ico("settings_backup_restore", style="font-size:56px")}</div>'
                f'<div style="font-size:24px;font-weight:760;margin-top:8px">Backup found</div><div style="font-size:15px;color:var(--onSurfaceVariant);line-height:1.5">Google Drive · 3 Dec 2026, 2:00 AM · 46 MB<br>Restore your chats to this phone?</div>'
                f'<div class="field" style="width:100%;margin-top:12px;text-align:left"><span class="lb" style="color:var(--onSurfaceVariant)">Backup password</span>••••••••</div></div>'
                f'<div style="padding:0 24px 8px"><div class="btn f">Restore</div></div><div style="padding:0 24px 20px"><div class="btn x">Skip, start fresh</div></div><div class="gest"></div>')

def new_group():
    sel = [("PS", 1, "Priya"), ("RK", 3, "Rohit"), ("AK", 2, "Ankit")]
    s = '<div style="display:flex;gap:14px;padding:4px 16px 12px;flex:none">' + ''.join(f'<div style="display:flex;flex-direction:column;align-items:center;gap:4px;position:relative">{av(i, k, 52, fsz=17)}<div style="position:absolute;right:-4px;top:-2px;width:22px;height:22px;border-radius:50%;background:var(--surfaceContainerHighest);display:flex;align-items:center;justify-content:center">{ico("close", style="font-size:14px")}</div><span style="font-size:12px">{n}</span></div>' for i, k, n in sel) + '</div>'
    ppl = [("PS", 1, "Priya Sharma", "@priya.s", True), ("RK", 3, "Rohit Kumar", "@rohitk", True), ("AK", 2, "Ankit Raj", "@ankit_raj", True), ("NK", 6, "Neha Kumari", "@neha", False), ("DK", 6, "Deepak Yadav", "@deepak.y", False)]
    p = ''.join(f'<div class="row">{av(i, k, 40, fsz=14)}<div class="tx"><div class="t1">{n}</div><div class="t2">{u}</div></div><div style="width:24px;height:24px;border-radius:6px;{"background:var(--primary);color:var(--onPrimary)" if c else "border:2px solid var(--outline)"};display:flex;align-items:center;justify-content:center">{ico("check", style="font-size:18px") if c else ""}</div></div>' for i, k, n, u, c in ppl)
    return page(f'{status()}{tbar("New group", actions=("search",))}<div style="padding:0 20px 8px;font-size:14px;color:var(--onSurfaceVariant)">3 of 49 selected</div>{s}<div style="flex:1;overflow:hidden">{p}</div><div class="fab" style="bottom:28px">{ico("arrow_forward")}Next</div>')

def poll():
    opts = ['Sunday 10 AM', 'Sunday 4 PM', 'Saturday 6 PM']
    o = ''.join(f'<div class="field" style="margin:0 16px 12px">{ico("drag_indicator")}<span style="color:var(--onSurface)">{t}</span></div>' for t in opts) + '<div class="field" style="margin:0 16px 12px;border-style:dashed">' + ico('add') + 'Add option</div>'
    return page(f'{status()}{tbar("New poll")}<div style="flex:1;overflow:hidden"><div class="field foc" style="margin:8px 16px 20px"><span class="lb">Question</span><span style="color:var(--onSurface)">Mock test kab rakhein?</span></div>{o}'
                f'<div class="sect">Settings</div><div class="row"><div class="tx"><div class="t1">Allow multiple answers</div></div>{sw(True)}</div><div class="row"><div class="tx"><div class="t1">Anonymous voting</div><div class="t2">Nobody sees who voted for what</div></div>{sw(False)}</div>'
                f'<div class="row"><div class="tx"><div class="t1">Voting ends</div><div class="t2">Sat, 12 Dec · 9:00 PM</div></div>{ico("event", style="color:var(--onSurfaceVariant)")}</div></div>'
                f'<div style="padding:8px 24px 20px"><div class="btn f">{ico("send")}Send poll</div></div><div class="gest"></div>')

def media_viewer():
    return page(f'<div style="flex:1;background:#000;color:#fff;display:flex;flex-direction:column">{status().replace("class=" + chr(34) + "status" + chr(34), "class=" + chr(34) + "status" + chr(34) + " style=color:#fff")}'
                f'<div class="tbar" style="color:#fff"><div class="ib" style="color:#fff">{ico("arrow_back")}</div><div style="flex:1"><div style="font-weight:700">Ankit Raj</div><div style="font-size:13px;opacity:.75">Today, 9:47 AM</div></div><div class="ib" style="color:#fff">{ico("star")}</div><div class="ib" style="color:#fff">{ico("share")}</div><div class="ib" style="color:#fff">{ico("more_vert")}</div></div>'
                f'<div style="flex:1;display:flex;align-items:center;justify-content:center"><div class="img" style="width:360px;height:260px;border-radius:0"></div></div>'
                f'<div style="padding:16px 20px 28px;font-size:15px">Library notes</div></div>')

SCREENS = {
    '01-welcome': welcome,
    '02-setup-notifications': lambda: setup_step(1, 'notifications_active', 'Never miss a message', 'Allow notifications so you know when friends message you, even when ChatOne is closed.', 'Allow notifications', False),
    '03-setup-battery': lambda: setup_step(2, 'battery_saver', 'Keep messages on time', 'Your phone may pause apps to save battery. Let ChatOne run in the background so messages arrive instantly.', 'Allow background use'),
    '04-setup-backup': lambda: setup_step(3, 'cloud_upload', 'Back up your chats', 'ChatOne keeps chats on this phone. Turn on daily backup to Google Drive so you never lose them.', 'Turn on daily backup'),
    '05-sign-in': signin, '06-create-profile': create_profile, '07-restore-backup': restore,
    '10-home': home, '10-home-empty': lambda: home('empty'), '10-home-offline': lambda: home('offline'),
    '11-chat-group': chat, '12-chat-personal': chat_dm, '13-message-actions': chat_menu, '14-attach': attach,
    '15-new-chat': new_chat, '16-new-group': new_group, '17-poll': poll, '18-search': search, '19-message-requests': requests,
    '20-chat-info': chat_info, '21-group-info': group_info, '22-qr-code': my_qr, '23-locked-chat': locked, '24-media-viewer': media_viewer,
    '30-starred': starred, '30-starred-empty': starred_empty,
    '40-settings': settings, '41-appearance': appearance, '42-storage-data': storage_data, '43-storage-manager': storage_manager,
    '44-privacy': privacy, '45-backup': backup, '46-notification-check': health, '47-about': about,
}

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1]).resolve(); out.mkdir(parents=True, exist_ok=True)
    for n, f in SCREENS.items():
        (out / f'{n}.html').write_text(f())
    print(len(SCREENS), 'screens')
