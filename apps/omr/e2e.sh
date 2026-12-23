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
# T6 startup (release APK = what ships)
adb uninstall $PKG >/dev/null 2>&1; adb install -r "$REL" >/dev/null 2>&1
for i in $(seq 1 10); do adb shell am force-stop $PKG; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-cold.txt
echo "T6 cold_median_ms=$(sort -n $A/T6-cold.txt | sed -n '5p')" >> $LOG
for i in $(seq 1 5); do adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -W -n $ACT | grep TotalTime | awk '{print $2}'; done > $A/T6-warm.txt
# back to debug for the rest
adb uninstall $PKG >/dev/null 2>&1; adb install -r -t "$DBG" >/dev/null 2>&1
# T13 large data + T7 jank on the longest list
start_debug --ei testSeconds 9000 --ei questions 300; sleep 3
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in $(seq 1 12); do adb shell input swipe 540 1700 540 500 120; done
adb shell dumpsys gfxinfo $PKG > $A/T7-gfxinfo.txt
echo "T7 $(grep -m1 'Janky frames' $A/T7-gfxinfo.txt)" >> $LOG
echo "T13 crashes_300_questions=$(crashes) anrs=$(anrs)" >> $LOG
# T8 memory after repeated navigation
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 > $A/T8-meminfo.txt
for r in home sheet settings about home sheet settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $A/T8-meminfo.txt
# T9 process death: background, kill, relaunch from Recents
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT > /dev/null; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_after_process_death.png
echo "T9 crashes=$(crashes)" >> $LOG
# T10 offline (the app has no network features: launch and walk must not hang)
adb shell svc wifi disable; adb shell svc data disable
for r in home sheet settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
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

