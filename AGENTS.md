# Multiple Alarm Clock (Clock It) — Agent Instructions

## Operating Mode

- Follow [`.agents/skills/poteto-mode/SKILL.md`](.agents/skills/poteto-mode/SKILL.md) for all non-trivial work (read it in full at task start; it is hidden from the skill catalog). Sibling pstack skills live in `.agents/skills/<name>/SKILL.md`.
- Where `poteto-mode` references `cursor-team-kit`, use repo-local skills instead: `.agents/skills/verify-clock-it/SKILL.md` for app verification and `.agents/skills/thermo-nuclear-code-quality-review/SKILL.md` for pre-PR code review.
- Use the latest APIs (Kotlin, Jetpack Compose, Navigation 3, Material 3 Expressive, Metro DI, Room 3) and layered, adaptive UDF architecture.
- If your assumptions about the solution differ significantly (>65%), stop and ask before proceeding — unless the user wouldn't know either.

## Architecture & Invariants

- Repeating alarms (`com.coolApps.MultipleAlarmClock`) schedule the first trigger via `AlarmManager.setAlarmClock`; when `AlarmReceiver` fires, it starts `AlarmService` and chains the next alarm via `ScheduleNextAlarmInSeriesUseCase`.
- **DI:** Metro (`@Inject`, `@SingleIn`, `@ContributesBinding`, `@ContributesIntoMap`) — never Hilt or Dagger.
- **Time math:** `java.time.*` only — never `java.util.Calendar` or `SimpleDateFormat`.
- **Errors:** Return typed `com.coolApps.MultipleAlarmClock.util.Result<Success, Error>` with sealed errors in domain/data layers instead of throwing raw exceptions.
- **Foreground service:** Keep `AlarmService` on `FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED` and alarm notifications with `FOREGROUND_SERVICE_IMMEDIATE`.

## Verification & Quality Gates

- **Static & unit checks (every change):** Run `./gradlew lintCheck` and `./gradlew :app:testDebugUnitTest` and report observed output. Never edit `config/detekt/baseline.xml`, `app/lint-baseline.xml`, or delete/weaken tests to pass.
- **Code review loop:** Before opening/updating a PR, run a subagent with `.agents/skills/thermo-nuclear-code-quality-review/SKILL.md` on the diff; fix findings and re-verify.
- **App verification (`.agents/skills/verify-clock-it/SKILL.md`):**
  - **Local (emulator available):** Drive UI, onboarding, settings, or alarm changes via `scripts/clockit-verify.sh` with before/after screenshots, Room DB dump, and `dumpsys alarm`.
  - **Headless (no emulator / Gemini Tasks):** Run `./gradlew lintCheck :app:testDebugUnitTest :app:assembleDebug`, attach Robolectric Compose screenshots for UI changes, and note emulator verification was skipped.
- **Formal verification (`.agents/skills/verify-alarm-chaining-formal/SKILL.md`):** Whenever modifying `AlarmLifecycleLock.kt`, `AlarmEntity.kt`, `AndroidAlarmScheduler.kt`, `AlarmReceiver.kt`, `resetAlarmAfterBoot.kt`, or any alarm lifecycle use case (`StartAlarmSeriesUseCase`, `ScheduleNextAlarmInSeriesUseCase`, `CancelAlarmUseCase`, `DeleteAlarmUseCase`, `RescheduleAlarmUseCase`), check the TLA+ model via `.agents/skills/statechart/SKILL.md` (update model + sync commit when behavior changes; note if TLC is unavailable in sandbox).

## Testing Policy

- Do not write new tests unless explicitly asked. If critical invariants warrant tests (alarm chaining, scheduling/cancellation/boot rescheduling, audio/FGS), propose a concise plan and wait for approval — skip trivial UI/wiring tests.
- When approved, have a separate subagent that has not read the implementation write tests from the spec/contract.
