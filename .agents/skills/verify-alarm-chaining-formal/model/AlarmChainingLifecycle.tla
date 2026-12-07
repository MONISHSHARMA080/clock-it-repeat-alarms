------------------------ MODULE AlarmChainingLifecycle ------------------------
EXTENDS Naturals, Sequences

(*
 * Formal TLA+ model of Clock It's alarm chaining & lifecycle state machine.
 *
 * Faithful to commit 8a891f7ae614e85bb3a2248e05f3e7efb879f907:
 *   - AlarmEntity.kt: AlarmData.alarmTimeSequence / getNextAlarmTriggerTime / rollOverIfTimeIntervalPassed
 *   - AlarmLifecycleLock.kt: @SingleIn(AppScope) Mutex + NonCancellable serializing Room + AlarmManager ops
 *   - ScheduleNextAlarmInSeriesUseCase.kt (invoked by AlarmReceiver.kt via goAsync; rollover uses getNextAlarmTriggerTime(now))
 *   - CancelAlarmUseCase.kt (Home switch toggle OFF)
 *   - DeleteAlarmUseCase.kt (serialized DB delete + AlarmManager cancel)
 *   - StartAlarmSeriesUseCase.kt (Edit alarm + rollbackFailedStart preserving/restoring active AM trigger)
 *   - resetAlarmAfterBoot.kt + RescheduleAlarmUseCase.kt (boot: requireCurrentlyEnabled = true, disableOnFailure = isFinalAttempt;
 *       UI toggle ON: requireCurrentlyEnabled = false, disableOnFailure = true)
 *   - AndroidAlarmScheduler.kt (triggerTimeMillis > now & canScheduleExactAlarms guards; infoIntent cancelled before receiverIntent)
 *)

CONSTANTS MAX_SLOT, MAX_DAY

VARIABLES
    \* Room database (AlarmData row for a single alarm series id)
    dbExists, dbReady, dbDay, dbRepeats,
    \* Android AlarmManager (single PendingIntent slot keyed by alarm.id)
    amScheduled, amDay, amSlot,
    \* Delivery history, overdue clock jump, & user intent
    lastFiredDay, lastFiredSlot, clockJumped, userStopped,
    \* AlarmLifecycleLock (@SingleIn(AppScope) Mutex + NonCancellable)
    lockHolder,
    \* In-flight AlarmReceiver -> ScheduleNextAlarmInSeriesUseCase (supports queued receivers waiting on lock)
    rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
    \* In-flight CancelAlarmUseCase (user toggle OFF)
    cancelPc,
    \* In-flight DeleteAlarmUseCase (user delete)
    deletePc,
    \* In-flight StartAlarmSeriesUseCase (user edit)
    editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
    \* In-flight ResetAlarmAfterBoot -> RescheduleAlarmUseCase(requireCurrentlyEnabled = true)
    bootPc, bootDay, bootSlot, bootAttempt, bootDone,
    \* In-flight UI toggle ON -> RescheduleAlarmUseCase(requireCurrentlyEnabled = false, disableOnFailure = true)
    toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone

vars == <<
    dbExists, dbReady, dbDay, dbRepeats,
    amScheduled, amDay, amSlot,
    lastFiredDay, lastFiredSlot, clockJumped, userStopped,
    lockHolder,
    rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
    cancelPc, deletePc,
    editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
    bootPc, bootDay, bootSlot, bootAttempt, bootDone,
    toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
>>

\* True when no lifecycle use case is mid-flight or queued.
Quiescent ==
    /\ rxPending = 0
    /\ rxPc = "idle"
    /\ cancelPc = "idle"
    /\ deletePc = "idle"
    /\ editPc = "idle"
    /\ bootPc = "idle"
    /\ toggleOnPc = "idle"
    /\ lockHolder = "none"

NextSlotAfter(day, slot) ==
    IF day = lastFiredDay /\ lastFiredSlot >= slot
    THEN lastFiredSlot + 1
    ELSE slot

