#!/usr/bin/env bash
# Language refresh: changing "I want to learn" must reload the feed without a
# relaunch. Before the fix the old language stayed on screen because the new
# batch was appended under it.
set -u
PKG=com.aistudio.storyreader.fklpwq
mkdir -p shots
log() { echo "[lang] $*" >> shots/notes.log; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui.xml; }
on_screen() { grep -q "$1" /tmp/ui.xml 2>/dev/null; }
arabic_hits() { python3 - <<'PY'
import re
try:
    s = open('/tmp/ui.xml', encoding='utf8', errors='ignore').read()
except Exception:
    print(0); raise SystemExit
print(len(re.findall(r'[\u0600-\u06FF]{3,}', s)))
PY
}
tap_text() {
  local want="$1" i
  for i in $(seq 1 6); do
    dump
    local xy
    xy=$(python3 - "$want" <<'PY'
import re, sys
want = sys.argv[1]
s = open('/tmp/ui.xml', encoding='utf8', errors='ignore').read()
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if want.lower() in m.group(1).lower():
        x1,y1,x2,y2 = map(int, m.groups()[1:])
        best = ((x1+x2)//2, (y1+y2)//2); break
print(f"{best[0]} {best[1]}" if best else "")
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; echo "tapped $want"; return 0; fi
    sleep 2
  done
  echo "NO ELEMENT: $want"; return 1
}

adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null 2>&1
adb shell am force-stop "$PKG"
adb shell am start -n "$PKG/com.example.MainActivity" >/dev/null 2>&1
sleep 8
tap_text "Browse as guest" || true
sleep 4
log "baseline arabic hits: $(dump; arabic_hits)"

# Settings -> I want to learn -> Arabic
tap_text "Settings" || log "settings tab not found"
sleep 3
# The learning row can sit below the fold; scroll until it is on screen.
for i in 1 2 3 4 5; do
  dump; on_screen "I want to learn" && break
  adb shell input swipe 540 1700 540 900 300; sleep 2
done
tap_text "I want to learn" || log "learning row not found"
sleep 3
# The language sheet scrolls too, and the later languages are below the fold.
for i in 1 2 3 4 5; do
  if tap_text "Arabic"; then break; fi
  adb shell input swipe 540 1600 540 900 400; sleep 2
done
sleep 3
dump; log "settings shows Arabic: $(on_screen Arabic && echo yes || echo no)"
tap_text "Explore" || log "explore tab not found"
sleep 4

# Pull to refresh inside the list, then poll: no relaunch anywhere below.
adb shell input swipe 540 900 540 2000 600
for i in $(seq 1 10); do
  dump
  n=$(arabic_hits)
  log "poll $i: arabic hits $n"
  [ "$n" -gt 0 ] && break
  sleep 6
done
log "final arabic hits: $(dump; arabic_hits)"
adb logcat -d -s FeedDebug | tail -20 >> shots/notes.log 2>&1
log "language refresh check done"
