---
name: verify-alarm-chaining-formal
description: "Formally verify Clock It's repeating alarm chaining and Room-to-AlarmManager lifecycle consistency using a TLA+ model checked with TLC via /statechart. Use whenever changing AlarmData rollover/next-trigger logic, StartAlarmSeriesUseCase, ScheduleNextAlarmInSeriesUseCase, CancelAlarmUseCase, DeleteAlarmUseCase, RescheduleAlarmUseCase, AlarmReceiver, ResetAlarmAfterBoot, or AndroidAlarmScheduler."
---

# Formally Verify Alarm Chaining and Lifecycle Consistency

Exhaustively model-check every interleaving of alarm ringing/chaining, user toggle-off, user delete, user edit (with rollback), and post-boot/time-change rescheduling for **Clock It** (`com.coolApps.MultipleAlarmClock`).

## Coverage record

- **Sync commit:** `8a891f7ae614e85bb3a2248e05f3e7efb879f907`
- **Model files:**
  - Spec: `.agents/skills/verify-alarm-chaining-formal/model/AlarmChainingLifecycle.tla`
  - Config: `.agents/skills/verify-alarm-chaining-formal/model/AlarmChainingLifecycle.cfg`
  - View: `.agents/skills/verify-alarm-chaining-formal/model/AlarmChainingLifecycle.view.mjs`