IsFuture(day, slot) ==
    day > lastFiredDay \/ (day = lastFiredDay /\ slot > lastFiredSlot)

Init ==
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ dbDay = 1
    /\ dbRepeats \in {FALSE, TRUE}
    \* Initial state right after StartAlarmSeriesUseCase succeeded for slot 1 on day 1.
    /\ amScheduled = TRUE
    /\ amDay = 1
    /\ amSlot = 1
    /\ lastFiredDay = 0
    /\ lastFiredSlot = 0
    /\ clockJumped = FALSE
    /\ userStopped = FALSE
    /\ lockHolder = "none"
    /\ rxPending = 0
    /\ rxPc = "idle"
    /\ rxSnapDay = 0
    /\ rxSnapSlot = 0
    /\ rxSnapRepeats = FALSE
    /\ cancelPc = "idle"
    /\ deletePc = "idle"
    /\ editPc = "idle"
    /\ editPrevReady = FALSE
    /\ editTargetDay = 0
    /\ editTargetSlot = 0
    /\ editDone = FALSE
    /\ bootPc = "idle"
    /\ bootDay = 0
    /\ bootSlot = 0
    /\ bootAttempt = 0
    /\ bootDone = FALSE
    /\ toggleOnPc = "idle"
    /\ toggleOnDay = 0
    /\ toggleOnSlot = 0
    /\ toggleOnDone = FALSE

\* ---------------------------------------------------------------------------
\* 1. AlarmManager fires -> AlarmReceiver.onReceive -> ScheduleNextAlarmInSeriesUseCase
\* ---------------------------------------------------------------------------

\* OS delivers the one-shot AlarmManager alarm independently of AlarmLifecycleLock,
\* even if an earlier AlarmReceiver coroutine is still queued waiting for the lock.
AlarmFires ==
    /\ amScheduled = TRUE
    /\ rxPending < 2
    /\ amScheduled' = FALSE
    /\ lastFiredDay' = amDay
    /\ lastFiredSlot' = amSlot
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ rxPending' = rxPending + 1
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats, clockJumped, userStopped, lockHolder,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* Delayed delivery / overdue rollover: after day 1's last slot fired, wall-clock now jumps
\* past day 2's startTime (slot 1) while day 2's endTime (slot 2) is still in the future.
ClockAdvanceOverdue ==
    /\ ~clockJumped
    /\ ~amScheduled
    /\ rxPending > 0
    /\ rxPc = "idle"
    /\ lastFiredDay = 1
    /\ lastFiredSlot = MAX_SLOT
    /\ MAX_DAY >= 2
    /\ MAX_SLOT >= 2
    /\ lastFiredDay' = 2
    /\ lastFiredSlot' = 1
    /\ clockJumped' = TRUE
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — acquire AlarmLifecycleLock, read live row, pick branch
RxAcquireAndRead ==
    /\ rxPc = "idle"
    /\ rxPending > 0
    /\ lockHolder = "none"
    /\ rxPending' = rxPending - 1
    /\ IF ~dbExists \/ ~dbReady
       THEN /\ rxPc' = "idle"
            /\ lockHolder' = "none"
            /\ UNCHANGED <<rxSnapDay, rxSnapSlot, rxSnapRepeats>>
       ELSE /\ lockHolder' = "rx"
            /\ rxSnapDay' = dbDay
            /\ rxSnapRepeats' = dbRepeats
            /\ IF dbDay >= lastFiredDay /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
               THEN /\ rxSnapSlot' = NextSlotAfter(dbDay, 1)
                    /\ rxPc' = "sched_next"
               ELSE /\ rxSnapSlot' = 0
                    /\ rxPc' = IF dbRepeats /\ dbDay < MAX_DAY THEN "rollover_db" ELSE "mark_done"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — scheduleWithinWindow succeeds (AndroidAlarmScheduler checks triggerTime > now)
