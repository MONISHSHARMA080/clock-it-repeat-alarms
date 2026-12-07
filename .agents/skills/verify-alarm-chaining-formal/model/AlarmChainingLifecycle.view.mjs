export const title = "Clock It - Alarm Chaining and Lifecycle Consistency";

export const colors = {
  Active: "teal",
  InFlight: "blue",
  Stopped: "tan",
  Broken: "orange",
};

const isQuiescent = (v) =>
  v.rxPc === "idle" &&
  v.cancelPc === "idle" &&
  v.deletePc === "idle" &&
  v.editPc === "idle" &&
  v.bootPc === "idle";

export const state = (v) => {
  const q = isQuiescent(v);
  if (!q) {
    const busy = [];
    if (v.rxPc !== "idle") busy.push("chaining");
    if (v.cancelPc !== "idle") busy.push("toggling off");
    if (v.deletePc !== "idle") busy.push("deleting");
    if (v.editPc !== "idle") busy.push("editing");
    if (v.bootPc !== "idle") busy.push("boot rescheduling");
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
    case "RxReadDb":
      return to.rxPc === "idle"
        ? "receiver sees alarm off/deleted"
        : "receiver reads enabled alarm";
    case "RxScheduleNext":
      return `receiver schedules next ring ${to.amSlot}`;
    case "RxRolloverUpdateDb":
      return to.rxPc === "idle"
        ? "rollover sees row deleted"
        : `rollover writes day ${to.dbDay} enabled`;
    case "RxRolloverSchedule":
      return `rollover schedules day ${to.amDay} ring 1`;
    case "RxMarkFinished":
      return "receiver marks series finished";
    case "CancelUpdateDb":
      return "user toggles alarm OFF in DB";
    case "CancelAlarmManager":
      return "cancel clears AlarmManager";
    case "DeleteStart":
      return "user taps Delete";
    case "DeleteDb":
      return "delete removes DB row";
    case "DeleteCancel":
      return "delete clears AlarmManager";
    case "EditUpsert":
      return "user edits and upserts alarm";
    case "EditScheduleOk":
      return "edit schedules new trigger";
    case "EditScheduleFail":
      return "edit schedule fails";
    case "EditRollbackDb":
      return "rollback restores DB row";
    case "EditRollbackCancel":
      return "rollback cancels AlarmManager";
    case "BootReadEnabled":
      return "boot worker snapshots enabled alarm";
    case "BootUpdateDb":
      return "boot worker writes enabled alarm";
    case "BootScheduleOk":
      return "boot worker schedules trigger";
    case "BootScheduleFail":
      return "boot schedule fails (cancels AM, keeps DB on)";
    case "Done":
      return null;
    default:
      return action;
  }
};
