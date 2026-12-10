#!/usr/bin/env bash
# Explore scroll capture: the Explore feed at rest, then after real scrolls.
# Same script on every branch, so the before/after of the adaptive header is
# the same screen measured the same way.
PKG=com.aistudio.storyreader.fklpwq
mkdir -p shots
notes() { echo "$*" >> shots/notes.log; }
shot() {
  timeout 25 adb exec-out screencap -p > "shots/$1.png"
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml "shots/$1.xml" >/dev/null 2>&1
}
dump() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
}
find_xy() {
  dump
  python3 - "$1" <<'PY'
import re,sys
t=sys.argv[1].lower(); x=open('/tmp/ui.xml',encoding='utf8').read()
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=((re.search(r' text="([^"]*)"',n) or [0,''])[1]+' '+(re.search(r' content-desc="([^"]*)"',n) or [0,''])[1]).lower()
    if t in txt:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        if b:
            a=list(map(int,b.groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
}
tap_text() {
  xy=$(find_xy "$1")
  if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi
  notes "NO ELEMENT: $1"; return 1
}
wait_needle() {
  for i in $(seq 1 ${2:-15}); do
    dump
    if grep -qi "$1" /tmp/ui.xml; then return 0; fi
    sleep 2
  done
  return 1
}
swipe_up() { adb shell input swipe 540 1700 540 600 400; sleep 1.5; }
tap() { adb shell input tap $1 $2; sleep ${3:-3}; }

adb shell am start -n "$PKG/com.example.MainActivity" >/dev/null 2>&1
sleep 20
tap_text "Wait" 2 || true
tap_text "Browse as guest" 12 || notes "SCROLL: no guest entry"

# A fresh install can open the sample story in the reader, which has no bottom
# bar, so back out until the Explore screen (its search field) is on screen.
reached=1
for i in 1 2 3 4 5 6; do
  dump
  if grep -qi "Search Wikipedia" /tmp/ui.xml; then reached=0; break; fi
  if ! grep -q "$PKG" /tmp/ui.xml; then
    notes "SCROLL: app not in foreground, relaunching"
    adb shell am start -n "$PKG/com.example.MainActivity" >/dev/null 2>&1
    sleep 12
    tap_text "Wait" 2 || true
    tap_text "Browse as guest" 6 || true
  else
    adb shell input keyevent 4
    sleep 2
  fi
done
if [ $reached -ne 0 ]; then
  tap_text "Explore" 4 || notes "SCROLL: no Explore tab"
  wait_needle "Search Wikipedia" 10 || notes "SCROLL: search field never appeared"
fi
wait_needle "For you" 15 || notes "SCROLL: the For you heading never appeared"
sleep 4
shot explore-top
swipe_up; swipe_up
sleep 2
shot explore-scrolled
swipe_up; swipe_up; swipe_up
sleep 2
shot explore-deep
notes "SCROLL capture: explore-top, explore-scrolled and explore-deep written"

# Reader focus capture: the story cards at rest and after real scrolls. The
# focused-card treatment is what Mohab's recording shows, so the same three
# shots on both branches is the comparison.
tap 540 900 5
if ! wait_needle "CARD #" 15; then
  notes "READER: the first feed card did not open a story"
  tap_text "Library" 5 || true
  tap_text "Secrets of the Alhambra" 8 || true
  wait_needle "CARD #" 15 || notes "READER: never reached the story cards"
fi
sleep 3
shot reader-top
swipe_up
sleep 2
shot reader-scrolled
swipe_up; swipe_up
sleep 2
shot reader-deep
notes "READER capture: reader-top, reader-scrolled and reader-deep written"
adb logcat -d -s AndroidRuntime:E > shots/crash.log 2>/dev/null || true
