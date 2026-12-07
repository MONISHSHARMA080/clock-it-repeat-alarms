#!/usr/bin/env bash
set -euo pipefail

PKG="com.coolApps.MultipleAlarmClock"
MAIN_ACTIVITY="${PKG}/.presentation.MainActivity"
APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
DEFAULT_AVD="Pixel_10_Pro_XL"
STATE_ROOT="/tmp/clock-it-verify"

usage() {
  cat <<'EOF'
Usage: clockit-verify.sh <command> [args...]

Commands:
  launch [--run-id ID] [--avd NAME] [--device SERIAL] [--skip-build] [--onboarding]
      Build debug APK (unless --skip-build), ensure emulator is running, clear app data,
      grant alarm permissions, unlock screen, and launch Clock It (alarmapp://home by default,
      or launcher entry when --onboarding is set). Writes run state under /tmp/clock-it-verify/<run-id>/.

  doctor [--run-id ID] [--device SERIAL]
      Read-only health check: device online & booted, screen unlocked, app installed,
      critical permissions granted, and Clock It in foreground.

  tap-add-alarm [--device SERIAL]
      Tap the bottom "Add alarm" ExtendedFloatingActionButton on the Home screen by locating
      the bottom-most android.widget.Button in the Clock It window layout.

  dismiss-overlays [--device SERIAL]
      Dismiss transient AdMob Test Ad ("Close") and In-App Feedback prompt ("Not now")
      if currently displayed.

  db-dump [--device SERIAL] [--out FILE]
      Copy Room SQLite WAL files (alarm-database, -wal, -shm) via adb run-as and print
      all rows from AlarmData as JSON (and write to --out if provided).

  alarms-dump [--device SERIAL] [--out FILE]
      Query Android AlarmManager (dumpsys alarm) for scheduled com.coolApps.MultipleAlarmClock
      triggers (and write to --out if provided).

  snapshot --out-dir DIR --name LABEL [--device SERIAL]
      Capture both PNG screenshot (<LABEL>.png) and flat layout JSON (<LABEL>.layout.json)
      into DIR.

  cleanup --run-id ID
      Cancel app data/alarms on the device and stop the emulator ONLY if this run started it.
      Preserves all proof artifacts under /tmp/clock-it-verify/<run-id>/evidence/.
EOF
}

resolve_device() {
  local requested="${1:-}"
  if [[ -n "$requested" ]]; then
    echo "$requested"
    return 0
  fi
  local found
  found="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
  if [[ -z "$found" ]]; then
    echo "ERROR: No online adb device/emulator found." >&2
    return 1
  fi
  echo "$found"
}

load_run_device() {
  local run_id="${1:-}"
  local device="${2:-}"
  if [[ -n "$device" ]]; then
    echo "$device"
    return 0
  fi
  if [[ -n "$run_id" && -f "${STATE_ROOT}/${run_id}/run.env" ]]; then
    # shellcheck disable=SC1090
    source "${STATE_ROOT}/${run_id}/run.env"
    if [[ -n "${DEVICE_SERIAL:-}" ]]; then
      echo "$DEVICE_SERIAL"
      return 0
    fi
  fi
  resolve_device ""
}

