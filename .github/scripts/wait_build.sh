#!/usr/bin/env bash
# Wait for the GitHub Actions result of the commit currently checked out, then unpack it.
#
#   bash wait_build.sh <app> [repo_dir] [result_dir] [timeout_min]
#   e.g. bash .github/scripts/wait_build.sh saveo            (defaults: /home/claude/testgit /home/claude/result 25)
#   legacy single-branch layout: pass the app as "apk-builds"
#
# Results of app X are published to branch builds/X (one branch per app, so parallel chats never collide).
# Polls every 20 s: shallow-fetches the branch and, when FETCH_HEAD:SOURCE_SHA equals the repo's HEAD, prints
# STATUS / CHECKS / UNIT_TESTS / UI_TESTS / E2E / JOBS and extracts the branch into result_dir.
# Exit: 0 = result for this commit unpacked · 2 = TIMEOUT (never trust files; push an empty commit to re-trigger)
set -euo pipefail
APP="${1:?usage: wait_build.sh <app> [repo_dir] [result_dir] [timeout_min]}"
REPO="${2:-/home/claude/testgit}"
OUT="${3:-/home/claude/result}"
TIMEOUT_MIN="${4:-25}"
BRANCH="builds/$APP"; [ "$APP" = "apk-builds" ] && BRANCH="apk-builds"

cd "$REPO" || { echo "no repo at $REPO"; exit 1; }
WANT="$(git rev-parse HEAD)"
DEADLINE=$(( $(date +%s) + TIMEOUT_MIN * 60 ))
echo "waiting for $BRANCH to carry SOURCE_SHA=$WANT (timeout ${TIMEOUT_MIN} min)"
while [ "$(date +%s)" -lt "$DEADLINE" ]; do
  if git fetch --quiet --depth 1 origin "$BRANCH" 2>/dev/null; then
    GOT="$(git show FETCH_HEAD:SOURCE_SHA 2>/dev/null | tr -d '[:space:]' || true)"
    if [ "$GOT" = "$WANT" ]; then
      rm -rf "$OUT"; mkdir -p "$OUT"
      git archive FETCH_HEAD | tar -x -C "$OUT"
      for f in STATUS CHECKS UNIT_TESTS ROBORAZZI UI_TESTS UI_TESTS_TABLET E2E JOBS; do
        [ -f "$OUT/$f" ] && printf '%-16s %s\n' "$f" "$(tr '\n' ' ' < "$OUT/$f")"
      done
      echo "result unpacked to $OUT"
      exit 0
    fi
  fi
  sleep 20
done
echo "TIMEOUT after ${TIMEOUT_MIN} min: no result for $WANT on $BRANCH"
exit 2
