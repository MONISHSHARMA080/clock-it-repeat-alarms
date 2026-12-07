# Manage alarms

Managing alarms lets a user disable or re-enable an alarm series from its Home card toggle, edit an existing alarm's settings, and delete an alarm from the editor or by swiping its card on Home.

## Sub-features

- `manage-toggle-off` disables an active alarm series and cancels its pending `AlarmManager` trigger.
- `manage-toggle-on` re-enables a disabled alarm series and schedules its next trigger in `AlarmManager`.
- `manage-edit` opens an existing alarm card, modifies its frequency, and persists the update.
- `manage-delete` removes an alarm via the Edit screen `Delete` button and cancels its scheduled alarm.

## How to get to it (user POV)

- Tap the toggle switch on an alarm card on the Home screen.
- Tap an alarm card on the Home screen to open it in Edit mode, then tap `Set alarm` (to save changes) or `Delete`.
- Swipe an alarm card horizontally on the Home screen to delete it.

## Driving it with clockit-verify

Preconditions:

- `clockit-verify.sh doctor --run-id <run-id>` reports `DOCTOR_OK`.
- Exactly one active alarm exists on Home (created via the `Create an alarm series` flow).

- **Disable alarm via Home switch.** Tap the active switch. Run `android input --device="$DEV" tap "checkable=true,checked=true"` and `sleep 1`. The switch becomes unchecked (`checkable=true,checked=false`), `db-dump` shows `isReadyToUse: 0`, and `alarms-dump` has no pending `ALARM_TRIGGERED` entry for that alarm.
- **Capture disabled proof.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/manage-alarms" --name 01-disabled` and save `db-dump` / `alarms-dump`.
- **Re-enable alarm via Home switch.** Tap the unchecked switch. Run `android input --device="$DEV" tap "checkable=true,checked=false"` and `sleep 1`. The switch returns to checked, `db-dump` shows `isReadyToUse: 1`, and `alarms-dump` lists a pending `RTC_WAKEUP` trigger again.
- **Edit existing alarm.** Tap the alarm card (`android input --device="$DEV" tap "txt=Today"` or tap the card time text). The editor opens in Edit mode with a `Delete` button on the bottom-left instead of `Cancel`. Tap `desc=Increase` once, tap `txt=Set alarm`, `sleep 2`, and run `dismiss-overlays`. `db-dump` shows `frequencyInMin` incremented by 1.
- **Delete alarm from Edit screen.** Reopen the alarm card, then run `android input --device="$DEV" tap "txt=Delete"` and `sleep 1`. Home returns to `"Add an alarm"`, `db-dump` returns `[]`, and `alarms-dump` has no `ALARM_TRIGGERED` entry.
- **Capture deleted proof.** Run `snapshot` (`02-deleted`), `db-dump` (`02-db.json`), and `alarms-dump` (`02-alarms.txt`).

## Gotchas

- If the alarm's start time is today, the card's relative date text is `Today`; if rolled over to the next day, it is `Tomorrow` or a formatted weekday (`EEEE, MMM d`). Inspect the layout JSON if `txt=Today` does not match.
- Re-enabling an alarm whose original window has already passed automatically rolls the alarm forward (`rollOverIfTimeIntervalPassed`), so the new `startTime` in `db-dump` may advance to the next valid date.
- Saving in Edit mode can also trigger an interstitial Test Ad on non-Pro builds; call `dismiss-overlays` after tapping `Set alarm`.
