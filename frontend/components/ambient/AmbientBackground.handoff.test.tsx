import fs from "node:fs";
import path from "node:path";

/** US-26 R-26-3: nền phải là bản chép nguyên của bàn giao (shader, ORBS, flat, dpr, low-power, 30 fps, PerformanceMonitor). */
const ROOT = path.resolve(__dirname, "..", "..", "..");
const read = (p: string) => fs.readFileSync(path.join(ROOT, p), "utf8").replace(/\r\n/g, "\n");

describe("S-26-3: AmbientBackground giống bàn giao", () => {
  it("S-26-3: frontend/components/ambient/AmbientBackground.tsx giống từng dòng design/handoff/glass-ui/src/AmbientBackground.tsx", () => {
    const handoff = read("design/handoff/glass-ui/src/AmbientBackground.tsx");
    const app = read("frontend/components/ambient/AmbientBackground.tsx");
    expect(app.split("\n")).toEqual(handoff.split("\n"));
  });
});
