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
tap_text "Search Wikipedia" 2 && adb shell input text "Cairo" && sleep 1
adb shell input keyevent 66; sleep 10; shot 04-results
adb shell input keyevent 111; sleep 1
tap_text "Read Live" 12 ; shot 06-reader-open
swipe_up; shot 07-reader-scrolled
adb shell input tap 540 1000; sleep 3; shot 08-reader-tap-sentence
swipe_up; swipe_up; shot 09-reader-scrolled2
adb shell input keyevent 4; sleep 3; shot 10-after-back-1
step "Reading Feed" 11-feed 5
swipe_up; shot 12-feed-scrolled
step "Saved Reviews" 13-saved 4
step "Settings" 14-settings 4
swipe_up; shot 15-settings-scrolled
swipe_up; shot 16-settings-scrolled2
swipe_up; shot 17-settings-bottom
step "Discover" 18-discover 4
step "Arabic" 19-arabic 3
tap_text "Search Wikipedia" 2 && adb shell input text "Egipto" ; adb shell input keyevent 66; sleep 8; shot 20-arabic-results
step "Home" 21-home 4
swipe_up; shot 22-home-scrolled
adb logcat -d '*:W' | grep -E "com.aistudio|AndroidRuntime|FATAL|storyreader" > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true
