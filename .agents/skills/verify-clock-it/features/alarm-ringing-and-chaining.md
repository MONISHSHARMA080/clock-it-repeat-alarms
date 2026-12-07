# Alarm ringing and chaining

When an alarm series reaches its scheduled trigger time, Clock It starts `AlarmService` as a foreground service, posts the ringing notification (or launches `AlarmActivity` on the lockscreen), plays the alarm sound, and immediately chains the next trigger (`triggerTime + frequencyInMin`) in `AlarmManager` until the window ends.

## Sub-features

- `ring-deliver` fires the exact alarm at `startTime` and shows the ringing notification (`Alarm is ringing` with a `Dismiss` button for missionless alarms).
- `ring-chain` schedules the next alarm in the series (`startTime + frequencyInMin`) while the first alarm is firing.
- `ring-dismiss` stops playback and clears the foreground notification when the user taps `Dismiss` (or `Stop` in `AlarmActivity`).
- `ring-series-end` marks a non-repeating series `isReadyToUse = 0` (or rolls a weekday-repeating series to its next repeat day) after the final ring.

## How to get to it (user POV)

- Create an active alarm series whose `startTime` is 1–2 minutes ahead of the emulator clock and wait for `AlarmManager` to fire it.
- Tap `Dismiss` on the heads-up notification or tap the notification to open `AlarmActivity` and tap `Stop`.

## Driving it with clockit-verify

Preconditions:

- `clockit-verify.sh doctor --run-id <run-id>` reports `DOCTOR_OK` (specifically `POST_NOTIFICATIONS` granted and `USE_FULL_SCREEN_INTENT` allowed).
- An active alarm series is saved via the `Create an alarm series` flow with default near-term `startTime` (typically 1–2 minutes ahead) and `frequencyInMin` (for example `5`).

- **Record initial scheduled trigger.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh alarms-dump --device "$DEV" --out "$EV/alarm-ringing-and-chaining/01-before-ring-alarms.txt"` and note `origWhen` (timestamp `T1`).
- **Wait for alarm to ring.** Poll `android layout --device="$DEV" --flat` (every 5s, up to 150s) until `"Alarm is ringing"` (heads-up notification) or `"Stop"` (`AlarmActivity`) appears.
- **Capture ringing proof.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/alarm-ringing-and-chaining" --name 02-ringing`. The screenshot and layout JSON show `"Alarm is ringing"` with the `"Dismiss"` action (or `AlarmActivity` with `"Stop"`).
- **Dismiss the ringing alarm.** Run `android input --device="$DEV" tap "txt=Dismiss,clz=Button"` (or `android input --device="$DEV" tap "txt=Stop"` if `AlarmActivity` is in front) and `sleep 1`. The ringing notification disappears.
- **Verify chained next trigger and capture proof.** Run:
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/alarm-ringing-and-chaining" --name 03-after-dismiss`
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh alarms-dump --device "$DEV" --out "$EV/alarm-ringing-and-chaining/03-after-ring-alarms.txt"`
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh db-dump --device "$DEV" --out "$EV/alarm-ringing-and-chaining/03-db.json"`
  `03-after-ring-alarms.txt` shows a new `RTC_WAKEUP` entry at `T2 = T1 + frequencyInMin * 60000` (still within `endTime`).

## Gotchas

- If the screen is unlocked and Clock It is already in the foreground, Android delivers the full-screen intent as a **heads-up notification** (`resource-id: android:id/action0`, `text: Dismiss`) rather than launching `AlarmActivity` full-screen. Lock the screen (`adb shell input keyevent KEYCODE_SLEEP`) before `T1` if you specifically need to exercise `AlarmActivity` full-screen lockscreen launch.
- Mission-protected alarms omit the `Dismiss` action from the notification and require completing the mission in `AlarmActivity`.
- Do not advance the emulator wall clock backwards mid-run; wait for real elapsed time or set a 1-minute start offset in the editor.
