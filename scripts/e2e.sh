#!/usr/bin/env bash
PKG=com.aistudio.storyreader.fklpwq.lab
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
# Cold start measurement (lab): 7 samples in the same run, so one sample's
# ~40% run-to-run swing on the CI emulator does not decide anything. After
# the APK is installed and before the tour starts, loop 7 times:
# force-stop, sleep 2, timed launch, capture TotalTime + WaitTime. No
# screenshots during the loop and no UI dependency. shots/cold-start.txt
# gets one "TotalTime: <ms>" line per sample (7 lines, in order) plus a
# final "MEDIAN: <ms>" line; the first line keeps the old format so
# nothing that reads the file breaks. The component must be the fully
# qualified activity ($PKG/com.example.MainActivity): the ".MainActivity"
# shorthand resolves against the applicationId, but the Activity lives in
# package com.example, so $PKG/.MainActivity does not exist and the launch
# (and the TotalTime grep) silently produced an empty file. After the loop
# the app is left running on Explore and the tour continues as before.
: > shots/cold-start.txt
TT_ALL=()
TOTALS=()
WAITS=()
for s in 1 2 3 4 5 6 7; do
  adb shell am force-stop $PKG
  sleep 2
  OUT=$(adb shell am start -W -n "$PKG/com.example.MainActivity" 2>&1 || true)
  TT=$(echo "$OUT" | grep -E "TotalTime" | grep -oE "[0-9]+" | head -n 1 || true)
  WT=$(echo "$OUT" | grep -E "WaitTime" | grep -oE "[0-9]+" | head -n 1 || true)
  if [ -n "$TT" ]; then
    echo "TotalTime: $TT" >> shots/cold-start.txt
    TT_ALL+=("$TT")
    TOTALS+=("$TT")
  else
    echo "TotalTime: NOT MEASURED (launch failed)" >> shots/cold-start.txt
    TT_ALL+=("?")
  fi
  if [ -n "$WT" ]; then WAITS+=("$WT"); else WAITS+=("?"); fi
