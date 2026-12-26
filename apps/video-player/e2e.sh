#!/bin/bash
# Real-device-style checks + automated audit evidence T3–T14 (T15 build job, T19 emulator-run.sh) for this app.
# Usage: e2e.sh [api-tag]   (no tag = main audit run). Never calls ./gradlew (emulator jobs have no Gradle).
TAG=${1:-main}
OUT=/tmp/out; mkdir -p $OUT/screens $OUT/audit
APP_DIR=$(pwd)
NAME=$(basename "$APP_DIR")
PKG=$(grep -m1 'applicationId' app/build.gradle.kts | sed 's/.*"\(.*\)".*/\1/')
ACT=$PKG/.MainActivity
# one APK per phone type since 1.3.0: the emulator is x86_64, phones get arm64-v8a
DBG=$(ls app/build/outputs/apk/debug/*x86_64*.apk app/build/outputs/apk/debug/*.apk 2>/dev/null | grep -m1 x86_64 || ls app/build/outputs/apk/debug/*.apk | head -1)
REL=$(ls $OUT/apks/*x86_64*.apk 2>/dev/null | head -1)
[ -n "$REL" ] && cp "$REL" "$OUT/$NAME.apk" # T19 (shared script) installs this copy; the emulator job never uploads it
REL=$OUT/$NAME.apk
LOG=$OUT/e2e-results-$TAG.txt
A=$OUT/audit
echo "== $NAME e2e on Android $(adb shell getprop ro.build.version.release) ($TAG) ==" > $LOG
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1
crashes() { adb logcat -d | grep -A3 "FATAL EXCEPTION" | grep -c "Process: $PKG"; }
anrs() { adb logcat -d | grep "ANR in $PKG" | grep -vc "leakcanary"; }
tap_text() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; local b=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep -m1 "text=\"$1\"" | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | tr '\n' ' '); set -- $b; [ -n "$4" ] && adb shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep 2; }
start_debug() { adb shell am start -W -n $ACT --ez skipSetup true "$@" > /tmp/start.txt 2>&1; sleep 3; }

# ---------- smoke on every API level: the release APK, what he installs
adb uninstall $PKG >/dev/null 2>&1
adb install -r "$REL" >> $LOG 2>&1 && echo "install_release=PASSED" >> $LOG || echo "install_release=FAILED" >> $LOG
adb logcat -c; adb shell am start -W -n $ACT > /dev/null 2>&1; sleep 4
[ "$(crashes)" = "0" ] && echo "launch=PASSED" >> $LOG || echo "launch=FAILED" >> $LOG
adb exec-out screencap -p > $OUT/screens/e2e_${TAG}_launch.png
[ "$TAG" != "main" ] && { adb logcat -d -t 3000 > $OUT/logcat-e2e-$TAG.txt; exit 0; }

# ---------- AUDIT (main run): debug build for StrictMode / LeakCanary / test hooks
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t "$DBG" >> $LOG 2>&1
adb logcat -G 16M >/dev/null 2>&1; adb logcat -c
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow
# a real test video so the monkey can reach the player
adb shell mkdir -p "/sdcard/Movies/E2E"
[ -f app/src/androidTest/assets/"Lecture 1 - Intro.mp4" ] && adb push app/src/androidTest/assets/"Lecture 1 - Intro.mp4" /sdcard/Movies/E2E/clip.mp4 >/dev/null
start_debug --ei seed 40

# T3 crash crawl
adb shell monkey -p $PKG -s 42 --throttle 80 --pct-syskeys 0 -v 5000 > $A/T3-monkey.txt 2>&1
echo "T3 crashes=$(crashes) anrs=$(anrs)" | tee -a $LOG > $A/T3.txt
# T4 StrictMode / T5 leaks (debug build logs them)
# only this app's violations: blocks whose stack mentions the app's own package
adb logcat -d -s StrictMode:D | grep -A30 "policy violation" > $A/T4-strictmode-all.txt
V=$(awk -v p="$PKG" '/policy violation/{if(b&&hit)n++; b=1; hit=0} index($0,"at " p){hit=1} END{if(b&&hit)n++; print n+0}' $A/T4-strictmode-all.txt)
echo "T4 app_violations=$V" >> $LOG
adb logcat -d -s LeakCanary:D | grep -oE "[0-9]+ APPLICATION LEAKS" > $A/T5-leaks.txt
L=$(awk '{s+=$1} END{print s+0}' $A/T5-leaks.txt); echo "T5 app_leaks=$L" >> $LOG
# T6 startup (release APK = what ships)
adb uninstall $PKG >/dev/null 2>&1; adb install -r "$REL" >/dev/null 2>&1
adb logcat -c
for i in $(seq 1 10); do adb shell am force-stop $PKG; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-cold.txt
adb logcat -d -s VidOneStart:I ActivityTaskManager:I | grep -E "VidOneStart|Displayed com.sushant" > $A/T6-trace.txt
echo "T6 cold_median_ms=$(sort -n $A/T6-cold.txt | sed -n '5p')" >> $LOG
for i in $(seq 1 5); do adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-warm.txt
# T7r scrolling in the release APK (what ships) on 150 real files; the emulator draws in software, so Android's own
# Settings app is measured the same way as the yardstick
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow
adb shell 'mkdir -p /sdcard/Movies/Rows; for i in $(seq 100 249); do cp /sdcard/Movies/E2E/clip.mp4 /sdcard/Movies/Rows/Clip$i.mp4; done'
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null; sleep 4
adb shell am force-stop $PKG; adb shell am start -W -n $ACT >/dev/null; sleep 4; tap_text "Skip setup"; sleep 2; tap_text "All videos"; sleep 5
scroll_stats() { adb shell dumpsys gfxinfo $1 reset >/dev/null; for i in $(seq 1 8); do adb shell input swipe 540 1700 540 500 120; sleep 0.4; done; for i in $(seq 1 8); do adb shell input swipe 540 700 540 1900 120; sleep 0.4; done; adb shell dumpsys gfxinfo $1 | grep -E "Total frames|Janky frames:|50th percentile|90th percentile" | tr -s ' \n' ' '; }
adb exec-out screencap -p > $OUT/screens/T7r_list.png
echo "T7r release: $(scroll_stats $PKG)" >> $LOG
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 4; echo "T7r yardstick (Android Settings): $(scroll_stats com.android.settings)" >> $LOG
adb shell am force-stop com.android.settings; adb shell rm -r /sdcard/Movies/Rows
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null; sleep 2
# back to debug for the rest
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t "$DBG" >/dev/null 2>&1
# T13 large data + T7 jank on the longest list
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow
start_debug --ei seed 5000 --es route home; sleep 6
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in $(seq 1 12); do adb shell input swipe 540 1700 540 500 120; done
adb shell dumpsys gfxinfo $PKG > $A/T7-gfxinfo.txt
echo "T7 $(grep -m1 'Janky frames' $A/T7-gfxinfo.txt)" >> $LOG
echo "T13 crashes_after_5000=$(crashes) anrs=$(anrs)" >> $LOG
# T8 memory after repeated navigation
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 > $A/T8-meminfo.txt
for r in home network settings about home search settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $A/T8-meminfo.txt
# T9 process death: background, kill, relaunch from Recents
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT > /dev/null; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_after_process_death.png
echo "T9 crashes=$(crashes)" >> $LOG
# T10 offline: Library, Network (links / SMB) and Settings must not hang without a connection
adb shell svc wifi disable; adb shell svc data disable
adb shell am start -n $PKG/.PlayerActivity -a android.intent.action.VIEW -d "https://example.invalid/live.m3u8" >/dev/null; sleep 4
adb exec-out screencap -p > $OUT/screens/T10_offline_stream.png
adb shell input keyevent KEYCODE_BACK
for r in home network smb settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell svc wifi enable; adb shell svc data enable
echo "T10 crashes=$(crashes)" >> $LOG
# T11 battery modes
adb shell dumpsys deviceidle force-idle >/dev/null; adb shell am set-inactive $PKG true; sleep 3
adb shell dumpsys deviceidle unforce >/dev/null; adb shell am set-inactive $PKG false
adb shell am start -n $ACT >/dev/null; sleep 2
echo "T11 crashes=$(crashes)" >> $LOG
# T12 upgrade: needs the previous release APK (none for version 1) → N/A here; apps add it from their builds/<app> history
echo "T12 upgrade=N/A (first version)" >> $LOG
# player: play the pushed clip, rotate while playing, PiP, back
adb shell am start -n $PKG/.PlayerActivity -a android.intent.action.VIEW -d "file:///sdcard/Movies/E2E/clip.mp4" -t video/mp4 >/dev/null; sleep 4
adb exec-out screencap -p > $OUT/screens/player_intent.png
adb shell settings put system user_rotation 1; sleep 2; adb exec-out screencap -p > $OUT/screens/player_landscape.png
adb shell settings put system user_rotation 0; sleep 1
adb shell input keyevent KEYCODE_HOME; sleep 2; adb exec-out screencap -p > $OUT/screens/player_home_pip.png
echo "PLAYER crashes=$(crashes) anrs=$(anrs)" >> $LOG

# BACK: real gesture navigation (back swipes run Android's predictive-back animation, unlike KEYCODE_BACK).
# Items 3/4/9/12: no freeze, no "leaving the app" shrink from inside pages, player double-back, sound stops.
adb shell am force-stop $PKG; sleep 1 # no PiP window left over from the player check above
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; sleep 3
W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f1); H=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f2)
back_swipe() { adb shell input swipe 2 $((H/2)) $((W/2)) $((H/2)) 450; sleep 1.5; }
top_pkg() { adb shell dumpsys activity activities | grep -m1 "topResumedActivity\|mResumedActivity" | grep -o "$PKG/[A-Za-z.]*" | head -1; }
playing() { adb shell dumpsys media_session | grep -m1 -o "state=PlaybackState {state=[A-Z_]*" | grep -c PLAYING; }
BACK_FAILS=0
for r in home network settings about; do
  start_debug --es route $r; sleep 2
  [ "$r" = home ] && tap_text "E2E"
  adb exec-out screencap -p > $OUT/screens/BACK_${r}_page.png
  back_swipe; adb exec-out screencap -p > $OUT/screens/BACK_${r}_after_swipe.png
  [ -z "$(top_pkg)" ] && { echo "BACK from a page under $r left the app=FAILED" >> $LOG; BACK_FAILS=1; }
done
# record a held back swipe from Settings and from a folder: frames are checked for a fade (no zoom)
for r in settings folder; do
  if [ "$r" = folder ]; then start_debug --es route home; tap_text "E2E"; else start_debug --es route settings; sleep 2; fi
  adb shell screenrecord --time-limit 5 /sdcard/back_$r.mp4 & REC=$!; sleep 1
  adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 1800; sleep 3; wait $REC 2>/dev/null
  adb pull /sdcard/back_$r.mp4 $OUT/screens/back_$r.mp4 >/dev/null 2>&1
done
# the player: first back swipe shows the pill and stays, the second leaves; sound must stop (background play off)
start_debug --es route home; tap_text "E2E"; tap_text "clip"; sleep 3
adb shell input keyevent KEYCODE_BACK; sleep 0.5
case "$(top_pkg)" in *PlayerActivity*) ;; *) echo "BACK player first press left=FAILED" >> $LOG; BACK_FAILS=1;; esac
adb shell input keyevent KEYCODE_BACK; sleep 3 # second press inside the 2-second window (no screenshot in between: it is slow)
adb exec-out screencap -p > $OUT/screens/BACK_player_left.png
case "$(top_pkg)" in *PlayerActivity*) echo "BACK player second swipe stayed=FAILED" >> $LOG; BACK_FAILS=1;; esac
[ "$(playing)" != "0" ] && { echo "BACK sound still playing after leaving=FAILED" >> $LOG; BACK_FAILS=1; }
# HOME while playing with background play off: the PiP window shows; locking the screen must pause it
tap_text "clip"; sleep 3; adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell input keyevent KEYCODE_SLEEP; sleep 3
[ "$(playing)" != "0" ] && { echo "BACK sound playing with screen off=FAILED" >> $LOG; BACK_FAILS=1; }
adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard >/dev/null 2>&1; sleep 1
adb shell dumpsys activity exit-info $PKG | grep -c "reason=6 (ANR)" > $OUT/audit/exit-anrs.txt
# a freeze is recorded by the app on its next start (Diagnostics): start it once and keep the main-thread stack
start_debug --es route home; sleep 4; adb logcat -d -s VidOneFreeze:E > $OUT/audit/freeze-traces.txt
echo "BACK fails=$BACK_FAILS crashes=$(crashes) anrs=$(anrs)" >> $LOG
adb shell cmd overlay disable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; sleep 2
# T14 config stress
for i in 1 2 3 4 5; do adb shell settings put system user_rotation 1; sleep 1; adb shell settings put system user_rotation 0; sleep 1; done
adb shell cmd uimode night yes; sleep 2; adb shell cmd uimode night no; sleep 2
adb shell wm size 1280x800; adb shell wm density 240; sleep 3; adb exec-out screencap -p > $OUT/screens/T14_resized.png
adb shell wm size reset; adb shell wm density reset; sleep 2
echo "T14 crashes=$(crashes) anrs=$(anrs)" >> $LOG

# keep any freeze stacks Android wrote (emulator images allow root): the main thread shows what blocked
adb root >/dev/null 2>&1; sleep 3; mkdir -p $OUT/audit/anr; adb pull /data/anr/. $OUT/audit/anr/ >/dev/null 2>&1 || true
for f in $OUT/audit/anr/*; do [ -f "$f" ] && grep -l "$PKG" "$f" >/dev/null 2>&1 || rm -f "$f"; done

FAILS=$(grep -cE "=FAILED|crashes=[1-9]|anrs=[1-9]|app_leaks=[1-9]" $LOG)
[ "$FAILS" = "0" ] && echo PASSED > $OUT/E2E || echo FAILED > $OUT/E2E
adb logcat -d -t 3000 > $OUT/logcat-e2e.txt || true
cat $LOG
