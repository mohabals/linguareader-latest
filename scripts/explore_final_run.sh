#!/usr/bin/env bash
# Drives the two capture passes on the emulator: the redesign build first, then
# the main build, each from a clean install. Kept in a script because the
# emulator action runs its `script:` block one line at a time in a fresh shell
# each time, and the two checkouts live in after/ and before/, so this script
# is the only place that can keep state between steps.
set -uo pipefail
PKG=com.aistudio.storyreader.fklpwq
log() { echo "$*" >> shots/notes.log; }

AFTER=${APK_AFTER:-}
BEFORE=${APK_BEFORE:-}
log "after=$AFTER"
log "before=$BEFORE"
ls -l "$AFTER" "$BEFORE" >> shots/notes.log 2>&1

if [ ! -f "$AFTER" ] || [ ! -f "$BEFORE" ]; then
  log "MISSING APK - stopping before the capture"
  exit 1
fi

log "=== after capture ==="
if adb install -r -g "$AFTER" >> shots/notes.log 2>&1; then
  PREFIX=after bash after/scripts/explore_final_capture.sh
else
  log "INSTALL FAILED for the after build"
fi
adb shell pm clear "$PKG" >/dev/null 2>&1
adb uninstall "$PKG" >> shots/notes.log 2>&1

# The before side (main) is unchanged and already captured in
# qa-shots-explore-final-7791eb2; this run only needs the fixed after build.
if [ "${CAPTURE_BEFORE:-0}" != "1" ]; then
  log "skipping the before capture on this run"
  log "run done"
  exit 0
fi

log "=== before capture ==="
if adb install -r -g "$BEFORE" >> shots/notes.log 2>&1; then
  PREFIX=before bash after/scripts/explore_final_capture.sh
else
  log "INSTALL FAILED for the before build"
fi
adb shell pm clear "$PKG" >/dev/null 2>&1
log "run done"
