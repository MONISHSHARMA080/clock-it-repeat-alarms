# Create an alarm series

Creating an alarm series lets a user configure a start/end time window, repeat interval (`Ring every`), optional weekdays, sound, wake-up mission, and message, then save it so Clock It persists the series and schedules the first exact alarm in Android `AlarmManager`.

## Sub-features

- `create-open` opens the alarm editor from the Home FAB or the `alarmapp://create` deep link.
- `create-configure` adjusts weekday repeat chips and ring frequency (`Ring every`).
- `create-save` persists the alarm series in Room and registers the first trigger in `AlarmManager`.
- `create-cancel` discards an unsaved draft without writing a row or scheduling an alarm.

## How to get to it (user POV)

- Tap the `Add alarm` button at the bottom of the Home screen.
- Open the deep link `alarmapp://create`.

## Driving it with clockit-verify

Preconditions:

- `clockit-verify.sh launch --run-id <run-id>` completed and `clockit-verify.sh doctor --run-id <run-id>` reported `DOCTOR_OK`.
- Home screen is empty (`Add an alarm` visible) and `db-dump` returns `[]`.

- **Capture baseline.** Record the empty Home state before acting. Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/create-alarm-series" --name 01-home-empty`. The layout JSON shows `"Add an alarm"`.
- **Open editor from FAB.** Tap the bottom `Add alarm` button. Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh tap-add-alarm --device "$DEV"` and `sleep 1`. The layout shows `Ring every`, `Date`, `Sound`, `Wake-up missions`, `Cancel`, and `Set alarm`.
- **Test draft cancellation.** Discard a draft before saving. Run `android input --device="$DEV" tap "txt=Cancel"` and `sleep 1`. Home returns with `"Add an alarm"`, and `clockit-verify.sh db-dump --device "$DEV"` returns `[]`.
- **Reopen editor and configure frequency.** Open the editor again via `clockit-verify.sh tap-add-alarm --device "$DEV"`, then step frequency down once with `android input --device="$DEV" tap "desc=Decrease"`. The `EditText` beside `Ring every` updates from `5 min` to `4 min`.
- **Capture configured editor.** Save the pre-submit editor state. Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/create-alarm-series" --name 02-editor-configured`.
- **Save alarm series.** Tap `Set alarm`. Run `android input --device="$DEV" tap "txt=Set alarm"`, `sleep 2`, and `.agents/skills/verify-clock-it/scripts/clockit-verify.sh dismiss-overlays --device "$DEV"`. Home displays an `AlarmCard` with a checked toggle (`checkable=true,checked=true`).
- **Verify side effects and capture proof.** Run:
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/create-alarm-series" --name 03-home-created`
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh db-dump --device "$DEV" --out "$EV/create-alarm-series/03-db.json"`
  - `.agents/skills/verify-clock-it/scripts/clockit-verify.sh alarms-dump --device "$DEV" --out "$EV/create-alarm-series/03-alarms.txt"`
  `03-db.json` contains 1 row with `isReadyToUse: 1` and `frequencyInMin: 4`. `03-alarms.txt` contains an `RTC_WAKEUP` entry for `com.coolApps.MultipleAlarmClock` whose `origWhen` equals the row's `startTime` (or next future trigger in the series).

## Gotchas

- Never use `android input tap "txt=Add alarm"` on an empty Home screen: it matches the static hint `"Tap 'Add alarm' to set an alarm"` instead of the FAB. Use `clockit-verify.sh tap-add-alarm`.
- Saving an alarm on a non-Pro build can show a Google AdMob `Test Ad` interstitial (`desc=Close`) and, on the first alarm, an In-App Feedback dialog (`txt=Not now`). Run `dismiss-overlays` before asserting on Home.
- Room uses SQLite WAL mode; always inspect the DB via `clockit-verify.sh db-dump` (which copies `-wal` and `-shm` alongside `alarm-database`), not by pulling `alarm-database` alone.
- The default new-alarm start time is near the current minute, so the alarm may ring shortly after saving if you pause between steps.