RxScheduleNextOk ==
    /\ rxPc = "sched_next"
    /\ lockHolder = "rx"
    /\ IsFuture(rxSnapDay, rxSnapSlot)
    /\ amScheduled' = TRUE
    /\ amDay' = rxSnapDay
    /\ amSlot' = rxSnapSlot
    /\ rxPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — scheduleWithinWindow fails -> disable DB + cancel AM
RxScheduleNextFail ==
    /\ rxPc = "sched_next"
    /\ lockHolder = "rx"
    /\ rxPc' = "fail_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — rollOverToNextRepeatDay computes getNextAlarmTriggerTime(now) & updates DB
RxRolloverUpdateDb ==
    /\ rxPc = "rollover_db"
    /\ lockHolder = "rx"
    /\ LET nextDay == rxSnapDay + 1
           nextSlot == NextSlotAfter(nextDay, 1)
       IN IF ~dbExists
          THEN /\ rxPc' = "idle"
               /\ lockHolder' = "none"
               /\ UNCHANGED <<dbReady, dbDay, rxSnapSlot>>
          ELSE IF nextDay < lastFiredDay \/ nextSlot > MAX_SLOT
          THEN \* validateRollover fails -> disable DB + cancel AM
               /\ rxPc' = "fail_db"
               /\ UNCHANGED <<dbReady, dbDay, rxSnapSlot, lockHolder>>
          ELSE /\ dbReady' = TRUE
               /\ dbDay' = nextDay
               /\ rxSnapSlot' = nextSlot
               /\ rxPc' = "rollover_sched"
               /\ UNCHANGED lockHolder
    /\ UNCHANGED <<
        dbExists, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxSnapDay, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — rollOverToNextRepeatDay schedules nextTriggerTime (supports overdue mid-window)
RxRolloverScheduleOk ==
    /\ rxPc = "rollover_sched"
    /\ lockHolder = "rx"
    /\ IsFuture(rxSnapDay + 1, rxSnapSlot)
    /\ amScheduled' = TRUE
    /\ amDay' = rxSnapDay + 1
    /\ amSlot' = rxSnapSlot
    /\ rxPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — rollOverToNextRepeatDay schedule fails -> disable DB + cancel AM
RxRolloverScheduleFail ==
    /\ rxPc = "rollover_sched"
    /\ lockHolder = "rx"
    /\ rxPc' = "fail_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — error handler disables alarm in DB
RxFailDisableDb ==
    /\ rxPc = "fail_db"
    /\ lockHolder = "rx"
    /\ IF dbExists THEN dbReady' = FALSE ELSE UNCHANGED dbReady
    /\ rxPc' = "fail_cancel"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — error handler cancels AlarmManager and releases lock
RxFailCancelAm ==
    /\ rxPc = "fail_cancel"
    /\ lockHolder = "rx"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ rxPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt — markSeriesFinished disables DB and cancels AlarmManager
RxMarkFinishedDb ==
    /\ rxPc = "mark_done"
    /\ lockHolder = "rx"
    /\ IF dbExists THEN dbReady' = FALSE ELSE UNCHANGED dbReady
    /\ rxPc' = "mark_done_cancel"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

RxMarkFinishedCancel ==
    /\ rxPc = "mark_done_cancel"
    /\ lockHolder = "rx"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ rxPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ---------------------------------------------------------------------------
\* 2. User toggles alarm OFF -> CancelAlarmUseCase.invoke
\* ---------------------------------------------------------------------------

\* CancelAlarmUseCase.kt — acquire lock, read live row, updateAlarm(isReadyToUse = false)
CancelAcquireAndUpdateDb ==
    /\ cancelPc = "idle"
    /\ deletePc = "idle"
    /\ lockHolder = "none"
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ ~userStopped
    /\ lockHolder' = "cancel"
    /\ dbReady' = FALSE
    /\ userStopped' = TRUE
    /\ cancelPc' = "cancel_am"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* CancelAlarmUseCase.kt — alarmScheduler.cancel(previousAlarm) and release lock
