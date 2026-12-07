---
name: verify-clock-it
description: "Drive and verify the Clock It Android app (com.coolApps.MultipleAlarmClock) end to end on an Android emulator using android CLI, adb, Room SQLite DB inspection, and AlarmManager dumps. Use when proving UI flows, repeating alarm scheduling/chaining, onboarding, or settings behavior after changes."
---

# Verify Clock It

Drive the real **Clock It** Jetpack Compose Android app (`com.coolApps.MultipleAlarmClock`) on a local Android emulator (`Pixel_10_Pro_XL`, 10 GB data partition) and prove behavior with UI layout dumps, screenshots, Room SQLite database rows, and Android `AlarmManager` state.

Primary surface: Android Compose UI (`MainActivity`, `AlarmActivity`) plus system notifications and `AlarmManager` exact-alarm triggers. Secondary surfaces: deep links (`alarmapp://home`, `alarmapp://create`, `alarmapp://settings`, `alarmapp://onboarding4`) and Room DB (`databases/alarm-database`).

Read [`features/README.md`](./features/README.md) before driving a journey so you use the maintained baseline preconditions, selectors, and proof contract.

## Isolation

Two verification runs **cannot** share the same Android device/emulator serial concurrently: `com.coolApps.MultipleAlarmClock` has a single app data directory (`alarm-database`, `user_settings.pb`) and shares the emulator's system `AlarmManager`.

`scripts/clockit-verify.sh launch` writes a per-device lockfile (`/tmp/clock-it-verify/device-<serial>.lock`) and refuses to start if another run owns that device. To run two verifications side by side, pass distinct `--device` serials backed by distinct AVDs (for example `Pixel_10_Pro_XL` and `Pixel_10_Pro_Fold`). Avoid `Pixel_9` unless freed: its 6 GB data partition can run out of space installing the ~105 MB debug APK.

## Launch

Run the helper from the repo root to build the debug APK, start `Pixel_10_Pro_XL` headless (if no device is attached), install with `-g`, wipe app state (`pm clear`) for a clean empty start, grant `POST_NOTIFICATIONS` and `USE_FULL_SCREEN_INTENT`, wake and dismiss the lockscreen, and open Clock It:

```bash
.agents/skills/verify-clock-it/scripts/clockit-verify.sh launch --run-id verify-001
```

Options:
- `--skip-build`: reuse `app/build/outputs/apk/debug/app-debug.apk` when the APK is already built.
- `--onboarding`: start `MainActivity` via launcher intent so a fresh `pm clear` lands on Onboarding v4 instead of deep-linking directly to `alarmapp://home`.
- `--avd <name>` / `--device <serial>`: target a specific AVD or connected device.

Build note: `:app:assembleDebug` depends on `:app:detektDebug`. If a pre-existing Detekt issue blocks `assembleDebug`, `clockit-verify.sh launch` logs a warning and falls back to `./gradlew :app:assembleDebug -x detektDebug`.

Ready signal: stdout ends with `READY run_id=<id> device=<serial> evidence_dir=/tmp/clock-it-verify/<id>/evidence started_emulator=<0|1>`, and `doctor` exits `0`.

## Doctor

Run this read-only check before driving any journey or whenever an action looks stuck:

```bash
.agents/skills/verify-clock-it/scripts/clockit-verify.sh doctor --run-id verify-001
```

`doctor` verifies without mutating state:
1. Target emulator is online and `sys.boot_completed == 1`.
2. `com.coolApps.MultipleAlarmClock` is installed and prints its `versionName`.
3. `android.permission.POST_NOTIFICATIONS` is `granted=true` and `appops` `USE_FULL_SCREEN_INTENT` is `allow`.
4. `com.coolApps.MultipleAlarmClock` owns `mCurrentFocus` (not the lockscreen or another app).

## Drive

Drive the app with `android input`, `android layout`, `android screen capture`, and the helper script. Always pass `--device=<serial>` when multiple devices exist.

Prefer stable accessibility selectors (`desc=...`, `txt=...`, `checkable=true`, `clz=...`) over hardcoded coordinates:

- Open Settings from Home: `android input --device="$DEV" tap "desc=Settings"`
- Open Alarm Picker from Home FAB: `.agents/skills/verify-clock-it/scripts/clockit-verify.sh tap-add-alarm --device "$DEV"` *(the `Add alarm` `ExtendedFloatingActionButton` does not expose its label text to UIAutomator, so the helper locates the bottom-most `android.widget.Button` in the app window; do not tap `txt=Add alarm`, which matches the empty-state hint text `"Tap 'Add alarm' to set an alarm"`)*
- Open Alarm Picker via deep link: `adb -s "$DEV" shell am start -W -a android.intent.action.VIEW -d "alarmapp://create" com.coolApps.MultipleAlarmClock/.presentation.MainActivity`
- Toggle weekday repeat chips in Picker: `android input --device="$DEV" tap "desc=Monday"` (also `Sunday`..`Saturday`)
- Step frequency (`Ring every`): `android input --device="$DEV" tap "desc=Increase"` / `"desc=Decrease"` or edit `clz=EditText,txt=min`
- Save alarm: `android input --device="$DEV" tap "txt=Set alarm"`
- Dismiss post-save AdMob Test Ad and/or In-App Feedback prompt: `.agents/skills/verify-clock-it/scripts/clockit-verify.sh dismiss-overlays --device "$DEV"`
- Toggle active alarm switch on Home card: `android input --device="$DEV" tap "checkable=true,checked=true"` (disable) or `"checkable=true,checked=false"` (re-enable)
- Dismiss ringing alarm notification: `android input --device="$DEV" tap "txt=Dismiss,clz=Button"`
- Stop ringing alarm on `AlarmActivity` (no mission): `android input --device="$DEV" tap "txt=Stop"`

## Evidence

Store all proof artifacts under the run's evidence directory:

```text
/tmp/clock-it-verify/<run-id>/evidence/<feature-id>/
```

Proof standards:
1. **Real user path:** create, toggle, edit, delete, and dismiss alarms through the UI or user-facing notification actions—never by mutating Room SQLite rows directly.
2. **Action and resulting state:** capture a `before` snapshot, perform the user action, dismiss any transient overlay (`dismiss-overlays`), and capture an `after` snapshot (`snapshot` saves both `.png` and `.layout.json`).
3. **Side effects alongside UI:** pair every alarm mutation with `db-dump` (Room WAL SQLite rows from `databases/alarm-database` + `-wal` + `-shm`) and `alarms-dump` (`dumpsys alarm` filtered for `com.coolApps.MultipleAlarmClock`) to prove persisted DB state and OS-scheduled exact alarms match what is visible on screen.
4. **No weakened journeys:** if a precondition or permission is missing, fail and report the missing precondition rather than skipping the step.

## Cleanup

Always run cleanup at the end of a verification run—and after any failed iteration—so emulators and lockfiles are never stranded:

```bash
.agents/skills/verify-clock-it/scripts/clockit-verify.sh cleanup --run-id verify-001
```

Cleanup:
- Force-stops and clears `com.coolApps.MultipleAlarmClock` data (cancelling any scheduled test alarms).
- Stops the AVD via `android emulator stop <avd>` **only** if `EMULATOR_STARTED_BY_RUN=1` in `run.env` (never kills arbitrary processes by name).
- Releases `/tmp/clock-it-verify/device-<serial>.lock` and removes `run.env`.
- **Preserves** `/tmp/clock-it-verify/<run-id>/evidence/` untouched so proof artifacts survive teardown.

## Helpers

Executable script: [clockit-verify.sh](./scripts/clockit-verify.sh)

| Subcommand | Purpose | Example |
| :--- | :--- | :--- |
| `launch` | Build, start emulator if needed, install, wipe state, grant perms, unlock, launch | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh launch --run-id r1` |
| `doctor` | Read-only health check (boot, install, perms, focus) | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh doctor --run-id r1` |
| `tap-add-alarm` | Tap the Home `Add alarm` FAB reliably | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh tap-add-alarm --device emulator-5554` |
| `dismiss-overlays` | Dismiss AdMob Test Ad and Feedback prompt if shown | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh dismiss-overlays --device emulator-5554` |
| `db-dump` | Dump Room `AlarmData` rows (including WAL) as JSON | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh db-dump --device emulator-5554 --out /tmp/.../db.json` |
| `alarms-dump` | Dump `dumpsys alarm` entries for Clock It | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh alarms-dump --device emulator-5554 --out /tmp/.../alarms.txt` |
| `snapshot` | Capture `.png` screenshot + `.layout.json` | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device emulator-5554 --out-dir /tmp/... --name after` |
| `cleanup` | Clear app state, stop run-owned emulator, keep evidence | `.agents/skills/verify-clock-it/scripts/clockit-verify.sh cleanup --run-id r1` |
