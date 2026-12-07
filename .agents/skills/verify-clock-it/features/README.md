# Clock It verification map

This directory is the maintained source for verifying the user-facing behavior of **Clock It** (`com.coolApps.MultipleAlarmClock`). Read this index before driving the app, then follow the matching feature file as the recipe.

## Baseline preconditions

- Launch from the repo root with `.agents/skills/verify-clock-it/scripts/clockit-verify.sh launch --run-id <run-id>` (using `Pixel_10_Pro_XL` or another AVD with >= 10 GB data partition).
- App data is wiped (`pm clear`) and critical permissions (`POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`) are granted before launch.
- The emulator screen is awake and unlocked (`KEYCODE_WAKEUP` + `wm dismiss-keyguard`).
- Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh doctor --run-id <run-id>` and require `DOCTOR_OK`.
- Never drive a device locked by another active verification run.

## Driving conventions

- Start each recipe from the baseline empty Home state (`alarmapp://home`) unless its preconditions specify `--onboarding` or a seeded alarm created through the UI.
- Prefer `android input` accessibility selectors (`desc=...`, `txt=...`, `checkable=true`) over raw pixel coordinates.
- Use `clockit-verify.sh tap-add-alarm` for the Home `Add alarm` FAB and `clockit-verify.sh dismiss-overlays` after saving an alarm.
- Always run `clockit-verify.sh cleanup --run-id <run-id>` after the run (pass or fail). Cleanup never deletes `/tmp/clock-it-verify/<run-id>/evidence/`.

## Proof and skip reporting

- Capture both the action and the resulting state (`before` and `after` snapshots), not only the final screen.
- UI proof includes both a screenshot (`.png`) and a flat layout dump (`.layout.json`) with Clock It visible.
- Alarm mutation proof includes a Room SQLite dump (`db-dump`) and an Android `AlarmManager` dump (`alarms-dump`).
- Record the feature ID and entry point used in the evidence path (`/tmp/clock-it-verify/<run-id>/evidence/<feature-id>/`).
- Report an unreachable path with the attempted command and the unmet precondition. Do not report a skipped entry point as verified through a different path.

## Feature entry contract

Each feature file starts with an H1 title and one paragraph describing the user-visible behavior. It then uses exactly four H2 sections in this order:

1. `Sub-features` lists short IDs with one line for each behavior.
2. `How to get to it (user POV)` lists every user entry point.
3. `Driving it with clockit-verify` starts with `Preconditions:` and pairs each user action with an exact command and observable result.
4. `Gotchas` lists traps that can waste or invalidate a verification run.

Keep implementation internals out of the map. Name only user paths, stable handles, required state, commands, and observable proof.

## Features

- [Create an alarm series](./create-alarm-series.md) covers opening the alarm editor, configuring repeat days and frequency, saving, cancelling a draft, and verifying DB + `AlarmManager` registration.
- [Manage alarms](./manage-alarms.md) covers toggling an alarm off and back on, editing an existing alarm, and deleting via Edit screen or swipe-to-dismiss.
- [Alarm ringing and chaining](./alarm-ringing-and-chaining.md) covers real alarm delivery, dismissing a ringing alarm, and verifying `AlarmManager` chains the next ring in the series.
- [Onboarding](./onboarding.md) covers the fresh-install Onboarding v4 flow from launcher start through creating the first alarm and landing on Home.
- [Settings and feedback](./settings-and-feedback.md) covers navigating to Settings, verifying Premium/About rows, entering feedback text, and returning Home.
