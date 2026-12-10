#!/usr/bin/env bash
# Reader focus capture: the sample story opens in the reader on a fresh install.
set -uo pipefail
mkdir -p shots
PKG=com.aistudio.storyreader.fklpwq
ACT=$PKG/com.example.MainActivity
log() { echo "$*" >> shots/notes.log; }
shot() { adb exec-out screencap -p > "shots/$1.png" 2>/dev/null; log "shot $1"; }
dump() { adb exec-out uiautomator dump /dev/tty 2>/dev/null | sed 's/></>\n</g' > "shots/$1.xml"; }

APK=$(ls app/build/outputs/apk/debug/*.apk 2>/dev/null | head -1)
log "apk=$APK"
adb install -r -g "$APK" >> shots/notes.log 2>&1 || adb install -r "$APK" >> shots/notes.log 2>&1
adb shell am start -n "$ACT" >/dev/null 2>&1
sleep 14
shot 01-reader-top
dump 01-reader-top

adb shell input swipe 540 1700 540 900 500; sleep 4
shot 02-reader-scroll1
adb shell input swipe 540 1700 540 900 500; sleep 4
shot 03-reader-scroll2
adb shell input swipe 540 1700 540 900 500; sleep 4
shot 04-reader-scroll3
dump 04-reader-scroll3

# half-card offsets: stop between two cards so the focused one is clearly raised
adb shell input swipe 540 1500 540 1150 800; sleep 4
shot 05-reader-halfway
adb shell input swipe 540 1500 540 1150 800; sleep 4
shot 06-reader-halfway2

log done
ls -la shots >> shots/notes.log