CancelAlarmManager ==
    /\ cancelPc = "cancel_am"
    /\ lockHolder = "cancel"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ cancelPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ---------------------------------------------------------------------------
\* 3. User deletes alarm -> DeleteAlarmUseCase.invoke (serialized under lock)
\* ---------------------------------------------------------------------------

\* DeleteAlarmUseCase.kt — acquire lock and deleteAlarm(alarm)
DeleteAcquireAndDb ==
    /\ deletePc = "idle"
    /\ cancelPc = "idle"
    /\ lockHolder = "none"
    /\ dbExists = TRUE
    /\ ~userStopped
    /\ lockHolder' = "delete"
    /\ dbExists' = FALSE
    /\ dbReady' = FALSE
    /\ userStopped' = TRUE
    /\ deletePc' = "cancel_am"
    /\ UNCHANGED <<
        dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* DeleteAlarmUseCase.kt — alarmScheduler.cancel(alarm) and release lock
DeleteCancel ==
    /\ deletePc = "cancel_am"
    /\ lockHolder = "delete"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ deletePc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ---------------------------------------------------------------------------
\* 4. User edits alarm -> StartAlarmSeriesUseCase.invoke (with fixed rollbackFailedStart)
\* ---------------------------------------------------------------------------

\* StartAlarmSeriesUseCase.kt — acquire lock, compute triggerTime from now, read previousAlarm, upsertAlarm
EditAcquireAndUpsert ==
    /\ editPc = "idle"
    /\ ~editDone
    /\ ~userStopped
    /\ lockHolder = "none"
    /\ dbExists = TRUE
    /\ dbDay >= lastFiredDay
    /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
    /\ lockHolder' = "edit"
    /\ editPrevReady' = dbReady
    /\ editTargetDay' = dbDay
    /\ editTargetSlot' = NextSlotAfter(dbDay, 1)
    /\ dbReady' = TRUE
    /\ editPc' = "upserted"
    /\ editDone' = TRUE
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* StartAlarmSeriesUseCase.kt + AndroidAlarmScheduler.kt — schedule checks triggerTime > now
EditScheduleOk ==
    /\ editPc = "upserted"
    /\ lockHolder = "edit"
    /\ IsFuture(editTargetDay, editTargetSlot)
    /\ amScheduled' = TRUE
    /\ amDay' = editTargetDay
    /\ amSlot' = editTargetSlot
    /\ editPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* StartAlarmSeriesUseCase.kt — alarmScheduler.schedule fails (stale trigger or OS error) -> rollbackFailedStart
EditScheduleFail ==
    /\ editPc = "upserted"
    /\ lockHolder = "edit"
    /\ editPc' = "rollback_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* StartAlarmSeriesUseCase.kt — rollback restores previousAlarm; only cancels AM when !previousAlarm.isReadyToUse
EditRollbackDb ==
    /\ editPc = "rollback_db"
    /\ lockHolder = "edit"
    /\ IF dbExists THEN dbReady' = editPrevReady ELSE UNCHANGED dbReady
    /\ IF editPrevReady
       THEN /\ editPc' = "idle"
            /\ lockHolder' = "none"
       ELSE /\ editPc' = "rollback_cancel"
            /\ UNCHANGED lockHolder
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* StartAlarmSeriesUseCase.kt — rollback cancels AM only when previousAlarm was disabled/absent
EditRollbackCancel ==
    /\ editPc = "rollback_cancel"
    /\ lockHolder = "edit"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ editPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ---------------------------------------------------------------------------
\* 5. OS reboot / time change -> ResetAlarmAfterBoot -> RescheduleAlarmUseCase(requireCurrentlyEnabled = true)
\* ---------------------------------------------------------------------------

