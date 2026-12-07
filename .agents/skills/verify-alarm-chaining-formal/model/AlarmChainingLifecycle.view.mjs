export const title = "Clock It - Alarm Chaining and Lifecycle Consistency";

export const colors = {
  Active: "teal",
  InFlight: "blue",
  Stopped: "tan",
  Broken: "orange",
};

const isQuiescent = (v) =>
  v.rxPending === 0 &&
  v.rxPc === "idle" &&
  v.cancelPc === "idle" &&
  v.deletePc === "idle" &&
  v.editPc === "idle" &&
  v.bootPc === "idle" &&
  v.toggleOnPc === "idle" &&
  v.lockHolder === "none";

export const state = (v) => {
  const q = isQuiescent(v);
  if (!q) {
    const busy = [];
    if (v.rxPending > 0 || v.rxPc !== "idle") busy.push("chaining");
    if (v.cancelPc !== "idle") busy.push("toggling off");
    if (v.deletePc !== "idle") busy.push("deleting");
    if (v.editPc !== "idle") busy.push("editing");
    if (v.bootPc !== "idle") busy.push("boot rescheduling");
    if (v.toggleOnPc !== "idle") busy.push("toggling on");
    return `In flight: ${busy.join(" + ")}`;
  }
  if (!v.dbExists && v.amScheduled) return "Deleted in DB, still scheduled (ghost)";
  if (v.dbExists && !v.dbReady && v.amScheduled) return "Disabled in DB, still scheduled (ghost)";
  if (v.dbExists && v.dbReady && !v.amScheduled) return "Enabled in DB, nothing scheduled (silent)";
  if (v.dbExists && v.dbReady && v.userStopped) return "Resurrected after user turned off";
  if (!v.dbExists) return "Deleted and cancelled";
  if (!v.dbReady) return "Disabled and cancelled";
  return `Active (day ${v.dbDay}, next ring ${v.amSlot})`;
};

export const group = (v) => {
  const q = isQuiescent(v);
  if (!q) return "InFlight";
  if (
    (!v.dbExists && v.amScheduled) ||
    (!v.dbReady && v.amScheduled) ||
    (v.dbExists && v.dbReady && !v.amScheduled) ||
    (v.dbExists && v.dbReady && v.userStopped)
  ) {
    return "Broken";
  }
  if (!v.dbExists || !v.dbReady) return "Stopped";
  return "Active";
};

export const step = (action, _from, to) => {
  switch (action) {
    case "AlarmFires":
      return `alarm rings (day ${to.lastFiredDay}, ring ${to.lastFiredSlot})`;
    case "ClockAdvanceOverdue":
      return `clock advances overdue into day ${to.lastFiredDay} past ring ${to.lastFiredSlot}`;
    case "RxAcquireAndRead":
      return to.rxPc === "idle"
        ? "receiver acquires lock, sees alarm off/deleted"
        : "receiver acquires lock and reads enabled alarm";
    case "RxScheduleNextOk":
      return `receiver schedules next ring ${to.amSlot} and releases lock`;
    case "RxScheduleNextFail":
      return "receiver schedule fails";
    case "RxRolloverUpdateDb":
      return to.rxPc === "idle"
        ? "rollover sees row deleted"
        : to.rxPc === "fail_db"
          ? "rollover validation fails"
          : `rollover writes day ${to.dbDay} enabled`;
    case "RxRolloverScheduleOk":
      return `rollover schedules day ${to.amDay} ring ${to.amSlot} and releases lock`;
    case "RxRolloverScheduleFail":
      return "rollover schedule fails";
    case "RxFailDisableDb":
      return "receiver error handler disables DB row";
    case "RxFailCancelAm":
      return "receiver error handler cancels AlarmManager and releases lock";
    case "RxMarkFinishedDb":
      return "receiver marks series finished in DB";
    case "RxMarkFinishedCancel":
      return "receiver clears AlarmManager and releases lock";
    case "CancelAcquireAndUpdateDb":
      return "user toggles alarm OFF under lock";
    case "CancelAlarmManager":
      return "cancel clears AlarmManager and releases lock";
    case "DeleteAcquireAndDb":
      return "user deletes alarm row under lock";
    case "DeleteCancel":
      return "delete clears AlarmManager and releases lock";
    case "EditAcquireAndUpsert":
      return "user edits and upserts alarm under lock";
    case "EditScheduleOk":
      return "edit schedules new trigger and releases lock";
    case "EditScheduleFail":
      return "edit schedule fails";
    case "EditRollbackDb":
      return to.editPc === "idle"
        ? "rollback restores enabled DB row (keeps AM) and releases lock"
        : "rollback restores disabled DB row";
    case "EditRollbackCancel":
      return "rollback cancels AlarmManager and releases lock";
    case "OsReboot":
      return "OS reboots (clears AlarmManager and queues boot worker)";
    case "BootReadEnabled":
      return "boot worker snapshots enabled alarm";
    case "BootAcquireAndCheck":
      return to.bootPc === "idle"
        ? "boot worker acquires lock, sees alarm off/deleted"
        : "boot worker acquires lock and validates live alarm";
    case "BootUpdateDb":
      return "boot worker writes enabled alarm";
    case "BootScheduleOk":
      return "boot worker schedules trigger and releases lock";
    case "BootScheduleFailRetry":
      return "boot schedule fails (retry pending, keeps DB on)";
    case "BootScheduleFailFinal":
      return "boot final attempt fails";
    case "BootFailDisableDb":
      return "boot final failure disables DB row";
    case "BootFailCancelAm":
      return "boot final failure cancels AlarmManager and releases lock";
    case "ToggleOnAcquire":
      return to.toggleOnPc === "idle"
        ? "toggle ON fails validation (stays disabled)"
        : "user toggles alarm ON under lock";
    case "ToggleOnUpdateDb":
      return "toggle ON writes enabled alarm";
    case "ToggleOnScheduleOk":
      return `toggle ON schedules day ${to.amDay} ring ${to.amSlot} and releases lock`;
    case "ToggleOnScheduleFail":
      return "toggle ON schedule fails";
    case "ToggleOnFailDisableDb":
      return "toggle ON failure disables DB row";
    case "ToggleOnFailCancelAm":
      return "toggle ON failure cancels AlarmManager and releases lock";
    case "Done":
      return null;
    default:
      return action;
  }
};
