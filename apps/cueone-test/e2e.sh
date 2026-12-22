#!/bin/bash
# Overlay, mic sharing with the camera, turning, finger scroll and the offline engine on a real Android image.
TAG=${1:-main}; OUT=/tmp/out; mkdir -p $OUT/screens $OUT/audit; PKG=com.sushant.cueone.test; LOG=$OUT/e2e-results-$TAG.txt
ADB=$(command -v adb); adb() { timeout 40 "$ADB" "$@"; }   # a hung emulator must not hold the whole build
shot() { adb exec-out screencap -p > $OUT/screens/${TAG}_$1.png; }
size() { adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+'; }
echo "== Android $TAG ==" > $LOG
adb install -r -g $OUT/cueone-test.apk >> $LOG 2>&1
sudo apt-get install -y -qq espeak-ng sox >/dev/null 2>&1
espeak-ng -v hi -s 120 -w /tmp/a.wav "फोन में मैसेज आता है। स्टोरेज फुल। आप पाँच सौ फोटो डिलीट करते हो।" && sox /tmp/a.wav -r 16000 -c 1 -b 16 /tmp/s.wav pad 12 3
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; shot 0_setup
adb push /tmp/s.wav /sdcard/Android/data/$PKG/files/s.wav >> $LOG 2>&1
# camera dialogs first: uiautomator switches accessibility services off while it runs
adb shell pm grant com.android.camera2 android.permission.CAMERA; for p in RECORD_AUDIO ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant com.android.camera2 android.permission.$p; done
adb shell am start -a android.media.action.VIDEO_CAMERA >/dev/null; sleep 6
for t in NEXT "Next" "OK" "While using the app"; do
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  B=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -m1 "text=\"$t\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | tr '\n' ' ')
  [ -n "$B" ] && set -- $B && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)) && sleep 2
done
adb shell input keyevent HOME; sleep 1
adb shell settings put secure enabled_accessibility_services $PKG/$PKG.LayerService; adb shell settings put secure accessibility_enabled 1; sleep 4
adb logcat -c
adb shell am start -n $PKG/.MainActivity --es wav s.wav >/dev/null; sleep 3; shot 1_layer
adb shell am start -a android.media.action.VIDEO_CAMERA >/dev/null; sleep 4
shot 2_camera; adb shell input keyevent KEYCODE_CAMERA; sleep 4
adb shell dumpsys audio | grep -q 'source client=CAMCORDER' || adb shell input keyevent KEYCODE_CAMERA
sleep 11; shot 3_recording
adb shell dumpsys audio | grep -iE "silenced|src:|CAMCORDER|VOICE_RECOG" | tail -20 > $OUT/audit/audio-$TAG.txt
S=$(size); W=${S%x*}; H=${S#*x}
adb shell input swipe $((W/2)) $((H*42/100)) $((W/2)) $((H*20/100)) 600; sleep 1; shot 4_scrolled
adb shell input tap $((W/2)) $((H*30/100)); sleep 1; shot 5_controls
adb shell input keyevent KEYCODE_CAMERA; sleep 2
adb shell am start -n $PKG/.MainActivity --ei hold 90 >/dev/null; sleep 2; shot 6_turned_right
adb shell am start -n $PKG/.MainActivity --ei hold 270 >/dev/null; sleep 2; shot 7_turned_left
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 3; shot 8_screen_landscape
adb logcat -d -s CueTest:I | sed 's/^.*CueTest *: //' >> $LOG
echo "crashes=$(adb logcat -d | grep -A3 'FATAL EXCEPTION' | grep -c "Process: $PKG")" >> $LOG
adb logcat -d | grep -B2 -A30 'FATAL EXCEPTION' | grep AndroidRuntime | head -20 >> $LOG