\* Real OS reboot: Android wipes all AlarmManager triggers and enqueues ResetAlarmAfterBoot.
OsReboot ==
    /\ Quiescent
    /\ ~bootDone
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ bootPc' = "wait_lock"
    /\ bootAttempt' = 1
    /\ bootDone' = TRUE
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* resetAlarmAfterBoot.kt (TIME_CHANGED / MY_PACKAGE_REPLACED) — reads enabled alarms up front (OUTSIDE lock)
BootReadEnabled ==
    /\ bootPc = "idle"
    /\ ~bootDone
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ bootPc' = "wait_lock"
    /\ bootAttempt' = 1
    /\ bootDone' = TRUE
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* RescheduleAlarmUseCase.kt — acquire lock, re-read live row (requireCurrentlyEnabled = true), compute next trigger
BootAcquireAndCheck ==
    /\ bootPc = "wait_lock"
    /\ lockHolder = "none"
    /\ IF ~dbExists \/ ~dbReady
       THEN /\ bootPc' = "idle"
            /\ UNCHANGED <<lockHolder, bootDay, bootSlot, bootAttempt>>
       ELSE IF dbDay >= lastFiredDay /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
       THEN /\ lockHolder' = "boot"
            /\ bootDay' = dbDay
            /\ bootSlot' = NextSlotAfter(dbDay, 1)
            /\ bootPc' = "update_db"
            /\ UNCHANGED bootAttempt
       ELSE IF dbDay < MAX_DAY /\ NextSlotAfter(dbDay + 1, 1) <= MAX_SLOT
       THEN /\ lockHolder' = "boot"
            /\ bootDay' = dbDay + 1
            /\ bootSlot' = NextSlotAfter(dbDay + 1, 1)
            /\ bootPc' = "update_db"
            /\ UNCHANGED bootAttempt
       ELSE IF bootAttempt = 1
       THEN /\ bootPc' = "wait_lock"
            /\ bootAttempt' = 2
            /\ UNCHANGED <<lockHolder, bootDay, bootSlot>>
       ELSE /\ lockHolder' = "boot"
            /\ bootPc' = "fail_db"
            /\ UNCHANGED <<bootDay, bootSlot, bootAttempt>>
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* RescheduleAlarmUseCase.kt — updateAlarm(newAlarm with isReadyToUse = true)
BootUpdateDb ==
    /\ bootPc = "update_db"
    /\ lockHolder = "boot"
    /\ IF dbExists
       THEN /\ dbReady' = TRUE
            /\ dbDay' = bootDay
            /\ bootPc' = "schedule"
            /\ UNCHANGED lockHolder
       ELSE /\ bootPc' = "idle"
            /\ lockHolder' = "none"
            /\ UNCHANGED <<dbReady, dbDay>>
    /\ UNCHANGED <<
        dbExists, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* RescheduleAlarmUseCase.kt + AndroidAlarmScheduler.kt — schedule checks triggerTime > now
BootScheduleOk ==
    /\ bootPc = "schedule"
    /\ lockHolder = "boot"
    /\ IsFuture(bootDay, bootSlot)
    /\ amScheduled' = TRUE
    /\ amDay' = bootDay
    /\ amSlot' = bootSlot
    /\ bootPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* resetAlarmAfterBoot.kt + RescheduleAlarmUseCase.kt — non-final attempt fails (disableOnFailure = false) -> WorkManager retries
BootScheduleFailRetry ==
    /\ bootPc = "schedule"
    /\ lockHolder = "boot"
    /\ bootAttempt = 1
    /\ bootPc' = "wait_lock"
    /\ bootAttempt' = 2
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* resetAlarmAfterBoot.kt + RescheduleAlarmUseCase.kt — final attempt fails (disableOnFailure = true) -> disable DB + cancel AM
BootScheduleFailFinal ==
    /\ bootPc = "schedule"
    /\ lockHolder = "boot"
    /\ bootAttempt = 2
    /\ bootPc' = "fail_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* RescheduleAlarmUseCase.kt — final failure disables alarm in DB