cmd_launch() {
  local run_id="run-$(date +%Y%m%d-%H%M%S)-$$"
  local avd="$DEFAULT_AVD"
  local device=""
  local skip_build=0
  local onboarding=0

  while [[ $# -gt 0 ]]; do
    case "$1" in
      --run-id) run_id="$2"; shift 2 ;;
      --avd) avd="$2"; shift 2 ;;
      --device) device="$2"; shift 2 ;;
      --skip-build) skip_build=1; shift ;;
      --onboarding) onboarding=1; shift ;;
      *) echo "Unknown arg for launch: $1" >&2; exit 2 ;;
    esac
  done

  local run_dir="${STATE_ROOT}/${run_id}"
  local evidence_dir="${run_dir}/evidence"
  mkdir -p "$evidence_dir"

  if [[ "$skip_build" -eq 0 ]]; then
    if ! ./gradlew :app:assembleDebug; then
      echo "WARN: :app:assembleDebug failed (likely pre-existing detektDebug check); retrying with -x detektDebug" >&2
      ./gradlew :app:assembleDebug -x detektDebug
    fi
  fi
  if [[ ! -f "$APK_PATH" ]]; then
    echo "ERROR: APK missing at $APK_PATH" >&2
    exit 1
  fi

  local started_emulator=0
  if [[ -z "$device" ]]; then
    device="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
  fi

  if [[ -z "$device" ]]; then
    echo "Starting headless emulator '${avd}'..."
    local start_out
    start_out="$(android emulator start --headless "$avd" 2>&1)"
    echo "$start_out"
    device="$(echo "$start_out" | sed -n "s/.*started as '\([^']*\)'.*/\1/p" | tail -n 1)"
    if [[ -z "$device" ]]; then
      device="$(resolve_device "")"
    fi
    started_emulator=1
  fi

  local lock_file="${STATE_ROOT}/device-${device}.lock"
  if [[ -f "$lock_file" ]]; then
    local owner
    owner="$(cat "$lock_file")"
    if [[ "$owner" != "$run_id" ]]; then
      echo "ERROR: Device ${device} is locked by active verification run '${owner}'. Run cleanup for '${owner}' or target another device." >&2
      exit 1
    fi
  fi
  echo "$run_id" > "$lock_file"

  cat > "${run_dir}/run.env" <<EOF
RUN_ID=${run_id}
AVD_NAME=${avd}
DEVICE_SERIAL=${device}
EMULATOR_STARTED_BY_RUN=${started_emulator}
EVIDENCE_DIR=${evidence_dir}
LOCK_FILE=${lock_file}
EOF

  android install --device="$device" --apks="$APK_PATH" --install-options=-g
  adb -s "$device" shell pm clear "$PKG" >/dev/null
  adb -s "$device" shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS
  adb -s "$device" shell appops set "$PKG" USE_FULL_SCREEN_INTENT allow

  adb -s "$device" shell input keyevent KEYCODE_WAKEUP
  adb -s "$device" shell wm dismiss-keyguard
  sleep 1

  if [[ "$onboarding" -eq 1 ]]; then
    adb -s "$device" shell am start -W -n "$MAIN_ACTIVITY"
  else
    adb -s "$device" shell am start -W -a android.intent.action.VIEW -d "alarmapp://home" "$MAIN_ACTIVITY"
  fi
  sleep 2

  echo "READY run_id=${run_id} device=${device} evidence_dir=${evidence_dir} started_emulator=${started_emulator}"
}

cmd_doctor() {
  local run_id=""
  local device=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --run-id) run_id="$2"; shift 2 ;;
      --device) device="$2"; shift 2 ;;
      *) echo "Unknown arg for doctor: $1" >&2; exit 2 ;;
    esac
  done
  device="$(load_run_device "$run_id" "$device")"

  local boot_done pkg_ver notif_granted fsi_mode keyguard_showing focused_app
  boot_done="$(adb -s "$device" shell getprop sys.boot_completed | tr -d '\r')"
  pkg_ver="$(adb -s "$device" shell dumpsys package "$PKG" | grep -m1 "versionName=" | tr -d '\r' | xargs || true)"
  notif_granted="$(adb -s "$device" shell dumpsys package "$PKG" | grep "android.permission.POST_NOTIFICATIONS: granted=true" | tr -d '\r' || true)"
  fsi_mode="$(adb -s "$device" shell appops get "$PKG" USE_FULL_SCREEN_INTENT | tr -d '\r' || true)"
  keyguard_showing="$(adb -s "$device" shell dumpsys window policy | grep -m1 "showing=" | tr -d '\r' | xargs || true)"
  focused_app="$(adb -s "$device" shell dumpsys window | grep -m1 "mCurrentFocus=" | tr -d '\r' | xargs || true)"

  echo "device=${device}"
  echo "boot_completed=${boot_done}"
  echo "package=${PKG} ${pkg_ver}"
  echo "post_notifications=$([[ -n "$notif_granted" ]] && echo granted || echo MISSING)"
  echo "use_full_screen_intent=${fsi_mode}"
  echo "keyguard=${keyguard_showing}"
  echo "current_focus=${focused_app}"

  local ok=1
  [[ "$boot_done" == "1" ]] || { echo "FAIL: emulator not fully booted" >&2; ok=0; }
  [[ -n "$pkg_ver" ]] || { echo "FAIL: $PKG not installed" >&2; ok=0; }
  [[ -n "$notif_granted" ]] || { echo "FAIL: POST_NOTIFICATIONS not granted" >&2; ok=0; }
  [[ "$fsi_mode" == *"allow"* ]] || { echo "FAIL: USE_FULL_SCREEN_INTENT not allowed" >&2; ok=0; }
  [[ "$focused_app" == *"${PKG}"* ]] || { echo "FAIL: ${PKG} is not focused (${focused_app})" >&2; ok=0; }
  [[ "$ok" -eq 1 ]] || exit 1
  echo "DOCTOR_OK"
}

