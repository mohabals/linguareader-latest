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
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 30
shot 01-login
tap() { adb shell input tap $1 $2; sleep ${3:-3}; }
NAVY=2155
nav_discover() { tap 188 $NAVY 3; }
nav_home() { tap 366 $NAVY 3; }
nav_feed() { tap 543 $NAVY 3; }
nav_saved() { tap 721 $NAVY 3; }
nav_settings() { tap 895 $NAVY 3; }
# Robust guest login (DS PR 5 fix): the Pixel Launcher can show an ANR dialog
# ("Pixel Launcher isn't responding") that swallows the first tap, leaving the
# tour stuck on Login while the later shots run. Dismiss it via "Wait" if
# present, tap "Continue as Guest", and wait until Discover ("Search
# Wikipedia") is on screen, retrying the guest tap if needed.
tap_text "Wait" 2 || true
tap_text "Continue as Guest" 12 || tap 540 2160 12
for i in 1 2 3; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
  echo "Discover not on screen after guest login (try $i), retrying" >> shots/notes.log
  tap_text "Wait" 2 || true
  tap_text "Continue as Guest" 5 || tap 540 2160 5
  sleep 5
done
shot 02-discover; cp shots/02-discover.png shots/ds-discover.png
# DS PR 1 is tokens-only (no UI change); ds-discover.png is the sanity-check shot.
# DS PR 5: Home empty state — fresh guest library is empty before any import.
# Wait for Home to settle, then screenshot; the library is empty so the
# EmptyState (icon + short text + action) is what shows.
nav_home; sleep 2; shot 02b-home-empty; cp shots/02b-home-empty.png shots/ds-states.png; nav_discover
# DS PR 5: ds-states.png is the Home empty-state sanity-check shot.
tap 443 233 2; adb shell input text "Cairo"; adb shell input keyevent 66; sleep 15; shot 04-results
adb shell input keyevent 111; sleep 1
tap_text "Read Live" 18 || tap 353 1087 18; shot 06-reader-open
# DS PR 5 fix: verify the word popup actually opened before screenshotting.
# Tap a word, check the popup's Dismiss button is on screen, retry if needed.
tap 335 493 3
for i in 1 2; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "Dismiss" /tmp/ui.xml; then break; fi
  tap 335 493 3
done
shot 08-reader-tap-word; cp shots/08-reader-tap-word.png shots/ds-states-sheet.png
# DS PR 5: ds-states-sheet.png is the word-popup sheet sanity-check shot.
tap 969 397 3; shot 09-reader-expand
tap 1013 210 3; shot 10-reader-settings
adb shell input keyevent 4; sleep 2; shot 11-after-back-1
nav_feed
# Fullscreen revision: wait for the background translation banner to finish
# so it does not push the reading content down (or leave a gap) in the shot.
# Polls the UI dump for the banner text, up to ~5 min, then proceeds anyway.
for i in $(seq 1 20); do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "Translating in background" /tmp/ui.xml; then break; fi
  sleep 15
done
shot 13-feed; cp shots/13-feed.png shots/reading-fullscreen.png; cp shots/13-feed.png shots/ds-reading.png
# DS PR 3: ds-reading.png is the Reading (Feed) sanity-check shot; ds-home.png is retaken below for the category-card fix.
# Preserve the earlier mockups (ci-artifacts bf20f5aa) so this run's force-push does not wipe them.
curl -fsSL https://raw.githubusercontent.com/mohabals/linguareader-latest/bf20f5aa/reading-old.png -o shots/reading-old.png || echo "reading-old download failed" >> shots/notes.log
curl -fsSL https://raw.githubusercontent.com/mohabals/linguareader-latest/bf20f5aa/reading-new.png -o shots/reading-new.png || echo "reading-new download failed" >> shots/notes.log
swipe_up; shot 14-feed-scrolled; tap 97 240 2; shot 14b-after-feed-back
nav_saved; shot 15-saved
nav_home; shot 16-home; cp shots/16-home.png shots/ds-home.png; cp shots/16-home.png shots/ds-icons-home.png; cp shots/16-home.png shots/ds-depth-home.png
# DS PR 2: ds-home.png is the Home (Library) sanity-check shot.
# DS PR 6: ds-icons-home.png is the Lucide-icons Home sanity-check shot.
# DS PR 7: ds-depth-home.png is the subtle-depth Home sanity-check shot.
swipe_up; shot 17-home-scrolled
# DS PR 4 fix: the search keyboard can stay open and cover the bottom nav,
# so a plain nav_settings tap hits the keyboard and the tour stays on
# Discover (18/19-settings.png showed Discover + emoji keyboard). Dismiss
# the keyboard with ESCAPE (keyevent 111 — unlike BACK it does not trigger
# the app's back navigation), tap the Settings tab, and assert the Settings
# title is on screen before screenshotting; retry up to 3 times.
adb shell input keyevent 111; sleep 1
nav_settings
for i in 1 2 3; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "APPLICATION CONTROL PANEL" /tmp/ui.xml; then break; fi
  echo "Settings title not on screen (try $i), retrying tab tap" >> shots/notes.log
  adb shell input keyevent 111; sleep 1
  nav_settings
done
shot 18-settings; cp shots/18-settings.png shots/ds-settings.png; cp shots/18-settings.png shots/ds-icons-settings.png; cp shots/18-settings.png shots/ds-depth-settings.png
# DS PR 4: ds-settings.png is the Settings sanity-check shot.
# DS PR 6: ds-icons-settings.png is the Lucide-icons Settings sanity-check shot.
# DS PR 7: ds-depth-settings.png is the subtle-depth Settings sanity-check shot.
swipe_up; shot 19-settings-scrolled; cp shots/19-settings-scrolled.png shots/ds-settings-scrolled.png
swipe_up; shot 20-settings-scrolled2
swipe_up; shot 21-settings-bottom
nav_discover; shot 22-discover
tap 439 453 3; tap 443 233 2; adb shell input text "Egipto"; adb shell input keyevent 66; sleep 10; shot 23-arabic-results
adb logcat -d '*:W' | grep -E "com.aistudio|AndroidRuntime|FATAL|storyreader" > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true
