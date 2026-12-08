/**
 * US-26 R-26-6/7/8 — lựa chọn nền của người dùng, lưu ở localStorage["ambient"].
 * motion: true/false = người dùng đã chọn; null = theo hệ thống (prefers-reduced-motion).
 */
export type AmbientPrefs = { motion: boolean | null; solid: boolean };

export const PREFS_KEY = "ambient";
export const DEFAULT_PREFS: AmbientPrefs = { motion: null, solid: false };

export function readPrefs(): AmbientPrefs {
  try {
    const raw: unknown = JSON.parse(localStorage.getItem(PREFS_KEY) ?? "null");
    if (!raw || typeof raw !== "object") return { ...DEFAULT_PREFS };
    const { motion, solid } = raw as Record<string, unknown>;
    return { motion: typeof motion === "boolean" ? motion : null, solid: solid === true };
  } catch {
    return { ...DEFAULT_PREFS };
  }
}

export function writePrefs(p: AmbientPrefs) {
  try {
    localStorage.setItem(PREFS_KEY, JSON.stringify(p));
  } catch {
    /* localStorage bị chặn: giữ lựa chọn trong phiên */
  }
}

export function applySurface(solid: boolean) {
  if (solid) document.documentElement.dataset.surface = "solid";
  else document.documentElement.removeAttribute("data-surface");
}

/** Chạy trong <head> trước lần vẽ đầu (R-26-7): đặt html[data-surface] để không nhấp nháy kính → đặc. */
export const PREFS_SCRIPT =
  `try{var p=JSON.parse(localStorage.getItem("${PREFS_KEY}")||"null");` +
  `if(p&&p.solid===true)document.documentElement.dataset.surface="solid"}catch(e){}`;

/**
 * Kho lựa chọn cho useSyncExternalStore: máy chủ và lần hydrate đầu thấy `null` (chưa đọc), sau đó client đọc
 * localStorage — không lệch hydration, không setState trong effect. Bộ nhớ đệm xóa khi không còn ai đăng ký.
 */
let cache: AmbientPrefs | undefined;
const subscribers = new Set<() => void>();

export const prefsStore = {
  subscribe(cb: () => void) {
    subscribers.add(cb);
    return () => {
      subscribers.delete(cb);
      if (subscribers.size === 0) cache = undefined;
    };
  },
  get(): AmbientPrefs {
    return (cache ??= readPrefs());
  },
  server(): AmbientPrefs | null {
    return null;
  },
  set(p: Partial<AmbientPrefs>) {
    cache = { ...prefsStore.get(), ...p };
    writePrefs(cache);
    applySurface(cache.solid);
    subscribers.forEach((f) => f());
  },
};
