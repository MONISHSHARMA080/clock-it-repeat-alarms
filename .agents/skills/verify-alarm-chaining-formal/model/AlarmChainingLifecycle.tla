------------------------ MODULE AlarmChainingLifecycle ------------------------
EXTENDS Naturals, Sequences

(*
 * Formal TLA+ model of Clock It's alarm chaining & lifecycle state machine.
 *
 * Faithful to commit 005501315555d8d731d99c11aa4de8546e944746:
 *   - AlarmEntity.kt: AlarmData.alarmTimeSequence / getNextAlarmTriggerTime / rollOverIfTimeIntervalPassed
 *   - ScheduleNextAlarmInSeriesUseCase.kt (invoked by AlarmReceiver.kt via goAsync)
 *   - CancelAlarmUseCase.kt (Home switch toggle OFF)
 *   - DeleteAlarmUseCase.kt (parallel DB delete + AlarmManager cancel)
 *   - StartAlarmSeriesUseCase.kt (Edit alarm + rollbackFailedStart)
 *   - resetAlarmAfterBoot.kt + RescheduleAlarmUseCase.kt (boot/time reschedule, disableOnFailure = false)
 *   - AndroidAlarmScheduler.kt (AlarmManager.setAlarmClock / cancel)
 *)

CONSTANTS MAX_SLOT, MAX_DAY

VARIABLES
    \* Room database (AlarmData row for a single alarm series id)
    dbExists, dbReady, dbDay, dbRepeats,
    \* Android AlarmManager (single PendingIntent slot keyed by alarm.id)
    amScheduled, amDay, amSlot,
    \* Delivery history & user intent
    lastFiredDay, lastFiredSlot, userStopped,
    \* In-flight AlarmReceiver -> ScheduleNextAlarmInSeriesUseCase
    rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
    \* In-flight CancelAlarmUseCase (user toggle OFF)
    cancelPc,
    \* In-flight DeleteAlarmUseCase (user delete)
    deletePc,
    \* In-flight StartAlarmSeriesUseCase (user edit)
    editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
    \* In-flight ResetAlarmAfterBoot -> RescheduleAlarmUseCase(disableOnFailure = false)
    bootPc, bootDay, bootSlot, bootDone

vars == <<
    dbExists, dbReady, dbDay, dbRepeats,
    amScheduled, amDay, amSlot,
    lastFiredDay, lastFiredSlot, userStopped,
    rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
    cancelPc, deletePc,
    editPc, editPrevReady, editTargetDay, editTargetSlot, editDone,
    bootPc, bootDay, bootSlot, bootDone
>>

\* True when no lifecycle use case is mid-flight.
Quiescent ==
    /\ rxPc = "idle"
    /\ cancelPc = "idle"
    /\ deletePc = "idle"
    /\ editPc = "idle"
    /\ bootPc = "idle"

NextSlotAfter(day, slot) ==
    IF day = lastFiredDay /\ lastFiredSlot >= slot
    THEN lastFiredSlot + 1
    ELSE slot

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
    /\ userStopped = FALSE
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
    /\ bootDone = FALSE

\* ---------------------------------------------------------------------------
\* 1. AlarmManager fires -> AlarmReceiver.onReceive -> ScheduleNextAlarmInSeriesUseCase
\* ---------------------------------------------------------------------------

\* OS delivers the one-shot AlarmManager alarm and starts AlarmReceiver.onReceive.
AlarmFires ==
    /\ amScheduled = TRUE
    /\ rxPc = "idle"
    /\ amScheduled' = FALSE
    /\ lastFiredDay' = amDay
    /\ lastFiredSlot' = amSlot
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ rxPc' = "read"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats, userStopped,
        rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt:25-38 — getAlarmById + branch decision
RxReadDb ==
    /\ rxPc = "read"
    /\ IF ~dbExists \/ ~dbReady
       THEN /\ rxPc' = "idle"
            /\ UNCHANGED <<rxSnapDay, rxSnapSlot, rxSnapRepeats>>
       ELSE /\ rxSnapDay' = dbDay
            /\ rxSnapSlot' = lastFiredSlot
            /\ rxSnapRepeats' = dbRepeats
            /\ rxPc' =
                IF lastFiredSlot < MAX_SLOT THEN "sched_next"
                ELSE IF dbRepeats /\ dbDay < MAX_DAY THEN "rollover_db"
                ELSE "mark_done"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt:48 — scheduleWithinWindow (uses stale snapshot!)
RxScheduleNext ==
    /\ rxPc = "sched_next"
    /\ amScheduled' = TRUE
    /\ amDay' = rxSnapDay
    /\ amSlot' = rxSnapSlot + 1
    /\ rxPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt:74 — rollOverToNextRepeatDay updateAlarm(newAlarm)
