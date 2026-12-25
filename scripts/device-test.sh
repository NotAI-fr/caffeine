#!/usr/bin/env bash
# Uses the installed app on a real or emulated phone the way a person would, and
# checks that the screen really stays on. Needs adb and one connected device.
# Usage: scripts/device-test.sh path/to/app.apk [folder for screenshots]
set -euo pipefail

apk=$1
shots=${2:-device-test}
mkdir -p "$shots"
app=fr.notai.caffeine
tile="custom($app/.CaffeineTile)"

step() { echo "== $*"; }
fail() {
    echo "FAILED: $*"
    adb exec-out screencap -p > "$shots/failure.png" || true
    dump || true
    cat "$shots/ui.xml" || true
    adb logcat -d | grep -E 'caffeine|AndroidRuntime' | tail -40 || true
    exit 1
}
shot() { adb exec-out screencap -p > "$shots/$1.png"; }

# wait_for <seconds> <command...>: retries until the command succeeds.
wait_for() {
    local end=$((SECONDS + $1))
    shift
    until "$@"; do
        ((SECONDS < end)) || return 1
        sleep 1
    done
}
awake() { [[ $(adb shell dumpsys power) == *mWakefulness=Awake* ]]; }
asleep() { ! awake; }
lock_held() { [[ $(adb shell dumpsys power) == *"'caffeine:screen'"* ]]; }
running() { [[ $(adb shell dumpsys activity services $app) == *KeepAwakeService* ]]; }
is_on() { lock_held && running; }
is_off() { ! lock_held && ! running; }

dump() {
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 &&
        adb exec-out cat /sdcard/ui.xml | sed 's/<node/\n<node/g' > "$shots/ui.xml"
}
# find <regex>: puts the centre of the first match for its text or description in $x and $y.
find_text() {
    dump || return 1
    local line
    line=$(grep -iE "(text|content-desc)=\"($1)\"" "$shots/ui.xml" | head -1) || return 1
    [[ $line =~ bounds=\"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\] ]] || return 1
    x=$(((BASH_REMATCH[1] + BASH_REMATCH[3]) / 2))
    y=$(((BASH_REMATCH[2] + BASH_REMATCH[4]) / 2))
}
see() { wait_for 20 find_text "$1" || fail "'$1' is not on the screen"; }
tap() { see "$1"; adb shell input tap $x $y; }
hold() { see "$1"; adb shell input swipe $x $y $x $y 1500; }
# Opens quick settings on the page that has the tile. New tiles land on the last page.
open_panel() {
    adb shell cmd statusbar expand-settings
    sleep 2
    local page
    for page in 1 2 3; do
        find_text "Caffeine.*|.*min left.*" && return
        adb shell input swipe 650 700 70 700 250
        sleep 2
    done
    fail "the tile is not in quick settings"
}
close_panel() { adb shell cmd statusbar collapse; sleep 1; }
wake() { adb shell input keyevent WAKEUP; adb shell wm dismiss-keyguard; sleep 2; }
screen_timeout() { adb shell settings put system screen_off_timeout "$1"; }

adb install -r "$apk"
adb shell settings put global stay_on_while_plugged_in 0
adb shell settings put secure doze_enabled 0
screen_timeout 600000
wake

step "The app's button adds the tile"
adb shell am start -W -n $app/.MainActivity > /dev/null
see "Add tile"
shot 1-app
tap "Add tile"
wait_for 20 find_text "Do not add tile" || fail "the phone did not offer to add the tile"
shot 2-add-tile
tap "Add tile"
added() { [[ $(adb shell settings get secure sysui_qs_tiles) == *"$tile"* ]]; }
wait_for 20 added || fail "the tile was not added"
see "Tile added"
adb shell input keyevent HOME

step "With Caffeine off, the screen turns off by itself"
is_off || fail "something runs while it is off"
screen_timeout 15000
wake
wait_for 40 asleep || fail "the screen never turned off, so this phone can't prove anything"

step "Tapping the tile keeps the screen on, with the app closed"
wake
open_panel
tap "Caffeine.*"
wait_for 10 is_on || fail "a tap did not turn it on"
see "Caffeine on.*"
shot 3-tile-on
close_panel
sleep 45
awake || fail "the screen turned off"

step "The power button turns it off"
adb shell input keyevent POWER
wait_for 10 asleep || fail "the power button did not turn the screen off"
wait_for 10 is_off || fail "it is still on after the power button"
sleep 5
asleep || fail "the screen came back on"
wake
is_off || fail "it came back on with the screen"

step "Holding the tile opens the popup, and 5 min starts a timer"
screen_timeout 60000
open_panel
hold "Caffeine.*"
see "Keep screen on"
sleep 1
shot 4-popup
tap "5 min"
wait_for 10 is_on || fail "5 min did not turn it on"
open_panel
see "[45] min left.*"
shot 5-tile-timer

step "Tapping the tile again turns it off"
tap "[345] min left.*"
wait_for 10 is_off || fail "a second tap did not turn it off"

step "A custom time of 1 minute ends by itself"
hold "Caffeine.*"
tap "Custom"
see "45"
sleep 1
shot 6-popup-custom
adb shell input tap $x $y
sleep 1
adb shell input keyevent MOVE_END DEL DEL DEL
adb shell input text 1
tap "Start"
started=$SECONDS
wait_for 10 is_on || fail "the custom time did not turn it on"
screen_timeout 15000
sleep $((50 - (SECONDS - started)))
is_on || fail "it ended early"
awake || fail "the screen turned off early"
wait_for 25 is_off || fail "it did not end after 1 minute"
wait_for 30 asleep || fail "the screen stayed on after the time ran out"

if adb logcat -d | grep -A5 'FATAL EXCEPTION' | grep -q "$app"; then fail "the app crashed"; fi
echo "ALL PASSED"
