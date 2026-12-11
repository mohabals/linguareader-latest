#!/usr/bin/env bash
# Explore final capture: one matrix of steps, run twice against the same
# emulator (before = main, after = the redesign branch) so the report compares
# like for like. Every step logs; nothing here fails the job.
set -uo pipefail
PKG=com.aistudio.storyreader.fklpwq
ACT=$PKG/com.example.MainActivity
P=${PREFIX:-run}
mkdir -p shots
log() { echo "[$P] $*" >> shots/notes.log; }
shot() {
  timeout 30 adb exec-out screencap -p > "shots/$P-$1.png" 2>/dev/null
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml "shots/$P-$1.xml" >/dev/null 2>&1
  log "shot $P-$1"
}
dump() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
}
# exact text first, then a contains match; prints "cx cy"
xy_of() {
  dump
  python3 - "$1" <<'PY'
import re,sys
want=sys.argv[1].strip().lower()
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
def center(n):
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not b: return None
    a=list(map(int,b.groups())); return ((a[0]+a[2])//2,(a[1]+a[3])//2)
nodes=[m.group(0) for m in re.finditer(r'<node[^>]*>',x)]
def label(n):
    t=(re.search(r' text="([^"]*)"',n) or [0,''])[1]
    d=(re.search(r' content-desc="([^"]*)"',n) or [0,''])[1]
    return (t+' '+d).strip().lower()
for n in nodes:
    if label(n)==want:
        c=center(n)
        if c: print(c[0],c[1]); sys.exit()
for n in nodes:
    if want in label(n):
        c=center(n)
        if c: print(c[0],c[1]); sys.exit()
PY
}
tap_text() {
  local xy; xy=$(xy_of "$1")
  if [ -n "$xy" ]; then adb shell input tap $xy; sleep "${2:-3}"; log "tap '$1' at $xy"; return 0; fi
  log "NO ELEMENT: $1"; return 1
}
tap_any() { local w; for w in "$@"; do tap_text "$w" 2 && return 0; done; return 1; }
wait_for() {
  local i; for i in $(seq 1 "${2:-15}"); do dump; grep -qi "$1" /tmp/ui.xml && return 0; sleep 2; done; return 1
}
fling() { adb shell input swipe 540 1800 540 500 "${1:-120}"; sleep "${2:-1.2}"; }
fling_back() { adb shell input swipe 540 500 540 1800 "${1:-120}"; sleep "${2:-1.2}"; }
has_text() { dump; grep -qi "$1" /tmp/ui.xml; }
on_screen() { python3 - "$1" <<'PY'
import re,sys
want=sys.argv[1].strip().lower()
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
print('yes' if want in x.lower() else 'no')
PY
}

start_app() {
  adb shell am start -n "$ACT" >/dev/null 2>&1
  sleep "${1:-12}"
  tap_any "Wait" "Close app" >/dev/null 2>&1
  tap_any "Browse as guest" "Continue as guest" "Guest" >/dev/null 2>&1
  sleep 8
}

reach_explore() {
  local i
  for i in 1 2 3 4 5 6; do
    if wait_for "Search Wikipedia" 3; then return 0; fi
    tap_any "Explore" >/dev/null 2>&1
    sleep 2
  done
  return 1
}

# Article text direction: the app UI is English, so RTL/LTR is what the cards
# themselves do with Arabic and Russian article text.
script_check() {
  dump
  python3 - "$1" <<'PY'
import re,sys
mode=sys.argv[1]
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
texts=[(re.search(r' text="([^"]*)"',m.group(0)) or [0,''])[1] for m in re.finditer(r'<node[^>]*>',x)]
if mode=='arabic':
    hits=[t for t in texts if re.search(r'[\u0600-\u06FF]',t)]
else:
    hits=[t for t in texts if re.search(r'[\u0400-\u04FF]',t)]
print('HITS %d' % len(hits))
for t in hits[:3]: print('SAMPLE', t[:120])
PY
}

echo "=== $P capture start ===" >> shots/notes.log
start_app 20
if ! reach_explore; then log "EXPLORE never reached"; fi
sleep 3

# ---------------------------------------------------------------- 1. adaptive header
shot 01-top
python3 - <<'PY' >> shots/notes.log 2>&1
import re
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
for name in ('For you','Search Wikipedia','Saved','Pick your interests'):
    print('TOP has %-18s %s' % (name, 'yes' if name.lower() in x.lower() else 'no'))
PY
fling; fling; sleep 2
shot 02-scrolled
python3 - <<'PY' >> shots/notes.log 2>&1
import re
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
for name in ('For you','Search Wikipedia','Pick your interests'):
    print('SCROLLED has %-18s %s' % (name, 'yes' if name.lower() in x.lower() else 'no'))
PY
fling; fling; fling; fling; fling; fling; sleep 2
shot 03-deep

# ---------------------------------------------------------------- 2. back to the top
for i in 1 2 3 4 5 6 7 8; do fling_back; done
sleep 2
shot 04-back-to-top
python3 - <<'PY' >> shots/notes.log 2>&1
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read().lower()
print('BACK-TO-TOP has For you: %s' % ('yes' if 'for you' in x else 'no'))
print('BACK-TO-TOP has Search Wikipedia: %s' % ('yes' if 'search wikipedia' in x else 'no'))
PY

# ---------------------------------------------------------------- 3. long vs short titles
long_found=no
for i in $(seq 1 14); do
  dump
  len=$(python3 - <<'PY'
import re
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
best=0
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    if 'content-desc' in n and 'clickable="true"' not in n: pass
    t=(re.search(r' text="([^"]*)"',n) or [0,''])[1]
    if len(t)>best: best=len(t)
print(best)
PY
)
  if [ "${len:-0}" -gt 90 ]; then long_found=yes; break; fi
  fling
done
shot 05-long-title
log "LONG TITLE on screen: $long_found (longest text node ${len:-0} chars)"
python3 - <<'PY' >> shots/notes.log 2>&1
import re
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
texts=[]
for m in re.finditer(r'<node[^>]*>',x):
    t=(re.search(r' text="([^"]*)"',m.group(0)) or [0,''])[1]
    if len(t)>3: texts.append(t)
texts=sorted(set(texts),key=len)
if texts:
    print('SHORTEST title-ish text: %r' % texts[0][:80])
    print('LONGEST title-ish text: %r (%d chars)' % (texts[-1][:200], len(texts[-1])))
PY

# ---------------------------------------------------------------- 4. filters
tap_text "Saved" 4 && { sleep 3; shot 06-filter-saved; tap_text "All" 4; sleep 3; shot 07-filter-all; }

# ---------------------------------------------------------------- 5. like
xy=$(xy_of "Like")
if [ -n "$xy" ]; then
  adb shell input tap $xy; sleep 3
  shot 08-liked
  log "LIKED at $xy"
else
  log "NO ELEMENT: Like"
fi

# ---------------------------------------------------------------- 6. scroll performance
adb shell dumpsys gfxinfo $PKG reset >/dev/null 2>&1
fling; fling; fling; fling; fling; fling
sleep 2
adb shell dumpsys gfxinfo $PKG > /tmp/gfx.txt 2>/dev/null
grep -E "Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile" /tmp/gfx.txt | sed "s/^/[$P] /" >> shots/notes.log
adb shell dumpsys meminfo $PKG 2>/dev/null | grep -E "TOTAL PSS|TOTAL:" | head -2 | sed "s/^/[$P] mem /" >> shots/notes.log

# ---------------------------------------------------------------- 7. screen sizes
for size in "720x1600 320 small" "1440x3200 560 large"; do
  set -- $size
  adb shell wm size "$1" >/dev/null 2>&1
  adb shell wm density "$2" >/dev/null 2>&1
  sleep 3
  adb shell am force-stop $PKG
  start_app 14
  reach_explore || log "EXPLORE not reached at $3 size"
  sleep 4
  shot "09-$3-top"
  fling; fling; sleep 2
  shot "10-$3-scrolled"
  adb shell wm size reset >/dev/null 2>&1
  adb shell wm density reset >/dev/null 2>&1
  sleep 3
done

# ---------------------------------------------------------------- 8. Arabic then Russian
start_app 14
reach_explore || true
tap_text "Settings" 5
for i in 1 2 3 4; do has_text "I want to learn" && break; adb shell input swipe 540 1700 540 800 300; sleep 2; done
tap_text "I want to learn" 4
tap_text "Arabic" 6 || log "Arabic not in the language sheet"
sleep 2
tap_text "Explore" 6
wait_for "Search Wikipedia" 15 || log "feed not back after switching to Arabic"
sleep 8
shot 11-arabic-top
script_check arabic >> shots/notes.log 2>&1
fling; fling; sleep 3
shot 12-arabic-scrolled
script_check arabic >> shots/notes.log 2>&1

tap_text "Settings" 5
for i in 1 2 3 4; do has_text "I want to learn" && break; adb shell input swipe 540 1700 540 800 300; sleep 2; done
tap_text "I want to learn" 4
tap_text "Russian" 6 || log "Russian not in the language sheet"
sleep 2
tap_text "Explore" 6
wait_for "Search Wikipedia" 15 || log "feed not back after switching to Russian"
sleep 8
shot 13-russian-top
script_check russian >> shots/notes.log 2>&1
fling; fling; sleep 3
shot 14-russian-scrolled
script_check russian >> shots/notes.log 2>&1

adb logcat -d -s AndroidRuntime:E > "shots/$P-crash.log" 2>/dev/null || true
log "$P capture done"
