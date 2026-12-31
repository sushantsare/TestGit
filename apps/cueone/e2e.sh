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
start_debug --ei seed 2000; sleep 3
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in $(seq 1 12); do adb shell input swipe 540 1700 540 500 120; done
adb shell dumpsys gfxinfo $PKG > $A/T7-gfxinfo.txt
echo "T7 $(grep -m1 'Janky frames' $A/T7-gfxinfo.txt)" >> $LOG
echo "T13 crashes_2000_scripts=$(crashes) anrs=$(anrs)" >> $LOG
# T8 memory after repeated navigation
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 > $A/T8-meminfo.txt
for r in home camera/1 settings script home camera/1 edit/1 about; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
adb shell dumpsys meminfo $PKG | grep -E "TOTAL PSS|TOTAL:" | head -2 >> $A/T8-meminfo.txt
# T9 process death: background, kill, relaunch from Recents
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am kill $PKG; sleep 1
adb shell am start -W -n $ACT > /dev/null; sleep 3
adb exec-out screencap -p > $OUT/screens/T9_after_process_death.png
echo "T9 crashes=$(crashes)" >> $LOG
# T10 offline (the app has no network features: launch and walk must not hang)
adb shell svc wifi disable; adb shell svc data disable
for r in home camera/1 settings; do adb shell am start -n $ACT --es route $r >/dev/null; sleep 1; done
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
for p in CAMERA RECORD_AUDIO; do adb shell pm grant $PKG android.permission.$p >/dev/null 2>&1; done
adb shell cmd notification allow_dnd $PKG >/dev/null 2>&1
cue() { adb logcat -d -s CueOne:I; }
check() { if [ "$2" = "1" ]; then echo "$1=PASSED" >> $LOG; else echo "$1=FAILED" >> $LOG; adb exec-out screencap -p > $OUT/screens/FAILED_$1.png; fi; }
has_log() { cue | grep -c "$1" | awk '{print ($1>0)?1:0}'; }
fresh() { adb shell am force-stop $PKG; adb logcat -c; start_debug "$@"; }
route() { adb shell am start -n $ACT --es route $1 >/dev/null; sleep ${2:-2}; }
ui() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml; }
tap_id() { local b; b=$(ui | tr '>' '\n' | grep "resource-id=\"$1\"" | head -1 | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p'); [ -z "$b" ] && { echo "tap $1: not on screen" >> $LOG; return 1; }; set -- $b; adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }
zen() { adb shell settings get global zen_mode | tr -d '\r'; }
wait_log() { for i in $(seq 1 ${2:-20}); do [ "$(has_log "$1")" = "1" ] && return 0; sleep 1; done; return 1; }
# taps need a still screen and the level meter never rests, so Record is pressed with a volume key set in the app or by position
W=$(adb shell wm size | tail -1 | sed 's/.*: //;s/x.*//'); H=$(adb shell wm size | tail -1 | sed 's/.*x//' | tr -d '\r')
press_record() { adb exec-out screencap -p > /tmp/rec.png; python3 - <<'P' > /tmp/rec.xy
import struct,zlib
d=open('/tmp/rec.png','rb').read(); i=8; z=b''
while i<len(d):
    n,t=struct.unpack('>I4s',d[i:i+8])
    if t==b'IHDR': w,h,bd,ct=struct.unpack('>IIBB',d[i+8:i+18])
    if t==b'IDAT': z+=d[i+8:i+8+n]
    i+=12+n
c={2:3,6:4}[ct]; r=zlib.decompress(z); s=w*c; p=bytearray(s); xs=[];ys=[]; k=0
for y in range(h):
    f=r[k]; l=bytearray(r[k+1:k+1+s]); k+=s+1
    if f==1:
        for x in range(c,s): l[x]=(l[x]+l[x-c])&255
    elif f==2:
        for x in range(s): l[x]=(l[x]+p[x])&255
    elif f==3:
        for x in range(s): l[x]=(l[x]+(((l[x-c] if x>=c else 0)+p[x])>>1))&255
    elif f==4:
        for x in range(s):
            a=l[x-c] if x>=c else 0; b=p[x]; q=p[x-c] if x>=c else 0; e=a+b-q
            pa,pb,pc=abs(e-a),abs(e-b),abs(e-q); l[x]=(l[x]+(a if pa<=pb and pa<=pc else b if pb<=pc else q))&255
    p=l
    if y%4==0:
        for x in range(0,w,4):
            R,G,B=l[x*c:x*c+3]
            if abs(R-229)<14 and abs(G-57)<16 and abs(B-53)<18: xs.append(x);ys.append(y)
xs.sort();ys.sort()
print((f"{xs[len(xs)//2]} {ys[len(ys)//2]}") if len(xs)>20 else "")
P
XY=$(cat /tmp/rec.xy); [ -z "$XY" ] && { echo "record button not found" >> $LOG; return 1; }; adb shell input tap $XY; }
videos() { adb shell content query --uri content://media/external/video/media --projection _display_name 2>/dev/null | grep -c "CueOne "; }

# record like he does: Do Not Disturb at once, back to normal at stop
fresh --ei seed 3; route camera/1 6
N=$(videos); Z=$(zen); press_record; sleep 1
check dnd_on_at_press "$([ "$(zen)" != "0" ] && [ "$Z" = "0" ] && echo 1 || echo 0)"
wait_log 'recording started'; check recording_starts "$(has_log 'recording started')"
sleep 4; adb exec-out screencap -p > $OUT/screens/REC_running.png; press_record; wait_log 'saved error=0'; sleep 1
check stop_saves "$([ "$(videos)" = "$((N+1))" ] && echo 1 || echo 0)"
check dnd_back_after_stop "$([ "$(zen)" = "0" ] && echo 1 || echo 0)"

# Home, power button and a call while recording: the video is kept, Do Not Disturb goes back
for how in home power call; do
  fresh --ei seed 3; route camera/1 6; N=$(videos); press_record; wait_log 'recording started'; sleep 4
  case $how in
    home) adb shell input keyevent KEYCODE_HOME;;
    power) adb shell input keyevent KEYCODE_SLEEP;;
    call) adb emu gsm call 5551234 >/dev/null; sleep 4; adb exec-out screencap -p > $OUT/screens/REC_call.png; adb emu gsm accept 5551234 >/dev/null; sleep 3; adb emu gsm cancel 5551234 >/dev/null; sleep 1; adb shell input keyevent KEYCODE_HOME;;
  esac
  wait_log 'saved ' 15; sleep 2
  check ${how}_keeps_video "$([ "$(videos)" = "$((N+1))" ] && echo 1 || echo 0)"
  check ${how}_dnd_back "$([ "$(zen)" = "0" ] && echo 1 || echo 0)"
  adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 1
