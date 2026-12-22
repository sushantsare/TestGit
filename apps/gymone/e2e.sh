#!/bin/bash
# Real-device-style checks + automated audit evidence T3–T14 (T15 build job, T19 emulator-run.sh) for this app.
# Usage: e2e.sh [api-tag]   (no tag = main audit run). Never calls ./gradlew (emulator jobs have no Gradle).
TAG=${1:-main}
OUT=/tmp/out; mkdir -p $OUT/screens $OUT/audit
APP_DIR=$(pwd)
NAME=$(basename "$APP_DIR")
PKG=$(grep -m1 'applicationId' app/build.gradle.kts | sed 's/.*"\(.*\)".*/\1/')
ACT=$PKG/.MainActivity
DBG=$(ls app/build/outputs/apk/debug/*.apk 2>/dev/null | head -1)
REL=$OUT/$NAME.apk
LOG=$OUT/e2e-results-$TAG.txt
A=$OUT/audit
echo "== $NAME e2e on Android $(adb shell getprop ro.build.version.release) ($TAG) ==" > $LOG
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1
crashes() { adb logcat -d | grep -A3 "FATAL EXCEPTION" | grep -c "Process: $PKG"; }
anrs() { adb logcat -d | grep "ANR in $PKG" | grep -vc "leakcanary"; }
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
start_debug --ei seed 6

# T3 crash crawl
adb shell monkey -p $PKG -s 42 --throttle 80 --pct-syskeys 0 -v 5000 > $A/T3-monkey.txt 2>&1
echo "T3 crashes=$(crashes) anrs=$(anrs)" | tee -a $LOG > $A/T3.txt
if [ "$(anrs)" != "0" ]; then # say where it froze
  adb root >/dev/null 2>&1; sleep 3
  adb shell 'for f in /data/anr/anr_*; do echo "== $f"; head -c 60000 $f; done' > $A/T3-anr-traces.txt 2>&1
  adb logcat -d -b events | grep -E "wm_|input_focus|am_anr" | tail -120 > $A/T3-anr-events.txt
fi
# T4 StrictMode / T5 leaks (debug build logs them)
# only this app's violations: blocks whose stack mentions the app's own package
adb logcat -d -s StrictMode:D | grep -A30 "policy violation" > $A/T4-strictmode-all.txt
V=$(awk -v p="$PKG" '/policy violation/{if(b&&hit)n++; b=1; hit=0} index($0,"at " p){hit=1} END{if(b&&hit)n++; print n+0}' $A/T4-strictmode-all.txt)
echo "T4 app_violations=$V" >> $LOG
adb logcat -d -s LeakCanary:D | grep -oE "[0-9]+ APPLICATION LEAKS" > $A/T5-leaks.txt
L=$(awk '{s+=$1} END{print s+0}' $A/T5-leaks.txt); echo "T5 app_leaks=$L" >> $LOG
# T6 startup (release APK = what ships)
adb uninstall $PKG >/dev/null 2>&1; adb install -r "$REL" >/dev/null 2>&1
for i in $(seq 1 10); do adb shell am force-stop $PKG; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-cold.txt
echo "T6 cold_median_ms=$(sort -n $A/T6-cold.txt | sed -n '5p')" >> $LOG
for i in $(seq 1 5); do adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-warm.txt
# back to debug for the rest
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t "$DBG" >/dev/null 2>&1
# T13 large data + T7 jank on the longest list
start_debug --ei seed 150 --es route exercises; sleep 6
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in $(seq 1 12); do adb shell input swipe 540 1700 540 500 120; done
adb shell dumpsys gfxinfo $PKG > $A/T7-gfxinfo.txt
echo "T7 $(grep -m1 'Janky frames' $A/T7-gfxinfo.txt)" >> $LOG
echo "T13 crashes_after_3_years=$(crashes) anrs=$(anrs)" >> $LOG
# T8 memory after repeated navigation
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 > $A/T8-meminfo.txt
for r in today plan exercises progress settings about calendar exercise/squat today progress; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $A/T8-meminfo.txt
# T9 process death: background, kill, relaunch from Recents
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT > /dev/null; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_after_process_death.png
echo "T9 crashes=$(crashes)" >> $LOG
# T10 offline (the app has no network: launch and walk must not hang)
adb shell svc wifi disable; adb shell svc data disable
for r in today plan exercises progress; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell svc wifi enable; adb shell svc data enable
echo "T10 crashes=$(crashes)" >> $LOG
# T11 battery modes
adb shell dumpsys deviceidle force-idle >/dev/null; adb shell am set-inactive $PKG true; sleep 3
adb shell dumpsys deviceidle unforce >/dev/null; adb shell am set-inactive $PKG false
adb shell am start -n $ACT >/dev/null; sleep 2
echo "T11 crashes=$(crashes)" >> $LOG
# T12 upgrade: needs the previous release APK (none for version 1) → N/A here; apps add it from their builds/<app> history
echo "T12 upgrade=N/A (first version)" >> $LOG
# T14 config stress
for i in 1 2 3 4 5; do adb shell settings put system user_rotation 1; sleep 1; adb shell settings put system user_rotation 0; sleep 1; done
adb shell cmd uimode night yes; sleep 2; adb shell cmd uimode night no; sleep 2
adb shell wm size 1280x800; adb shell wm density 240; sleep 3; adb exec-out screencap -p > $OUT/screens/T14_resized.png
adb shell wm size reset; adb shell wm density reset; sleep 2
echo "T14 crashes=$(crashes) anrs=$(anrs)" >> $LOG

# ---------- GymOne: the morning reminder really arrives with the app closed (release-like: outside instrumentation)
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t -g "$DBG" >/dev/null 2>&1
adb root >/dev/null 2>&1; sleep 2
start_debug --ei seed 2 --ei remindIn 2
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell dumpsys alarm | grep -A6 "$PKG" | head -20 > $A/reminder-alarm.txt
sleep 130
adb shell dumpsys notification --noredact | grep -A25 "pkg=$PKG" | head -60 > $A/reminder-notification.txt
if [ "$(adb shell date +%u | tr -d '\r')" = "7" ]; then echo "reminder=N/A (Sunday, rest day)" >> $LOG
elif grep -q "Today: " $A/reminder-notification.txt; then echo "reminder=PASSED" >> $LOG; else echo "reminder=FAILED" >> $LOG; fi
adb shell cmd statusbar expand-notifications; sleep 2; adb exec-out screencap -p > $OUT/screens/reminder.png; adb shell cmd statusbar collapse
# held back swipe: both pages stay full size and blend
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; sleep 2
adb shell am start -n $ACT --es route settings >/dev/null; sleep 2
adb shell input swipe 2 1200 700 1200 2000 & sleep 1.4; adb exec-out screencap -p > $OUT/screens/back_swipe_held.png; wait

FAILS=$(grep -cE "=FAILED|crashes=[1-9]|anrs=[1-9]|app_leaks=[1-9]" $LOG)
[ "$FAILS" = "0" ] && echo PASSED > $OUT/E2E || echo FAILED > $OUT/E2E
adb logcat -d -t 3000 > $OUT/logcat-e2e.txt || true
cat $LOG