RxRolloverUpdateDb ==
    /\ rxPc = "rollover_db"
    /\ IF dbExists
       THEN /\ dbReady' = TRUE
            /\ dbDay' = rxSnapDay + 1
            /\ rxPc' = "rollover_sched"
       ELSE \* rowsAffected == 0 -> returns DatabaseOperationFailed
            /\ rxPc' = "idle"
            /\ UNCHANGED <<dbReady, dbDay>>
    /\ UNCHANGED <<
        dbExists, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt:81 — rollOverToNextRepeatDay alarmScheduler.schedule
RxRolloverSchedule ==
    /\ rxPc = "rollover_sched"
    /\ amScheduled' = TRUE
    /\ amDay' = rxSnapDay + 1
    /\ amSlot' = 1
    /\ rxPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ScheduleNextAlarmInSeriesUseCase.kt:92 — markSeriesFinished updateAlarm(isReadyToUse = false)
RxMarkFinished ==
    /\ rxPc = "mark_done"
    /\ IF dbExists THEN dbReady' = FALSE ELSE UNCHANGED dbReady
    /\ rxPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ---------------------------------------------------------------------------
\* 2. User toggles alarm OFF -> CancelAlarmUseCase.invoke
\* ---------------------------------------------------------------------------

\* CancelAlarmUseCase.kt:20 — updateAlarm(isReadyToUse = false)
CancelUpdateDb ==
    /\ cancelPc = "idle"
    /\ deletePc = "idle"
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ ~userStopped
    /\ dbReady' = FALSE
    /\ userStopped' = TRUE
    /\ cancelPc' = "cancel_am"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* CancelAlarmUseCase.kt:28 — alarmScheduler.cancel(alarm)
CancelAlarmManager ==
    /\ cancelPc = "cancel_am"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ cancelPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ---------------------------------------------------------------------------
\* 3. User deletes alarm -> DeleteAlarmUseCase.invoke (parallel DB delete + AM cancel)
\* ---------------------------------------------------------------------------

\* DeleteAlarmUseCase.kt:25 — launch parallel deleteAlarm + cancel
DeleteStart ==
    /\ deletePc = "idle"
    /\ cancelPc = "idle"
    /\ dbExists = TRUE
    /\ ~userStopped
    /\ userStopped' = TRUE
    /\ deletePc' = "started"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* DeleteAlarmUseCase.kt:26 — alarmRepository.deleteAlarm(alarm)
DeleteDb ==
    /\ deletePc \in {"started", "am_only"}
    /\ dbExists' = FALSE
    /\ dbReady' = FALSE
    /\ deletePc' = IF deletePc = "started" THEN "db_only" ELSE "idle"
    /\ UNCHANGED <<
        dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* DeleteAlarmUseCase.kt:27 — alarmScheduler.cancel(alarm)
DeleteCancel ==
    /\ deletePc \in {"started", "db_only"}
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ deletePc' = IF deletePc = "started" THEN "am_only" ELSE "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ---------------------------------------------------------------------------
\* 4. User edits alarm -> StartAlarmSeriesUseCase.invoke (with rollbackFailedStart)
\* ---------------------------------------------------------------------------

\* StartAlarmSeriesUseCase.kt:33-41 — compute triggerTime from now, read previousAlarm, upsertAlarm(readyAlarm)
EditUpsert ==
    /\ editPc = "idle"
    /\ ~editDone
    /\ ~userStopped
    /\ dbExists = TRUE
    /\ dbDay >= lastFiredDay
    /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
    /\ editPrevReady' = dbReady
    /\ editTargetDay' = dbDay
    /\ editTargetSlot' = NextSlotAfter(dbDay, 1)
    /\ dbReady' = TRUE
    /\ editPc' = "upserted"
    /\ editDone' = TRUE
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, bootPc, bootDay, bootSlot, bootDone
      >>

\* StartAlarmSeriesUseCase.kt:48 + AndroidAlarmScheduler.kt:47 (validate checks endTime >= now, i.e. editTargetDay >= lastFiredDay)
EditScheduleOk ==
    /\ editPc = "upserted"
    /\ editTargetDay >= lastFiredDay
    /\ amScheduled' = TRUE
    /\ amDay' = editTargetDay
    /\ amSlot' = editTargetSlot
    /\ editPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* StartAlarmSeriesUseCase.kt:50-58 — alarmScheduler.schedule fails (validation or OS error) -> rollbackFailedStart
EditScheduleFail ==
    /\ editPc = "upserted"
    /\ editPc' = "rollback_db"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* StartAlarmSeriesUseCase.kt:70-71 — rollback restores previousAlarm in DB