BootFailDisableDb ==
    /\ bootPc = "fail_db"
    /\ lockHolder = "boot"
    /\ IF dbExists THEN dbReady' = FALSE ELSE UNCHANGED dbReady
    /\ bootPc' = "fail_cancel"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* RescheduleAlarmUseCase.kt — final failure cancels AlarmManager and releases lock
BootFailCancelAm ==
    /\ bootPc = "fail_cancel"
    /\ lockHolder = "boot"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ bootPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnPc, toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* ---------------------------------------------------------------------------
\* 6. User toggles alarm ON -> AlarmContainerViewModel.resetAlarm -> RescheduleAlarmUseCase(requireCurrentlyEnabled = false)
\* ---------------------------------------------------------------------------

ToggleOnAcquire ==
    /\ toggleOnPc = "idle"
    /\ ~toggleOnDone
    /\ lockHolder = "none"
    /\ dbExists = TRUE
    /\ ~dbReady
    /\ toggleOnDone' = TRUE
    /\ IF dbDay >= lastFiredDay /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
       THEN /\ lockHolder' = "toggle_on"
            /\ userStopped' = FALSE
            /\ toggleOnDay' = dbDay
            /\ toggleOnSlot' = NextSlotAfter(dbDay, 1)
            /\ toggleOnPc' = "update_db"
       ELSE IF dbDay < MAX_DAY /\ NextSlotAfter(dbDay + 1, 1) <= MAX_SLOT
       THEN /\ lockHolder' = "toggle_on"
            /\ userStopped' = FALSE
            /\ toggleOnDay' = dbDay + 1
            /\ toggleOnSlot' = NextSlotAfter(dbDay + 1, 1)
            /\ toggleOnPc' = "update_db"
       ELSE \* validation fails before DB update; alarm stays disabled
            /\ UNCHANGED <<lockHolder, userStopped, toggleOnDay, toggleOnSlot, toggleOnPc>>
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone
      >>

ToggleOnUpdateDb ==
    /\ toggleOnPc = "update_db"
    /\ lockHolder = "toggle_on"
    /\ IF dbExists
       THEN /\ dbReady' = TRUE
            /\ dbDay' = toggleOnDay
            /\ toggleOnPc' = "schedule"
            /\ UNCHANGED lockHolder
       ELSE /\ toggleOnPc' = "idle"
            /\ lockHolder' = "none"
            /\ UNCHANGED <<dbReady, dbDay>>
    /\ UNCHANGED <<
        dbExists, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnDay, toggleOnSlot, toggleOnDone
      >>

ToggleOnScheduleOk ==
    /\ toggleOnPc = "schedule"
    /\ lockHolder = "toggle_on"
    /\ IsFuture(toggleOnDay, toggleOnSlot)
    /\ amScheduled' = TRUE
    /\ amDay' = toggleOnDay
    /\ amSlot' = toggleOnSlot
    /\ toggleOnPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnDay, toggleOnSlot, toggleOnDone
      >>

ToggleOnScheduleFail ==
    /\ toggleOnPc = "schedule"
    /\ lockHolder = "toggle_on"
    /\ toggleOnPc' = "fail_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnDay, toggleOnSlot, toggleOnDone
      >>

ToggleOnFailDisableDb ==
    /\ toggleOnPc = "fail_db"
    /\ lockHolder = "toggle_on"
    /\ IF dbExists THEN dbReady' = FALSE ELSE UNCHANGED dbReady
    /\ toggleOnPc' = "fail_cancel"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, clockJumped, userStopped, lockHolder,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnDay, toggleOnSlot, toggleOnDone
      >>

ToggleOnFailCancelAm ==
    /\ toggleOnPc = "fail_cancel"
    /\ lockHolder = "toggle_on"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ toggleOnPc' = "idle"
    /\ lockHolder' = "none"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, clockJumped, userStopped,
        rxPending, rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
        bootPc, bootDay, bootSlot, bootAttempt, bootDone,
        toggleOnDay, toggleOnSlot, toggleOnDone
      >>

