#!/usr/bin/env bash
# Signs PageOne APKs with the key-rotation lineage: the old (public) debug key hands over to the
# permanent release key, so a new APK installs over one signed with the old key, and from then on
# only the release key can update the app (the old key has no "installed data" capability).
# Needs: APKSIGNER (path to apksigner), PAGEONE_KEYSTORE_FILE, PAGEONE_KEYSTORE_PASSWORD,
#        PAGEONE_KEY_ALIAS, PAGEONE_KEY_PASSWORD. The release key never lives in git.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
old="$here/../debug.keystore"
lineage="$here/lineage.bin"
: "${APKSIGNER:=apksigner}"
[ -n "${PAGEONE_KEYSTORE_FILE:-}" ] || { echo "resign: no release key, leaving APKs as they are"; exit 0; }
# Newer apksigner defaults rotation to Android 13+; ask for it from Android 12 (minSdk) where supported.
rot=()
"$APKSIGNER" sign --help 2>&1 | grep -q -- --rotation-min-sdk-version && rot=(--rotation-min-sdk-version 31)
for apk in "$@"; do
  tmp="$apk.signing"
  cp "$apk" "$tmp"
  "$APKSIGNER" sign --min-sdk-version 31 \
    --ks "$old" --ks-pass pass:android --ks-key-alias androiddebugkey --key-pass pass:android \
    --next-signer --ks "$PAGEONE_KEYSTORE_FILE" --ks-pass env:PAGEONE_KEYSTORE_PASSWORD \
      --ks-key-alias "$PAGEONE_KEY_ALIAS" --key-pass env:PAGEONE_KEY_PASSWORD \
    --lineage "$lineage" "${rot[@]}" --out "$apk" "$tmp"
  rm -f "$tmp" "$apk.idsig"
  "$APKSIGNER" verify --min-sdk-version 31 "$apk" >/dev/null
  echo "resign: $(basename "$apk") signed with the release key (lineage)"
done