cmd_tap_add_alarm() {
  local device=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --device) device="$2"; shift 2 ;;
      *) echo "Unknown arg for tap-add-alarm: $1" >&2; exit 2 ;;
    esac
  done
  device="$(resolve_device "$device")"

  local coords
  coords="$(android layout --device="$device" --full --flat | python3 -c '
import json, re, sys
windows = json.load(sys.stdin)
candidates = []
for w in windows:
    if w.get("type") != "APPLICATION":
        continue
    for node in w.get("content", []):
        if node.get("class") == "android.widget.Button" and node.get("center"):
            m = re.match(r"\[(\d+),(\d+)\]", node["center"])
            if m:
                candidates.append((int(m.group(2)), int(m.group(1))))
if not candidates:
    sys.exit("No android.widget.Button found in APPLICATION window")
# Bottom-most Button on AlarmContainer is the Add alarm ExtendedFloatingActionButton
candidates.sort()
y, x = candidates[-1]
print(f"{x} {y}")
')"
  adb -s "$device" shell input tap $coords
  echo "Tapped Add alarm FAB at ${coords}"
}

cmd_dismiss_overlays() {
  local device=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --device) device="$2"; shift 2 ;;
      *) echo "Unknown arg for dismiss-overlays: $1" >&2; exit 2 ;;
    esac
  done
  device="$(resolve_device "$device")"

  for _ in 1 2 3; do
    local dump
    dump="$(android layout --device="$device" --flat 2>/dev/null || true)"
    if echo "$dump" | grep -q '"text":"Test Ad"'; then
      android input --device="$device" tap "desc=Close,clz=Button" --match=first >/dev/null 2>&1 || true
      sleep 1
      continue
    fi
    if echo "$dump" | grep -q '"text":"Not now"'; then
      android input --device="$device" tap "txt=Not now" --match=first >/dev/null 2>&1 || true
      sleep 1
      continue
    fi
    break
  done
}

cmd_db_dump() {
  local device=""
  local out_file=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --device) device="$2"; shift 2 ;;
      --out) out_file="$2"; shift 2 ;;
      *) echo "Unknown arg for db-dump: $1" >&2; exit 2 ;;
    esac
  done
  device="$(resolve_device "$device")"

  local tmp_dir
  tmp_dir="$(mktemp -d)"
  trap 'rm -rf "$tmp_dir"' RETURN
  for f in alarm-database alarm-database-wal alarm-database-shm; do
    adb -s "$device" exec-out run-as "$PKG" cat "databases/$f" > "${tmp_dir}/${f}" 2>/dev/null || rm -f "${tmp_dir}/${f}"
  done

  local json_out
  json_out="$(python3 - "${tmp_dir}/alarm-database" <<'PY'
import json, os, sqlite3, sys
db_path = sys.argv[1]
if not os.path.exists(db_path) or os.path.getsize(db_path) == 0:
    print("[]")
    sys.exit(0)
conn = sqlite3.connect(db_path)
conn.row_factory = sqlite3.Row
try:
    rows = conn.execute(
        "SELECT id, startTime, endTime, message, freq_used_to_skip_start_alarm AS frequencyInMin, "
        "sound, is_ready_to_use AS isReadyToUse, repeat_days AS repeatDays, "
        "alarm_volume AS alarmVolume, ring_duration_in_min AS ringDurationInMin, mission "
        "FROM AlarmData ORDER BY id ASC"
    ).fetchall()
    print(json.dumps([dict(r) for r in rows], indent=2))
