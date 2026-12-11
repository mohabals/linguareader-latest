#!/usr/bin/env bash
# Kill-mid-write test.
#
# Starts the refill worker so it begins writing a cache file, kills the app
# process mid-write, then checks every cache file on the device. The rule is
# that the reader must only ever see a complete article: a truncated file at the
# real path is a failure, a leftover .tmp is acceptable (it is not indexed and
# the next save overwrites it).
set -u
PKG=com.aistudio.storyreader.fklpwq
mkdir -p shots
log() { echo "[kill] $*" >> shots/notes.log; }

adb shell dumpsys battery set ac 1 >/dev/null 2>&1
adb shell svc wifi enable >/dev/null 2>&1
sleep 5

adb shell am force-stop "$PKG"
adb logcat -c 2>/dev/null || true
adb shell am start -n "$PKG/com.example.MainActivity" --ez offline_prefetch_qa true >/dev/null 2>&1

# Wait for the first cached article, then kill while the next one is writing.
hit=0
for i in $(seq 1 40); do
  if adb logcat -d -s OfflinePrefetch 2>/dev/null | grep -q "cached '"; then hit=1; break; fi
  sleep 5
done
log "first cache write seen: $hit"
sleep 6
adb shell am force-stop "$PKG"
log "process killed mid-write"

# What is on disk now.
adb shell run-as "$PKG" ls -l files 2>/dev/null | tr -d '\r' > /tmp/files.txt
log "files after kill: $(wc -l < /tmp/files.txt)"
log "tmp files left: $(grep -c '\.tmp' /tmp/files.txt || true)"

# Every cache file must be complete JSON with an elements array.
valid=0; invalid=0; names=""
while read -r name; do
  case "$name" in *.tmp|"") continue ;; esac
  body=$(adb shell run-as "$PKG" cat "files/$name" 2>/dev/null | tr -d '\r')
  if printf '%s' "$body" | python3 -c "
import json,sys
d=json.load(sys.stdin)
assert isinstance(d.get('elements'), list) and len(d['elements'])>0
" 2>/dev/null; then
    valid=$((valid+1))
  else
    invalid=$((invalid+1)); names="$names $name"
  fi
done < <(adb shell run-as "$PKG" ls files 2>/dev/null | tr -d '\r')

log "cache files valid: $valid, invalid/truncated: $invalid"
[ -n "$names" ] && log "truncated files:$names"

# The app must still start and show what it cached.
adb shell am force-stop "$PKG"
adb shell am start -n "$PKG/com.example.MainActivity" >/dev/null 2>&1
sleep 12
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui.xml
log "relaunch reached Explore: $(grep -c 'Search Wikipedia' /tmp/ui.xml || true)"
log "relaunch shows Saved offline: $(grep -c 'Saved offline' /tmp/ui.xml || true)"
adb logcat -d -s OfflinePrefetch | tail -30 >> shots/notes.log 2>&1
log "kill test done"
