#!/usr/bin/env bash
# Sheet capture re-run 2: no functional change, re-triggers the run that 34991cf never got.
# Sheet capture re-run: no functional change, re-triggers the screenshot run.
# EXPLORE_MODE=full captures the whole tour; set it to "explore" to capture only the Explore screen.
# DECK_MODE=deck
PKG=com.aistudio.storyreader.fklpwq
mkdir -p shots
shot() { timeout 25 adb exec-out screencap -p > "shots/$1.png"; timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; timeout 20 adb pull /sdcard/ui.xml "shots/$1.xml" >/dev/null 2>&1; }
find_xy() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
# Exact-text tap: find_xy matches by SUBSTRING, so "System" would hit the
# "System Settings" header instead of the theme-picker "System" option.
# This matches the node text (or content-desc) EXACTLY (case-insensitive).
find_xy_exact() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'PY'
import re,sys
t=sys.argv[1].lower().strip(); x=open('/tmp/ui.xml',encoding='utf8').read()
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=(re.search(r' text="([^"]*)"',n) or [0,''])[1].strip().lower()
    cd=(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1].strip().lower()
    if txt==t or cd==t:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        if b:
            a=list(map(int,b.groups())); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
}
tap_exact() { xy=$(find_xy_exact "$1"); if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi; echo "NO ELEMENT (exact): $1" >> shots/notes.log; return 1; }
swipe_up() { adb shell input swipe 540 1700 540 600 400; sleep 1.5; }
find_xy_tile() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'PY2'
import re,sys
t=sys.argv[1].lower()
x=open('/tmp/ui.xml',encoding='utf8').read()
nodes=[]
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=((re.search(r' text="([^"]*)"',n) or [0,''])[1]+' '+(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1]).lower()
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not b: continue
    a=list(map(int,b.groups()))
    nodes.append((txt,a,'clickable="true"' in n))
