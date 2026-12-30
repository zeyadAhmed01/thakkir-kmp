// Run only in your own legacy Thakkir web origin. No network or storage writes.
// Download a new copy. The Android preview remains read-only until you confirm.
(() => {
  const current = localStorage.getItem("thakkir_state_v2");
  const raw = current ?? localStorage.getItem("thakkir_state");
  if (!raw) throw new Error("No saved Thakkir state on this origin");
  const parsed = JSON.parse(raw);
  const record = x => x && typeof x === "object" && !Array.isArray(x);
  if (!record(parsed)) throw new Error("Invalid Thakkir data");
  if ("version" in parsed && parsed.version !== 2) throw new Error("Unknown version");
  if ("state" in parsed && "data" in parsed) throw new Error("Ambiguous state");
  const state = parsed.version === 2 ? parsed.state ?? parsed.data : parsed;
  if (!record(state) || "thakkirExtras" in state) throw new Error("Cannot safely merge extras");
  const extras = {};
  for (const key of [
    "user_calendar_events", "adhkar_date", "adhkar_progress", "custom_adhkar",
    "customDhikrTypes", "thakkir_audio_state", "last_adhan_played",
  ]) {
    const value = localStorage.getItem(key);
    if (value !== null) extras[key] = value;
  }
  const data = { ...state, thakkirExtras: extras };
  const blob = new Blob([JSON.stringify({ version: 2, data })], { type: "application/json" });
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob);
  link.download = "thakkir-web-backup.json";
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 10000);
})();