done
if [ ${#TOTALS[@]} -gt 0 ]; then
  MEDIAN=$(printf '%s\n' "${TOTALS[@]}" | sort -n | sed -n "$(( (${#TOTALS[@]} + 1) / 2 ))p")
else
  MEDIAN="NOT MEASURED"
fi
echo "MEDIAN: $MEDIAN" >> shots/cold-start.txt
echo "COLD START TotalTime: $(IFS=,; echo "${TT_ALL[*]}") | WaitTime: $(IFS=,; echo "${WAITS[*]}") | MEDIAN TotalTime: $MEDIAN" >> shots/notes.log
# Startup trace: what the cold-start time goes into (activity display
# times + process starts), appended to the log.
echo "COLD START TRACE:" >> shots/notes.log
adb logcat -d -v time 2>/dev/null | grep -E "Displayed|ActivityTaskManager.*Displayed|Start proc" >> shots/notes.log || true
adb shell screenrecord --time-limit 170 /sdcard/run.mp4 &
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1; sleep 30
tap() { adb shell input tap $1 $2; sleep ${3:-3}; }
# Tab tap by label (content-desc or visible text), restricted to the bottom
# tab-bar region (centre y >= 2000). The LabTabBar (Milestone 1) replaced
# the stock NavigationBar, and the old coordinate taps (NAVY=2155) miss it,
# so the tour never left Explore. An exact label match in the bottom region
# is the tab itself; content matches for the same word sit higher up and
# cannot win. Falls back to any exact match if no bottom match is found.
find_tab_xy() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  python3 - "$1" <<'PY'
import re,sys
t=sys.argv[1].lower().strip(); x=open('/tmp/ui.xml',encoding='utf8').read()
best=None
for m in re.finditer(r'<node[^>]*>',x):
    n=m.group(0)
    txt=(re.search(r' text="([^"]*)"',n) or [0,''])[1].strip().lower()
    cd=(re.search(r'content-desc="([^"]*)"',n) or [0,''])[1].strip().lower()
    if txt==t or cd==t:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n)
        if b:
            a=list(map(int,b.groups())); cx=(a[0]+a[2])//2; cy=(a[1]+a[3])//2
            if cy>=2000:
                print(cx,cy); sys.exit(0)
            if best is None:
                best=(cx,cy)
if best:
    print(best[0],best[1])
PY
}
tap_tab() { xy=$(find_tab_xy "$1"); if [ -n "$xy" ]; then adb shell input tap $xy; sleep ${2:-3}; return 0; fi; echo "NO TAB: $1" >> shots/notes.log; return 1; }
# Bottom tabs by label (Explore, Home, Reading, Reviews, Settings). Order is
# Explore, Home, Reading, Reviews, Settings — do not reorder.
nav_discover() { tap_tab "Explore" 3; }
nav_home() { tap_tab "Home" 3; }
nav_feed() { tap_tab "Reading" 3; }
nav_saved() { tap_tab "Reviews" 3; }
nav_settings() { tap_tab "Settings" 3; }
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
    # Lab entry flow: the app lands straight on Explore (no login screen),
    # so there is no "Continue as Guest" step — just wait for Explore.
    for i in 1 2 3; do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
      sleep 5
    done
  fi
}
# Lab entry flow: the app launches straight onto Explore (the login /
# onboarding gates are skipped in the lab build), so there is no
# "Continue as Guest" step. Wait for Explore ("Search Wikipedia") to be
# on screen, then the tour proceeds as before.
for i in 1 2 3; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  if grep -qi "Search Wikipedia" /tmp/ui.xml; then break; fi
  echo "Explore not on screen after launch (try $i), waiting" >> shots/notes.log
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
# Lab Milestone 1: the five rebuilt screens in Light, the reader (Light),
# then the same five in Dark. Runs last so the earlier tour steps have
# already loaded the feed (a story exists for the Reading tab and the
# reader card). The lab tab bar keeps the stock tap coordinates.
lab1() {
  # Poll the UI dump for $1, up to $2 seconds (2s interval). Returns 0/1.
  lab1_poll() {
    local text="$1"
    local tries=$(( ${2:-15} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "$text" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Poll until the reader header no longer shows "Translating", up to $1 s.
  lab1_poll_reader() {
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
  # Poll until the feed has rendered its content: at least one card, or
  # the explicit empty/error state. A card carries its source label as a
  # TextView ("Wikipedia" / "Global Voices" / "Wikisource"); the search
  # placeholder is "Search Wikipedia", so the exact text="..." match does
  # NOT hit it. Accepting the empty/error state too means a genuinely
  # empty feed still shoots its true state instead of hanging.
  lab1_poll_feed_cards() {
    local tries=$(( ${1:-60} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -q 'text="Wikipedia"\|text="Global Voices"\|text="Wikisource"' /tmp/ui.xml; then return 0; fi
      if grep -qi "No articles yet" /tmp/ui.xml; then return 0; fi
      if grep -q 'text="Retry"' /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Poll until the reader opened: the translating header or a sentence
  # card ("CARD #1") is visible. Either proves the article opened and we
  # left Explore. Returns 1 if we never left Explore (empty feed, missed
  # tap), so the caller can skip the shot instead of photographing Explore
  # as the reader.
  lab1_poll_reader_open() {
    local tries=$(( ${1:-60} / 2 ))
    local i
    for i in $(seq 1 $tries); do
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if grep -qi "Translating\|CARD #" /tmp/ui.xml; then return 0; fi
      sleep 2
    done
    return 1
  }
  # Scroll a list back to the top (3x swipe down) so the large title shows.
  lab1_top() {
    local i
    for i in 1 2 3; do adb shell input swipe 540 600 540 1700 400; sleep 1; done
  }
  # The five tab shots for one theme. $1 = "" (light) or "-dark".
  # Each poll waits for a string that is ONLY on that screen (not the tab
  # bar): the tab labels themselves ("Reviews", "Explore", "Settings") are
  # always visible, so polling for them passes on the wrong screen.
  lab1_tabs() {
    local suffix="$1"
    ensure_app; nav_home; sleep 2; lab1_top
    if ! lab1_poll "Library" 15; then echo "LAB1 lab1-home$suffix NOT ON HOME" >> shots/notes.log; fi
    shot "lab1-home$suffix"
    ensure_app; nav_feed; sleep 2; lab1_top
    if ! lab1_poll "Go Home" 15; then echo "LAB1 lab1-reading$suffix NOT ON FEED" >> shots/notes.log; fi
    shot "lab1-reading$suffix"
    # The feed hides the bottom nav: tap Go Home (by content-desc) to
    # return to Discover before the next tab tap.
    tap_exact "Go Home" 2
    ensure_app; nav_saved; sleep 2; lab1_top
    if ! lab1_poll "Categories\|Saved reviews is empty" 15; then echo "LAB1 lab1-reviews$suffix NOT ON REVIEWS" >> shots/notes.log; fi
    shot "lab1-reviews$suffix"
    ensure_app; nav_discover; sleep 2
    if ! lab1_poll "For you" 15; then echo "LAB1 lab1-explore$suffix NOT ON EXPLORE" >> shots/notes.log; fi
    # Wait for the first card (or the explicit empty/error state) before
    # shooting: "For you" appears the moment the feed UI composes, long
    # before the network returns, so shooting right after it photographs
    # a blank grid.
    if ! lab1_poll_feed_cards 60; then echo "LAB1 lab1-explore$suffix FEED NEVER LOADED" >> shots/notes.log; fi
    shot "lab1-explore$suffix"
    # LABFEED probe (light only): tap the Technology chip and see whether
    # a topic feed fills while "All" stays blank. If Technology shows cards
    # and All does not, the bug is in the interests/trending branch of
    # fetchFeedInitialBatch, not in every source.
    if [ -z "$suffix" ]; then
      tap_exact "Technology" 3
      sleep 8
      shot lab1-explore-topic
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      topic_cards=$(grep -o -E 'text="(Wikipedia|Global Voices|Wikisource)"' /tmp/ui.xml | wc -l)
      echo "LAB1 lab1-explore-topic TECHNOLOGY cards=$topic_cards" >> shots/notes.log
    fi
    ensure_app; nav_settings; sleep 2; lab1_top
    if ! lab1_poll "Account" 15; then echo "LAB1 lab1-settings$suffix NOT ON SETTINGS" >> shots/notes.log; fi
    shot "lab1-settings$suffix"
  }
  # Open the first feed card by its title's uiautomator bounds, not a fixed
  # coordinate: scroll the grid to the top, read the first card title from
  # the dump, tap the centre of its bounds. One retry if the reader did
  # not open (still on Explore). Returns 0 when we left Explore.
  lab1_open_first_card() {
    local attempt xy
    for attempt in 1 2; do
      lab1_top
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      xy=$(python3 - <<'PY'
import re
x = open('/tmp/ui.xml', encoding='utf8').read()
# The first card title is the first text below the chips row (y >= 900):
# a card lays out title, excerpt, then the source label, so the topmost
# text in the card is its title. Skip the known chrome strings and the
# 2-letter language tags (ES, EN, ...).
skip = {"for you", "search wikipedia", "demo mode", "wikipedia", "global voices", "wikisource", "all", "explore", "home", "reading", "reviews", "settings"}
for m in re.finditer(r'<node[^>]*>', x):
    n = m.group(0)
    txt = (re.search(r' text="([^"]*)"', n) or [0, ''])[1].strip()
    if not txt:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b:
        continue
    a = list(map(int, b.groups()))
    if a[1] < 900 or a[1] > 2100:
        continue
    if txt.lower() in skip:
        continue
    if re.fullmatch(r'[A-Z]{2}', txt):
        continue
    print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
    break
PY
)
      if [ -n "$xy" ]; then
        adb shell input tap $xy; sleep 3
      else
        echo "LAB1 lab1-reader NO CARD TITLE FOUND (attempt $attempt)" >> shots/notes.log
      fi
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
      adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
      if ! grep -qi "For you" /tmp/ui.xml; then return 0; fi
      echo "LAB1 lab1-reader STILL ON EXPLORE after tap (attempt $attempt)" >> shots/notes.log
    done
    return 1
  }

  # Light: five tabs, then the reader.
  lab1_tabs ""
  # Reader (light): open the first "For you" card, wait for translation.
  # Wait for the feed to have a card first, or the tap lands on empty
  # space and the reader never opens.
  ensure_app; nav_discover; sleep 2
  if ! lab1_poll "For you" 30; then echo "LAB1 lab1-reader NOT ON FEED" >> shots/notes.log; fi
  if ! lab1_poll_feed_cards 60; then echo "LAB1 lab1-reader FEED NEVER LOADED" >> shots/notes.log; fi
  lab1_open_first_card
  # Wait for the article to open (translating header or a sentence card)
  # before waiting for translation to finish: if the tap missed and we
  # are still on Explore, there is no "Translating" text, so the old
  # poll passed instantly and the shot photographed Explore as the reader.
  if ! lab1_poll_reader_open 60; then
    echo "LAB1 lab1-reader NEVER OPENED (still on Explore)" >> shots/notes.log
  else
    if ! lab1_poll_reader 240; then echo "LAB1 lab1-reader STILL TRANSLATING" >> shots/notes.log; fi
    sleep 2
    shot lab1-reader
  fi
  adb shell input keyevent 4; sleep 2
  # Dark: same five tabs, then restore Light.
  set_app_theme Dark
  lab1_tabs "-dark"
  set_app_theme Light
}
ds12_onboarding
ds13_feed
ds14_feed
lab1
adb logcat -d '*:W' | grep -E "com.aistudio|AndroidRuntime|FATAL|storyreader" > shots/logcat-errors.txt
adb logcat -d -s AndroidRuntime:E > shots/crash.log
# LABFEED: full logcat with timestamps, so the LABFEED diagnostics from the
# app are published to ci-artifacts-lab for the run to be read directly.
adb logcat -d -v time > shots/logcat.txt
sleep 5; adb pull /sdcard/run.mp4 shots/run.mp4 || true

# DS PR 11: no-op re-trigger — PR-run publish step hit a ci-artifacts push race; no functional change.