tc=None
for txt,a,click in nodes:
    if t in txt and not click:
        tc=((a[0]+a[2])//2,(a[1]+a[3])//2); break
if tc is None:
    for txt,a,click in nodes:
        if t in txt:
            tc=((a[0]+a[2])//2,(a[1]+a[3])//2); break
if tc is None: sys.exit(1)
best=None
for txt,a,click in nodes:
    if not click: continue
    if a[0]<=tc[0]<=a[2] and a[1]<=tc[1]<=a[3]:
        area=(a[2]-a[0])*(a[3]-a[1])
        if best is None or area>best[0]: best=(area,((a[0]+a[2])//2,(a[1]+a[3])//2))
print(*(best[1] if best else tc))
PY2
}
step() { tap_text "$1" "$3" && shot "$2"; }
adb install -r apk/*.apk
# Clear app data so the run starts with no stored theme preference; the
# auth shots then follow the system theme (light, then night yes for dark).
adb shell pm clear $PKG
adb shell screenrecord --time-limit 170 /sdcard/run.mp4 &
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 30
tap() { adb shell input tap $1 $2; sleep ${3:-3}; }
NAVY=2155
nav_discover() { tap 188 $NAVY 3; }
nav_home() { tap 366 $NAVY 3; }
nav_feed() { tap 543 $NAVY 3; }
nav_saved() { tap 721 $NAVY 3; }
nav_settings() { tap 895 $NAVY 3; }
# Relaunch our app if the tour left it. BACK on the Discover root exits the
# app to the launcher, and later nav taps then hit the launcher/Google app
# instead of our screens. Call after any BACK and before the Home/Settings
# shots so the ds-*.png files always show our real app.
ensure_app() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "com.aistudio.storyreader.fklpwq" /tmp/ui.xml; then
    echo "App not in foreground, relaunching" >> shots/notes.log
    adb shell am start -n "$PKG/com.example.MainActivity" >/dev/null 2>&1; sleep 15
    tap_text "Wait" 2 || true
    tap_text "Browse as guest" 12 || tap 540 2160 12
    for i in 1 2 3; do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
      tap_text "Wait" 2 || true
      tap_text "Browse as guest" 5 || tap 540 2160 5
      sleep 5
    done
  fi
}
# --- Reader header (branch header-fix): an imported Wikipedia title shows
# without its "[WP:ES-EN]" language tag, and a long title is clamped to two
# lines. The import runs the real import path, so the stored title still
# carries the tag; the DB row is logged next to what the header displayed.
wait_needle() { # $1 = needle, $2 = tries (2s apart)
  for i in $(seq 1 ${2:-15}); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "$1" /tmp/ui.xml; then return 0; fi
    sleep 2
  done
  return 1
}
# Tap the TOP-most matching node: on the results screen every card has an
# "Import" button and only the first result is the long title.
tap_top() { # $1 = needle, $2 = settle seconds
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  xy=$(python3 - "$1" <<'PYT'
import re,sys
t=sys.argv[1].lower(); x=open('/tmp/ui.xml',encoding='utf8').read()
best=None
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=(re.search(r' text="([^"]*)"',n) or [0,''])[1].lower()
    cd=(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1].lower()
    if t not in txt and t not in cd: continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not b: continue
    a=list(map(int,b.groups())); cy=(a[1]+a[3])//2
    if best is None or cy<best[1]: best=((a[0]+a[2])//2,cy)
print(("%d %d" % best) if best else "")
PYT
)
  if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi
  echo "NO ELEMENT (top): $1" >> shots/notes.log; return 1
}
log_top_texts() { # every text node in the header band, into notes.log
  python3 - <<'PYH' >> shots/notes.log
import re
x=open('/tmp/ui.xml',encoding='utf8').read()
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    t=(re.search(r' text="([^"]*)"',n) or [0,''])[1]
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not t or not b: continue
    a=list(map(int,b.groups()))
    if a[1] < 380: print("HEADER TEXT: "+t)
PYH
}
log_stored_titles() {
  adb exec-out "run-as $PKG cat databases/bilingual_reader_db" > /tmp/db.sqlite 2>/dev/null
  adb exec-out "run-as $PKG cat databases/bilingual_reader_db-wal" > /tmp/db.sqlite-wal 2>/dev/null
  python3 - <<'PYH' >> shots/notes.log 2>&1
import sqlite3
try:
    c=sqlite3.connect('/tmp/db.sqlite')
    for (t,) in c.execute("select title from stories order by rowid desc limit 5"):
        print("STORED TITLE: "+t)
except Exception as e:
    print("STORED TITLE: db read failed (%s)" % e)
PYH
}
reader_header() {
  ensure_app; nav_discover; sleep 3
  if ! wait_needle "Search Wikipedia" 12; then
    echo "NO ELEMENT: Discover search field (header capture)" >> shots/notes.log
    return 0
  fi
  tap_text "Clear" 2 || true
  # Tap the search field by its own hint: the hardcoded 443,233 lands on the
  # reader's top bar when the app opens straight into a story, and then the
  # query text goes nowhere and nothing is ever imported.
  tap_exact "Search Wikipedia" 3 || tap_text "Search Wikipedia" 3 || tap 443 233 2
  sleep 2
  adb shell input text "Guerra%sde%sla%sIndependencia"
  adb shell input keyevent 66
  if ! wait_needle "Import" 15; then
    echo "NO ELEMENT: Wikipedia results with Import buttons (header capture)" >> shots/notes.log
    return 0
  fi
  sleep 2
  if ! tap_top "Import" 6; then
    echo "NO ELEMENT: Import on the first Wikipedia result" >> shots/notes.log
    return 0
  fi
  if ! wait_needle "READING:" 45; then
    echo "HEADER capture never reached the reader" >> shots/notes.log
    return 0
  fi
  sleep 3
  shot reader-header
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  log_top_texts
  log_stored_titles
  if grep -q "WP:" shots/reader-header.xml; then
    echo "HEADER still shows the WP language tag" >> shots/notes.log
  else
    echo "HEADER tag stripped" >> shots/notes.log
  fi
  if grep -qi "Tortoise" shots/reader-header.xml; then
    echo "HEADER shows the sample story, not the imported article" >> shots/notes.log
  else
    echo "HEADER shows the imported article" >> shots/notes.log
  fi
  # The import panel names the same story, so it gets the same treatment.
  if tap_text "Post / Paste" 4; then
    sleep 2
    shot import-panel
    if grep -q "Import to:" shots/import-panel.xml && ! grep -q "WP:" shots/import-panel.xml; then
      echo "IMPORT PANEL title clean" >> shots/notes.log
    else
      echo "IMPORT PANEL: no Import-to header, or the tag is still there" >> shots/notes.log
    fi
    adb shell input keyevent 4; sleep 2
  else
    echo "NO ELEMENT: import FAB (import panel capture)" >> shots/notes.log
  fi
  # The same imported title on the Home story list, so both screens are
  # reviewed together.
  ensure_app; nav_home; sleep 4
  shot home-imported-title
  if grep -q "WP:" shots/home-imported-title.xml; then
    echo "HOME list still shows the WP language tag" >> shots/notes.log
  elif grep -qi "Independencia" shots/home-imported-title.xml; then
    echo "HOME list shows the imported title with the tag stripped" >> shots/notes.log
  else
    echo "HOME list: imported story not on screen, tag check inconclusive" >> shots/notes.log
  fi
  adb shell input keyevent 111; sleep 1
  ensure_app
}

# The header capture needs its own short run: the full tour now runs past the
# job's 90-minute limit, so a capture placed at the end never happens. With the
# marker set at the top of this file, this does only the import and the shots.
if grep -q '^# HEADER_MODE=header' "$0"; then
  ensure_app
  tap_text "Wait" 2 || true
  tap_text "Browse as guest" 12 || tap 540 2160 12
  sleep 3
  reader_header
  adb logcat -d -s AndroidRuntime:E > shots/crash.log 2>/dev/null || true
  exit 0
fi
# A fresh install of this build seeds the sample story and opens it in the
# reader, which has no bottom bar, and a stray tap there can leave a
# "Clear Current Story?" sheet on top. Nothing that follows works from that
# screen, so get to the feed first: dismiss any modal, then BACK until the
# Explore search field is actually in the dump.
# Tap the first node whose text is exactly $1, by reading its bounds out of the
# dump. tap_text misses here because a feed card carries several Download nodes
# and the needle matcher gives up on the ambiguity.
tap_first_text() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  xy=$(python3 /tmp/tap_center.py /tmp/ui.xml "$1" 2>/dev/null)
  if [ -n "$xy" ]; then
    adb shell input tap $xy
    return 0
  fi
  return 1
}

write_tap_helper() {
  cat > /tmp/tap_center.py <<'PYEOF'
import sys, re, xml.etree.ElementTree as ET
path, want = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(path).getroot()
except Exception:
    print('')
    raise SystemExit
for n in root.iter('node'):
    if n.get('text') == want:
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', n.get('bounds', ''))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print('%d %d' % ((x1 + x2) // 2, (y1 + y2) // 2))
            raise SystemExit
print('')
PYEOF
}

to_feed() {
  for b in 1 2 3 4 5 6; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Search Wikipedia" /tmp/ui.xml; then
      echo "on the feed after $((b-1)) steps" >> shots/notes.log
      return 0
    fi
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      echo "dismissing the clear-story sheet" >> shots/notes.log
      tap_exact "Cancel" 3 || adb shell input keyevent 4
      sleep 2
      continue
    fi
    echo "leaving the story screen (try $b)" >> shots/notes.log
    adb shell input keyevent 4; sleep 3
  done
  return 1
}

download_one_card() {
write_tap_helper
dl=0
for t in 1 2 3; do
  if tap_first_text "Download"; then dl=1; break; fi
  echo "download tap try $t missed (dump $(wc -c < /tmp/ui.xml 2>/dev/null) bytes, $(grep -c 'text="Download"' /tmp/ui.xml 2>/dev/null) hits, py: $(python3 /tmp/tap_center.py /tmp/ui.xml Download 2>&1 | head -1))" >> shots/notes.log
  sleep 5
done
if [ $dl -eq 0 ]; then
  adb shell input tap 435 1292
  echo "download tapped by fallback coordinates" >> shots/notes.log
fi
echo "tapped Download on the first feed card" >> shots/notes.log
for i in $(seq 1 8); do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "Translating in background" /tmp/ui.xml; then break; fi
  sleep 15
done
echo "download wait finished" >> shots/notes.log
}

deck_explore() {
  to_feed || true
  for i in $(seq 1 12); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if ! grep -q "Translating in background" /tmp/ui.xml; then break; fi
    sleep 15
  done
  # The offline badge counts stories that are actually in the cache, and an
  # import through the reader does not always write one. Download the first
  # card on the feed, which is the path the deck is built on, and wait for the
  # background translation to land before looking for the badge.

  # A blind nav tap landed in the system Files app on an earlier run and the
  # capture published that screen as if it were Explore. Only shoot once the
  # dump shows the feed itself, and write no image at all otherwise.
  # The sample article opens straight into the reader, and the reader hides the
  # bottom bar, so a nav tap there does nothing. BACK out of it first.
  for b in 1 2 3 4 5 6; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Search Wikipedia" /tmp/ui.xml; then
      echo "bottom bar reachable after $((b-1)) back presses" >> shots/notes.log
      break
    fi
    echo "back out: no Explore field yet (try $b)" >> shots/notes.log
    adb shell input keyevent 4; sleep 3
  done
  on_explore=1
  for attempt in 1 2 3; do
    ensure_app
    nav_discover; sleep 4
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml && grep -qi "Search Wikipedia" /tmp/ui.xml; then
      on_explore=0
      break
    fi
    adb shell input keyevent 4; sleep 2
  done
  if [ $on_explore -eq 0 ]; then
    download_one_card
    # The badge only shows when loadFeed runs with a warm cache. Explore loaded
    # its feed before the article was cached, so nudge it: switch topic and come
    # back. If that still shows nothing, restart the app so Explore reloads from
    # the cache. Poll the dump between tries instead of trusting a fixed sleep.
    badge_visible() {
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      grep -qi "ready offline" /tmp/ui.xml
    }
    for w in $(seq 1 3); do badge_visible && break; sleep 10; done
    if ! badge_visible; then
      echo "DECK badge absent on first load, re-selecting the All topic" >> shots/notes.log
      tap_exact "Saved" 4 || true
      tap_exact "All" 4 || true
      for w in $(seq 1 6); do badge_visible && break; sleep 10; done
    fi
    if ! badge_visible; then
      echo "DECK badge still absent, restarting the app so Explore loads from cache" >> shots/notes.log
      adb shell am force-stop $PKG; sleep 3
      ensure_app
      nav_discover; sleep 8
      to_feed || true
      for w in $(seq 1 6); do badge_visible && break; sleep 10; done
    fi
    # A relaunch can drop back into the reader (and its guest-tap fallback can
    # open the clear-story sheet), so make sure we are on the feed before the
    # shot instead of photographing the reader again.
    to_feed || true
    sleep 3
    shot deck-explore
    if grep -qi "ready offline" shots/deck-explore.xml; then
      echo "DECK badge visible on Explore" >> shots/notes.log
    else
      echo "DECK badge NOT visible (nothing cached yet, or the deck did not seed)" >> shots/notes.log
    fi
  else
    echo "DECK capture skipped: never got to the Explore feed" >> shots/notes.log
    # Still write something, so a failed attempt leaves evidence of what was
    # actually on screen instead of an empty artifact nobody can diagnose.
    shot deck-explore-miss
  fi
  echo "DECK-NOTES-BEGIN"
  cat shots/notes.log 2>/dev/null || true
  echo "DECK-NOTES-END"
  ls -la shots 2>/dev/null || true
}

# The deck capture needs a story in the device cache: import one, let the
# background translation write it, then look at Explore for the offline badge.
# Its own short run, because the full tour does not finish inside the job limit.
if grep -q '^# DECK_MODE=deck' "$0"; then
  adb shell pm clear $PKG >/dev/null 2>&1; sleep 3
  ensure_app; sleep 6
  tap_text "Wait" 2 || true
  tap_text "Browse as guest" 12 || tap 540 2160 12
  to_feed || true
  reader_header
  deck_explore
  exit 0
fi

# Explore-only mode. The EXPLORE_MODE line at the top of this file switches the
# run to a single Explore shot instead of the whole tour, so one screen can be
# checked without waiting for the full forty-minute run.
if grep -q '^# EXPLORE_MODE=explore' "$0"; then
  # A fresh install opens on the sign-in screen, so enter as guest first;
  # ensure_app only relaunches when the app is not in the foreground.
  ensure_app
  tap_text "Wait" 2 || true
  if tap_text "Browse as guest" 12; then :; else
    echo "EXPLORE-ONLY could not leave the sign-in screen" >> shots/notes.log
  fi
  nav_discover; sleep 2
  found=1
  for i in $(seq 1 20); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml; then found=0; break; fi
    sleep 2
  done
  if [ $found -ne 0 ]; then echo "EXPLORE-ONLY NOT ON THE EXPLORE FEED" >> shots/notes.log; fi
  sleep 3
  shot ds13-feed
  if grep -qi "No Wikipedia results found" /tmp/ui.xml; then
    echo "EXPLORE-ONLY STALE SEARCH BANNER STILL ON SCREEN" >> shots/notes.log
  fi
  adb logcat -d -s AndroidRuntime:E > shots/crash.log
  echo "EXPLORE-ONLY run: one Explore shot" >> shots/notes.log
  exit 0
fi

# Auth entry (new stock-M3 SignInScreen): the app opens on sign-in.
# Shot it (light), prove the Google button is wired to the real
# Credential Manager flow, visit sign-up, then enter as guest.
# The Pixel Launcher can show an ANR dialog ("Pixel Launcher isn't
# responding") that swallows the first tap, so dismiss it via "Wait"
# if present. Then wait until Discover ("Search Wikipedia") is on
# screen, retrying the guest tap if needed.
shot 01-signin; cp shots/01-signin.png shots/ds11-login.png
# "Continue with Google": the CI emulator has no Google account, so the
# real Credential Manager path must answer "No Google account found on
# this device". That is honest proof the button is wired to the real
# flow, not a fake. The first tap can be eaten by the Pixel Launcher
# ANR dialog, so dismiss it via "Wait" first. Poll the dump for that
# text (or any visible Credential Manager sheet); if the first tap
# produces neither after 3 polls, tap once more and poll again before
# giving up.
tap_text "Wait" 3 || true
tap_text "Continue with Google" 5 || true
google_ok=0
sheet_seen=0
for i in $(seq 1 3); do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "No Google account found" /tmp/ui.xml; then google_ok=1; break; fi
  if grep -qi "BottomSheet\|com.google.android.gms" /tmp/ui.xml; then sheet_seen=1; fi
  sleep 2
done
if [ $google_ok -eq 0 ] && [ $sheet_seen -eq 0 ]; then
  tap_text "Continue with Google" 5 || true
fi
if [ $google_ok -eq 0 ]; then
  for i in $(seq 1 10); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "No Google account found" /tmp/ui.xml; then google_ok=1; break; fi
    sleep 2
  done
fi
if [ $google_ok -eq 1 ]; then
  echo "AUTH Google button: real Credential Manager answered 'No Google account found on this device'" >> shots/notes.log
else
  echo "AUTH Google button: 'No Google account found' NOT seen after 10 polls" >> shots/notes.log
fi
shot 01b-google-no-account
adb shell cmd uimode night yes; sleep 3; shot 01a-signin-dark; adb shell cmd uimode night no; sleep 3
# Sign-up screen (light), then back to sign-in.
tap_text "Create account" 3 || true
shot 01c-signup
tap_text "Back to sign in" 3 || true
# Guest entry: "Browse as guest" lands on Explore (Discover).
tap_text "Wait" 2 || true
tap_text "Browse as guest" 12 || tap 540 2160 12
for i in 1 2 3; do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
  echo "Discover not on screen after guest login (try $i), retrying" >> shots/notes.log
  tap_text "Wait" 2 || true
  tap_text "Browse as guest" 5 || tap 540 2160 5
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

# --- Bottom bar mockup (branch nav-bar-mockup): the dock follows the list ---
# Captured here, right after the Cairo search, because the full tour now runs
# close to the 60-minute job limit and a capture at the end never gets reached.
# The search results are a populated list on the same tab, so they scroll.
shot navbar-results-visible
adb shell input swipe 540 1500 540 700 300; sleep 1
adb shell input swipe 540 1500 540 700 300; sleep 1
shot navbar-results-hidden
if grep -q 'Discover Content' shots/navbar-results-hidden.xml; then
  echo "NAVBAR STILL VISIBLE AFTER SCROLLING DOWN ON RESULTS" >> shots/notes.log
fi
adb shell input swipe 540 700 540 1500 300; sleep 1
shot navbar-results-restored
if ! grep -q 'Discover Content' shots/navbar-results-restored.xml; then
  echo "NAVBAR DID NOT RETURN AFTER SCROLLING UP ON RESULTS" >> shots/notes.log
fi
# Selected-icon states, so the selected and unselected sizes can be compared.
nav_home; sleep 1; shot navbar-icon-home
nav_saved; sleep 1; shot navbar-icon-words
nav_discover; sleep 1
adb shell input keyevent 111; sleep 1
# `cmd uimode night`; app theme via the Settings theme picker (exact-match
# taps, so the "System Settings" header is never hit by mistake).
set_sys_theme() { # $1 = yes (system Dark) | no (system Light)
  adb shell cmd uimode night "$1"; sleep 2
}
set_app_theme() { # $1 = System | Light | Dark
  ensure_app; nav_settings; sleep 1
  adb shell input keyevent 111; sleep 1
  # The Application Theme Mode picker sits ~70% down the Settings list and
  # the scroll position is rememberSaveable, so it can be anywhere. Scroll
  # to the very top first (known start), then scan DOWN in small 600px
  # steps, trying the exact tap after each step — uiautomator only lists
  # visible nodes, and a small step cannot jump over the picker row.
  for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  for j in 1 2 3 4 5 6 7 8 9 10 11 12; do
    if tap_exact "$1" 2; then return 0; fi
    adb shell input swipe 540 1500 540 900 400; sleep 1
  done
  echo "APP THEME TAP FAILED after full scan: $1" >> shots/notes.log
  return 1
}
# Retry the Cairo search if the lossy `input text` garbled it (e.g. "Caior")
# and Wikipedia found nothing — otherwise there is no Read Live button, the
# reader steps run on Discover, and the BACK below exits the app to the
# launcher. Clear via the search-field X, retype, and re-check.
for i in 1 2; do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "No Wikipedia results found" /tmp/ui.xml; then
    echo "Cairo search found nothing (try $i), retyping" >> shots/notes.log
    tap 849 234 2; adb shell input text "Cairo"; adb shell input keyevent 66; sleep 15
    shot 04-results
    adb shell input keyevent 111; sleep 1
  else
    break
  fi
done
# The word chips move with the article, so a fixed tap lands in the gaps
# between them and the popup never opens. Read the dump and tap the centre of
# the first short word in the article body instead.
tap_first_word() { # taps the first word chip on screen, returns 1 if none
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy
  xy=$(python3 - <<'WPY'
import re, sys
try:
    s = open('/tmp/ui.xml', encoding='utf-8').read()
except Exception:
    sys.exit(0)
best = None
for m in re.finditer(r'text="([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    t = m.group(1).strip()
    x1, y1, x2, y2 = (int(v) for v in m.groups()[1:])
    if not t or len(t) > 12 or not t.isalpha():
        continue
    if y1 < 380 or y2 > 950:
        continue
    cy = (y1 + y2) // 2
    if best is None or cy < best[1]:
        best = ((x1 + x2) // 2, cy)
if best:
    print(best[0], best[1])
WPY
)
  if [ -n "$xy" ]; then adb shell input tap $xy; return 0; fi
  return 1
}

# Only run the reader steps if Read Live actually exists. If the search still
# found nothing, skip them (and the BACK) so the tour stays in our app.
timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -qi "Read Live" /tmp/ui.xml; then
  tap_text "Read Live" 18 || tap 353 1087 18
  shot 06-reader-open
  # DS PR 5 fix: verify the word popup actually opened before screenshotting.
  # Tap a word, check the popup's Dismiss button is on screen, retry if needed.
  for i in 1 2 3; do
    tap_first_word || tap 335 493 3
    sleep 2
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Dismiss" /tmp/ui.xml; then break; fi
  done
  grep -qi "Dismiss" /tmp/ui.xml || echo "WORD PANEL did not open in the reader" >> shots/notes.log
  shot 08-reader-tap-word; cp shots/08-reader-tap-word.png shots/ds-states-sheet.png
  # DS PR 5: ds-states-sheet.png is the word-popup sheet sanity-check shot.
  tap 969 397 3; shot 09-reader-expand
  tap 1013 210 3; shot 10-reader-settings
  adb shell input keyevent 4; sleep 2; shot 11-after-back-1
  # The word panel now carries its own surface, and a surface that reads well
  # in light can look wrong in dark, so capture the same screen in Dark too.
  # Discover still holds the Cairo results, so Read Live is one tap away.
  set_app_theme Dark
  ensure_app; nav_discover; sleep 2
  if tap_text "Read Live" 18; then
    sleep 3
    for i in 1 2 3; do
      tap_first_word || tap 335 493 3
      sleep 2
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Dismiss" /tmp/ui.xml; then break; fi
    done
    grep -qi "Dismiss" /tmp/ui.xml || echo "WORD PANEL did not open in dark mode" >> shots/notes.log
    shot 27-reader-word-dark
    adb shell input keyevent 4; sleep 2
  else
    echo "DARK READER: Read Live not found, no dark word-panel shot" >> shots/notes.log
  fi
  set_app_theme System
else
  echo "Read Live not found, skipping reader steps" >> shots/notes.log
  shot 06-reader-open
  shot 08-reader-tap-word; cp shots/08-reader-tap-word.png shots/ds-states-sheet.png
fi
ensure_app
nav_feed
# Fullscreen revision: wait for the background translation banner to finish
# so it does not push the reading content down (or leave a gap) in the shot.
# Polls the UI dump for the banner text, up to ~5 min, then proceeds anyway.
for i in $(seq 1 20); do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "Translating in background" /tmp/ui.xml; then break; fi
  sleep 15
done
shot 13-feed; cp shots/13-feed.png shots/reading-fullscreen.png; cp shots/13-feed.png shots/ds-reading.png; cp shots/13-feed.png shots/ds9-reading.png; cp shots/13-feed.png shots/ds11-reading.png
# --- Word sheet translation (branch word-sheet-translation) ---
# Tap a word inside a card on the Reading tab and capture the sheet with the
# plain translation filled in. Retries until the sheet's Dismiss button shows.
# The tour's state drifts between runs: an earlier attempt shot LeakCanary
# because the app had been pushed to the background. Force the app to the
# foreground on the Reading tab each attempt, and write the PNG only once the
# sheet's own Dismiss button is on screen, so a wrong screen can never be
# published as if it were the sheet.
sheet_ok=1
for attempt in 1 2 3; do
  ensure_app
  nav_feed; sleep 3
  tap_first_word || tap 300 900 3
  sleep 4
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "Dismiss" /tmp/ui.xml; then sheet_ok=0; break; fi
done
if [ $sheet_ok -eq 0 ]; then
  sleep 3
  shot wordsheet-translation
  if grep -qi "Translating" /tmp/ui.xml; then
    echo "WORD SHEET still showed Translating at capture time" >> shots/notes.log
  fi
  if grep -qi "Gemini" /tmp/ui.xml; then
    echo "WORD SHEET still shows a Gemini button" >> shots/notes.log
  fi
else
  echo "WORD SHEET did not open after 3 attempts - no wordsheet-translation.png written" >> shots/notes.log
fi
adb shell input keyevent 4; sleep 2
# DS PR 9: ds9-reading.png is the stock-M3 Reading (Feed) sanity-check shot.
# DS PR 3: ds-reading.png is the Reading (Feed) sanity-check shot; ds-home.png is retaken below for the category-card fix.
# Preserve the earlier mockups (ci-artifacts bf20f5aa) so this run's force-push does not wipe them.
curl -fsSL https://raw.githubusercontent.com/mohabals/linguareader-latest/bf20f5aa/reading-old.png -o shots/reading-old.png || echo "reading-old download failed" >> shots/notes.log
curl -fsSL https://raw.githubusercontent.com/mohabals/linguareader-latest/bf20f5aa/reading-new.png -o shots/reading-new.png || echo "reading-new download failed" >> shots/notes.log
swipe_up; shot 14-feed-scrolled; tap 97 240 2; shot 14b-after-feed-back
nav_saved; shot 15-saved
ensure_app; nav_home; shot 16-home; cp shots/16-home.png shots/ds-home.png; cp shots/16-home.png shots/ds-icons-home.png; cp shots/16-home.png shots/ds-depth-home.png; cp shots/16-home.png shots/ds8-home.png; cp shots/16-home.png shots/ds9-home.png; cp shots/16-home.png shots/ds11-home.png; cp shots/16-home.png shots/ds11-nav-home.png
# DS PR 9: ds9-home.png is the stock-M3 Home (Library) sanity-check shot.
# DS PR 2: ds-home.png is the Home (Library) sanity-check shot.
# DS PR 6: ds-icons-home.png is the icons Home sanity-check shot.
# DS PR 7: ds-depth-home.png is the subtle-depth Home sanity-check shot.
swipe_up; shot 17-home-scrolled
# DS PR 4 fix: the search keyboard can stay open and cover the bottom nav,
# so a plain nav_settings tap hits the keyboard and the tour stays on
# Discover (18/19-settings.png showed Discover + emoji keyboard). Dismiss
# the keyboard with ESCAPE (keyevent 111 — unlike BACK it does not trigger
# the app's back navigation), tap the Settings tab, and assert the Settings
# title is on screen before screenshotting; retry up to 3 times.
adb shell input keyevent 111; sleep 1
ensure_app; nav_settings
for i in 1 2 3; do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "APPLICATION CONTROL PANEL" /tmp/ui.xml; then break; fi
  echo "Settings title not on screen (try $i), retrying tab tap" >> shots/notes.log
  adb shell input keyevent 111; sleep 1
  ensure_app; nav_settings
done
shot 18-settings; cp shots/18-settings.png shots/ds-settings.png; cp shots/18-settings.png shots/ds-icons-settings.png; cp shots/18-settings.png shots/ds-depth-settings.png; cp shots/18-settings.png shots/ds8-settings.png; cp shots/18-settings.png shots/ds9-settings.png; cp shots/18-settings.png shots/ds11-settings.png; cp shots/18-settings.png shots/ds11-nav-settings.png
# DS PR 9: ds9-settings.png is the stock-M3 Settings sanity-check shot.
# DS PR 4: ds-settings.png is the Settings sanity-check shot.
# DS PR 6: ds-icons-settings.png is the icons Settings sanity-check shot.
# DS PR 7: ds-depth-settings.png is the subtle-depth Settings sanity-check shot.
swipe_up; shot 19-settings-scrolled; cp shots/19-settings-scrolled.png shots/ds-settings-scrolled.png; cp shots/19-settings-scrolled.png shots/ds8-settings-scrolled.png
swipe_up; shot 20-settings-scrolled2
swipe_up; shot 21-settings-bottom
swipe_up; shot 22-settings-version
swipe_up; shot 22b-settings-version
# The build identity row is the last thing in the Settings column, after the
# debug-only Design system row, so keep swiping until the list stops moving
# and shoot the bottom. A missing row is logged instead of silently passing.
swipe_up; shot 22c-settings-version
swipe_up; swipe_up; shot 23-settings-version
if ! grep -q "Version " shots/23-settings-version.xml; then echo "NO VERSION ROW: 23-settings-version.xml has no Version text" >> shots/notes.log; fi

# Settings redesign: the destructive rows live in the danger zone at the
# bottom of the list, so scroll there before tapping. Only the sheets are
# opened; nothing is confirmed (the delete sheet needs "DELETE" typed, the
# reset sheet needs its own confirm button).
settings_redesign_sheets() {
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5 6 7 8; do adb shell input swipe 540 1500 540 900 400; sleep 0.5; done
  sleep 1
  shot settings-redesign-danger-zone
  tap_text "Delete Account permanently" 3
  shot settings-redesign-delete-sheet
  tap_text "Dismiss" 2 || adb shell input keyevent 4; sleep 1
  tap_text "Revert to Classic Defaults" 3
  shot settings-redesign-reset-sheet
  tap_text "Cancel" 2 || adb shell input keyevent 4; sleep 1
}
settings_redesign_sheets
# --- Backup & Restore round trip (debug-only self-test button in Settings) ---
# The button seeds one row in every table the backup carries, exports the whole
# local database to a file, imports that file back through the same atomic code
# path the real Import button uses, then feeds the importer a truncated file and
# checks the data is untouched. Its status line prints the counts before and
# after, so the screenshot is the evidence.
for i in $(seq 1 8); do adb shell input swipe 540 600 540 1700 200; sleep 0.5; done
bt=0
for i in $(seq 1 8); do
  if tap_text "Run backup self-test" 2; then bt=1; break; fi
  swipe_up
done
if [ "$bt" = "1" ]; then
  sleep 12
  shot 24-backup-selftest
  adb shell input swipe 540 1400 540 900 300; sleep 1
  shot 24a-backup-selftest-result
  # The real thing: export through Android's Save dialog, then import that same
  # file back through the Open dialog, over data that already exists.
  tap_text "Export my data to a file" 6
  shot 25-export-picker
  tap_text "Save" 8
  shot 25a-after-save
  tap_text "Import data from a file" 6
  shot 26-import-picker
  # DocumentsUI shows the file as a grid tile whose label can be truncated
  # ("bilingual-reader-..."), so match the prefix and tap up to three times,
  # checking after each tap whether the picker actually went away. Log every
  # attempt so a silent no-op tap is visible in notes.log.
  # The grid thumbnail's content-desc is "Preview the file ..." and tapping it
  # does nothing; the selectable target is the tile CardView that contains the
  # file name, so find_xy_tile taps the smallest clickable container around the
  # name. If that still does not pick the file, switch the picker to list view
  # and tap the row there.
  for a in 1 2 3; do
    if [ "$a" = "3" ]; then tap_text "List view" 3 || true; sleep 2; fi
    xy=$(find_xy_tile "bilingual-reader")
    if [ -z "$xy" ]; then echo "IMPORT TAP $a: file tile not found in picker" >> shots/notes.log; break; fi
    adb shell input tap $xy; sleep 4
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if ! grep -q documentsui /tmp/ui.xml; then echo "IMPORT TAP $a: picker closed after tap at $xy" >> shots/notes.log; break; fi
    echo "IMPORT TAP $a: still in picker after tap at $xy" >> shots/notes.log
  done
  if grep -q documentsui /tmp/ui.xml; then
    echo "IMPORT PICKER STUCK: dismissing with BACK" >> shots/notes.log
    adb shell input keyevent 4; sleep 3
  fi
  sleep 3
  shot 26a-after-picker-import
  ensure_app; nav_home; sleep 2; shot 24b-library-after-import
  ensure_app; nav_saved; sleep 2; shot 24c-saved-after-import
  ensure_app; nav_settings; sleep 2
else
  echo "NO ELEMENT: backup self-test button (Backup card not reachable)" >> shots/notes.log
fi
# Design-system specimen (debug-only "Design system" row at the bottom of
# Settings; the e2e runs a debug build so the row is present). Open it,
# shoot light (top + scrolled), then re-open it in dark mode and shoot
# dark (top + scrolled), then return to Settings.
# open_specimen taps the row (retrying) and sets SPECIMEN_ON_SCREEN=1
# only if the specimen is actually on screen. The check is a
# case-sensitive grep for the specimen app-bar title "Design System" —
# the Settings row is "Design system" (lowercase s), so a case-insensitive
# grep would match Settings too and the check would be useless. The shots
# are conditional on the flag, so a failed open never shoots the wrong
# screen.
open_specimen() {
  SPECIMEN_ON_SCREEN=0
  tap_text "Design system" 5 || true
  sleep 2
  for i in 1 2 3; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -q "Design System" /tmp/ui.xml; then SPECIMEN_ON_SCREEN=1; break; fi
    echo "Specimen not on screen (try $i), retrying tap" >> shots/notes.log
    tap_text "Design system" 5 || true
    sleep 2
  done
}
# Light pass: already on Settings, scrolled to the bottom by 21-settings-bottom.
open_specimen
if [ "$SPECIMEN_ON_SCREEN" = "1" ]; then
  shot specimen-light
  swipe_up; shot specimen-light-scrolled
  adb shell input keyevent 4; sleep 2
else
  echo "SPECIMEN light NOT captured" >> shots/notes.log
fi
adb shell cmd uimode night yes; sleep 3
# The night switch recreates the Activity and the app comes back on
# Discover/Explore, not Settings. Navigate back to Settings and scroll
# to the bottom again (the exact steps the light pass used) before
# tapping "Design system".
adb shell input keyevent 111; sleep 1
ensure_app; nav_settings
for i in 1 2 3; do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "APPLICATION CONTROL PANEL" /tmp/ui.xml; then break; fi
  echo "Settings title not on screen (try $i), retrying tab tap" >> shots/notes.log
  adb shell input keyevent 111; sleep 1
  ensure_app; nav_settings
done
swipe_up; swipe_up; swipe_up
open_specimen
if [ "$SPECIMEN_ON_SCREEN" = "1" ]; then
  shot specimen-dark
  swipe_up; shot specimen-dark-scrolled
  adb shell input keyevent 4; sleep 2
else
  echo "SPECIMEN dark NOT captured" >> shots/notes.log
fi
adb shell cmd uimode night no; sleep 3
nav_discover; shot 22-discover; cp shots/22-discover.png shots/ds9-discover.png; cp shots/22-discover.png shots/ds11-discover.png; cp shots/22-discover.png shots/ds11-nav-discover.png
# DS PR 9: ds9-discover.png is the stock-M3 Discover sanity-check shot.
tap 439 453 3; tap 443 233 2; adb shell input text "Egipto"; adb shell input keyevent 66; sleep 10; shot 23-arabic-results
# DS PR 9 theme matrix (user requirement 2026-12-03): every screen must
# follow the APP theme setting, not the phone system theme. Capture
# Discover, Reading (feed) and Settings in 4 combos. System theme via
theme_shots() { # $1 = suffix (sysdark-applight | syslight-appdark | sysdark-appsystem | light)
  ensure_app; nav_discover; shot "theme-discover-$1"
  cp "shots/theme-discover-$1.png" "shots/ds9-discover-$1.png"
  ensure_app; nav_feed; sleep 2; shot "theme-reading-$1"
  cp "shots/theme-reading-$1.png" "shots/ds9-reading-$1.png"
  # The feed hides the bottom nav: tap Go Home (top-left) to return to
  # Home first, then the Settings tab works.
  tap 97 240 2
  ensure_app; nav_settings; shot "theme-settings-$1"
  cp "shots/theme-settings-$1.png" "shots/ds9-settings-$1.png"
}
# Combo 1: system Dark + app Light (screens must render LIGHT)
set_sys_theme yes; set_app_theme Light; theme_shots sysdark-applight
# Combo 2: system Light + app Dark (screens must render DARK)
set_sys_theme no; set_app_theme Dark; theme_shots syslight-appdark
auth_dark_shots
# Auth screens in Dark: log out (Settings -> "Log Out Session") to return
# to the sign-in screen, capture sign-in and sign-up in Dark, then
# re-enter as guest. The app theme stays Dark (logout does not clear the
# theme setting), so these are the Dark auth shots. Called after the
# system-Light + app-Dark combo.
auth_dark_shots() {
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  for j in 1 2 3 4 5 6 7 8; do
    if tap_text "Log Out Session" 3; then break; fi
    adb shell input swipe 540 1500 540 900 400; sleep 1
  done
  # Wait for the sign-in screen (logged out -> no user -> auth entry).
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Continue with Google" /tmp/ui.xml; then break; fi
    if [ $i -eq 5 ]; then echo "AUTH DARK: sign-in screen did not appear after logout" >> shots/notes.log; fi
    sleep 2
  done
  shot 01-signin-dark
  tap_text "Create account" 3 || true
  shot 01c-signup-dark
  tap_text "Back to sign in" 3 || true
  tap_text "Browse as guest" 8 || tap 540 2160 8
  for i in 1 2 3; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
    tap_text "Browse as guest" 5 || tap 540 2160 5
    sleep 5
  done
}
# Combo 3: app System + system Dark (screens must render DARK, following system)
set_sys_theme yes; set_app_theme System; theme_shots sysdark-appsystem
# Combo 4: system Light + app Light (matching Light/Light)
set_sys_theme no; set_app_theme Light; theme_shots light
# DS PR 10 sheets: capture 4 different ModalBottomSheets in Light, then in
# Dark. Each sheet is opened, screenshotted, then dismissed (Cancel/Dismiss
# button where one exists, otherwise BACK). Nothing is confirmed or deleted.
ds10_sheets() { # $1 = light | dark
  # Word popup: feed, tap the word "tortuga" in the first card.
  ensure_app; nav_feed; sleep 2
  tap_text "tortuga" 2
  shot "ds10-wordpopup-$1"
  tap_text "Dismiss Parser" 2 || adb shell input keyevent 4; sleep 1
  # Reader menu: 3-dot "Reading options" button, top-right in the feed.
  tap_text "Reading options" 2
  shot "ds10-readermenu-$1"
  adb shell input keyevent 4; sleep 1
  # Library delete: Home, tap "Delete Group" (red trash on the group card),
  # then Cancel. (The story delete needs the group expanded first, so the
  # group delete is the reliable trigger for this confirmation sheet.)
  tap 97 240 2
  ensure_app; nav_home; sleep 1
  tap_text "Delete Group" 2
  shot "ds10-librarydelete-$1"
  tap_text "Cancel" 2 || adb shell input keyevent 4; sleep 1
  # Settings delete: Settings, scroll to top, tap "Delete Account
  # permanently", then Dismiss (never confirm).
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5 6 7 8; do adb shell input swipe 540 1500 540 900 400; sleep 1; done
  tap_text "Delete Account permanently" 2
  shot "ds10-settingsdelete-$1"
  tap_text "Dismiss" 2 || adb shell input keyevent 4; sleep 1
}
set_sys_theme no; set_app_theme Light; ds10_sheets light
set_sys_theme no; set_app_theme Dark; ds10_sheets dark
set_app_theme Light
# DS PR 12: onboarding order + interests + Settings Learning. Runs in Light
# mode (set_app_theme Light was just restored). Re-enacts onboarding from
# Settings, walks WELCOME -> USER_NAME -> TARGET_LANG -> NATIVE_LANG ->
# INTERESTS (5 chips selected) capturing each, completes onboarding, then
# captures the Settings Learning section and the interests sheet. Test data
# only; the account buttons are mimics (no real sign-in).
ds12_onboarding() {
  # Trigger onboarding: Settings -> "Re-enact Premium Onboarding Setup".
  # The button is near the BOTTOM of the Settings list, so it is NOT visible
  # from the top — the old code scrolled to the top then tapped once and the
  # tap missed, so the onboarding shots just showed Settings. Scroll to the
  # top first (known start), then scan DOWN in small steps, trying the tap
  # after each step — uiautomator only lists visible nodes.
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  for j in 1 2 3 4 5 6 7 8 9 10 11 12; do
    if tap_text "Re-enact Premium Onboarding Setup" 3; then break; fi
    adb shell input swipe 540 1500 540 900 400; sleep 1
  done
  sleep 3
  # Verify onboarding actually opened (WELCOME step shows "Get Started").
  # If it did not open, the onboarding shots would just show Settings again.
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Get Started" /tmp/ui.xml; then break; fi
    if [ $i -eq 5 ]; then echo "ONBOARDING DID NOT OPEN after Re-enact tap" >> shots/notes.log; fi
    sleep 2
  done
  # WELCOME -> Get Started
  tap_text "Get Started" 3
  sleep 1
  # USER_NAME: tap the "Your name" field, type a test name, Continue.
  tap_text "Your name" 2
  adb shell input text "Alex"; sleep 1
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -qi "Hello, Alex" /tmp/ui.xml; then
    echo "Name not typed (try 2), re-tapping field" >> shots/notes.log
    tap_text "Your name" 2
    adb shell input text "Alex"; sleep 1
  fi
  adb shell input keyevent 111; sleep 1
  tap_text "Continue" 3
  sleep 1
  # TARGET_LANG ("What do you want to learn?"): screenshot, pick Spanish, Continue.
  shot ds12-onboarding-target
  tap_text "Spanish" 2
  tap_text "Continue" 3
  sleep 1
  # NATIVE_LANG ("Translate into"): screenshot, pick English, Continue.
  shot ds12-onboarding-native
  tap_text "English" 2
  tap_text "Continue" 3
  sleep 1
  # INTERESTS: pick 5 chips, screenshot, Continue.
  tap_text "Sports" 2
  tap_text "History" 2
  tap_text "Science" 2
  tap_text "Astronomy" 2
  tap_text "Technology" 2
  shot ds12-onboarding-interests
  tap_text "Continue, 5 selected" 3
  sleep 1
  # JOURNEY_PREVIEW -> Continue; GOAL_SELECTION -> Continue.
  tap_text "Continue" 3
  sleep 1
  tap_text "Continue" 3
  sleep 1
  # CREATE_ACCOUNT: the buttons are mimics; "Continue with Google" just advances.
  tap_text "Continue with Google" 3
  # LOADING takes ~3s; poll for FINAL_WELCOME ("Start Reading").
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Start Reading" /tmp/ui.xml; then break; fi
    sleep 3
  done
  tap_text "Start Reading" 3
  sleep 3
  # Settings Learning section: scroll to the "I want to learn" row, screenshot.
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  for j in 1 2 3 4 5 6 7 8; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "I want to learn" /tmp/ui.xml; then break; fi
    adb shell input swipe 540 1500 540 900 400; sleep 1
  done
  shot ds12-settings-learning
  # The Interests row is the 3rd row of the Learning card and sits just below
  # the fold after the Learning shot, so it is NOT in the UI dump yet (the
  # dump only lists visible nodes) and tap_text "Interests" misses with
  # NO ELEMENT. Scroll DOWN once to bring it fully into view first.
  adb shell input swipe 540 1700 540 600 400; sleep 1
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  # The 5 interests set during onboarding are already selected in the sheet
  # (it initialises from the profile), so do NOT tap chips in that case —
  # tapping would toggle the 5 off. Only select 5 chips if the profile has
  # none (the Learning row says "None yet"), which happens if onboarding did
  # not run.
  if grep -qi "None yet" /tmp/ui.xml; then
    INTERESTS_EMPTY=1
  else
    INTERESTS_EMPTY=0
  fi
  tap_text "Interests" 2
  sleep 2
  # Verify the sheet opened (its Save button is on screen). If it did not
  # open, the shot would just show Settings again.
  for i in 1 2 3; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Save" /tmp/ui.xml; then break; fi
    if [ $i -eq 3 ]; then echo "INTERESTS SHEET DID NOT OPEN" >> shots/notes.log; fi
    sleep 2
  done
  if [ "$INTERESTS_EMPTY" = "1" ]; then
    echo "Interests empty in profile, selecting 5 in the sheet" >> shots/notes.log
    tap_text "Sports" 2
    tap_text "History" 2
    tap_text "Science" 2
    tap_text "Astronomy" 2
    tap_text "Technology" 2
  fi
  shot ds12-settings-interests-sheet
  adb shell input keyevent 4; sleep 1
}
# DS PR 13: "For you" feed on Discover. Runs in Light, then Dark, then
# back to Light. Captures the feed, a topic-chip filter, and a scrolled
# view. The ds12 flow sets 5 profile interests, so the feed has interests
# to personalise on. Test data only; nothing is confirmed or deleted.
ds13_feed() {
  # Poll the UI dump for the "For you" feed header, up to $1 seconds
  # (2s interval). Returns 0 when found, 1 on timeout.
  poll_feed() {
    local tries=$(( ${1:-15} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Poll until the reader header no longer shows "Translating N / M
  # sentences" (translation finished), up to $1 seconds (2s interval).
  # Returns 0 when done, 1 on timeout.
  poll_reader() {
    local tries=$(( ${1:-240} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "Translating" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Tap the first feed card (language chips are gone, so the grid starts
  # higher than before). Retries on the right column, then lower, until
  # the reader opens (feed header gone).
  open_first_card() {
    tap 285 750 3
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml; then tap 800 750 3; fi
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml; then tap 285 1100 3; fi
  }
  # (1) Light: clear any leftover search text, wait for the feed.
  ensure_app; nav_discover; sleep 1
  adb shell input tap 849 234; sleep 1
  if ! poll_feed 30; then echo "DS13 FEED DID NOT LOAD" >> shots/notes.log; fi
  # (2) Light shot.
  if ! poll_feed 5; then echo "DS13 ds13-feed NOT ON FEED" >> shots/notes.log; fi
  shot ds13-feed
  # (3) Dark shot, then restore Light.
  set_app_theme Dark; ensure_app; nav_discover; sleep 2
  if ! poll_feed 15; then echo "DS13 ds13-feed-dark NOT ON FEED" >> shots/notes.log; fi
  shot ds13-feed-dark
  set_app_theme Light
  # (4) Topic chip: filter to Sports, screenshot, restore All.
  ensure_app; nav_discover; sleep 1
  tap_text "Topic Sports" 3 || tap_text "Sports" 3
  sleep 5
  if ! poll_feed 15; then echo "DS13 ds13-feed-chip NOT ON FEED" >> shots/notes.log; fi
  shot ds13-feed-chip
  tap_text "Topic All" 3 || tap_text "All" 3 || true
  # (5) Scrolled view — BEFORE opening any article, so no translation is
  # running and the shot is a clean feed.
  ensure_app; nav_discover; sleep 1
  if ! poll_feed 15; then echo "DS13 ds13-feed-scrolled NOT ON FEED" >> shots/notes.log; fi
  swipe_up; sleep 2
  swipe_up; sleep 2
  swipe_up; sleep 2
  if ! poll_feed 5; then echo "DS13 ds13-feed-scrolled NOT ON FEED" >> shots/notes.log; fi
  shot ds13-feed-scrolled
  # (6) Back shot: open the first card, go back while its translation is
  # still running — Explore must show the feed under the
  # "Translating in background" banner, not the banner alone.
  ensure_app; nav_discover; sleep 1
  if ! poll_feed 15; then echo "DS13 ds13-feed-back NOT ON FEED" >> shots/notes.log; fi
  open_first_card
  sleep 5
  adb shell input keyevent 4; sleep 2
  if ! poll_feed 15; then echo "DS13 ds13-feed-back NOT ON FEED" >> shots/notes.log; fi
  shot ds13-feed-back
  # (7) Reader: re-open the same card (the running job just shows the
  # viewer again), wait until the translation finishes (up to 4 min),
  # expand CARD #1 so the English translation is visible, screenshot.
  open_first_card
  sleep 5
  if ! poll_reader 240; then echo "DS13 ds13-feed-reader STILL TRANSLATING" >> shots/notes.log; fi
  tap_text "Expand translation" 3 || tap 933 430 3
  sleep 2
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -qi "Collapse translation" /tmp/ui.xml; then tap 933 430 3; sleep 2; fi
  shot ds13-feed-reader
  adb shell input keyevent 4; sleep 2
}
# DS PR 14: Global Voices + Wikisource in the "For you" feed. Runs in
# Light, then Dark, then back to Light. Captures the mixed-source feed and
# opens one card from each new source in the reader. The feed content is
# dynamic (trending/random), so a GV/WS card may not be on the first
# screen — scroll-and-retry before shooting or tapping. Test data only;
# nothing is confirmed or deleted.
ds14_feed() {
  # Poll the UI dump for the "For you" feed header, up to $1 seconds
  # (2s interval). Returns 0 when found, 1 on timeout.
  poll_feed() {
    local tries=$(( ${1:-15} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Poll until the reader header no longer shows "Translating N / M
  # sentences" (translation finished), up to $1 seconds (2s interval).
  # Returns 0 when done, 1 on timeout.
  poll_reader() {
    local tries=$(( ${1:-240} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "Translating" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Cards are visible when the "For you" header AND at least one source
  # label are in the dump. Up to $1 seconds (2s interval).
  poll_feed_cards() {
    local tries=$(( ${1:-30} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then
        if grep -qi "Wikipedia" /tmp/ui.xml || grep -qi "Global Voices" /tmp/ui.xml || grep -qi "Wikisource" /tmp/ui.xml; then return 0; fi
      fi
      sleep 2
    done
    return 1
  }
  # How many of the three source labels are in the current dump (0-3).
  label_count() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local c=0
    grep -qi "Wikipedia" /tmp/ui.xml && c=$((c+1))
    grep -qi "Global Voices" /tmp/ui.xml && c=$((c+1))
    grep -qi "Wikisource" /tmp/ui.xml && c=$((c+1))
    echo "$c"
  }
  # Space-separated source labels present in the current dump (for logs).
  labels_now() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local out=""
    grep -qi "Wikipedia" /tmp/ui.xml && out="$out Wikipedia"
    grep -qi "Global Voices" /tmp/ui.xml && out="$out Global Voices"
    grep -qi "Wikisource" /tmp/ui.xml && out="$out Wikisource"
    echo "$out"
  }
  # Dismiss a blocking dialog (e.g. "Clear Current Story?") if one is up.
  # Cancel keeps the current story; BACK is the fallback.
  dismiss_dialog() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      tap_text "Cancel" 2 || adb shell input keyevent 4
      sleep 1
    fi
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      adb shell input keyevent 4; sleep 1
    fi
  }
  # Robustly reach the Explore "For you" feed with cards visible.
  # Dismisses dialogs, exits full-screen views, retries up to 3 times.
  # Returns 0 when cards are visible, 1 otherwise.
  go_feed() {
    local attempt
    for attempt in 1 2 3; do
      dismiss_dialog
      ensure_app
      # Exit the full-screen reading feed (it hides the bottom nav).
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Go Home" /tmp/ui.xml; then tap 97 240 2; dismiss_dialog; fi
      # Exit the article reader if it is open (bottom nav hidden there
      # too): BACK returns to the feed. Only BACK when the nav is not
      # visible, otherwise BACK on a tab root exits the app to the launcher.
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "For you" /tmp/ui.xml && ! grep -qi "Explore" /tmp/ui.xml; then
        adb shell input keyevent 4; sleep 2; dismiss_dialog; ensure_app
      fi
      nav_discover; sleep 2
      if poll_feed_cards 30; then return 0; fi
      echo "DS14 go_feed attempt $attempt: feed cards not visible" >> shots/notes.log
    done
    echo "DS14 go_feed FAILED after 3 attempts" >> shots/notes.log
    return 1
  }
  # Open a feed card by its source label ($1 = "Global Voices"|"Wikisource").
  # The label sits inside the card, so tapping it opens the card.
  # Scrolls and retries until the reader opens (feed header gone), up to 4.
  # Returns 0 when the reader opened, 1 otherwise.
  open_source_card() {
    local label="$1"
    local i
    for i in 1 2 3 4; do
      tap_text "$label" 3
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "For you" /tmp/ui.xml; then return 0; fi
      if [ $i -eq 4 ]; then return 1; fi
      swipe_up; sleep 2
    done
    return 1
  }

  # (a) Light feed: mixed sources with the source labels on the cards.
  # Only scroll if the first screen shows fewer than 2 sources.
  if ! go_feed; then echo "DS14 ds14-feed NOT ON FEED" >> shots/notes.log; fi
  for i in 1 2 3 4 5 6; do
    if [ "$(label_count)" -ge 2 ]; then break; fi
    swipe_up; sleep 2
  done
  echo "DS14 ds14-feed labels:$(labels_now)" >> shots/notes.log
  shot ds14-feed
  # (b) Dark feed, then restore Light.
  set_app_theme Dark
  if ! go_feed; then echo "DS14 ds14-feed-dark NOT ON FEED" >> shots/notes.log; fi
  shot ds14-feed-dark
  set_app_theme Light
  # (c) Global Voices card -> reader, content loaded, CARD #1 expanded.
  if ! go_feed; then echo "DS14 ds14-feed-gv NOT ON FEED" >> shots/notes.log; fi
  if open_source_card "Global Voices"; then
    if ! poll_reader 240; then echo "DS14 ds14-feed-gv STILL TRANSLATING" >> shots/notes.log; fi
    tap_text "Expand translation" 3 || tap 933 430 3
    sleep 2
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if ! grep -qi "Collapse translation" /tmp/ui.xml; then tap 933 430 3; sleep 2; fi
    shot ds14-feed-gv
  else
    echo "DS14 ds14-feed-gv NO GLOBAL VOICES CARD FOUND" >> shots/notes.log
    echo "DS14 ds14-feed-gv labels on feed:$(labels_now)" >> shots/notes.log
    shot ds14-feed-gv
  fi
  adb shell input keyevent 4; sleep 2
  # (d) Wikisource card -> reader, content loaded, CARD #1 expanded.
  if ! go_feed; then echo "DS14 ds14-feed-ws NOT ON FEED" >> shots/notes.log; fi
  if open_source_card "Wikisource"; then
    if ! poll_reader 240; then echo "DS14 ds14-feed-ws STILL TRANSLATING" >> shots/notes.log; fi
    tap_text "Expand translation" 3 || tap 933 430 3
    sleep 2
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if ! grep -qi "Collapse translation" /tmp/ui.xml; then tap 933 430 3; sleep 2; fi
    shot ds14-feed-ws
  else
    echo "DS14 ds14-feed-ws NO WIKISOURCE CARD FOUND" >> shots/notes.log
    echo "DS14 ds14-feed-ws labels on feed:$(labels_now)" >> shots/notes.log
    shot ds14-feed-ws
  fi
  adb shell input keyevent 4; sleep 2
  # (e) Scrolled feed where all three source labels show.
  # Scroll down FIRST so this is new cards, not the top of the feed
  # (the light shot already covers the top), then keep scrolling until
  # all three labels are visible in the same screen.
  if ! go_feed; then echo "DS14 ds14-feed-sources NOT ON FEED" >> shots/notes.log; fi
  for i in 1 2 3; do swipe_up; sleep 2; done
  for i in 1 2 3 4 5 6 7 8 9 10; do
    if [ "$(label_count)" -ge 3 ]; then break; fi
    swipe_up; sleep 2
  done
  echo "DS14 ds14-feed-sources labels:$(labels_now)" >> shots/notes.log
  shot ds14-feed-sources
}
# DS PR 15: feed quality — Russian profile + interests, infinite scroll,
# "Pick your interests" prompt with no interests. Runs in Light (ds14
# restores Light). Captures ds15-feed (Russian profile, several interest
# chips), ds15-feed-scrolled (new cards after scrolling twice), and
# ds15-feed-nointerests (prompt at the top, only the "All" chip).
# Two code facts drive this flow (read from SettingsScreen.kt /
# InterestsSheet.kt / ForYouFeed.kt, NOT assumed):
# - The TARGET sheet has NO Save button: tapping a language row saves it
#   immediately (updateLearningPreferences) and closes the sheet.
# - Interests chips TOGGLE: ds12 leaves Sports/History/Science/Astronomy/
#   Technology selected, so blindly tapping the 5 target chips would turn
#   4 of them OFF. ensure_chip below reads the chip's selected state from
#   the dump and taps only when the state is wrong (ds12-known state is
#   the fallback when the dump carries no selected attribute).
# - The interests sheet is shared (Settings + feed prompt); its Save
#   button text is exactly "Save", its subtitle "Pick the topics ...".
ds15_feed() {
  # Local copies of the ds14 helpers this step needs (do not hoist).
  poll_feed() {
    local tries=$(( ${1:-15} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  poll_feed_cards() {
    local tries=$(( ${1:-30} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then
        if grep -qi "Wikipedia" /tmp/ui.xml || grep -qi "Global Voices" /tmp/ui.xml || grep -qi "Wikisource" /tmp/ui.xml; then return 0; fi
      fi
      sleep 2
    done
    return 1
  }
  dismiss_dialog() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      tap_text "Cancel" 2 || adb shell input keyevent 4
      sleep 1
    fi
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      adb shell input keyevent 4; sleep 1
    fi
  }
  go_feed() {
    local attempt
    for attempt in 1 2 3; do
      dismiss_dialog
      ensure_app
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Go Home" /tmp/ui.xml; then tap 97 240 2; dismiss_dialog; fi
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "For you" /tmp/ui.xml && ! grep -qi "Explore" /tmp/ui.xml; then
        adb shell input keyevent 4; sleep 2; dismiss_dialog; ensure_app
      fi
      nav_discover; sleep 2
      if poll_feed_cards 30; then return 0; fi
      echo "DS15 go_feed attempt $attempt: feed cards not visible" >> shots/notes.log
    done
    echo "DS15 go_feed FAILED after 3 attempts" >> shots/notes.log
    return 1
  }
  # Scroll Settings to the Learning section ("I want to learn" row).
  scroll_to_learning() {
    for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
    for j in 1 2 3 4 5 6 7 8; do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "I want to learn" /tmp/ui.xml; then return 0; fi
      adb shell input swipe 540 1500 540 900 400; sleep 1
    done
    echo "DS15 Learning section NOT FOUND in Settings" >> shots/notes.log
    return 1
  }
  # Open the shared interests sheet from Settings. The Interests row sits
  # just below the fold after the Learning section is in view (ds12
  # lesson), so scroll down once first. $1 = step tag for logs.
  open_interests_sheet() {
    adb shell input swipe 540 1700 540 600 400; sleep 1
    tap_text "Interests" 2
    sleep 2
    local i
    for i in 1 2 3 4; do
      timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Pick the topics" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    echo "DS15 INTERESTS SHEET DID NOT OPEN ($1)" >> shots/notes.log
    return 1
  }
  # Save the interests sheet (exact "Save" button) and verify it closed.
  save_interests() {
    tap_exact "Save" 2 || echo "DS15 Save tap missed ($1)" >> shots/notes.log
    sleep 2
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Pick the topics" /tmp/ui.xml; then
      echo "DS15 INTERESTS SHEET STILL OPEN after Save ($1)" >> shots/notes.log
    fi
  }
  # How many times exact text $1 occurs in the current dump (prints it).
  count_text() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    grep -o "$1" /tmp/ui.xml | wc -l | tr -d ' '
  }
  # Selected state ("true"/"false"/"unknown") of the exact-text chip $1.
  # The chip LABEL is a plain TextView whose selected/checked are always
  # false — the state lives on the nearest checkable ancestor (the chip
  # itself), as its checked attribute. Grounded in this run's
  # ds12-settings-interests-sheet.xml: the 5 ds12 chips have checked=true
  # on that ancestor, Nature checked=false. (The first version read the
  # label's selected attr, got "false" for selected chips, and toggled
  # the 4 ds12 chips OFF + Nature ON, leaving {Astronomy, Nature}.)
  chip_selected() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    python3 - "$1" <<'PY'
import sys
import xml.etree.ElementTree as ET
label=sys.argv[1].strip().lower()
result=["unknown"]
try:
    root=ET.parse('/tmp/ui.xml').getroot()
except Exception:
    print("unknown"); sys.exit(0)
def walk(node, ancestors):
    text=(node.get('text') or '').strip().lower()
    if text==label and result[0]=="unknown":
        for a in reversed(ancestors):
            if a.get('checkable')=='true':
                result[0]=a.get('checked','unknown')
                break
    for ch in node:
        walk(ch, ancestors+[node])
walk(root, [])
print(result[0])
PY
  }
  # Bring chip $1 to state $2 (selected|deselected). $3 is the ds12-known
  # state (true|false) used only when the dump carries no selected attr.
  ensure_chip() {
    local state
    state=$(chip_selected "$1")
    if [ "$state" = "unknown" ]; then
      echo "DS15 chip $1 selected-state unknown in dump, assuming ds12-known state: $3" >> shots/notes.log
      state="$3"
    fi
    if [ "$2" = "selected" ] && [ "$state" = "false" ]; then
      tap_exact "$1" 2 || echo "DS15 chip tap missed: $1" >> shots/notes.log
      state=$(chip_selected "$1")
      if [ "$state" != "true" ]; then echo "DS15 chip $1 STILL NOT selected after tap (selected=$state)" >> shots/notes.log; fi
    elif [ "$2" = "deselected" ] && [ "$state" = "true" ]; then
      tap_exact "$1" 2 || echo "DS15 chip tap missed: $1" >> shots/notes.log
      state=$(chip_selected "$1")
      if [ "$state" != "false" ]; then echo "DS15 chip $1 STILL NOT deselected after tap (selected=$state)" >> shots/notes.log; fi
    else
      echo "DS15 chip $1 already $2 (selected=$state)" >> shots/notes.log
    fi
  }
  # Count the 5 interest chips on the feed via their "Topic X"
  # content-descriptions (chip-specific, unlike bare text). Logs the list;
  # prints the count on stdout.
  count_feed_chips() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local found="" n=0
    for c in Sports History Science Technology Nature; do
      if grep -qi "Topic $c" /tmp/ui.xml; then found="$found $c"; n=$((n+1)); fi
    done
    echo "DS15 $1 feed topic chips found: $n/5:$found" >> shots/notes.log
    echo "$n"
  }
  # 0 when any Cyrillic text is in the current dump (Russian articles).
  cyrillic_present() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    python3 - <<'PY'
import re,sys
x=open('/tmp/ui.xml',encoding='utf8').read()
sys.exit(0 if re.search(r'[\u0400-\u04FF]', x) else 1)
PY
  }
  # Log the visible texts of the current screen (first 25) + Cyrillic
  # ones, so (a) vs (b) titles can be compared during verification.
  log_feed_titles() {
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    python3 - "$1" <<'PY'
import re,sys
tag=sys.argv[1]
x=open('/tmp/ui.xml',encoding='utf8').read()
texts=[]
for t in re.findall(r' text="([^"]*)"',x):
    t=t.strip()
    if len(t)>=2 and t not in texts:
        texts.append(t)
cyr=[t for t in texts if re.search(r'[\u0400-\u04FF]',t)]
with open('shots/notes.log','a',encoding='utf8') as f:
    f.write("DS15 %s titles (%d texts, %d cyrillic): %s\n" % (tag,len(texts),len(cyr)," | ".join(texts[:25])))
    if cyr:
        f.write("DS15 %s cyrillic texts: %s\n" % (tag," | ".join(cyr[:10])))
PY
  }

  # (a) Russian profile + 5 interests -> feed with chips + Russian titles.
  ensure_app; nav_settings; sleep 1
  scroll_to_learning
  # TARGET sheet: tap the "I want to learn" row. The sheet title repeats
  # the row label, so "I want to learn" occurring twice proves it opened;
  # tapping "Russian" saves immediately and closes it (no Save).
  tap_text "I want to learn" 3
  # The sheet title repeats the row label, so the text occurs twice when
  # the sheet is open (once when closed). ("Portuguese" was a bad probe:
  # it never appeared in run 1 even though the sheet had opened.)
  for i in 1 2 3; do
    if [ "$(count_text "I want to learn")" -ge 2 ]; then break; fi
    if [ $i -eq 3 ]; then echo "DS15 TARGET SHEET DID NOT OPEN" >> shots/notes.log; fi
    sleep 2
  done
  tap_exact "Russian" 3
  sleep 2
  if [ "$(count_text "I want to learn")" -ge 2 ]; then
    echo "DS15 TARGET SHEET STILL OPEN after Russian tap" >> shots/notes.log
  elif grep -qi "Russian" /tmp/ui.xml; then
    echo "DS15 profile target=Russian" >> shots/notes.log
  else
    echo "DS15 PROFILE TARGET DID NOT CHANGE to Russian" >> shots/notes.log
  fi
  # Interests sheet: end state must be Sports/History/Science/Technology/
  # Nature selected and Astronomy off (ds12 left Astronomy on + the other
  # four on, Nature off).
  open_interests_sheet "step-a"
  ensure_chip "Sports" selected true
  ensure_chip "History" selected true
  ensure_chip "Science" selected true
  ensure_chip "Technology" selected true
  ensure_chip "Nature" selected false
  ensure_chip "Astronomy" deselected true
  save_interests "step-a"
  # Feed: wait for cards, then for the Russian reload (target change
  # re-triggers loadFeed via LaunchedEffect(profileTargetName); stale
  # Spanish cards may show first, so poll for Cyrillic up to 60s).
  if ! go_feed; then echo "DS15 ds15-feed NOT ON FEED" >> shots/notes.log; fi
  cyr_ok=0
  for i in $(seq 1 30); do
    if cyrillic_present; then cyr_ok=1; break; fi
    sleep 2
  done
  if [ $cyr_ok -eq 0 ]; then echo "DS15 NO RUSSIAN (CYRILLIC) TITLES AFTER 60s - feed may still show Spanish content" >> shots/notes.log; fi
  n_chips=$(count_feed_chips ds15-feed)
  if [ "$n_chips" -lt 3 ]; then echo "DS15 FEED SHOWS FEWER THAN 3 INTEREST CHIPS ($n_chips/5)" >> shots/notes.log; fi
  log_feed_titles ds15-feed
  shot ds15-feed
  # (b) Same feed, scrolled twice -> new cards.
  swipe_up; sleep 2
  swipe_up; sleep 2
  if ! poll_feed_cards 15; then echo "DS15 ds15-feed-scrolled NOT ON FEED" >> shots/notes.log; fi
  log_feed_titles ds15-feed-scrolled
  shot ds15-feed-scrolled
  # (c) No interests -> "Pick your interests" prompt, only the "All" chip.
  ensure_app; nav_settings; sleep 1
  scroll_to_learning
  open_interests_sheet "step-c"
  ensure_chip "Sports" deselected true
  ensure_chip "History" deselected true
  ensure_chip "Science" deselected true
  ensure_chip "Technology" deselected true
  ensure_chip "Nature" deselected true
  save_interests "step-c"
  if ! go_feed; then echo "DS15 ds15-feed-nointerests NOT ON FEED" >> shots/notes.log; fi
  prompt_ok=0
  for i in $(seq 1 15); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml && grep -qi "Pick your interests" /tmp/ui.xml; then prompt_ok=1; break; fi
    sleep 2
  done
  if [ $prompt_ok -eq 0 ]; then echo "DS15 PICK-YOUR-INTERESTS PROMPT NOT VISIBLE" >> shots/notes.log; fi
  n_chips=$(count_feed_chips ds15-feed-nointerests)
  if [ "$n_chips" -gt 0 ]; then echo "DS15 NO-INTERESTS FEED STILL SHOWS $n_chips INTEREST CHIPS (expected 0, only All)" >> shots/notes.log; fi
  log_feed_titles ds15-feed-nointerests
  shot ds15-feed-nointerests
}
ds12_onboarding
ds13_feed
ds14_feed
ds15_feed
# DS PR 16: the X-style Explore with photos ON and with translated titles.
# Both switches live in Settings > Feed and both default to off, so this block
# flips them, reopens Explore, and puts photos back to off at the end (that is
# the state a new install starts in).
# A Compose Switch has no text of its own: find the label's row, then tap the
# checkable node whose centre is nearest that row.
toggle_switch_near() {
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  xy=$(python3 - "$1" <<'PY2'
import sys, re
x = open('/tmp/ui.xml').read()
needle = sys.argv[1].lower()
label = None
for m in re.finditer(r'<node[^>]*?text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
    if needle in m.group(1).lower():
        label = (int(m.group(2)), int(m.group(3)), int(m.group(4)), int(m.group(5)))
        break
if label is None:
    sys.exit(0)
ly = (label[1] + label[3]) // 2
best = None
for m in re.finditer(r'<node[^>]*?checkable="true"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
    b = (int(m.group(1)), int(m.group(2)), int(m.group(3)), int(m.group(4)))
    cy = (b[1] + b[3]) // 2
    cx = (b[0] + b[2]) // 2
    if best is None or abs(cy - ly) < best[0]:
        best = (abs(cy - ly), cx, cy)
if best is not None and best[0] <= 120:
    print(best[1], best[2])
    sys.exit(0)
print(1000, ly)
PY2
)
  if [ -z "$xy" ]; then return 1; fi
  adb shell input tap $xy; sleep 2
  return 0
}
# Wait for one of the two Feed subtitles, which is how this block proves the
# switch really changed state instead of trusting the tap.
wait_feed_subtitle() {
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -q "$1" /tmp/ui.xml; then return 0; fi
    sleep 2
  done
  return 1
}
# Explore is the Discover tab. Poll for the action row so the shot is taken on
# the feed itself, not on whatever screen the toggles left behind.
open_explore() {
  nav_discover; sleep 2
  for i in $(seq 1 15); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml && grep -qi "Save" /tmp/ui.xml; then return 0; fi
    sleep 2
  done
  return 1
}
ds16_explore_photos() {
  ensure_app; nav_settings; sleep 1
  ok=1
  for i in 1 2 3 4 5; do
    if toggle_switch_near "Load article images"; then ok=0; break; fi
    swipe_up; sleep 1
  done
  if [ $ok -ne 0 ]; then echo "DS16 PHOTO SWITCH NOT FOUND" >> shots/notes.log; fi
  if ! wait_feed_subtitle "Photos load with each article"; then
    echo "DS16 PHOTO SWITCH DID NOT FLIP ON, retrying once" >> shots/notes.log
    toggle_switch_near "Load article images" || true
    if ! wait_feed_subtitle "Photos load with each article"; then
      echo "DS16 PHOTO SWITCH STILL OFF AFTER RETRY" >> shots/notes.log
    fi
  fi
  # The title row can sit below the fold once the photo row has been tapped,
  # so scan for it the same way the photo switch is scanned for.
  ok=1
  for i in 1 2 3 4 5; do
    if toggle_switch_near "Translate article titles"; then ok=0; break; fi
    swipe_up; sleep 1
  done
  if [ $ok -ne 0 ]; then echo "DS16 TITLE SWITCH NOT FOUND" >> shots/notes.log; fi
  if ! wait_feed_subtitle "A translated title appears under the original"; then
    echo "DS16 TITLE SWITCH DID NOT FLIP ON" >> shots/notes.log
  fi
  if ! open_explore; then echo "DS16 ds16-explore-photos-on NOT ON EXPLORE" >> shots/notes.log; fi
  sleep 6
  shot ds16-explore-photos-on
  # The feed only shows a photo when the article itself has a lead image, and
  # the feed order changes on every refresh, so the dark shot is taken several
  # times with a refresh in between and every attempt is kept: whichever one
  # lands on a card with an image is the one that proves the setting.
  set_app_theme Dark || true
  if ! open_explore; then echo "DS16 ds16-dark NOT ON EXPLORE" >> shots/notes.log; fi
  sleep 4
  shot ds16-explore-photos-on-dark
  for i in 2 3 4 5; do
    adb shell input tap 975 412; sleep 6
    shot "ds16-explore-photos-on-dark-$i"
  done
  set_app_theme Light || true
  # Put photos back off: the default a new install starts in.
  ensure_app; nav_settings; sleep 1
  for i in 1 2 3 4 5; do
    if toggle_switch_near "Load article images"; then break; fi
    swipe_up; sleep 1
  done
  if ! wait_feed_subtitle "no photos are downloaded"; then
    echo "DS16 PHOTO SWITCH DID NOT GO BACK OFF" >> shots/notes.log
  fi
  if ! open_explore; then echo "DS16 ds16-explore-photos-off NOT ON EXPLORE" >> shots/notes.log; fi
  sleep 4
  shot ds16-explore-photos-off
}
ds16_explore_photos
# DS PR 17: the three card actions must do something, not just draw. Save has
# to put the article in Reviews and Like has to fill the heart, so this block
# taps both on the first card and photographs the result instead of trusting
# the tap.
ds17_card_actions() {
  ensure_app
  if ! open_explore; then echo "DS17 NOT ON EXPLORE" >> shots/notes.log; fi
  if tap_text "Like" 2; then :; else echo "DS17 LIKE BUTTON NOT FOUND" >> shots/notes.log; fi
  sleep 2
  shot ds17-explore-liked
  # Exact match: the Saved chip in the row above also contains "Save", so a
  # substring tap would toggle the filter instead of saving the card.
  if tap_exact "Save" 2; then :; else echo "DS17 SAVE BUTTON NOT FOUND" >> shots/notes.log; fi
  sleep 3
  shot ds17-explore-saved
  nav_saved; sleep 3
  shot ds17-reviews-saved
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "No saved reviews yet" /tmp/ui.xml; then
      echo "DS17 REVIEWS STILL EMPTY AFTER SAVE" >> shots/notes.log
      break
    fi
    sleep 2
  done
}
ds17_card_actions
# DS PR 18: the Saved chip on Explore lists only saved articles, and saving
# from inside that list unsaves, so the card leaves the list. Both states are
# captured: the list with the article DS17 just saved, then the empty state
# the unsave leaves behind.
ds18_saved_filter() {
  ensure_app
  if ! open_explore; then echo "DS18 NOT ON EXPLORE" >> shots/notes.log; fi
  if tap_text "Saved filter" 3; then :; else echo "DS18 SAVED CHIP NOT FOUND" >> shots/notes.log; fi
  sleep 2
  shot ds18-saved-list
  if tap_exact "Save" 2; then :; else echo "DS18 UNSAVE BUTTON NOT FOUND" >> shots/notes.log; fi
  sleep 3
  shot ds18-saved-empty
}
ds18_saved_filter
# DS PR 19: a search with no hits used to leave the results area blank under
# the search bar, so a dead end looked like a stuck screen. The screen now
# says so and offers a way back.
ds19_no_results() {
  ensure_app
  if ! open_explore; then echo "DS19 NOT ON EXPLORE" >> shots/notes.log; fi
  tap 849 234 2      # clear any leftover query via the search-field X
  sleep 1
  tap 443 233 2
  adb shell input text "zzqxvv"; adb shell input keyevent 66; sleep 8
  shot ds19-discover-empty
  for i in 1 2 3 4 5; do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "No articles found" /tmp/ui.xml; then break; fi
    sleep 2
  done
  grep -qi "No articles found" /tmp/ui.xml || echo "DS19 EMPTY STATE NOT FOUND" >> shots/notes.log
}
ds19_no_results
# --- Bottom bar mockup (branch nav-bar-mockup): the dock follows the list ---
# ds19 leaves a search running on Explore, and the For You feed is the long list
# that can scroll, so clear the query first and wait for the feed.
ensure_app; nav_discover; sleep 2
tap 849 234 2
for i in 1 2 3 4 5 6 7 8 9 10; do
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "For you" /tmp/ui.xml; then break; fi
  sleep 2
done
sleep 1
shot navbar-explore-visible
# Scroll down: the dock should slide away.
adb shell input swipe 540 1500 540 700 300; sleep 1
adb shell input swipe 540 1500 540 700 300; sleep 1
shot navbar-explore-hidden
if grep -q 'Discover Content' shots/navbar-explore-hidden.xml; then
  echo "NAVBAR STILL VISIBLE AFTER SCROLLING DOWN ON EXPLORE" >> shots/notes.log
fi
# Scroll back up: it should come back.
adb shell input swipe 540 700 540 1500 300; sleep 1
shot navbar-explore-restored
if ! grep -q 'Discover Content' shots/navbar-explore-restored.xml; then
  echo "NAVBAR DID NOT RETURN AFTER SCROLLING UP ON EXPLORE" >> shots/notes.log
fi
# Selected-icon states, so the selected and unselected sizes can be compared.
nav_home; sleep 1; shot navbar-icon-home
nav_saved; sleep 1; shot navbar-icon-words
# --- Interests save (branch interests-fix): picking interests and saving must
# show articles for those topics straight away, not an empty feed. The app is
# reset first so the "Pick your interests" prompt is the one a new user sees.
wait_needle() { # $1 = needle, $2 = tries (2s apart)
  for i in $(seq 1 ${2:-15}); do
    timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "$1" /tmp/ui.xml; then return 0; fi
    sleep 2
  done
  return 1
}
# Lowest matching node: the interests sheet's Save sits under the feed cards,
# whose own "Save" buttons are still in the dump, so the first match is wrong.
tap_text_bottom() { # $1 = needle, $2 = settle seconds
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  xy=$(python3 - "$1" <<'PYB'
import re,sys
t=sys.argv[1].lower(); x=open('/tmp/ui.xml',encoding='utf8').read()
best=None
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=(re.search(r' text="([^"]*)"',n) or [0,''])[1].lower()
    cd=(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1].lower()
    if t not in txt and t not in cd: continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
    if not b: continue
    a=list(map(int,b.groups())); cy=(a[1]+a[3])//2
    if best is None or cy>best[1]: best=((a[0]+a[2])//2,cy)
print(("%d %d" % best) if best else "")
PYB
)
  if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi
  echo "NO ELEMENT (bottom): $1" >> shots/notes.log; return 1
}
interests_save() {
  adb shell pm clear $PKG >/dev/null 2>&1; sleep 3
  adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 15
  tap_text "Wait" 2 || true
  tap_text "Browse as guest" 12 || tap 540 2160 12
  if ! wait_needle "Search Wikipedia" 12; then
    echo "INTERESTS: never reached Discover after the reset" >> shots/notes.log
    return 0
  fi
  if ! wait_needle "Pick your interests" 12; then
    echo "NO ELEMENT: Pick your interests prompt (interests capture)" >> shots/notes.log
    shot interests-no-prompt
    return 0
  fi
  shot interests-before
  tap_text "Pick your interests" 4
  sleep 3
  for t in Sports History Science Astronomy; do tap_exact "$t" 2 || true; done
  sleep 2
  timeout 25 adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  timeout 20 adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  echo "INTERESTS selected nodes in the sheet: $(grep -o 'selected="true"' /tmp/ui.xml | wc -l)" >> shots/notes.log
  shot interests-selected
  if tap_text_bottom "Save" 4; then
    sleep 2; shot interests-after-save-2s
    sleep 10; shot interests-after-save-12s
    adb logcat -d -s FeedDebug:D > shots/feed-debug.txt 2>/dev/null || true
    if grep -q "No articles yet" shots/interests-after-save-12s.xml; then
      echo "INTERESTS: feed still empty 12s after Save" >> shots/notes.log
    else
      echo "INTERESTS: feed has articles 12s after Save" >> shots/notes.log
    fi
    grep "FeedDebug" shots/feed-debug.txt >> shots/notes.log 2>/dev/null || true
  else
    echo "NO ELEMENT: Save in the interests sheet" >> shots/notes.log
  fi
}
interests_save

# Launcher icon: the app info page draws the app icon with the system mask, so
# this shot shows the adaptive icon, and on Android 13+ the monochrome layer.
adb shell am start -a android.settings.APPLICATION_DETAILS_SETTINGS -d "package:$PKG" >/dev/null 2>&1
sleep 4
shot launcher-icon
adb shell input keyevent 4; sleep 1
adb logcat -d '*:W' | grep -E "com.aistudio|AndroidRuntime|FATAL|storyreader" > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true

# DS PR 11: no-op re-trigger — PR-run publish step hit a ci-artifacts push race; no functional change.
# re-run marker: 1

# rerun: clean window after the main and PR runs published
# rerun 3: queue drained, deck run is the only publisher
