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

dismiss_anr() {
  local i
  for i in $(seq 1 12); do
    dump
    if grep -qi "isn.t responding" /tmp/ui.xml; then
      tap_any "Wait" "Close app" >/dev/null 2>&1
      log "dismissed an ANR dialog"
      sleep 3
    else
      return 0
    fi
  done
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
dismiss_anr
start_app 30
dismiss_anr
if ! reach_explore; then log "EXPLORE never reached"; fi
sleep 3

# ---------------------------------------------------------------- 8. Arabic then Russian
# The feed only refetches when it is asked to, so the switch is proven by
# pulling to refresh and, if the feed is still in Spanish, by relaunching.
switch_lang() {
  local want="$1" mode="$2" tag="$3"
  adb logcat -c 2>/dev/null || true
  # The bottom bar hides itself while the feed is scrolled (HideBottomBarOnScroll),
  # so scroll back up first or the Settings tab is not on screen at all.
  for i in 1 2 3 4; do has_text "Settings" && break; adb shell input swipe 540 700 540 1900 300; sleep 2; done
  tap_text "Settings" 5
  for i in 1 2 3 4; do has_text "I want to learn" && break; adb shell input swipe 540 1700 540 800 300; sleep 2; done
  tap_text "I want to learn" 4
  # the sheet is scrollable and the later languages sit below the fold
  local picked=1 i
  for i in 1 2 3 4 5; do
    if tap_text "$want" 4; then picked=0; break; fi
    adb shell input swipe 540 1600 540 900 400; sleep 2
  done
  [ $picked -eq 0 ] || { log "$want not in the language sheet"; return 1; }
  sleep 2
  dump
  log "settings shows $want: $(on_screen "$want")"
  tap_text "Explore" 6
  wait_for "Search Wikipedia" 15 || log "feed not back after switching to $want"
  sleep 4
  # Pull from inside the list, not from the search pill: a swipe that starts on
  # the pill drags the header instead of refreshing the feed.
  adb shell input swipe 540 900 540 2000 600; sleep 6
  # The reload is async: the fetch lands a few seconds after the gesture, so
  # poll instead of reading once. The old single check ran before the new
  # batch arrived and made a working refresh look broken.
  local hits="" n=0 i
  for i in 1 2 3 4 5 6 7 8 9 10; do
    hits=$(script_check "$mode" | head -1)
    n=$(printf '%s' "$hits" | grep -o '[0-9]\+$' | head -1)
    log "$tag poll $i: $hits"
    case $i in 3|6) shot "$tag-poll$i" ;; esac
    [ "${n:-0}" -gt 0 ] && break
    sleep 4
  done
  log "$tag after pull-to-refresh: $hits"
  # QA trace: what the feed's own loadFeed saw at the moment of the switch.
  adb logcat -d -s FeedDebug | tail -25 >> shots/notes.log 2>&1
  case "$hits" in
    "HITS 0")
      log "$tag feed still not $want, relaunching the app"
      adb shell am force-stop $PKG
      start_app 18
      reach_explore || log "EXPLORE not reached after relaunch"
      sleep 12
      log "$tag after relaunch: $(script_check "$mode" | head -1)"
      ;;
  esac
  sleep 2
  shot "$tag-top"
  script_check "$mode" >> shots/notes.log 2>&1
  fling; fling; sleep 3
  shot "$tag-scrolled"
  script_check "$mode" >> shots/notes.log 2>&1
}

# back to the feed for the layout matrix
start_app 14
dismiss_anr
reach_explore || log "EXPLORE not reached for the layout matrix"
sleep 3

# ---------------------------------------------------------------- 1. adaptive header
shot 01-top
python3 - <<'PY' >> shots/notes.log 2>&1
import re
x=open('/tmp/ui.xml',encoding='utf8',errors='ignore').read()
for name in ('For you','Search Wikipedia','Saved','Pick your interests'):
    print('TOP has %-18s %s' % (name, 'yes' if name.lower() in x.lower() else 'no'))
PY
# filters and like are tested at the top of the list, where the chips are
tap_text "Saved" 4 && { sleep 3; shot 06-filter-saved; tap_text "All" 4; sleep 3; shot 07-filter-all; }
xy=$(xy_of "Like")
if [ -n "$xy" ]; then
  adb shell input tap $xy; sleep 3
  shot 08-liked
  log "LIKED at $xy"
else
  log "NO ELEMENT: Like"
fi
adb shell input swipe 540 600 540 1700 300; sleep 2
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
  log "size $3 requested $1/$2 -> now $(adb shell wm size | tr -d '\r') $(adb shell wm density | tr -d '\r')"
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

# ---------------------------------------------------------------- 8. Arabic, then Russian
# Run AFTER the layout matrix so the matrix is captured on the feed the app
# starts with (Spanish), the content the before/after comparison uses. The
# language switch is proven separately here.
switch_lang "Arabic" arabic 11-arabic
switch_lang "Russian" russian 13-russian
# back to Spanish, so a later run starts from the same place
switch_lang "Spanish" spanish 15-spanish

adb logcat -d -s AndroidRuntime:F > "shots/$P-crash.log" 2>/dev/null || true
log "$P capture done"