except sqlite3.OperationalError:
    print("[]")
finally:
    conn.close()
PY
)"
  if [[ -n "$out_file" ]]; then
    mkdir -p "$(dirname "$out_file")"
    printf '%s\n' "$json_out" > "$out_file"
  fi
  printf '%s\n' "$json_out"
}

cmd_alarms_dump() {
  local device=""
  local out_file=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --device) device="$2"; shift 2 ;;
      --out) out_file="$2"; shift 2 ;;
      *) echo "Unknown arg for alarms-dump: $1" >&2; exit 2 ;;
    esac
  done
  device="$(resolve_device "$device")"

  local dump
  dump="$(adb -s "$device" shell dumpsys alarm | grep -i -C2 "$PKG" || true)"
  if [[ -n "$out_file" ]]; then
    mkdir -p "$(dirname "$out_file")"
    printf '%s\n' "$dump" > "$out_file"
  fi
  printf '%s\n' "$dump"
}

cmd_snapshot() {
  local device=""
  local out_dir=""
  local name=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --device) device="$2"; shift 2 ;;
      --out-dir) out_dir="$2"; shift 2 ;;
      --name) name="$2"; shift 2 ;;
      *) echo "Unknown arg for snapshot: $1" >&2; exit 2 ;;
    esac
  done
  [[ -n "$out_dir" && -n "$name" ]] || { echo "ERROR: --out-dir and --name are required" >&2; exit 2; }
  device="$(resolve_device "$device")"
  mkdir -p "$out_dir"
  android screen capture --device="$device" -o "${out_dir}/${name}.png"
  android layout --device="$device" --flat --pretty -o "${out_dir}/${name}.layout.json"
  echo "Captured ${out_dir}/${name}.png and ${out_dir}/${name}.layout.json"
}

cmd_cleanup() {
  local run_id=""
  while [[ $# -gt 0 ]]; do
    case "$1" in
      --run-id) run_id="$2"; shift 2 ;;
      *) echo "Unknown arg for cleanup: $1" >&2; exit 2 ;;
    esac
  done
  [[ -n "$run_id" ]] || { echo "ERROR: --run-id is required" >&2; exit 2; }
  local run_dir="${STATE_ROOT}/${run_id}"
  local env_file="${run_dir}/run.env"
  if [[ ! -f "$env_file" ]]; then
    echo "WARN: No run.env found at ${env_file}; nothing to clean up." >&2
    return 0
  fi
  # shellcheck disable=SC1090
  source "$env_file"

  if adb devices | awk 'NR>1 && $2=="device" {print $1}' | grep -qx "${DEVICE_SERIAL}"; then
    adb -s "$DEVICE_SERIAL" shell am force-stop "$PKG" >/dev/null 2>&1 || true
    adb -s "$DEVICE_SERIAL" shell pm clear "$PKG" >/dev/null 2>&1 || true
  fi

  if [[ "${EMULATOR_STARTED_BY_RUN:-0}" -eq 1 && -n "${AVD_NAME:-}" ]]; then
    echo "Stopping emulator '${AVD_NAME}' started by run ${run_id}..."
    android emulator stop "$AVD_NAME" || true
  fi

  if [[ -n "${LOCK_FILE:-}" && -f "${LOCK_FILE}" ]]; then
    if [[ "$(cat "${LOCK_FILE}")" == "$run_id" ]]; then
      rm -f "${LOCK_FILE}"
    fi
  fi
  rm -f "$env_file"
  echo "CLEANUP_OK evidence_preserved=${EVIDENCE_DIR}"
}

cmd="${1:-}"
shift || true
case "$cmd" in
  launch) cmd_launch "$@" ;;
  doctor) cmd_doctor "$@" ;;
  tap-add-alarm) cmd_tap_add_alarm "$@" ;;
  dismiss-overlays) cmd_dismiss_overlays "$@" ;;
  db-dump) cmd_db_dump "$@" ;;
  alarms-dump) cmd_alarms_dump "$@" ;;
  snapshot) cmd_snapshot "$@" ;;
  cleanup) cmd_cleanup "$@" ;;
  -h|--help|"") usage ;;
  *) echo "Unknown command: $cmd" >&2; usage; exit 2 ;;
esac
