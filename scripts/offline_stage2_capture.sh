#!/usr/bin/env bash
# Offline Stage 2 proof.
#
# 1. Constraints satisfied (charging + Wi-Fi): the worker must run and leave a
#    run report with the policy's numbers.
# 2. Constraints violated (unplugged, Wi-Fi off): the worker must NOT run, and
#    the report must not move.
# 3. A second run with the constraints back on must come back with a different
#    deck head, which is the "never the same order twice" rule.
#
# Nothing here fails the job; every step logs what it saw.
set -u
PKG=com.aistudio.storyreader.fklpwq
REPORT=cache/offline_stage2_last_run.json
mkdir -p shots
log() { echo "[stage2] $*" >> shots/notes.log; }

read_report() {
  adb shell run-as "$PKG" cat "$REPORT" 2>/dev/null | tr -d '\r'
}

enqueue() {
  adb shell am force-stop "$PKG"
  sleep 2
  adb shell am start -n "$PKG/com.example.MainActivity" --ez offline_prefetch_qa true >/dev/null 2>&1
}

wait_for_report() {
  local want="$1" before="$2" i cur
  # Long enough to see a late run: on this emulator WorkManager took about
  # three minutes to fire, and a short wait turns that into a false pass.
  for i in $(seq 1 32); do
    cur=$(read_report)
    if [ -n "$cur" ] && [ "$cur" != "$before" ]; then echo "$cur"; return 0; fi
    sleep 15
  done
  echo "$cur"
  return 1
}

# ---------------------------------------------------------------- constraints on
adb shell dumpsys battery set ac 1 >/dev/null 2>&1
adb shell svc wifi enable >/dev/null 2>&1
sleep 5
log "device: $(adb shell dumpsys battery | grep -i 'AC powered' | tr -d '\r')"
before=$(read_report)
enqueue
sleep 5
log "work state: $(adb shell dumpsys jobscheduler 2>/dev/null | grep -i -c offline)"
if run1=$(wait_for_report 1 "$before"); then
  log "RUN 1 (charging + wifi) report: $run1"
else
  log "RUN 1 (charging + wifi) NO NEW REPORT: $run1"
fi

# ---------------------------------------------------------------- constraints off
# The constraint state the job scheduler reports, so a late run cannot be read
# as "the constraints held".
log "job constraints before the off pass: $(adb shell dumpsys jobscheduler 2>/dev/null | grep -i -A3 'offline_prefetch' | head -12 | tr -d '\r' | tr '\n' ' ')"
adb shell dumpsys battery unplug >/dev/null 2>&1
adb shell svc wifi disable >/dev/null 2>&1
sleep 5
before2=$(read_report)
enqueue
if run2=$(wait_for_report 1 "$before2"); then
  log "RUN 2 (unplugged, wifi off) REPORT CHANGED, constraints not enforced: $run2"
else
  log "RUN 2 (unplugged, wifi off) no new report, as expected: $before2"
fi

# ---------------------------------------------------------------- constraints back on
adb shell dumpsys battery set ac 1 >/dev/null 2>&1
adb shell svc wifi enable >/dev/null 2>&1
sleep 5
before3=$(read_report)
enqueue
if run3=$(wait_for_report 1 "$before3"); then
  log "RUN 3 (charging + wifi) report: $run3"
else
  log "RUN 3 (charging + wifi) NO NEW REPORT: $run3"
fi

# The cache itself, so the cap and the stock can be seen from the device.
log "cache files: $(adb shell run-as "$PKG" ls -l files 2>/dev/null | wc -l)"
log "cache bytes: $(adb shell run-as "$PKG" du -sk files 2>/dev/null | tr -d '\r')"
adb logcat -d -s OfflinePrefetch | tail -40 >> shots/notes.log 2>&1
log "stage2 capture done"
