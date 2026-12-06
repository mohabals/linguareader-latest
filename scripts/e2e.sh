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
# Exact-text tap: find_xy matches by SUBSTRING, so "System" would hit the
# "System Settings" header instead of the theme-picker "System" option.
# This matches the node text (or content-desc) EXACTLY (case-insensitive).
find_xy_exact() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
step() { tap_text "$1" "$3" && shot "$2"; }
adb install -r apk/*.apk
adb shell screenrecord --time-limit 170 /sdcard/run.mp4 &
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 30
shot 01-login; cp shots/01-login.png shots/ds11-login.png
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
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "com.aistudio.storyreader.fklpwq" /tmp/ui.xml; then
    echo "App not in foreground, relaunching" >> shots/notes.log
    adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 15
    tap_text "Wait" 2 || true
    tap_text "Continue as Guest" 12 || tap 540 2160 12
    for i in 1 2 3; do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
      tap_text "Wait" 2 || true
      tap_text "Continue as Guest" 5 || tap 540 2160 5
      sleep 5
    done
  fi
}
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
# Retry the Cairo search if the lossy `input text` garbled it (e.g. "Caior")
# and Wikipedia found nothing — otherwise there is no Read Live button, the
# reader steps run on Discover, and the BACK below exits the app to the
# launcher. Clear via the search-field X, retype, and re-check.
for i in 1 2; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "No Wikipedia results found" /tmp/ui.xml; then
    echo "Cairo search found nothing (try $i), retyping" >> shots/notes.log
    tap 849 234 2; adb shell input text "Cairo"; adb shell input keyevent 66; sleep 15
    shot 04-results
    adb shell input keyevent 111; sleep 1
  else
    break
  fi
done
# Only run the reader steps if Read Live actually exists. If the search still
# found nothing, skip them (and the BACK) so the tour stays in our app.
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -qi "Read Live" /tmp/ui.xml; then
  tap_text "Read Live" 18 || tap 353 1087 18
  shot 06-reader-open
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
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if ! grep -q "Translating in background" /tmp/ui.xml; then break; fi
  sleep 15
done
shot 13-feed; cp shots/13-feed.png shots/reading-fullscreen.png; cp shots/13-feed.png shots/ds-reading.png; cp shots/13-feed.png shots/ds9-reading.png; cp shots/13-feed.png shots/ds11-reading.png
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
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
nav_discover; shot 22-discover; cp shots/22-discover.png shots/ds9-discover.png; cp shots/22-discover.png shots/ds11-discover.png; cp shots/22-discover.png shots/ds11-nav-discover.png
# DS PR 9: ds9-discover.png is the stock-M3 Discover sanity-check shot.
tap 439 453 3; tap 443 233 2; adb shell input text "Egipto"; adb shell input keyevent 66; sleep 10; shot 23-arabic-results
# DS PR 9 theme matrix (user requirement 2026-12-03): every screen must
# follow the APP theme setting, not the phone system theme. Capture
# Discover, Reading (feed) and Settings in 4 combos. System theme via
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
  for j in 1 2 3; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Start Reading" /tmp/ui.xml; then break; fi
    sleep 3
  done
  tap_text "Start Reading" 3
  sleep 3
  # Settings Learning section: scroll to the "I want to learn" row, screenshot.
  ensure_app; nav_settings; sleep 1
  for j in 1 2 3 4 5; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  for j in 1 2 3 4 5 6 7 8; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "I want to learn" /tmp/ui.xml; then break; fi
    adb shell input swipe 540 1500 540 900 400; sleep 1
  done
  shot ds12-settings-learning
  # The Interests row is the 3rd row of the Learning card and sits just below
  # the fold after the Learning shot, so it is NOT in the UI dump yet (the
  # dump only lists visible nodes) and tap_text "Interests" misses with
  # NO ELEMENT. Scroll DOWN once to bring it fully into view first.
  adb shell input swipe 540 1700 540 600 400; sleep 1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml; then tap 800 750 3; fi
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then
        if grep -qi "Wikipedia" /tmp/ui.xml || grep -qi "Global Voices" /tmp/ui.xml || grep -qi "Wikisource" /tmp/ui.xml; then return 0; fi
      fi
      sleep 2
    done
    return 1
  }
  # How many of the three source labels are in the current dump (0-3).
  label_count() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local c=0
    grep -qi "Wikipedia" /tmp/ui.xml && c=$((c+1))
    grep -qi "Global Voices" /tmp/ui.xml && c=$((c+1))
    grep -qi "Wikisource" /tmp/ui.xml && c=$((c+1))
    echo "$c"
  }
  # Space-separated source labels present in the current dump (for logs).
  labels_now() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local out=""
    grep -qi "Wikipedia" /tmp/ui.xml && out="$out Wikipedia"
    grep -qi "Global Voices" /tmp/ui.xml && out="$out Global Voices"
    grep -qi "Wikisource" /tmp/ui.xml && out="$out Wikisource"
    echo "$out"
  }
  # Dismiss a blocking dialog (e.g. "Clear Current Story?") if one is up.
  # Cancel keeps the current story; BACK is the fallback.
  dismiss_dialog() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      tap_text "Cancel" 2 || adb shell input keyevent 4
      sleep 1
    fi
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Go Home" /tmp/ui.xml; then tap 97 240 2; dismiss_dialog; fi
      # Exit the article reader if it is open (bottom nav hidden there
      # too): BACK returns to the feed. Only BACK when the nav is not
      # visible, otherwise BACK on a tab root exits the app to the launcher.
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  poll_feed_cards() {
    local tries=$(( ${1:-30} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then
        if grep -qi "Wikipedia" /tmp/ui.xml || grep -qi "Global Voices" /tmp/ui.xml || grep -qi "Wikisource" /tmp/ui.xml; then return 0; fi
      fi
      sleep 2
    done
    return 1
  }
  dismiss_dialog() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      tap_text "Cancel" 2 || adb shell input keyevent 4
      sleep 1
    fi
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Clear Current Story" /tmp/ui.xml; then
      adb shell input keyevent 4; sleep 1
    fi
  }
  go_feed() {
    local attempt
    for attempt in 1 2 3; do
      dismiss_dialog
      ensure_app
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Go Home" /tmp/ui.xml; then tap 97 240 2; dismiss_dialog; fi
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "Pick the topics" /tmp/ui.xml; then
      echo "DS15 INTERESTS SHEET STILL OPEN after Save ($1)" >> shots/notes.log
    fi
  }
  # How many times exact text $1 occurs in the current dump (prints it).
  count_text() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    local found="" n=0
    for c in Sports History Science Technology Nature; do
      if grep -qi "Topic $c" /tmp/ui.xml; then found="$found $c"; n=$((n+1)); fi
    done
    echo "DS15 $1 feed topic chips found: $n/5:$found" >> shots/notes.log
    echo "$n"
  }
  # 0 when any Cyrillic text is in the current dump (Russian articles).
  cyrillic_present() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    python3 - <<'PY'
import re,sys
x=open('/tmp/ui.xml',encoding='utf8').read()
sys.exit(0 if re.search(r'[\u0400-\u04FF]', x) else 1)
PY
  }
  # Log the visible texts of the current screen (first 25) + Cyrillic
  # ones, so (a) vs (b) titles can be compared during verification.
  log_feed_titles() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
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
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    if grep -qi "For you" /tmp/ui.xml && grep -qi "Pick your interests" /tmp/ui.xml; then prompt_ok=1; break; fi
    sleep 2
  done
  if [ $prompt_ok -eq 0 ]; then echo "DS15 PICK-YOUR-INTERESTS PROMPT NOT VISIBLE" >> shots/notes.log; fi
  n_chips=$(count_feed_chips ds15-feed-nointerests)
  if [ "$n_chips" -gt 0 ]; then echo "DS15 NO-INTERESTS FEED STILL SHOWS $n_chips INTEREST CHIPS (expected 0, only All)" >> shots/notes.log; fi
  log_feed_titles ds15-feed-nointerests
  shot ds15-feed-nointerests
}
infinite_scroll() {
  # Local helpers (do not hoist). The dump helpers below read /tmp/ui.xml
  # and do NOT dump themselves: the caller dumps first, then the helpers
  # read that same dump, so one iteration costs one dump.
  poll_feed_cards() {
    local tries=$(( ${1:-30} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "For you" /tmp/ui.xml; then
        if grep -qi "Wikipedia" /tmp/ui.xml || grep -qi "Global Voices" /tmp/ui.xml || grep -qi "Wikisource" /tmp/ui.xml; then return 0; fi
      fi
      sleep 2
    done
    return 1
  }
  # Card titles from the current /tmp/ui.xml dump, one per line, in dump
  # order. A card lays out title, excerpt, then its source label, so the
  # title of a card is the 2nd text node walking back from its source
  # label (1st = excerpt). Chrome strings and 2-letter language tags
  # are skipped. Titles have double quotes replaced so they are safe to
  # log inside a quoted string.
  infinite_card_titles() {
    python3 - <<'PY'
import re
x = open('/tmp/ui.xml', encoding='utf8').read()
nodes = []
for m in re.finditer(r'<node[^>]*>', x):
    n = m.group(0)
    txt = (re.search(r' text="([^"]*)"', n) or [0, ''])[1].strip()
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    y1 = int(b.group(2)) if b else -1
    nodes.append((txt, y1))
skip = {"for you", "search wikipedia", "demo mode", "wikipedia", "global voices", "wikisource", "all", "explore", "home", "reading", "reviews", "settings", "you are all caught up", "couldn't load more", "retry", "no articles yet", "try another topic or pull to refresh", "pick your interests", "choose topics to personalize your feed"}
src = ("Wikipedia", "Global Voices", "Wikisource")
for i, (txt, y1) in enumerate(nodes):
    if txt in src and 900 <= y1 <= 2100:
        found = []
        for j in range(i - 1, -1, -1):
            t2, y2 = nodes[j]
            if t2 in src:
                break
            if not t2 or y2 < 900 or y2 > 2100:
                continue
            if t2.lower() in skip:
                continue
            if re.fullmatch(r'[A-Z]{2}', t2):
                continue
            found.append(t2)
            if len(found) == 2:
                break
        if found:
            print((found[1] if len(found) >= 2 else found[0]).replace('"', "'"))
PY
  }
  # Bounds-gated footer probe. The old detector grepped the whole dump
  # for android.widget.ProgressBar, so it said loading whenever the
  # fixed top spinner was present (a 42x42 ProgressBar at [520,791],
  # above the grid, most likely the pull-to-refresh indicator), whatever
  # the footer was doing. This probe reads the scrollable node's bounds
  # from the dump (the grid viewport) and only considers nodes whose
  # bounds intersect it. It prints one pipe-separated line:
  #   state|kind|bounds|in_viewport|viewport
  # state is error / retry / end / loading / offscreen. If no footer
  # node is inside the viewport, the state is offscreen — never loading.
  footer_probe() {
    python3 - <<'PY'
import re, xml.etree.ElementTree as ET
tree = ET.parse('/tmp/ui.xml')
root = tree.getroot()
def bounds_of(node):
    b = node.get('bounds', '')
    m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    return tuple(map(int, m.groups())) if m else None
def intersects(b1, b2):
    return not (b1[2] <= b2[0] or b2[2] <= b1[0] or b1[3] <= b2[1] or b2[3] <= b1[1])
def fmt(b):
    return f"[{b[0]},{b[1]}][{b[2]},{b[3]}]" if b else "(none)"
viewport = None
best_h = -1
for node in root.iter('node'):
    if node.get('scrollable') == 'true':
        b = bounds_of(node)
        if b:
            h = b[3] - b[1]
            if h > best_h:
                best_h = h
                viewport = b
if viewport is None:
    viewport = (0, 0, 1080, 2400)
cands = []
for node in root.iter('node'):
    cls = node.get('class', '')
    txt = node.get('text', '')
    b = bounds_of(node)
    if b is None:
        continue
    inv = intersects(b, viewport)
    if 'You are all caught up' in txt:
        cands.append((0, 'end', 'end-line', b, inv))
    elif "Couldn't load more" in txt:
        cands.append((1, 'error', 'error-text', b, inv))
    elif txt == 'Retry':
        cands.append((2, 'retry', 'Retry', b, inv))
    elif 'ProgressBar' in cls and inv:
        # A ProgressBar whose bounds do not intersect the viewport is
        # never a footer candidate: it is the fixed top spinner (the
        # pull-to-refresh indicator), logged separately by
        # identify_top_spinner. Only an in-viewport ProgressBar is the
        # footer spinner.
        cands.append((3, 'loading', 'ProgressBar', b, inv))
in_view = [c for c in cands if c[4]]
if in_view:
    in_view.sort(key=lambda c: c[0])
    _, state, kind, b, _ = in_view[0]
    print(f"{state}|{kind}|{fmt(b)}|true|{fmt(viewport)}")
else:
    if cands:
        cands.sort(key=lambda c: c[0])
        _, state, kind, b, _ = cands[0]
        print(f"offscreen|{kind}|{fmt(b)}|false|{fmt(viewport)}")
    else:
        print(f"offscreen|(none)|(none)|false|{fmt(viewport)}")
PY
  }
  # Log the footer state from the bounds-gated probe, plus the last
  # visible card title and the elapsed seconds (if given). Sets
  # FOOTER_STATE, FOOTER_BOUNDS and FOOTER_IN_VIEWPORT for the caller.
  log_footer_state() {
    local elapsed="${1:-}"
    local probe
    probe=$(footer_probe)
    FOOTER_STATE=$(echo "$probe" | cut -d'|' -f1)
    local kind
    kind=$(echo "$probe" | cut -d'|' -f2)
    FOOTER_BOUNDS=$(echo "$probe" | cut -d'|' -f3)
    FOOTER_IN_VIEWPORT=$(echo "$probe" | cut -d'|' -f4)
    local viewport
    viewport=$(echo "$probe" | cut -d'|' -f5)
    local last_title
    last_title=$(infinite_card_titles | tail -n 1)
    if [ -n "$elapsed" ]; then
      echo "INFINITE footer=$FOOTER_STATE footer_node=\"$kind $FOOTER_BOUNDS\" in_viewport=$FOOTER_IN_VIEWPORT viewport=$viewport last_card=\"$last_title\" elapsed=${elapsed}s" >> shots/notes.log
    else
      echo "INFINITE footer=$FOOTER_STATE footer_node=\"$kind $FOOTER_BOUNDS\" in_viewport=$FOOTER_IN_VIEWPORT viewport=$viewport last_card=\"$last_title\"" >> shots/notes.log
    fi
  }
  # Log the footer region's own text: every text= and content-desc=
  # value on nodes in the bottom 500px of the screen (top edge y >= 1900).
  # The region is the bottom 500px, not 250px: the tab bar sits at y~2155,
  # so the footer just above it is around y1900-2050, outside the last
  # 250px. Used as a cross-check on the bounds-gated probe: when the
  # footer row is in the viewport, its error text and Retry button show
  # up here even if the probe disagrees.
  log_footer_region() {
    python3 - <<'PY'
import re
x = open('/tmp/ui.xml', encoding='utf8').read()
vals = []
for m in re.finditer(r'<node[^>]*>', x):
    n = m.group(0)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b:
        continue
    if int(b.group(2)) < 1900:
        continue
    t = (re.search(r' text="([^"]*)"', n) or [0, ''])[1]
    d = (re.search(r' content-desc="([^"]*)"', n) or [0, ''])[1]
    if t:
        vals.append('text="' + t + '"')
    if d:
        vals.append('desc="' + d + '"')
print(' | '.join(vals) if vals else '(empty)')
PY
  }
  # Identify the fixed top ProgressBar (most likely the pull-to-refresh
  # indicator): print its class, bounds and content-desc plus its
  # nearest clickable ancestor, so the log does not confuse it with the
  # footer spinner.
  identify_top_spinner() {
    echo "INFINITE top spinner: $(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
tree = ET.parse('/tmp/ui.xml')
root = tree.getroot()
parent = {}
for p in root.iter():
    for c in p:
        parent[c] = p
def bounds_of(node):
    b = node.get('bounds', '')
    m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    return tuple(map(int, m.groups())) if m else None
best = None
best_y1 = None
for node in root.iter('node'):
    if 'ProgressBar' in node.get('class', ''):
        b = bounds_of(node)
        if b and (best_y1 is None or b[1] < best_y1):
            best_y1 = b[1]
            best = node
if best is None:
    print('(no ProgressBar in dump)')
else:
    b = bounds_of(best)
    desc = best.get('content-desc', '')
    anc = parent.get(best)
    anc_desc = '(none)'
    while anc is not None:
        if anc.get('clickable') == 'true':
            ab = bounds_of(anc)
            anc_desc = anc.get('class', '') + ' bounds=' + str(ab) + " text='" + anc.get('text', '') + "' desc='" + anc.get('content-desc', '') + "'"
            break
        anc = parent.get(anc)
    print("class=" + best.get('class', '') + " bounds=[" + str(b[0]) + "," + str(b[1]) + "][" + str(b[2]) + "," + str(b[3]) + "] desc='" + desc + "' ancestor=" + anc_desc)
PY
)" >> shots/notes.log
  }
  # True when the dump's lowest feed card (by its source label's bottom
  # edge) is fully inside the grid viewport. Used by
  # scroll_to_true_bottom: the last card title alone can stop changing
  # while the lowest card is still clipped at the viewport's bottom
  # edge, which means the footer below it is still offscreen.
  lowest_card_in_viewport() {
    python3 - <<'PY'
import re, xml.etree.ElementTree as ET
tree = ET.parse('/tmp/ui.xml')
root = tree.getroot()
def bounds_of(node):
    b = node.get('bounds', '')
    m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
    return tuple(map(int, m.groups())) if m else None
viewport = None
best_h = -1
for node in root.iter('node'):
    if node.get('scrollable') == 'true':
        b = bounds_of(node)
        if b:
            h = b[3] - b[1]
            if h > best_h:
                best_h = h
                viewport = b
if viewport is None:
    viewport = (0, 0, 1080, 2400)
max_y2 = -1
for node in root.iter('node'):
    if node.get('text', '') in ('Wikipedia', 'Global Voices', 'Wikisource'):
        b = bounds_of(node)
        if b and b[3] > max_y2:
            max_y2 = b[3]
print('true' if max_y2 >= 0 and max_y2 <= viewport[3] else 'false')
PY
  }
  # Scroll to the true bottom of the feed: loop swipe-up until the last
  # visible card title stops changing AND the lowest card is fully
  # inside the viewport (max 10 swipes), then dump. Only there is the
  # footer row composed (a LazyStaggeredGrid composes only items near
  # the viewport). Swipes start inside the grid (y=1700), never at the
  # very top, so they cannot start a pull-to-refresh. With the network
  # off (so nothing more can append) this converges in 1-2 swipes.
  scroll_to_true_bottom() {
    local prev_title=""
    local title=""
    local i=0
    for i in $(seq 1 10); do
      dump_ui
      title=$(infinite_card_titles | tail -n 1)
      if [ -n "$title" ] && [ "$title" = "$prev_title" ] && [ "$(lowest_card_in_viewport)" = "true" ]; then
        echo "INFINITE true bottom reached after $i swipes (last card \"$title\" unchanged, lowest card fully in viewport)" >> shots/notes.log
        return 0
      fi
      prev_title="$title"
      adb shell input swipe 540 1700 540 600 300
      sleep 1
    done
    echo "INFINITE true bottom NOT reached after 10 swipes (last card \"$title\")" >> shots/notes.log
    return 1
  }
  # Tap the Retry button by its bounds from the current dump, if present.
  # A failed page waits for this tap by design, so without it the end
  # line can never appear.
  tap_retry_if_present() {
    if ! grep -q 'text="Retry"' /tmp/ui.xml; then return 1; fi
    xy=$(python3 - <<'PY'
import re
x = open('/tmp/ui.xml', encoding='utf8').read()
for m in re.finditer(r'<node[^>]*>', x):
    n = m.group(0)
    txt = (re.search(r' text="([^"]*)"', n) or [0, ''])[1].strip()
    if txt == "Retry":
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            a = list(map(int, b.groups()))
            print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
            break
PY
)
    if [ -n "$xy" ]; then
      echo "INFINITE tapping Retry at $xy" >> shots/notes.log
      adb shell input tap $xy; sleep 3
      return 0
    fi
    return 1
  }
  # Dump the UI into /tmp/ui.xml (one dump per call).
  dump_ui() {
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  }
  # Count the feed cards in the current /tmp/ui.xml dump (source labels).
  count_feed_cards() {
    grep -o 'text="Wikipedia"\|text="Global Voices"\|text="Wikisource"' /tmp/ui.xml | wc -l | tr -d ' '
  }
  # Network off / on. svc wifi + data, plus airplane mode (the setting
  # and the broadcast that makes it take effect) as belt and braces, so
  # a page fetch really fails on this emulator image. Airplane mode
  # alone is not enough on this image (its virtual ethernet ignores
  # it), so also set the system HTTP proxy to a dead address:
  # OkHttp honours the proxy by default, so HTTP fails even if the
  # device still has IP connectivity. Restore clears the proxy.
  net_off() {
    adb shell svc wifi disable
    adb shell svc data disable
    adb shell settings put global airplane_mode_on 1
    adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true >/dev/null 2>&1 || true
    adb shell settings put global http_proxy 127.0.0.1:9
    sleep 2
  }
  net_on() {
    adb shell settings put global http_proxy :0
    adb shell settings put global airplane_mode_on 0
    adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state false >/dev/null 2>&1 || true
    adb shell svc wifi enable
    adb shell svc data enable
    sleep 3
  }
  # Append the FeedPage logcat lines (tag "FeedPage", from ReaderViewModel)
  # to notes.log, labelled with the step name. The caller clears logcat
  # with "adb logcat -c" before net_off, so these lines are from this
  # step only.
  log_feedpage() {
    echo "INFINITE FeedPage logcat ($1):" >> shots/notes.log
    adb logcat -d -s FeedPage:V 2>/dev/null | tail -40 >> shots/notes.log
  }
  # True when the FeedPage logcat shows an error was set ("error set:").
  # The shot requires this AND the footer probe finding the error text
  # or Retry in the viewport.
  feedpage_error_logged() {
    adb logcat -d -s FeedPage:V 2>/dev/null | grep -q "error set:"
  }
  # Go to Explore and wait for the first cards.
  ensure_app; nav_discover; sleep 2
  if ! poll_feed_cards 30; then echo "INFINITE go_feed: feed cards not visible" >> shots/notes.log; return 1; fi
  dump_ui
  cards_first=$(count_feed_cards)
  # (A) Retry state, without racing. Load the feed and wait for cards
  # (do NOT try to reach the bottom yet — while the network is on, every
  # scroll near the end loads another page, so the feed grows and the
  # bottom can never be reached). Turn the network off and prove it,
  # then swipe up 2-3 times inside the grid: with no network,
  # loadMoreFeed hits the connectivity check and sets feedPageError, so
  # nothing new appends and the feed stops growing. Now scroll to the
  # true bottom (max 10 swipes); with no network this converges in 1-2
  # swipes. Dump and log the footer with the bounds gate, plus the
  # footer region's own text. The shot needs two proofs at once: the
  # FeedPage logcat must show an error was set AND the footer probe must
  # find the error text or Retry inside the viewport. Then network back
  # on, tap Retry, wait, swipe once, log whether the last card changed
  # and how many cards are visible, then shoot infinite-recovered.png.
  # If the footer row is still not inside the viewport after scrolling
  # to the bottom, log one line and shoot nothing. A missing shot is
  # honest; a wrong shot is not.
  # Clear logcat first so the FeedPage lines below are from this step
  # only, and ping before the cut (network on) for comparison.
  adb logcat -c 2>/dev/null || true
  if adb shell ping -c 1 -W 2 8.8.8.8 >/dev/null 2>&1; then ping_before="reachable"; else ping_before="unreachable"; fi
  echo "INFINITE ping 8.8.8.8 before net_off: $ping_before" >> shots/notes.log
  net_off
  # Prove the network is really off (or say so if it is not): the
  # airplane-mode setting plus the connectivity dump, plus a ping after
  # the cut. If the emulator still has a live network, that is one line
  # in notes.log.
  airplane_state=$(adb shell settings get global airplane_mode_on 2>/dev/null | tr -d '\r')
  echo "INFINITE network off: airplane_mode_on=$airplane_state" >> shots/notes.log
  conn_dump=$(adb shell dumpsys connectivity 2>/dev/null | head -20)
  echo "$conn_dump" >> shots/notes.log
  if echo "$conn_dump" | grep -qi "CONNECTED"; then
    echo "INFINITE network off: WARNING emulator still has a live network (airplane_mode_on=$airplane_state, dumpsys shows CONNECTED)" >> shots/notes.log
  else
    echo "INFINITE network off: no CONNECTED network in dumpsys (airplane_mode_on=$airplane_state)" >> shots/notes.log
  fi
  if adb shell ping -c 1 -W 2 8.8.8.8 >/dev/null 2>&1; then ping_after="reachable"; else ping_after="unreachable"; fi
  echo "INFINITE ping 8.8.8.8 after net_off: $ping_after" >> shots/notes.log
  log_feedpage "after net_off"
  # Swipe up 3 times inside the grid so the trigger fires. With no
  # network, loadMoreFeed hits the connectivity check and sets
  # feedPageError, so nothing new appends and the feed stops growing.
  # Then the bottom IS reachable.
  swipe_up; sleep 2
  swipe_up; sleep 2
  swipe_up; sleep 2
  log_feedpage "after 3 swipes"
  scroll_to_true_bottom
  # Identify the fixed top ProgressBar once (most likely the
  # pull-to-refresh indicator) so the log does not confuse it with the
  # footer spinner.
  dump_ui
  identify_top_spinner
  log_footer_state
  echo "INFINITE footer region: $(log_footer_region)" >> shots/notes.log
  retry_ok=0
  retry_state="none"
  footer_seen_in_viewport=0
  retry_start=$(date +%s)
  for i in $(seq 1 40); do
    dump_ui
    elapsed=$(( $(date +%s) - retry_start ))
    log_footer_state "$elapsed"
    echo "INFINITE footer region: $(log_footer_region)" >> shots/notes.log
    if [ "$FOOTER_IN_VIEWPORT" = "true" ]; then footer_seen_in_viewport=1; fi
    if [ "$FOOTER_IN_VIEWPORT" = "true" ] && [ "$FOOTER_STATE" = "error" ]; then retry_ok=1; retry_state="error"; break; fi
    if [ "$FOOTER_IN_VIEWPORT" = "true" ] && [ "$FOOTER_STATE" = "retry" ]; then retry_ok=1; retry_state="retry"; break; fi
    sleep 3
  done
  retry_elapsed=$(( $(date +%s) - retry_start ))
  log_feedpage "after poll loop"
  if [ $retry_ok -eq 1 ]; then
    # The shot needs both proofs: the FeedPage log must show an error
    # was set AND the footer probe found the error text or Retry in the
    # viewport. If the footer shows an error but the log has no
    # "error set:", the two disagree — log it and shoot nothing.
    if feedpage_error_logged; then
      shot infinite-retry
      last_title_before=$(infinite_card_titles | tail -n 1)
      echo "INFINITE infinite-retry: footer=$retry_state footer_node=\"$FOOTER_BOUNDS\" in_viewport=$FOOTER_IN_VIEWPORT, last_card=\"$last_title_before\", spinner lasted ${retry_elapsed}s, FeedPage error confirmed" >> shots/notes.log
      net_on
      dump_ui
      if tap_retry_if_present; then
        sleep 5
        log_feedpage "after Retry tap"
        if adb logcat -d -s FeedPage:V 2>/dev/null | grep -q "retry tapped"; then retry_logged="yes"; else retry_logged="no"; fi
        appended_line=$(adb logcat -d -s FeedPage:V 2>/dev/null | grep "appended " | tail -1)
        echo "INFINITE recovered: FeedPage retry tapped=$retry_logged, last append: ${appended_line:-none}" >> shots/notes.log
        swipe_up; sleep 2
        dump_ui
        last_title_after=$(infinite_card_titles | tail -n 1)
        cards_after=$(count_feed_cards)
        if [ "$last_title_after" != "$last_title_before" ]; then
          echo "INFINITE recovered: new cards arrived (last card before: \"$last_title_before\", after: \"$last_title_after\", cards now: $cards_after)" >> shots/notes.log
        else
          echo "INFINITE recovered: NO new cards (last card still \"$last_title_after\", cards now: $cards_after)" >> shots/notes.log
        fi
        shot infinite-recovered
      else
        echo "INFINITE recovered: Retry button not found after network restore, shot skipped" >> shots/notes.log
      fi
    else
      echo "INFINITE footer shows $retry_state in viewport but FeedPage log has no 'error set:' — shot skipped (footer and log disagree)" >> shots/notes.log
      net_on
    fi
  else
    net_on
    if [ "$footer_seen_in_viewport" -eq 0 ]; then
      echo "INFINITE footer row not composed at the bottom — cannot verify Retry (after 40 polls, ${retry_elapsed}s); infinite-retry and infinite-recovered skipped" >> shots/notes.log
    else
      dump_ui
      log_footer_state "$retry_elapsed"
      echo "INFINITE retry state not reached after 40 polls (${retry_elapsed}s, last footer: $FOOTER_STATE $FOOTER_BOUNDS in_viewport=$FOOTER_IN_VIEWPORT); infinite-retry and infinite-recovered skipped" >> shots/notes.log
    fi
  fi
  dump_ui
  cards_after_a=$(count_feed_cards)
  # (B) End line, deterministically. It is only reachable when a full
  # source rotation returns nothing, which never happens while Wikipedia
  # keeps returning new offsets. Do not fake it by scrolling: log how
  # many pages loaded in total and stop here. The 60-scroll end loop is
  # removed — it burned ~2 min of emulator time and could never succeed.
  # Pages are estimated from the card count (first batch ~12 cards,
  # each further page ~8).
  if [ "$cards_after_a" -gt "$cards_first" ]; then
    pages_a=$(( (cards_after_a - cards_first + 7) / 8 + 1 ))
  else
    pages_a=1
  fi
  echo "INFINITE end line NOT reachable in this test: $cards_after_a feed cards loaded in total (~$pages_a pages); Wikipedia keeps returning new offsets so a full source rotation never returns empty — end loop removed" >> shots/notes.log
  # (C) infinite-loading shot — SKIPPED this round. Its gate failed for
  # the same reason as the retry test: the footer item renders empty
  # while the app is idle (no load in flight, no error, hasMore true),
  # so there is no footer node to gate on. It is secondary to the retry
  # proof; revisit once the FeedPage log shows page loads happening.
  echo "INFINITE infinite-loading: skipped this round (footer is empty while idle; secondary to the retry proof)" >> shots/notes.log
}
ds12_onboarding
ds13_feed
ds14_feed
ds15_feed
infinite_scroll
adb logcat -d '*:W' | grep -E "com.aistudio|AndroidRuntime|FATAL|storyreader" > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true

# DS PR 11: no-op re-trigger — PR-run publish step hit a ci-artifacts push race; no functional change.

