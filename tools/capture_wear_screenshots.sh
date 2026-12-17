#!/usr/bin/env bash
# Play Store screenshots of the Wear OS Aim page (454x454, square, opaque, the app's screen only).
# Needs a running Wear OS emulator (e.g. wearos_large_round) with the debug watch app installed
# (./gradlew :wear:installDebug). The debug-only ScreenshotActivity shows the real Aim page fed one sample message
# in the AimWristMessage wire format: LA1|sent|pan|tilt|separation|state|below|zenith|night|target.
#
#   tools/capture_wear_screenshots.sh PlayStore/screenshots/wear [emulator-5554]
set -euo pipefail
out=${1:?output directory}
serial=${2:-}
adb_cmd=(adb)
if [ -n "$serial" ]; then adb_cmd+=(-s "$serial"); fi
mkdir -p "$out"
"${adb_cmd[@]}" shell settings put system screen_off_timeout 600000

shot() {
  "${adb_cmd[@]}" shell input keyevent KEYCODE_WAKEUP
  "${adb_cmd[@]}" shell "am start -W -S -n net.kuecker.lodestar/.wear.ScreenshotActivity --es message '$2'" >/dev/null
  sleep 6
  "${adb_cmd[@]}" exec-out screencap -p > "$out/$1.png"
}

shot 1-aim-far 'LA1|1|-24|12|26.8|far|0|0|0|Orion Nebula'
shot 2-aim-close 'LA1|2|3.5|-1.2|3.7|close|0|0|0|Andromeda Galaxy'
shot 3-on-target 'LA1|3|0.1|0.05|0.1|onTarget|0|0|0|Orion Nebula'
shot 4-night 'LA1|4|12|5|13|far|0|0|1|Pleiades'
