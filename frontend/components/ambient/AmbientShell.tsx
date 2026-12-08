"use client";
import dynamic from "next/dynamic";
import { Component, createContext, useContext, useEffect, useState, useSyncExternalStore, type ReactNode } from "react";
import { prefsStore } from "@/lib/ambientPrefs";

/**
 * US-26 — nền cầu mờ cho nhóm route (app) + trạng thái 2 công tắc (README glass-ui mục 3).
 * Nền thật (WebGL) tải sau (ssr: false); gradient CSS .amb-root luôn có ngay từ HTML máy chủ (S-26-L).
 */
const AmbientBackground = dynamic(() => import("./AmbientBackground").then((m) => m.AmbientBackground), {
  ssr: false,
  loading: () => <CssBackdrop />,
});

type Ctx = {
  /** Nền đang chuyển động (lựa chọn rõ của người dùng, hoặc theo hệ thống khi chưa chọn). */
  motion: boolean;
  solid: boolean;
  setMotion: (on: boolean) => void;
  setSolid: (on: boolean) => void;
};
const AmbientCtx = createContext<Ctx | null>(null);

export function useAmbient(): Ctx {
  const ctx = useContext(AmbientCtx);
  if (!ctx) throw new Error("useAmbient phải nằm trong <AmbientShell>");
  return ctx;
}

function CssBackdrop() {
  return <div className="amb-root" aria-hidden="true" />;
}

/** WebGL không tạo được (R-26-10): R3F ném lỗi khi render → chỉ còn gradient CSS, trang vẫn dùng được. */
class BackdropBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  render() {
    return this.state.failed ? <CssBackdrop /> : this.props.children;
  }
}

/**
 * WebGL có tạo được không (R-26-10), kiểm đồng bộ trước khi gắn nền. Không dựa riêng vào BackdropBoundary:
 * R3F tạo renderer trong một hàm async ở layout effect, lỗi ở đó không luôn tới error boundary nên thẻ <canvas>
 * có thể còn lại. Ngữ cảnh thử được nhả ngay để không chiếm suất ngữ cảnh WebGL của trình duyệt.
 */
function hasWebGL(): boolean {
  try {
    const c = document.createElement("canvas");
    const gl = (c.getContext("webgl2") ?? c.getContext("webgl")) as WebGLRenderingContext | null;
    gl?.getExtension?.("WEBGL_lose_context")?.loseContext();
    return !!gl;
  } catch {
    return false;
  }
}

function useReducedMotion() {
  const [reduced, setReduced] = useState(false);
  useEffect(() => {
    const m = window.matchMedia("(prefers-reduced-motion: reduce)");
    const on = () => setReduced(m.matches);
    on();
    m.addEventListener("change", on);
    return () => m.removeEventListener("change", on);
  }, []);
  return reduced;
}

export function AmbientShell({ children }: { children: ReactNode }) {
  // null ở máy chủ / lần hydrate đầu: chưa tạo canvas cho tới khi đọc xong lựa chọn đã lưu (không chạy rồi mới dừng, R-26-6).
  const prefs = useSyncExternalStore(prefsStore.subscribe, prefsStore.get, prefsStore.server);
  const reduced = useReducedMotion();
  // Máy chủ: false nhưng prefs cũng null nên không dùng tới; máy khách tính lại khi hydrate.
  const [webgl] = useState(() => typeof document !== "undefined" && hasWebGL());

  const motion = prefs?.motion ?? !reduced;
  const ctx: Ctx = {
    motion,
    solid: prefs?.solid ?? false,
    setMotion: (on) => prefsStore.set({ motion: on }),
    setSolid: (on) => prefsStore.set({ solid: on }),
  };

  return (
    <AmbientCtx.Provider value={ctx}>
      {prefs && webgl ? (
        <BackdropBoundary>
          {/* reduced={false}: lựa chọn rõ của người dùng thắng hệ thống (R-26-8 v2); mặc định đã tính trong `motion`.
              key={mode}: tạo lại nền khi đổi chế độ. Nếu không, PerformanceMonitor của bản bàn giao thấy nhịp vẽ nhảy từ ~0
              (khung tĩnh, frameloop demand) lên 30 khung/giây, gọi onFallback và gỡ canvas — quả cầu biến mất khi bật lại. */}
          <AmbientBackground key={motion ? "on" : "still"} mode={motion ? "on" : "still"} reduced={false} />
        </BackdropBoundary>
      ) : (
        <CssBackdrop />
      )}
      <div className="app-content relative z-1">{children}</div>
    </AmbientCtx.Provider>
  );
}
