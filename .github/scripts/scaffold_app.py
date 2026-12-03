#!/usr/bin/env python3
"""Create a new app from templates/android-starter in about a second, so a build starts from a pre-audited
skeleton (Warm ledger / Material 3 Expressive theme, Pure black, Motion.kt, FitText, EmptyState, setup guide,
About with hidden Diagnostics + bug report, DataStore settings, Room, tests, e2e audit, baseline profile).

    python3 .github/scripts/scaffold_app.py --name "Habit Tracker" --slug habit-tracker --pkg habittracker \
        [--style warm|expressive] [--archetype standard|tile-only|widget-only] [--distribution personal|play]

Then: replace the sample Item/Items screens with the app's features, drop in the designer's ui/theme files and
icon, and run app_map.py. Nothing here talks to the network.
"""
import argparse
import pathlib
import re
import shutil
import subprocess
import sys

REPO = pathlib.Path(__file__).resolve().parents[2]
TEMPLATE = REPO / 'templates' / 'android-starter'
TEXT = {'.kt', '.kts', '.xml', '.pro', '.txt', '.md', '.json', '.sh', '.properties', '.toml'}
SKIP = {'build', '.gradle', '.idea', 'schemas'}


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--name', required=True, help='app name shown to users, e.g. "Habit Tracker"')
    ap.add_argument('--slug', required=True, help='folder name under apps/, lowercase-with-dashes')
    ap.add_argument('--pkg', required=True, help='last package segment: com.sushant.<pkg> (lowercase letters/digits)')
    ap.add_argument('--style', choices=['warm', 'expressive'], default='warm')
    ap.add_argument('--archetype', choices=['standard', 'tile-only', 'widget-only'], default='standard')
    ap.add_argument('--distribution', choices=['personal', 'play'], default='personal')
    ap.add_argument('--force', action='store_true', help='overwrite an existing apps/<slug>')
    a = ap.parse_args()
    if not re.fullmatch(r'[a-z][a-z0-9-]*', a.slug):
        sys.exit('slug: lowercase letters, digits and dashes')
    if not re.fullmatch(r'[a-z][a-z0-9]*', a.pkg):
        sys.exit('pkg: lowercase letters and digits only')
    dest = REPO / 'apps' / a.slug
    if dest.exists():
        if not a.force:
            sys.exit(f'{dest} exists (use --force to overwrite)')
        shutil.rmtree(dest)
    shutil.copytree(TEMPLATE, dest, ignore=shutil.ignore_patterns(*SKIP, 'APP_MAP.md', 'screenshots'))

    for sub in ('main', 'test', 'androidTest'):
        old = dest / 'app' / 'src' / sub / 'java' / 'com' / 'sushant' / 'starter'
        if old.exists():
            old.rename(old.parent / a.pkg)

    style = 'AppStyle.EXPRESSIVE' if a.style == 'expressive' else 'AppStyle.WARM_LEDGER'
    style_word = 'Material 3 Expressive' if a.style == 'expressive' else 'Warm ledger'
    for f in dest.rglob('*'):
        if not f.is_file() or f.suffix not in TEXT:
            continue
        t = f.read_text(encoding='utf-8')
        n = t.replace('com.sushant.starter', f'com.sushant.{a.pkg}').replace('com/sushant/starter', f'com/sushant/{a.pkg}')
        if f.name == 'settings.gradle.kts':
            n = n.replace('rootProject.name = "Starter"', f'rootProject.name = "{a.name}"')
        if f.name == 'strings.xml' and f.parent.name == 'values':
            n = re.sub(r'(<string name="app_name"[^>]*>)Starter(</string>)', lambda m: m.group(1) + a.name + m.group(2), n)
        if f.name == 'Theme.kt':
            n = re.sub(r'val APP_STYLE = AppStyle\.\w+', f'val APP_STYLE = {style}', n)
        if f.name == 'NOTES.md':
            n = (n.replace('Distribution: personal', f'Distribution: {a.distribution}')
                  .replace('AppArchetype: standard', f'AppArchetype: {a.archetype}')
                  .replace('Style: Warm ledger', f'Style: {style_word}'))
        if n != t:
            f.write_text(n, encoding='utf-8')
    (dest / 'e2e.sh').chmod(0o755)
    (dest / 'gradlew').chmod(0o755)
    subprocess.run([sys.executable, str(REPO / '.github' / 'scripts' / 'app_map.py'), str(dest)], check=False)
    print(f'created {dest.relative_to(REPO)}  (package com.sushant.{a.pkg}, style {style_word}, {a.archetype}, {a.distribution})')
    print('next: build on branch build/%s/<slug-of-change>; results arrive on branch builds/%s' % (a.slug, a.slug))


if __name__ == '__main__':
    main()