EditRollbackDb ==
    /\ editPc = "rollback_db"
    /\ IF dbExists THEN dbReady' = editPrevReady ELSE UNCHANGED dbReady
    /\ editPc' = "rollback_cancel"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* StartAlarmSeriesUseCase.kt:75 — rollback unconditionally cancels AlarmManager
EditRollbackCancel ==
    /\ editPc = "rollback_cancel"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ editPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootPc, bootDay, bootSlot, bootDone
      >>

\* ---------------------------------------------------------------------------
\* 5. OS boot / time change -> ResetAlarmAfterBoot -> RescheduleAlarmUseCase(disableOnFailure = false)
\* ---------------------------------------------------------------------------

\* resetAlarmAfterBoot.kt:47-48 — reads enabled alarms up front
BootReadEnabled ==
    /\ bootPc = "idle"
    /\ ~bootDone
    /\ dbExists = TRUE
    /\ dbReady = TRUE
    /\ dbDay >= lastFiredDay
    /\ NextSlotAfter(dbDay, 1) <= MAX_SLOT
    /\ bootDay' = dbDay
    /\ bootSlot' = NextSlotAfter(dbDay, 1)
    /\ bootPc' = "update_db"
    /\ bootDone' = TRUE
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone
      >>

\* RescheduleAlarmUseCase.kt:41 — alarmRepository.updateAlarm(newAlarm with isReadyToUse = true)
BootUpdateDb ==
    /\ bootPc = "update_db"
    /\ IF dbExists THEN dbReady' = TRUE ELSE UNCHANGED dbReady
    /\ bootPc' = "schedule"
    /\ UNCHANGED <<
        dbExists, dbDay, dbRepeats,
        amScheduled, amDay, amSlot, lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootDay, bootSlot, bootDone
      >>

\* RescheduleAlarmUseCase.kt:42 + AndroidAlarmScheduler.kt:47 (validate checks endTime >= now, i.e. bootDay >= lastFiredDay)
BootScheduleOk ==
    /\ bootPc = "schedule"
    /\ bootDay >= lastFiredDay
    /\ amScheduled' = TRUE
    /\ amDay' = bootDay
    /\ amSlot' = bootSlot
    /\ bootPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootDay, bootSlot, bootDone
      >>

\* RescheduleAlarmUseCase.kt:44-49 — schedule fails with disableOnFailure = false -> cancels AM, leaves DB enabled
BootScheduleFail ==
    /\ bootPc = "schedule"
    /\ amScheduled' = FALSE
    /\ amDay' = 0
    /\ amSlot' = 0
    /\ bootPc' = "idle"
    /\ UNCHANGED <<
        dbExists, dbReady, dbDay, dbRepeats,
        lastFiredDay, lastFiredSlot, userStopped,
        rxPc, rxSnapDay, rxSnapSlot, rxSnapRepeats,
        cancelPc, deletePc, editPc, editPrevReady, editTargetDay, editTargetSlot, editDone, bootDay, bootSlot, bootDone
      >>

\* Valid terminal quiescent states (so TLC does not report expected end states as deadlock)
Done ==
    /\ Quiescent
    /\ ~amScheduled
    /\ UNCHANGED vars

Next ==
    \/ AlarmFires
    \/ RxReadDb
    \/ RxScheduleNext
    \/ RxRolloverUpdateDb
    \/ RxRolloverSchedule
    \/ RxMarkFinished
    \/ CancelUpdateDb
    \/ CancelAlarmManager
    \/ DeleteStart
    \/ DeleteDb
    \/ DeleteCancel
    \/ EditUpsert
    \/ EditScheduleOk
    \/ EditScheduleFail
    \/ EditRollbackDb
    \/ EditRollbackCancel
    \/ BootReadEnabled
    \/ BootUpdateDb
    \/ BootScheduleOk
    \/ BootScheduleFail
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
    /\ userStopped \in BOOLEAN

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

\* Promise 2: Once no lifecycle operation is in flight, a disabled or deleted alarm
\* never has a live trigger waiting in AlarmManager.
NoGhostAlarm ==
    Quiescent => ((~dbExists \/ ~dbReady) => ~amScheduled)

\* Promise 3: Once no lifecycle operation is in flight, an enabled alarm in Room
\* always has a live trigger registered in AlarmManager.
NoSilentEnabledAlarm ==
    Quiescent => ((dbExists /\ dbReady) => amScheduled)

\* Promise 4: Once the user explicitly turned off or deleted the alarm, no background
\* operation (receiver rollover or boot reschedule) resurrects it as enabled.
NoUserDisableResurrection ==
    (Quiescent /\ userStopped) => (~dbExists \/ ~dbReady)

=============================================================================
