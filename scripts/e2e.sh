#!/usr/bin/env bash
PKG=com.aistudio.storyreader.fklpwq
mkdir -p shots
shot() { adb exec-out screencap -p > "shots/$1.png"; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "shots/$1.xml" >/dev/null 2>&1; }
find_xy() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'PY'
import re,sys
t=sys.argv[1].lower(); x=open('/tmp/ui.xml',encoding='utf8').read()
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=(re.search(r' text="([^"]*)"',n) or [0,''])[1]+' '+(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1]
    if t in txt.lower():
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        if b:
            a=list(map(int,b.groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
}
tap_text() { xy=$(find_xy "$1"); if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi; echo "NO ELEMENT: $1" >> shots/notes.log; return 1; }
swipe_up() { adb shell input swipe 540 1700 540 600 400; sleep 1.5; }
step() { tap_text "$1" "$3" && shot "$2"; }
adb install -r apk/*.apk
adb shell screenrecord --time-limit 170 /sdcard/run.mp4 &
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 15
shot 01-login
step "Guest" 02-discover 6
# search flow
tap_text "Search Wikipedia" 2 && adb shell input text "Cairo" && sleep 1 && shot 03-typed
adb shell input keyevent 66; sleep 10; shot 04-results
swipe_up; shot 05-results-scrolled
# open first result-like node: tap near upper list area
adb shell input swipe 540 600 540 1700 400; sleep 1
adb shell input tap 540 900; sleep 8; shot 06-after-tap-result
swipe_up; shot 07-reader-scrolled
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2
shot 08-back
step "Arabic" 09-arabic 2
step "Reading Feed" 10-feed 4
swipe_up; shot 11-feed-scrolled
step "Saved Reviews" 12-saved 4
step "Settings" 13-settings 4
swipe_up; shot 14-settings-scrolled
swipe_up; shot 15-settings-bottom
step "Home" 16-home 3
adb shell input keyevent 4
sleep 2; shot 17-after-back
adb logcat -d *:E > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true
