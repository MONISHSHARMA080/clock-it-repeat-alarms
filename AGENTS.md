# Multiple Alarm Clock (Clock It) — Agent Instructions

## Workflow Rules

- Don't write comments unless it's not obvious what the code does; if a reader can tell from the code, omit the comment.
- If your assumptions about the solution differ significantly (>65%), stop and ask before proceeding — unless the user wouldn't know either.
- Use the latest docs/APIs (Kotlin, Jetpack Compose, Navigation 3, Material 3 Expressive, Metro DI, Room 3), not outdated ones.
- Follow modern app architecture: layered + adaptive, unidirectional data flow (UDF) in all layers, UI state holders, coroutines/flows, and DI best practices.

## Architecture & Invariants

- Clock It (`com.coolApps.MultipleAlarmClock`) sets multiple/repeating alarms by scheduling the first alarm via `AlarmManager.setAlarmClock`, and when `AlarmReceiver` fires, starting `AlarmService` and invoking `ScheduleNextAlarmInSeriesUseCase` to chain the next alarm in the series (e.g., 5:00 -> 6:00 AM every 1 min, optionally on selected weekdays).
- **DI:** Use Metro (`@Inject`, `@SingleIn`, `@ContributesBinding`, `@ContributesIntoMap`) — never introduce Hilt or Dagger.
- **Time math:** Use `java.time.*` for rollover and scheduling math — never `java.util.Calendar` or `SimpleDateFormat`.
- **Errors:** Return typed `com.coolApps.MultipleAlarmClock.util.Result<Success, Error>` with sealed errors in domain/data layers instead of throwing raw exceptions.
- **Foreground service & notifications:** Keep `AlarmService` on `FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED` and alarm notifications with `FOREGROUND_SERVICE_IMMEDIATE`.

## Verification & Quality Gates

- **Static & unit checks (required on every change):** Run `./gradlew lintCheck` and `./gradlew :app:testDebugUnitTest` before opening or updating a PR, and report the observed output. Never edit `config/detekt/baseline.xml`, `app/lint-baseline.xml`, or delete/weaken existing tests just to make checks pass.
- **Code review loop:** When done with a PR or change, spin up a subagent using `.agents/skills/thermo-nuclear-code-quality-review/SKILL.md` to review the diff; if it finds issues, have the implementer agent fix them and re-verify.
- **App verification (`.agents/skills/verify-clock-it/SKILL.md`):**
  - **Local (`agy` / emulator available):** For any UI, onboarding, settings, or alarm flow change, drive the real app using `.agents/skills/verify-clock-it/SKILL.md` (`scripts/clockit-verify.sh`) and include observed proof (before/after screenshots, Room DB dump, and `dumpsys alarm`).
  - **Headless (Gemini Tasks / no emulator):** Run `./gradlew lintCheck :app:testDebugUnitTest :app:assembleDebug`, and for UI layout changes render Robolectric Compose screenshots to attach to the PR. Note clearly that live emulator verification was skipped due to no emulator in the sandbox.
- **Formal verification (`.agents/skills/verify-alarm-chaining-formal/SKILL.md`):**
  - Whenever modifying `AlarmEntity.kt`, `AndroidAlarmScheduler.kt`, `AlarmReceiver.kt`, `resetAlarmAfterBoot.kt`, or any alarm lifecycle use case (`StartAlarmSeriesUseCase`, `ScheduleNextAlarmInSeriesUseCase`, `CancelAlarmUseCase`, `DeleteAlarmUseCase`, `RescheduleAlarmUseCase`), follow `.agents/skills/verify-alarm-chaining-formal/SKILL.md` to check the TLA+ model via `/statechart` (and update the model + sync commit when behavior changes). If TLC isn't available in the sandbox, state that in the PR so it can be run in `agy`.

## Testing Policy

- Don't write new tests unless I explicitly tell you to. If you think tests are warranted after building a feature or working on a PR, propose a concise plan and wait for my approval.
- Only suggest tests for critical features and invariants (e.g., repeating alarm chaining, scheduling/cancellation/boot rescheduling, audio/FGS behavior). Do not suggest low-value tests for trivial UI state or obvious wiring.
- When tests are approved, have a separate subagent that hasn't read the implementation write them from the specification/contract so they test behavior thoroughly rather than mirroring the code.
