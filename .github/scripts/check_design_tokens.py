#!/usr/bin/env python3
"""Pre-push static check for Sushant's Android apps (runs in about a second).

    python3 check_design_tokens.py apps/<app>            # human report, exit 1 on errors
    python3 check_design_tokens.py apps/<app> --strict   # warnings also fail

Catches the mistakes that otherwise cost a 7-10 minute CI round:
  E1  raw Color(0x...) / Color.Black / Color.White in screen files      (BP5, CQ6, VIS3)
  E2  raw .dp numbers in screen files (0.dp allowed)                    (BP5, VIS1)
  E3  fontSize = in screen files                                        (BP5, VIS2)
  E4  tween( / cubicBezier / CubicBezierEasing / durationMillis / keyframes in screen files (EXP2)
  E5  Toast.makeText outside TileService / AppWidgetProvider / BroadcastReceiver files (designer s.16)
  E6  getSharedPreferences / PreferenceManager outside a SharedPreferencesMigration (CQ13)
  E7  banned privacy/offline claim lines in strings.xml or Kotlin, permission text exempt (REL7)
  E8  unescaped apostrophe in strings.xml (breaks resource merging)
  E9  XML that does not parse (manifest, res/**/*.xml)
  E10 <activity|service|receiver|provider> without android:exported      (SEC-PLAT1)
  E11 clipboard use (ClipboardManager / LocalClipboardManager / LocalClipboard) (SEC-PRIV2)
  W1  broad words to review by hand: offline|internet|tracking|leave|on this phone|on this device
Screen files = Kotlin files under a 'screens' or 'screen' folder, or named *Screen.kt.
Theme files (ui/theme/: Color.kt, Dimens.kt, Type.kt, Shape.kt, Motion.kt, Theme.kt) are exempt from E1-E4.
Clipboard (E11) is allowed when the file carries the comment  // clipboard-approved: <reason>.
"""
import argparse
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ANDROID_NS = '{http://schemas.android.com/apk/res/android}'

HARD_CLAIMS = re.compile(
    r"no ads|no tracking|works (fully )?offline|fully offline|offline\s*[·•|-]\s*no ads|"
    r"stays? on (this|your) (phone|device)|everything stays on|nothing leaves|never leaves?|"
    r"(kept|saved|stored) on this (phone|device)( only)?|read and processed on this phone|"
    r"your offline \w+ (player|app)|no internet access|no internet, no ads",
    re.I)
SOFT_CLAIMS = re.compile(r"offline|internet|tracking|\bleave|on this phone|on this device", re.I)
PERMISSION_HINT = re.compile(r"perm|rationale|permission", re.I)

SCREEN_RULES = [
    ('E1', re.compile(r"\bColor\(\s*0x|\bColor\.(Black|White|Red|Green|Blue|Gray|Yellow)\b"), 'raw colour in a screen; use MaterialTheme.colorScheme / LocalSemanticColors'),
    ('E2', re.compile(r"(?<![\w.])(?!0(\.0+)?\.dp)\d+(\.\d+)?\.dp\b"), 'raw .dp in a screen; use LocalSpacing / Dimens tokens'),
    ('E3', re.compile(r"\bfontSize\s*="), 'fontSize in a screen; use MaterialTheme.typography'),
    ('E4', re.compile(r"\btween\s*\(|\bcubicBezier|CubicBezierEasing|\bdurationMillis\b|\bkeyframes\s*\{"), 'hard-coded motion in a screen; use Motion.kt (AppNavTransitions / AppGestureSpecs / MaterialTheme.motionScheme)'),
]


def is_screen(p: pathlib.Path) -> bool:
    parts = {x.lower() for x in p.parts}
    return ('screens' in parts or 'screen' in parts or p.name.endswith('Screen.kt')) and 'theme' not in parts


def strip_comments(src: str) -> str:
    src = re.sub(r"/\*.*?\*/", lambda m: '\n' * m.group(0).count('\n'), src, flags=re.S)
    return re.sub(r"//[^\n]*", '', src)