\* Valid terminal quiescent states (so TLC does not report expected end states as deadlock)
Done ==
    /\ Quiescent
    /\ ~amScheduled
    /\ UNCHANGED vars

Next ==
    \/ AlarmFires
    \/ ClockAdvanceOverdue
    \/ RxAcquireAndRead
    \/ RxScheduleNextOk
    \/ RxScheduleNextFail
    \/ RxRolloverUpdateDb
    \/ RxRolloverScheduleOk
    \/ RxRolloverScheduleFail
    \/ RxFailDisableDb
    \/ RxFailCancelAm
    \/ RxMarkFinishedDb
    \/ RxMarkFinishedCancel
    \/ CancelAcquireAndUpdateDb
    \/ CancelAlarmManager
    \/ DeleteAcquireAndDb
    \/ DeleteCancel
    \/ EditAcquireAndUpsert
    \/ EditScheduleOk
    \/ EditScheduleFail
    \/ EditRollbackDb
    \/ EditRollbackCancel
    \/ OsReboot
    \/ BootReadEnabled
    \/ BootAcquireAndCheck
    \/ BootUpdateDb
    \/ BootScheduleOk
    \/ BootScheduleFailRetry
    \/ BootScheduleFailFinal
    \/ BootFailDisableDb
    \/ BootFailCancelAm
    \/ ToggleOnAcquire
    \/ ToggleOnUpdateDb
    \/ ToggleOnScheduleOk
    \/ ToggleOnScheduleFail
    \/ ToggleOnFailDisableDb
    \/ ToggleOnFailCancelAm
    \/ Done

\* ---------------------------------------------------------------------------
\* Invariants (operator promises)
\* ---------------------------------------------------------------------------

TypeOK ==
    /\ dbExists \in BOOLEAN
    /\ dbReady \in BOOLEAN
    /\ dbDay \in 1..MAX_DAY
    /\ dbRepeats \in BOOLEAN
    /\ amScheduled \in BOOLEAN
    /\ amDay \in 0..MAX_DAY
    /\ amSlot \in 0..MAX_SLOT
    /\ lastFiredDay \in 0..MAX_DAY
    /\ lastFiredSlot \in 0..MAX_SLOT
    /\ clockJumped \in BOOLEAN
    /\ userStopped \in BOOLEAN
    /\ lockHolder \in {"none", "rx", "cancel", "delete", "edit", "boot", "toggle_on"}
    /\ rxPending \in 0..2
    /\ bootAttempt \in 0..2

\* Promise 1: Every scheduled AlarmManager trigger stays inside the configured [1..MAX_SLOT] window
\* and valid repeat days [1..MAX_DAY] (never rings past endTime).
NoTriggerPastEndTime ==
    amScheduled =>
        /\ amSlot \in 1..MAX_SLOT
        /\ amDay \in 1..MAX_DAY

\* Promise 2: Every scheduled AlarmManager trigger is strictly ahead of the last fired trigger
\* (no stale duplicate ring of an already-fired slot).
NoDuplicateTrigger ==
    amScheduled =>
        (amDay > lastFiredDay \/ (amDay = lastFiredDay /\ amSlot > lastFiredSlot))

\* Promise 3: Once no lifecycle operation is in flight, a disabled or deleted alarm
\* never has a live trigger waiting in AlarmManager.
NoGhostAlarm ==
    Quiescent => ((~dbExists \/ ~dbReady) => ~amScheduled)

\* Promise 4: Once no lifecycle operation is in flight, an enabled alarm in Room
\* always has a live trigger registered in AlarmManager.
NoSilentEnabledAlarm ==
    Quiescent => ((dbExists /\ dbReady) => amScheduled)

\* Promise 5: Once the user explicitly turned off or deleted the alarm, no background
\* operation (receiver rollover or boot reschedule) resurrects it as enabled.
NoUserDisableResurrection ==
    (Quiescent /\ userStopped) => (~dbExists \/ ~dbReady)

=============================================================================
