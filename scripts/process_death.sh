#!/usr/bin/env bash
set -euo pipefail

PKG=purenav.app
ACTIVITY=$PKG/.MainActivity
SCALES="window_animation_scale transition_animation_scale animator_duration_scale"

fail() { echo "FAIL: $*" >&2; exit 1; }

command -v adb >/dev/null || fail "adb is not on PATH"
[[ "$(adb get-state 2>/dev/null || true)" == device ]] || fail "no device: connect one, or set ANDROID_SERIAL if there are several"

declare -A saved
for s in $SCALES; do saved[$s]=$(adb shell settings get global "$s" | tr -d '\r'); done
restore() {
    for s in $SCALES; do
        if [[ "${saved[$s]}" == null ]]; then adb shell settings delete global "$s" >/dev/null; else adb shell settings put global "$s" "${saved[$s]}"; fi
    done
}
trap restore EXIT
for s in $SCALES; do adb shell settings put global "$s" 0; done

adb shell pm list packages "$PKG" | tr -d '\r' | grep -qx "package:$PKG" || fail "$PKG is not installed: run gradle :app:installDebug"

if [[ $# -ge 1 ]]; then
    ID=$1
else
    OUT=$(adb shell content query --uri content://media/external/images/media --projection _id | tr -d '\r')
    ID=$(awk -F'_id=' 'NF>1 { sub(/[^0-9].*/, "", $2); print $2; exit }' <<<"$OUT")
fi
[[ "$ID" =~ ^[0-9]+$ ]] || fail "no photo id: the device has no photos, or pass one as the first argument"

dump() { adb exec-out uiautomator dump /dev/tty; }
viewer_shown() { dump | grep -Eq "content-desc=\"Photo $ID, [0-9]+ [^v]"; }
shown_id() { dump | grep -oE 'content-desc="Photo [0-9]+, [0-9]+ [^v]' | grep -oE '[0-9]+' | head -n 1 || true; }
swipe() { adb shell input swipe $((WIDTH * $1 / 100)) $((HEIGHT / 2)) $((WIDTH * $2 / 100)) $((HEIGHT / 2)) 200; sleep 1; }
grid_shown() { dump | grep -Eq 'content-desc="Photo [0-9]+("|, [0-9]+ versions)'; }
pid() { adb shell pidof "$PKG" | tr -d '\r' || true; }

adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACTIVITY" -a android.intent.action.VIEW -d "https://pureapp.example/photo/$ID" >/dev/null
sleep 2
viewer_shown || fail "the link did not open photo $ID (is gallery access granted in full?)"

SIZE=$(adb shell wm size | tr -d '\r' | grep -oE '[0-9]+x[0-9]+' | tail -n 1)
[[ -n "$SIZE" ]] || fail "could not read the screen size"
WIDTH=${SIZE%x*}
HEIGHT=${SIZE#*x}
LINKED=$ID
for direction in "80 20" "20 80"; do
    swipe $direction
    ID=$(shown_id)
    [[ -n "$ID" ]] || fail "no photo is on the screen after a swipe from photo $LINKED"
    [[ "$ID" == "$LINKED" ]] || break
done
[[ "$ID" != "$LINKED" ]] || echo "NOTE: no swipe led away from photo $ID, so only the linked photo is checked (is it the only one?)"
PID_BEFORE=$(pid)

adb shell input keyevent KEYCODE_HOME
sleep 1
adb shell am kill "$PKG"
sleep 1
[[ -z "$(pid)" ]] || fail "the process survived am kill"

adb shell am start -W -n "$ACTIVITY" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER >/dev/null
sleep 2
PID_AFTER=$(pid)
[[ -n "$PID_BEFORE" && -n "$PID_AFTER" && "$PID_BEFORE" != "$PID_AFTER" ]] || fail "expected a new process, got '$PID_BEFORE' then '$PID_AFTER'"

viewer_shown || fail "photo $ID was not restored after process death"

adb shell input keyevent KEYCODE_BACK
sleep 1
grid_shown || fail "the grid was not under the restored photo"

echo "OK: photo $ID restored after process death, grid underneath"
