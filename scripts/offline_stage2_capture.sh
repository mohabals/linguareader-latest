#!/usr/bin/env bash
# Offline Stage 2 proof.
#
# The worker does not start immediately: on the emulator it took about eight
# minutes from enqueue to the first refill line. So each phase waits on the
# device's own report timestamp rather than on a fixed sleep, and the window is
# wide enough to see a late start. A run that appears in the off phase is a
# constraint failure, not a pass.
#
# Phase A: charging + Wi-Fi   -> a report must appear (worker runs).
# Phase B: unplugged, Wi-Fi off -> no new report inside the same window.
# Phase C: charging + Wi-Fi   -> a report again, with a different deck head.
set -u
PKG=com.aistudio.storyreader.fklpwq
REPORT=cache/offline_stage2_last_run.json
WINDOW=72   # 72 x 10s = 12 minutes
mkdir -p shots
log() { echo "[stage2] $*" >> shots/notes.log; }

report() { adb shell run-as "$PKG" cat "$REPORT" 2>/dev/null | tr -d '\r'; }
stamp()  { report | grep -o '"at":[0-9]*' | head -1; }
head_of(){ report | grep -o '"deckHead":"[^"]*"' | head -1; }

enqueue() {
  adb shell am force-stop "$PKG"
  sleep 2
  adb shell am start -n "$PKG/com.example.MainActivity" --ez offline_prefetch_qa true >/dev/null 2>&1
}

# Waits for the report timestamp to move. 0 = moved, 1 = did not.
wait_new() {
  local before="$1" i now
  for i in $(seq 1 $WINDOW); do
    now=$(stamp)
    if [ -n "$now" ] && [ "$now" != "$before" ]; then return 0; fi
    sleep 10
  done
  return 1
}

constraints_on() {
  adb shell dumpsys battery set ac 1 >/dev/null 2>&1
  adb shell svc wifi enable >/dev/null 2>&1
  sleep 5
}

constraints_off() {
  adb shell dumpsys battery unplug >/dev/null 2>&1
  adb shell svc wifi disable >/dev/null 2>&1
  sleep 5
}

log "=== phase A: charging + wifi"
constraints_on
log "battery: $(adb shell dumpsys battery | grep -i 'AC powered' | tr -d '\r')"
before=$(stamp)
enqueue
if wait_new "$before"; then
  log "A: worker ran, report $(report)"
  headA=$(head_of)
else
  log "A: NO NEW REPORT in the window (worker did not run)"
  headA=""
fi

log "=== phase B: unplugged, wifi off"
constraints_off
log "battery: $(adb shell dumpsys battery | grep -i 'AC powered' | tr -d '\r')"
log "job state: $(adb shell dumpsys jobscheduler 2>/dev/null | grep -i -B2 -A6 'offline_prefetch' | tr -d '\r' | tr '\n' ' ' | cut -c1-400)"
before=$(stamp)
enqueue
if wait_new "$before"; then
  log "B: CONSTRAINT FAILURE, the worker ran while unplugged and offline: $(report)"
else
  log "B: no new report in the window, the constraints held"
fi

log "=== phase C: charging + wifi again"
constraints_on
before=$(stamp)
enqueue
if wait_new "$before"; then
  log "C: worker ran, report $(report)"
  headC=$(head_of)
  log "C: deck head A=$headA C=$headC same=$([ "$headA" = "$headC" ] && echo yes || echo no)"
else
  log "C: NO NEW REPORT in the window"
fi

log "cache files: $(adb shell run-as "$PKG" ls -l files 2>/dev/null | wc -l)"
log "cache bytes: $(adb shell run-as "$PKG" du -sk files 2>/dev/null | tr -d '\r')"
adb logcat -d -s OfflinePrefetch | tail -60 >> shots/notes.log 2>&1
log "stage2 capture done"