# ---------- how he really uses it: rules that only show outside the app
adb shell cmd uimode night no; adb shell settings put system accelerometer_rotation 0
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
omr() { adb logcat -d -s OMR:I; }
check() { if [ "$2" = "1" ]; then echo "$1=PASSED" >> $LOG; else echo "$1=FAILED" >> $LOG; adb exec-out screencap -p > $OUT/screens/FAILED_$1.png; fi; }
has_log() { omr | grep -c "$1" | awk '{print ($1>0)?1:0}'; }
fresh() { adb shell am force-stop $PKG; adb logcat -c; start_debug "$@"; }
ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }
tap_id() { local b; b=$(ui | tr '>' '\n' | grep "resource-id=\"$1\"" | head -1 | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'); [ -z "$b" ] && { echo "tap $1: not on screen" >> $LOG; return 1; }; set -- $b; adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }

# leaving the app pauses and shows the notification
fresh --ei testSeconds 3000
tap_id key_1; tap_id key_3
adb shell input keyevent KEYCODE_HOME; sleep 2
check leave_pauses "$(has_log 'paused: left the app')"
check paused_notification "$(adb shell dumpsys notification --noredact | grep -c 'Paused, ' | awk '{print ($1>0)?1:0}')"
adb exec-out screencap -p > $OUT/screens/NOTIF_status_bar.png
adb shell cmd statusbar send-disable-flag none >/dev/null 2>&1
adb shell cmd statusbar expand-notifications; sleep 2
ui | grep -q 'text="Paused, ' || { adb shell input swipe 300 5 300 1500 300; sleep 2; }
adb exec-out screencap -p > $OUT/screens/NOTIF_paused.png
B=$(ui | tr '>' '\n' | grep 'text="Paused, ' | head -1 | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
if [ -n "$B" ]; then set -- $B; adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 3; else adb shell cmd statusbar collapse; fi
check notification_opens_sheet "$(ui | grep -c 'resource-id="paused_clock"')"
tap_id resume; sleep 1
check resume_keeps_answers "$(ui | grep -c 'resource-id="row_3"')"

# the app is killed in the background: the paused test is still there
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT >/dev/null; sleep 3
check killed_paused_test_kept "$(ui | grep -cE 'resource-id="paused_(card|clock)"')"

# power button: the clock keeps running, no pause
fresh --ei testSeconds 3000
adb shell input keyevent KEYCODE_SLEEP; sleep 5
check screen_off_keeps_running "$(( $(has_log 'screen off, clock keeps running') && ! $(has_log 'paused:') ))"
adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 5
check still_running_after_unlock "$(( $(ui | grep -c 'resource-id="clock"') && ! $(has_log 'paused:') ))"

# time runs out with the screen off: submitted by itself
fresh --ei testSeconds 12
adb shell input keyevent KEYCODE_SLEEP; sleep 16
check auto_submit_screen_off "$(has_log 'submitted timeUp=true')"
check time_up_notification "$(adb shell dumpsys notification --noredact | grep -c "Time up. Sheet" | awk '{print ($1>0)?1:0}')"
adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 4
check shows_finished_after_time_up "$(ui | grep -c 'resource-id="share_pdf"')"
# and in front of him
fresh --ei testSeconds 8; sleep 8
check auto_submit_in_front "$(( $(has_log 'submitted timeUp=true') && $(ui | grep -c 'resource-id="share_pdf"') ))"
adb exec-out screencap -p > $OUT/screens/TIME_UP.png
tap_id share_pdf; sleep 4
check share_menu_opens "$(adb shell dumpsys activity activities | grep -cE 'ResumedActivity.*(Chooser|Resolver)' | awk '{print ($1>0)?1:0}')"
adb exec-out screencap -p > $OUT/screens/SHARE_menu.png; adb shell input keyevent KEYCODE_BACK; sleep 1

# a phone call pauses
fresh --ei testSeconds 3000
adb emu gsm call 5551234 >/dev/null; sleep 4; adb emu gsm accept 5551234 >/dev/null; sleep 5
if [ "$(adb shell dumpsys audio | grep -cE 'mode.*(IN_CALL|IN_COMMUNICATION)')" = "0" ]; then echo "call_pauses=N/A (this emulator has no real call audio)" >> $LOG; else check call_pauses "$(has_log 'paused:')"; fi
adb emu gsm cancel 5551234 >/dev/null; sleep 2

# back swipe held halfway: a plain fade, on every page under Home
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 1; done
fresh --ei seed 3
H=$(adb shell wm size | tail -1 | sed 's/.*x//' | tr -d '\r'); W=$(adb shell wm size | tail -1 | sed 's/.*: //;s/x.*//')
for r in settings about diagnostics; do
  adb shell am start -n $ACT --es route $r >/dev/null; sleep 2
  adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 4000 & sleep 2.8
  adb exec-out screencap -p > $OUT/screens/BACK_${r}_mid_swipe.png; wait; sleep 1
done
adb shell am start -n $ACT --es route home >/dev/null; sleep 2; tap_id past_0
adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 4000 & sleep 2.8
adb exec-out screencap -p > $OUT/screens/BACK_finished_mid_swipe.png; wait; sleep 1

for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0; done
# a message can be swiped away
adb shell am start -n $ACT --es route diagnostics >/dev/null; sleep 2; tap_id diag_clear
B=$(ui | tr '>' '\n' | grep 'text="Crash log cleared' | head -1 | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\2 \4/p')
tap_id diag_clear; set -- $B
if [ -n "$B" ]; then Y=$((($1+$2)/2)); adb shell input swipe $((W/5)) $Y $((W*19/20)) $Y 250; sleep 0.6; adb exec-out screencap -p > $OUT/screens/SNACKBAR_after_swipe.png
  check snackbar_swiped "$(ui | grep -c 'text="Crash log cleared' | awk '{print ($1==0)?1:0}')"; else check snackbar_swiped 0; fi

# three-button navigation: nothing under the bar
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton >/dev/null 2>&1; sleep 4
fresh --ei testSeconds 3000; adb exec-out screencap -p > $OUT/screens/NAV3_rows.png
tap_id view; adb exec-out screencap -p > $OUT/screens/NAV3_one.png
adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; adb exec-out screencap -p > $OUT/screens/NAV3_home.png
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; sleep 3
echo "real_use crashes=$(crashes) anrs=$(anrs)" >> $LOG

# ---------- last, because locking the notification shade for the monkey cannot be undone reliably
adb logcat -c
start_debug --ei seed 40 --ei testSeconds 3000

# T3 crash crawl
# keep the monkey inside the app: a pulled-down shade takes focus and gives a false "no focused window" ANR
adb shell cmd statusbar disable-for-setup true >/dev/null 2>&1
adb shell monkey -p $PKG -s 42 --throttle 80 --pct-syskeys 0 -v 5000 > $A/T3-monkey.txt 2>&1
adb shell cmd statusbar disable-for-setup false >/dev/null 2>&1
adb logcat -d | grep -A25 "ANR in $PKG" > $A/T3-anr.txt
echo "T3 crashes=$(crashes) anrs=$(anrs)" | tee -a $LOG > $A/T3.txt
# T4 StrictMode / T5 leaks (debug build logs them)
# only this app's violations: blocks whose stack mentions the app's own package
adb logcat -d -s StrictMode:D | grep -A30 "policy violation" > $A/T4-strictmode-all.txt
V=$(awk -v p="$PKG" '/policy violation/{if(b&&hit)n++; b=1; hit=0} index($0,"at " p){hit=1} END{if(b&&hit)n++; print n+0}' $A/T4-strictmode-all.txt)
echo "T4 app_violations=$V" >> $LOG
adb logcat -d -s LeakCanary:D | grep -oE "[0-9]+ APPLICATION LEAKS" > $A/T5-leaks.txt
adb logcat -d -s LeakCanary:D | grep -A70 "APPLICATION LEAKS" > $A/T5-leak-traces.txt
L=$(awk '{s+=$1} END{print s+0}' $A/T5-leaks.txt); echo "T5 app_leaks=$L" >> $LOG

FAILS=$(grep -cE "=FAILED|crashes=[1-9]|anrs=[1-9]|app_leaks=[1-9]" $LOG)
[ "$FAILS" = "0" ] && echo PASSED > $OUT/E2E || echo FAILED > $OUT/E2E
adb logcat -d -t 3000 > $OUT/logcat-e2e.txt || true
cat $LOG