def string_literals(line: str):
    return re.findall(r'"((?:[^"\\]|\\.)*)"', line)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('app_dir')
    ap.add_argument('--strict', action='store_true', help='treat warnings as errors')
    a = ap.parse_args()
    root = pathlib.Path(a.app_dir)
    main_dir = root / 'app' / 'src' / 'main'
    if not main_dir.is_dir():
        main_dir = root / 'src' / 'main' if (root / 'src' / 'main').is_dir() else root
    errors, warns = [], []

    def add(kind, path, lineno, msg):
        (errors if kind.startswith('E') else warns).append(f"{kind} {path}:{lineno}  {msg}")

    for kt in sorted(main_dir.rglob('*.kt')):
        raw = kt.read_text(encoding='utf-8', errors='replace')
        code = strip_comments(raw)
        lines = code.split('\n')
        rel = kt.relative_to(root) if kt.is_relative_to(root) else kt
        if is_screen(kt):
            for i, line in enumerate(lines, 1):
                for rid, rx, msg in SCREEN_RULES:
                    if rx.search(line):
                        add(rid, rel, i, msg)
        bg_component = re.search(r":\s*(TileService|AppWidgetProvider|GlanceAppWidgetReceiver|BroadcastReceiver)\b", code)
        allow_clip = 'clipboard-approved:' in raw
        for i, line in enumerate(lines, 1):
            if 'Toast.makeText' in line and not bg_component:
                add('E5', rel, i, 'Toast in UI code; use the Scaffold SnackbarHost (Toast only from tile/widget/receiver code)')
            if re.search(r"getSharedPreferences|PreferenceManager", line) and 'SharedPreferencesMigration' not in code:
                add('E6', rel, i, 'SharedPreferences in app code; use Preferences DataStore')
            if re.search(r"ClipboardManager|LocalClipboardManager|LocalClipboard\b|CLIPBOARD_SERVICE", line) and not allow_clip:
                add('E11', rel, i, 'clipboard use; only when Sushant asked (mark the file // clipboard-approved: <reason>)')
            if PERMISSION_HINT.search(kt.name):
                continue
            for lit in string_literals(line):
                if HARD_CLAIMS.search(lit):
                    add('E7', rel, i, f'privacy/offline claim line: "{lit[:70]}"')
                elif SOFT_CLAIMS.search(lit):
                    add('W1', rel, i, f'review wording: "{lit[:70]}"')

    for xml in sorted((main_dir / 'res').rglob('*.xml')) if (main_dir / 'res').is_dir() else []:
        rel = xml.relative_to(root) if xml.is_relative_to(root) else xml
        try:
            tree = ET.parse(xml)
        except ET.ParseError as e:
            add('E9', rel, getattr(e, 'position', (0,))[0], f'XML does not parse: {e}')
            continue
        if xml.parent.name.startswith('values'):
            for el in tree.getroot().iter():
                if el.tag not in ('string', 'item'):
                    continue
                name = el.get('name', '') or ''
                text = ''.join(el.itertext())
                inner = (el.text or '')
                if "'" in text and not (inner.strip().startswith('"') and inner.strip().endswith('"')):
                    if re.search(r"(?<!\\)'", text):
                        add('E8', rel, 0, f'unescaped apostrophe in <{el.tag} name="{name}"> (write \\\' )')
                if PERMISSION_HINT.search(name):
                    continue
                if HARD_CLAIMS.search(text):
                    add('E7', rel, 0, f'privacy/offline claim line in "{name}": "{text[:70]}"')
                elif SOFT_CLAIMS.search(text):
                    add('W1', rel, 0, f'review wording in "{name}": "{text[:70]}"')

    manifest = main_dir / 'AndroidManifest.xml'
    if manifest.is_file():
        rel = manifest.relative_to(root) if manifest.is_relative_to(root) else manifest
        try:
            app = ET.parse(manifest).getroot().find('application')
            for tag in ('activity', 'activity-alias', 'service', 'receiver', 'provider'):
                for el in (app.iter(tag) if app is not None else []):
                    if el.get(ANDROID_NS + 'exported') is None:
                        add('E10', rel, 0, f'<{tag} {el.get(ANDROID_NS + "name")}> has no android:exported')
        except ET.ParseError as e:
            add('E9', rel, 0, f'manifest does not parse: {e}')

    for line in errors:
        print(line)
    for line in warns:
        print(line)
    print(f"\ncheck_design_tokens: {len(errors)} error(s), {len(warns)} warning(s) to review")
    sys.exit(1 if errors or (a.strict and warns) else 0)


if __name__ == '__main__':
    main()
