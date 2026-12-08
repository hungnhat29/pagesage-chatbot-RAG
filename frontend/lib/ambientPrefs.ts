/** US-26 — lựa chọn nền lưu ở localStorage (chưa làm). */
export type AmbientPrefs = { motion: boolean | null; solid: boolean };
export const PREFS_SCRIPT = "";
export function readPrefs(): AmbientPrefs {
  throw new Error("chưa làm");
}