- **Covered code:**
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/AlarmLifecycleLock.kt` (`AlarmLifecycleLock.withLock`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/data/local/AlarmEntity.kt` (`AlarmData.alarmTimeSequence`, `getNextAlarmTriggerTime`, `rollOverIfTimeIntervalPassed`, `validate`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/ScheduleNextAlarmInSeriesUseCase.kt` (`invoke`, `scheduleWithinWindow`, `rollOverToNextRepeatDay`, `markSeriesFinished`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/CancelAlarmUseCase.kt` (`invoke`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/DeleteAlarmUseCase.kt` (`invoke`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/StartAlarmSeriesUseCase.kt` (`invoke`, `rollbackFailedStart`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/RescheduleAlarmUseCase.kt` (`invoke`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/receiver/AlarmReceiver.kt` (`onReceive`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/data/background/resetAlarmAfterBoot.kt` (`ResetAlarmAfterBoot.doWork`)
  - `app/src/main/java/com/coolApps/MultipleAlarmClock/data/scheduler/AndroidAlarmScheduler.kt` (`schedule`, `cancel`)

## 1. Check whether a change touches covered code

Run:

```bash
git diff 8a891f7ae614e85bb3a2248e05f3e7efb879f907 -- \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/AlarmLifecycleLock.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/data/local/AlarmEntity.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/ScheduleNextAlarmInSeriesUseCase.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/CancelAlarmUseCase.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/DeleteAlarmUseCase.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/StartAlarmSeriesUseCase.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/domain/usecase/RescheduleAlarmUseCase.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/receiver/AlarmReceiver.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/data/background/resetAlarmAfterBoot.kt \
  app/src/main/java/com/coolApps/MultipleAlarmClock/data/scheduler/AndroidAlarmScheduler.kt
```

If this diff is non-empty (or there are uncommitted edits in these files), inspect the diff before trusting a pass: update `AlarmChainingLifecycle.tla` so every atomic Room DAO call, `AlarmManager` call, guard, and rollback still matches the Kotlin code one-for-one.

## 2. Properties checked

- **`NoTriggerPastEndTime`**: Every scheduled trigger in `AlarmManager` falls within the alarm's configured `[startTime..endTime]` window and valid repeat days. *Harm if broken:* a non-repeating series keeps ringing past its stop time or schedules out-of-range slots.
- **`NoDuplicateTrigger`**: Every scheduled trigger in `AlarmManager` is strictly later than the last ring already delivered for that series. *Harm if broken:* `AlarmManager.setAlarmClock` receives a trigger timestamp at or before `now` and immediately blasts a duplicate ring.
- **`NoGhostAlarm`**: Once no lifecycle operation is in flight, a disabled (`isReadyToUse = false`) or deleted alarm never has a pending trigger in `AlarmManager`. *Harm if broken:* an alarm the user turned off or deleted still rings later.
- **`NoSilentEnabledAlarm`**: Once no lifecycle operation is in flight, an enabled alarm (`isReadyToUse = true`) in Room always has a pending trigger in `AlarmManager`. *Harm if broken:* the Home screen shows the alarm ON, yet nothing is scheduled and the user oversleeps.
- **`NoUserDisableResurrection`**: Once the user explicitly turns off or deletes an alarm, no background task (`AlarmReceiver` rollover or `ResetAlarmAfterBoot`) flips `isReadyToUse` back to `true`. *Harm if broken:* a turned-off alarm silently turns itself back on.

## 3. Run the check

Use the pstack **`/statechart`** skill to check `.agents/skills/verify-alarm-chaining-formal/model/AlarmChainingLifecycle.tla` with its config (`.cfg`) and view module (`.view.mjs`), writing output to a fresh scratch directory outside the repo (for example `/tmp/statechart-alarm-run`).

Read every result through `/statechart` (do not read raw TLC dumps alone):
- When an invariant breaks, `/statechart` prints the shortest counterexample path in plain operator words and draws the bug-path statechart.
- When all invariants pass (and states stay within the chart budget), `/statechart` draws the full statechart.

## 4. Distinguish a real bug from a modeling error

Never weaken an invariant to make a check pass. For each broken invariant reported by `/statechart`:

1. **Trace every numbered step in the real Kotlin files.** Map each action in `AlarmChainingLifecycle.tla` to its exact line in the covered Kotlin files (comments above each TLA+ action point to the file and line).
2. **Check whether any real lock, Room transaction, mutex, or validation check blocks that step in Kotlin.**
   - If the Kotlin code genuinely allows that exact interleaving/sequence, it is a **real bug**. Replay it conceptually (or in a scratch test if requested) and report the counterexample in the code's words.
   - If the Kotlin code genuinely prevents one of the steps (for example, a new `Mutex`, `@Transaction` CAS update, or `triggerTime > now` guard in `AndroidAlarmScheduler.schedule` that the model omitted), it is a **modeling error**. Update `AlarmChainingLifecycle.tla` so the step matches the code, then rerun `/statechart`.

### Baseline status

All 7 rules — `TypeOK`, `NoTriggerPastEndTime`, `NoDuplicateTrigger`, `NoGhostAlarm`, `NoSilentEnabledAlarm`, `NoUserDisableResurrection`, and `NoDeadlock` — **pass with 0 violations** across **175,759** explored states. Any broken invariant reported by `/statechart` is a new regression (or a modeling drift after an intentional code change).

## 5. Updating the model and advancing the sync commit

When an intentional code change modifies covered files (such as adding per-alarm serialization, checking `triggerTime > now` in `AndroidAlarmScheduler.schedule`, using conditional SQL `WHERE is_ready_to_use = 1` updates, or changing rollback behavior):

1. Update `AlarmChainingLifecycle.tla` (and `AlarmChainingLifecycle.view.mjs` if new actions/states were added) so every atomic step matches the updated Kotlin code.
2. Rerun `/statechart` and verify that intended fixes pass and no new invariant breaks.
3. Only **after** confirming the model faithfully describes the code at the new commit, update the **Sync commit** hash at the top of this file (and in the header comment of `AlarmChainingLifecycle.tla`) and update the baseline findings section if any were resolved.

## Scope, bounds, and assumptions

- **Bounded model:** 1 alarm series ID, `MAX_SLOT = 2` rings per day (start + end), `MAX_DAY = 2` days, both `repeatDays == null` and `repeatDays != null`, queued receivers (`rxPending \in 0..2`), OS reboot wiping `AlarmManager`, overdue clock jump into the rolled-over window, UI toggle-ON (`RescheduleAlarmUseCase(requireCurrentlyEnabled = false)`), boot reschedule (`requireCurrentlyEnabled = true`, retryable and final attempt), user edit (with rollback), and user toggle-OFF / delete.
- **Atomicity assumption:** `AlarmLifecycleLock.withLock` serializes all 5 lifecycle use cases inside `mutex.withLock { withContext(NonCancellable) { ... } }`; OS alarm delivery (`AlarmFires`) and `OsReboot` happen independently of the lock.
- **Out of scope:** `alarmScheduler.cancel()` throwing `Unknown` inside `CancelAlarmUseCase` / `DeleteAlarmUseCase` (where `DeleteAlarmUseCase` preserves its unit-tested `isReadyToUse = false` fallback), wall-clock DST / timezone arithmetic in `AlarmEntity.kt`, multi-alarm `AlarmService` / `AlarmSessionManager` playback queue ordering, and Android OS process death mid-critical-section.
