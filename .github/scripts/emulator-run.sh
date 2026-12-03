#!/bin/bash
# Runs inside one emulator job. Working directory: the app folder (apps/<app>).
# Usage: emulator-run.sh <ui|audit|e2e> <api>
#   ui    - installs the prebuilt debug + test APKs and runs the instrumented tests (walkthrough)
#   audit - runs the app's e2e.sh main run (audit evidence T3-T15) on its own emulator
#   e2e   - runs e2e.sh <api> (smoke / real-world checks on that Android version)
#   tablet- the walkthrough on pixel_tablet; results kept apart (UI_TESTS_TABLET, screens-tablet/)
# The audit role also runs T19: the minified release APK under monkey (catches missing R8 keep rules).
ROLE=$1
API=$2
OUT=/tmp/out
mkdir -p $OUT/screens $OUT/audit
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure anr_show_background 0 || true

run_ui() {
  local APKS=app/build/outputs/apk LOG=$OUT/ui-tests.log
  local APP TEST BT PKG INSTR
  APP=$(ls $APKS/debug/*x86_64*.apk 2>/dev/null | head -1)
  [ -z "$APP" ] && APP=$(ls $APKS/debug/*universal*.apk $APKS/debug/app-debug.apk 2>/dev/null | head -1)
  [ -z "$APP" ] && APP=$(ls $APKS/debug/*.apk 2>/dev/null | head -1)
  TEST=$(ls $APKS/androidTest/debug/*.apk 2>/dev/null | head -1)
  if [ -z "$APP" ] || [ -z "$TEST" ]; then
    echo "Debug or test APK missing: the debug build failed (see debug-build.log)" > $LOG
    echo FAILED > $OUT/UI_TESTS
    return
  fi
  BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
  PKG=$("$BT/aapt" dump badging "$APP" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
  {
    echo "App APK:  $APP ($PKG)"
    echo "Test APK: $TEST"
    adb install -r -t "$APP"
    adb install -r -t "$TEST"
  } > $LOG 2>&1
  INSTR=$(adb shell pm list instrumentation | tr -d '\r' | grep "(target=$PKG)" | head -1 | sed 's/^instrumentation:\([^ ]*\) .*/\1/')
  echo "Instrumentation: $INSTR" >> $LOG
  adb logcat -G 16M 2>/dev/null; adb logcat -c
  adb shell am instrument -w -r "$INSTR" >> $LOG 2>&1
  if grep -q "OK (" $LOG && ! grep -qE "FAILURES!!!|Process crashed|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|shortMsg=" $LOG; then
    echo PASSED > $OUT/UI_TESTS
  else
    echo FAILED > $OUT/UI_TESTS
  fi
  # one-line summary at the end, e.g. "OK (12 tests)" or "Tests run: 12,  Failures: 1"
  grep -E "^OK \(|^Tests run:" $LOG | tail -1 > $OUT/UI_TESTS_SUMMARY || true
  adb logcat -d | grep -E "Walk|TestRunner|AndroidJUnitRunner|BahiNav" > $OUT/walk-log.txt 2>&1 || true
  adb pull /sdcard/Pictures/GymShots/. $OUT/screens/ || true
  adb pull /sdcard/Pictures/AppShots/. $OUT/screens/ || true
  adb shell rm -rf /sdcard/Pictures/AppShots >/dev/null 2>&1 || true
  adb logcat -d -t 3000 > $OUT/logcat.txt || true
  if [ ! -f e2e.sh ]; then adb logcat -d -s GrabbitE2E:I > $OUT/e2e-results.txt || true; fi
}

keep_ui_tablet() {
  mv $OUT/UI_TESTS $OUT/UI_TESTS_TABLET 2>/dev/null
  mv $OUT/UI_TESTS_SUMMARY $OUT/UI_TESTS_SUMMARY_TABLET 2>/dev/null
  mv $OUT/ui-tests.log $OUT/ui-tests-tablet.log 2>/dev/null
  mv $OUT/walk-log.txt $OUT/walk-log-tablet.txt 2>/dev/null
  mv $OUT/logcat.txt $OUT/logcat-tablet.txt 2>/dev/null
  mkdir -p $OUT/screens-tablet && mv $OUT/screens/* $OUT/screens-tablet/ 2>/dev/null
}

release_smoke() {   # T19
  local REL PKG BT
  REL=$(ls $OUT/*.apk 2>/dev/null | head -1)
  [ -z "$REL" ] && { echo "T19 release_apk=MISSING" > $OUT/audit/T19.txt; return; }
  BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
  PKG=$("$BT/aapt" dump badging "$REL" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")
  adb uninstall $PKG >/dev/null 2>&1; adb install -r "$REL" >/dev/null 2>&1; adb logcat -c
  adb shell monkey -p $PKG -s 19 --throttle 80 --pct-syskeys 0 -v 2000 > $OUT/audit/T19-monkey.txt 2>&1
  local C A
  C=$(adb logcat -d | grep -A3 "FATAL EXCEPTION" | grep -c "Process: $PKG")
  A=$(adb logcat -d | grep -c "ANR in $PKG")
  echo "T19 release_crashes=$C anrs=$A" > $OUT/audit/T19.txt
  adb logcat -d | grep -B2 -A30 "FATAL EXCEPTION" | head -120 >> $OUT/audit/T19.txt
}

keep_ui_by_api() {
  # A second/third walkthrough on another Android version keeps its results apart from the primary one.
  [ -z "$UI_PRIMARY" ] || [ "$API" = "$UI_PRIMARY" ] && return
  mv $OUT/UI_TESTS $OUT/UI_TESTS_$API 2>/dev/null
  mv $OUT/UI_TESTS_SUMMARY $OUT/UI_TESTS_SUMMARY_$API 2>/dev/null
  mv $OUT/ui-tests.log $OUT/ui-tests-$API.log 2>/dev/null
  mv $OUT/walk-log.txt $OUT/walk-log-$API.txt 2>/dev/null
  mv $OUT/logcat.txt $OUT/logcat-$API.txt 2>/dev/null
  mkdir -p $OUT/screens-api$API && mv $OUT/screens/* $OUT/screens-api$API/ 2>/dev/null
}

case $ROLE in
  ui)    run_ui; keep_ui_by_api ;;
  audit) bash e2e.sh || true; adb logcat -d -t 3000 > $OUT/logcat-audit.txt || true; release_smoke ;;
  tablet) run_ui; keep_ui_tablet ;;
  e2e)   bash e2e.sh "$API" || true ;;
  *)     echo "unknown role: $ROLE"; exit 1 ;;
esac
exit 0