done

# killed while recording: the next start puts Do Not Disturb back
fresh --ei seed 3; route camera/1 6; press_record; wait_log 'recording started'; sleep 3
adb shell am force-stop $PKG; sleep 1; echo "zen after kill=$(zen)" >> $LOG
adb shell am start -W -n $ACT >/dev/null; sleep 4
check killed_dnd_back "$([ "$(zen)" = "0" ] && echo 1 || echo 0)"

# turning the phone does not turn the camera screen (he does it with the button)
fresh --ei seed 3; route camera/1 5; adb shell settings put system accelerometer_rotation 1; adb emu sensor set acceleration 9.8:0:0 >/dev/null; sleep 4
adb exec-out screencap -p > $OUT/screens/TURNED.png
check stays_vertical "$(adb shell dumpsys window displays | grep -m1 -oE 'mCurrentRotation=ROTATION_[0-9]+|rotation=[0-9]' | grep -cE '_0$|=0$')"
adb emu sensor set acceleration 0:9.8:0 >/dev/null; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 0; sleep 2

# back swipe held halfway: a plain fade, on every page
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 1; done
fresh --ei seed 3
for r in edit/1 camera/1 settings script colours keys theme about diagnostics; do
  route $r 3; n=${r%%/*}
  adb shell input swipe 2 $((H/2)) $((W*2/3)) $((H/2)) 4000 & sleep 2.8
  adb exec-out screencap -p > $OUT/screens/BACK_${n}_mid_swipe.png; wait; sleep 1
done
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0; done

# three-button navigation: nothing under the bar
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.threebutton >/dev/null 2>&1; sleep 4
fresh --ei seed 12
for r in home camera/1 edit/1 settings script; do route $r 4; adb exec-out screencap -p > $OUT/screens/NAV3_${r%%/*}.png; done
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural >/dev/null 2>&1; sleep 3
check dnd_still_normal "$([ "$(zen)" = "0" ] && echo 1 || echo 0)"
echo "real_use crashes=$(crashes) anrs=$(anrs)" >> $LOG

# ---------- last, because locking the notification shade for the monkey cannot be undone reliably
adb logcat -c
start_debug --ei seed 40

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
