# Settings and feedback

Settings lets a user inspect their Pro subscription status, enter and send in-app feedback, open the Play Store rating link, check the installed app version, and navigate back to the Home alarm list.

## Sub-features

- `settings-open` opens Settings from the Home top-right icon button or the `alarmapp://settings` deep link.
- `settings-sections` renders the `PREMIUM` (`Go Pro` or `Premium Active`), `FEEDBACK` (`Help improve the app`), and `ABOUT` (`Rate Clock It`, `Version`) sections.
- `settings-feedback-input` updates the character counter (`N / 500`) as feedback text is entered.
- `settings-back` returns to Home via the top-left `Back` button.

## How to get to it (user POV)

- Tap the gear icon (`Settings`) in the top-right corner of the Home screen.
- Open the deep link `alarmapp://settings`.

## Driving it with clockit-verify

Preconditions:

- `clockit-verify.sh launch --run-id <run-id>` completed and `clockit-verify.sh doctor --run-id <run-id>` reported `DOCTOR_OK`.
- Home screen (`AlarmContainer`) is visible.

- **Capture Home before navigation.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/settings-and-feedback" --name 01-home`. Layout JSON includes `content-desc: "Settings"`.
- **Open Settings from Home.** Run `android input --device="$DEV" tap "desc=Settings"` and `sleep 1`. Layout JSON shows `"Settings"`, `"PREMIUM"`, `"Go Pro"`, `"FEEDBACK"`, `"0 / 500"`, `"ABOUT"`, `"Rate Clock It"`, and `"v1.0.0 (1)"` (or current version).
- **Enter feedback text.** Run `android input --device="$DEV" text "Great repeating alarm flow" "clz=EditText"` and `sleep 1`. The feedback text box displays `"Great repeating alarm flow"` and the counter updates from `0 / 500` to `26 / 500`.
- **Capture Settings proof.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/settings-and-feedback" --name 02-settings-feedback`.
- **Return to Home.** Run `android input --device="$DEV" tap "desc=Back"` and `sleep 1`. Home (`AlarmContainer`) returns and `"Settings"` icon button (`desc=Settings`) is visible again.
- **Verify deep link entry.** Run `adb -s "$DEV" shell am start -W -a android.intent.action.VIEW -d "alarmapp://settings" com.coolApps.MultipleAlarmClock/.presentation.MainActivity` and `sleep 1`. Settings opens directly; capture `03-settings-deeplink` snapshot.

## Gotchas

- Tapping `Go Pro` requests a RevenueCat offering; on an emulator without Play Billing / network offerings, the paywall sheet may immediately dismiss once `OfferingState.Failed` is observed.
- Do not tap `Rate Clock It` unless you intend to leave Clock It for the Play Store app; return with `android input --device="$DEV" key back` if triggered.
- Feedback submission sends an analytics event (`feedback_submitted`) rather than writing a local Room row, so verify input behavior via the live text and character counter before/after `Send`.
