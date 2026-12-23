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
start_debug --ei seed 40

# T3 crash crawl
# keep the monkey inside the app: a pulled-down notification shade takes window focus and the
# relaunch that follows reports a false "no focused window" ANR against the app
adb shell cmd statusbar disable-for-setup true >/dev/null 2>&1
adb shell monkey -p $PKG -s 42 --throttle 80 --pct-syskeys 0 -v 5000 > $A/T3-monkey.txt 2>&1
adb shell cmd statusbar disable-for-setup false >/dev/null 2>&1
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
for i in $(seq 1 10); do adb shell am force-stop $PKG; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-cold.txt
echo "T6 cold_median_ms=$(sort -n $A/T6-cold.txt | sed -n '5p')" >> $LOG
for i in $(seq 1 5); do adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-warm.txt
# back to debug for the rest
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t "$DBG" >/dev/null 2>&1
# T13 large data + T7 jank on the longest list
start_debug --ei seed 5000 --es route home; sleep 25
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in $(seq 1 12); do adb shell input swipe 540 1700 540 500 120; done
adb shell dumpsys gfxinfo $PKG > $A/T7-gfxinfo.txt
echo "T7 $(grep -m1 'Janky frames' $A/T7-gfxinfo.txt)" >> $LOG
echo "T13 crashes_after_5000=$(crashes) anrs=$(anrs)" >> $LOG
# T8 memory after repeated navigation
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 > $A/T8-meminfo.txt
for r in home quiz revise explore settings sources stats about home quiz revise explore; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $A/T8-meminfo.txt
# T9 process death: background, kill, relaunch from Recents
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT > /dev/null; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_after_process_death.png
echo "T9 crashes=$(crashes)" >> $LOG
# T10 offline: walk every tab and pull to refresh with no network: no hang, Home shows the failure banner
adb shell svc wifi disable; adb shell svc data disable
for r in home quiz revise explore sources settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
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

dump() { adb exec-out uiautomator dump /dev/tty 2>/dev/null; }
tap_tag() {
  local b; b=$(dump | grep -oE "resource-id=\"$1\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" | grep -oE "\[[0-9]+,[0-9]+\]" | tr -d '[]' | tr ',\n' '  ')
  set -- $b; [ -n "$4" ] && adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
tap_first_row() {
  # first row fully below the top bar (rows half-hidden under it don't take the tap)
  local line; line=$(dump | grep -oE 'resource-id="row_[0-9]+"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE "\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]" | tr -d '[' | tr ']' ' ' | tr ',' ' ' | awk '$2 > 450 {print; exit}')
  set -- $line; [ -n "$4" ] && adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
to_top() { for i in 1 2 3 4 5; do adb shell input swipe 540 600 540 1900 120; done; sleep 2; }
# T9b process death on the reader: reopening returns to the same note
start_debug --es route home; sleep 2
to_top
tap_first_row; sleep 2
adb exec-out screencap -p > $OUT/screens/T9_reader_before.png
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT >/dev/null 2>&1; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_reader_after_process_death.png
dump | grep -q 'reader_hero' && echo "T9 reader_restored=PASSED" >> $LOG || echo "T9 reader_restored=FAILED" >> $LOG

# T10b offline fetch: every source fails cleanly, no crash, failure banner on Home
adb shell svc wifi disable; adb shell svc data disable; sleep 2
adb logcat -c
start_debug --ei fetchDays 1 --es route home; sleep 20
to_top
adb exec-out screencap -p > $OUT/screens/T10_offline_fetch.png
adb logcat -d -s NewsOne:I | grep -c "failed" > $A/T10-offline-failures.txt
echo "T10 offline_fetch_failures=$(cat $A/T10-offline-failures.txt) crashes=$(crashes)" >> $LOG
dump | grep -q 'resource-id="banner"' && echo "T10 failure_banner=PASSED" >> $LOG || echo "T10 failure_banner=FAILED" >> $LOG
adb shell svc wifi enable; adb shell svc data enable; sleep 5

# REAL FETCH from the live sites (the app's core job): each reader logs ok/failed with its item count
adb shell pm clear $PKG >/dev/null 2>&1
adb logcat -c
start_debug --ei fetchDays 3 --es route home; sleep 150
adb logcat -d -s NewsOne:I > $A/REAL-fetch-log.txt
for src in pib rbi affairscloud adda247 drishti; do
  line=$(grep "fetch $src " $A/REAL-fetch-log.txt | tail -1)
  echo "FETCH $src: ${line:-no result}" >> $LOG
done
start_debug --es route home; sleep 3
adb exec-out screencap -p > $OUT/screens/REAL_home_after_fetch.png
start_debug --es route sources; sleep 3
adb exec-out screencap -p > $OUT/screens/REAL_sources_status.png
start_debug --es route quiz; sleep 3
adb exec-out screencap -p > $OUT/screens/REAL_quiz_tab.png
start_debug --es route explore; sleep 3
adb exec-out screencap -p > $OUT/screens/REAL_explore.png
start_debug --es route home; sleep 2
# open the first real note
tap_first_row; sleep 3
adb exec-out screencap -p > $OUT/screens/REAL_reader.png
echo "REAL crashes=$(crashes)" >> $LOG

# held back swipe (predictive back): mid-swipe frame must show both pages full size, no zoom
start_debug --ei seed 7 --es route settings; sleep 2
W=$(adb shell wm size | grep -oE "[0-9]+x[0-9]+" | tail -1 | cut -dx -f1); H=$(adb shell wm size | grep -oE "[0-9]+x[0-9]+" | tail -1 | cut -dx -f2)
( adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 2000 & ); sleep 1.2
adb exec-out screencap -p > $OUT/screens/BACK_midswipe_settings.png; sleep 2
start_debug --es route stats; sleep 2
( adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 2000 & ); sleep 1.2
adb exec-out screencap -p > $OUT/screens/BACK_midswipe_stats.png; sleep 2

# notifications blocked while the summary is on → Settings shows a "Turn on" state (BP4 / PERM)
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
start_debug --es route settings
tap_tag reminder; sleep 2
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1; sleep 1
start_debug --es route settings
adb exec-out screencap -p > $OUT/screens/e2e_reminder_blocked.png
dump | grep -q 'Notifications are off' && echo "notif_blocked_state=PASSED" >> $LOG || echo "notif_blocked_state=FAILED" >> $LOG

FAILS=$(grep -cE "=FAILED|crashes=[1-9]|anrs=[1-9]|app_leaks=[1-9]" $LOG)
[ "$FAILS" = "0" ] && echo PASSED > $OUT/E2E || echo FAILED > $OUT/E2E
adb logcat -d -t 3000 > $OUT/logcat-e2e.txt || true
cat $LOG
