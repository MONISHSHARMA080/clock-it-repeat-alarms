# Onboarding

Onboarding guides a first-time user through selecting wake-up challenges, choosing a profile, setting a wake-up window, previewing repeating notifications, and saving their first alarm before landing on the Home screen.

## Sub-features

- `onboarding-entry` starts Onboarding v4 automatically on first launch after a clean install or `pm clear`.
- `onboarding-personalize` lets the user pick struggles (`What are your main challenges?`) and a life-stage profile (`Which best describes you?`).
- `onboarding-first-alarm` guides the user through wake-up time, preview, and saving their first alarm.
- `onboarding-complete` transitions `isFirstLaunch` to `false` and lands on Home (`AlarmContainer`) with the newly created alarm.

## How to get to it (user POV)

- Launch Clock It from the Android launcher icon on a fresh install (after `pm clear`).
- Open the deep link `alarmapp://onboarding4` (or `alarmapp://onboarding`, `alarmapp://onboarding3` for variant entry screens).

## Driving it with clockit-verify

Preconditions:

- Launched with `--onboarding` so `pm clear` leaves `isFirstLaunch = true` and `MainActivity` opens without the `alarmapp://home` deep-link bypass:
  `.agents/skills/verify-clock-it/scripts/clockit-verify.sh launch --run-id <run-id> --onboarding`
- `clockit-verify.sh doctor --run-id <run-id>` reports `DOCTOR_OK`.

- **Capture initial onboarding step.** Run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh snapshot --device "$DEV" --out-dir "$EV/onboarding" --name 01-start`. Depending on assigned flow variant, the screen shows a problem intro or `"What are your main challenges?"`.
- **Select struggle and continue.** If on a problem intro screen, tap `txt=Continue`. On `"What are your main challenges?"`, run `android input --device="$DEV" tap "txt=Waking up on time"` then `android input --device="$DEV" tap "txt=Continue"`. The profile screen `"Which best describes you?"` appears.
- **Select profile and continue.** Run `android input --device="$DEV" tap "txt=Working professional"` then `android input --device="$DEV" tap "txt=Continue"`. The wake-up time picker appears.
- **Advance through wake-up time and preview.** Tap `txt=Continue` on the wake-up time screen and again on the repeating-alarm preview screen. The embedded first-alarm editor (`Set alarm`) appears.
- **Save first alarm and finish onboarding.** Run `android input --device="$DEV" tap "txt=Set alarm"`, `sleep 2`, dismiss any onboarding paywall if shown (check layout for close/skip/back), and run `.agents/skills/verify-clock-it/scripts/clockit-verify.sh dismiss-overlays --device "$DEV"`.
- **Capture completion proof.** Run `snapshot` (`02-home-after-onboarding`), `db-dump` (`02-db.json`), and `alarms-dump` (`02-alarms.txt`). Home shows the saved first alarm card and `02-db.json` contains 1 active row.

## Gotchas

- `clockit-verify.sh launch` without `--onboarding` deep-links directly to `alarmapp://home` and bypasses Onboarding. Always pass `--onboarding` for this feature.
- Onboarding flow variant (`ClassicProblem`, `RepeatingAlarmProblem`, `Direct`) can be assigned via preferences/feature flags; inspect `01-start.layout.json` to see whether a problem intro precedes `What are your main challenges?`.
- If RevenueCat offerings fail to load offline on an emulator, the end-of-onboarding paywall auto-dismisses and proceeds straight to Home.
