#!/usr/bin/env bash
# Deterministic APK check before delivery (T15 / REL3 / REL4 / permission table).
#
#   bash verify_apk.sh <apk> [allowed_permissions.txt] [expected_cert_sha256]
#
#   allowed_permissions.txt : one permission per line (the app's permission table);
#                             any permission in the APK that is not listed fails.
#   expected_cert_sha256    : SHA-256 of the signing certificate from the previous delivery
#                             (hex, colons optional); a mismatch fails (updates would not install).
# Tools are taken from $ANDROID_HOME/build-tools/<newest>/ or PATH. A missing tool is reported
# as SKIPPED (run the same checks in CI instead), never as PASS.
set -uo pipefail
APK="${1:?usage: verify_apk.sh <apk> [allowed_permissions.txt] [expected_cert_sha256]}"
ALLOWED="${2:-}"
EXPECT_SHA="$(echo "${3:-}" | tr -d ':' | tr '[:upper:]' '[:lower:]')"
FAIL=0

find_tool() {
  local t="$1" d
  if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/build-tools" ]; then
    d="$(ls -1 "$ANDROID_HOME/build-tools" | sort -V | tail -1)"
    [ -x "$ANDROID_HOME/build-tools/$d/$t" ] && { echo "$ANDROID_HOME/build-tools/$d/$t"; return; }
  fi
  command -v "$t" || true
}
AAPT="$(find_tool aapt2)"; [ -z "$AAPT" ] && AAPT="$(find_tool aapt)"
APKSIGNER="$(find_tool apksigner)"
ZIPALIGN="$(find_tool zipalign)"

[ -f "$APK" ] || { echo "FAIL  no APK at $APK"; exit 1; }
echo "APK   $APK  ($(du -h "$APK" | cut -f1))"

if [ -n "$AAPT" ]; then
  echo "--- badging"
  "$AAPT" dump badging "$APK" 2>/dev/null | grep -E "^(package|sdkVersion|targetSdkVersion|application-label:|application-debuggable)" || true
  if "$AAPT" dump badging "$APK" 2>/dev/null | grep -q "application-debuggable"; then
    echo "FAIL  APK is debuggable (SEC-CODE1)"; FAIL=1
  fi
  PERMS="$("$AAPT" dump permissions "$APK" 2>/dev/null | sed -n "s/.*name='\([^']*\)'.*/\1/p" | sort -u)"
  echo "--- permissions"; echo "${PERMS:-<none>}"
  if [ -n "$ALLOWED" ]; then
    EXTRA="$(comm -23 <(echo "$PERMS" | sed '/^$/d') <(grep -v '^\s*#' "$ALLOWED" | sed 's/\s//g;/^$/d' | sort -u))"
    if [ -n "$EXTRA" ]; then echo "FAIL  permissions not in the permission table:"; echo "$EXTRA"; FAIL=1
    else echo "PASS  every permission is in the table"; fi
  fi
else
  echo "SKIPPED badging/permissions (no aapt/aapt2)"
fi

if [ -n "$APKSIGNER" ]; then
  echo "--- signature"
  SIG="$("$APKSIGNER" verify --print-certs -v "$APK" 2>&1)"
  echo "$SIG" | grep -E "Verifies|Verified using v[0-9]|SHA-256 digest" | head -8
  if ! echo "$SIG" | grep -q "^Verifies"; then echo "FAIL  signature does not verify"; FAIL=1; fi
  if ! echo "$SIG" | grep -qE "Verified using v(2|3|3\.1|4) scheme.*: true"; then echo "FAIL  no v2+ signature (REL3)"; FAIL=1; fi
  if [ -n "$EXPECT_SHA" ]; then
    GOT="$(echo "$SIG" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1 | tr -d ':' | tr '[:upper:]' '[:lower:]')"
    if [ "$GOT" = "$EXPECT_SHA" ]; then echo "PASS  same signing key as the previous delivery"
    else echo "FAIL  signing cert changed ($GOT); updates would not install over the old app"; FAIL=1; fi
  fi
else
  echo "SKIPPED signature check (no apksigner)"
fi

echo "--- native libraries"
SO="$(unzip -l "$APK" 2>/dev/null | grep -E '\.so$' || true)"
if [ -z "$SO" ]; then
  echo "none (16 KB alignment N/A)"
else
  echo "$SO" | awk '{print $4}' | sed 's#/[^/]*$##' | sort | uniq -c
  if [ -n "$ZIPALIGN" ]; then
    if "$ZIPALIGN" -c -P 16 -v 4 "$APK" >/dev/null 2>&1; then echo "PASS  16 KB page alignment (REL4)"
    else echo "FAIL  not 16 KB aligned (REL4)"; FAIL=1; fi
  else
    echo "SKIPPED 16 KB alignment (no zipalign)"
  fi
fi

[ "$FAIL" -eq 0 ] && echo "verify_apk: PASS" || echo "verify_apk: FAIL"
exit "$FAIL"
