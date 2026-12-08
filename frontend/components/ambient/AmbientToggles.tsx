"use client";
import { useAmbient } from "./AmbientShell";

/** US-26 R-26-6/7 — 2 công tắc trên thanh điều hướng (WCAG 2.2.2: dừng được nền tự chạy). */
export function AmbientToggles() {
  const { motion, solid, setMotion, setSolid } = useAmbient();
  return (
    <div role="group" aria-label="Hiển thị nền" className="amb-toggles">
      <label className="amb-toggle">
        <input type="checkbox" data-testid="ambient-motion" checked={motion} onChange={(e) => setMotion(e.target.checked)} />
        Nền chuyển động
      </label>
      <label className="amb-toggle">
        <input type="checkbox" data-testid="ambient-solid" checked={solid} onChange={(e) => setSolid(e.target.checked)} />
        Mặt nền đặc
      </label>
    </div>
  );
}
