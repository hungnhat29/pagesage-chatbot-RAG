import fs from "node:fs";
import path from "node:path";

/**
 * US-26 R-26-3: nền là bản chép của bàn giao (shader, ORBS, flat, dpr, low-power, 30 fps, PerformanceMonitor),
 * khác đúng 1 dòng (spec v5): PerformanceMonitor thêm bounds={() => [20, Infinity]} — xem spec, Lịch sử v5.
 */
const ROOT = path.resolve(__dirname, "..", "..", "..");
const read = (p: string) => fs.readFileSync(path.join(ROOT, p), "utf8").replace(/\r\n/g, "\n");
const HANDOFF_MONITOR = "          <PerformanceMonitor flipflops={3} onFallback={() => setWeak(true)} />";
const APP_MONITOR = "          <PerformanceMonitor flipflops={3} bounds={() => [20, Infinity]} onFallback={() => setWeak(true)} />";

describe("S-26-3: AmbientBackground giống bàn giao", () => {
  it("S-26-3: giống từng dòng design/handoff/glass-ui/src/AmbientBackground.tsx, trừ đúng dòng PerformanceMonitor (thêm bounds)", () => {
    const handoff = read("design/handoff/glass-ui/src/AmbientBackground.tsx").split("\n");
    const app = read("frontend/components/ambient/AmbientBackground.tsx").split("\n");
    expect(handoff).toContain(HANDOFF_MONITOR);
    expect(app).toEqual(handoff.map((l) => (l === HANDOFF_MONITOR ? APP_MONITOR : l)));
  });
});
