import fs from "node:fs";
import path from "node:path";
import { ORBS } from "@/components/ambient/AmbientBackground";
import { AMB_GRADIENT, SURFACES, TEXT, backdrops, contrastRatio, worstRatio } from "@/lib/contrast";

/** US-26 R-26-11 / S-26-11 — tương phản chữ trên 3 tầng bề mặt, trường hợp xấu nhất (DESIGN.md v2.1). */
const glassCss = () => fs.readFileSync(path.resolve(__dirname, "..", "app", "styles", "glass.css"), "utf8");

describe("S-26-11: tương phản trên kính và nền cầu", () => {
  it("S-26-11: công thức WCAG 2.x khớp bảng DESIGN.md (trắng/đen 21:1, trắng trên accent 4,95:1)", () => {
    expect(contrastRatio("#FFFFFF", "#000000")).toBeCloseTo(21, 2);
    expect(contrastRatio("#FFFFFF", "#B5532F")).toBeCloseTo(4.95, 2);
    expect(contrastRatio("#231B16", "#FFFFFF")).toBeCloseTo(16.94, 2);
  });

  it("S-26-11: tập nền xấu nhất gồm mọi màu ORBS, bản tối 0,92× và 4 màu gradient .amb-root", () => {
    const set = backdrops().map((c) => c.join(","));
    const hex = (h: string, k = 1) => [1, 3, 5].map((i) => (parseInt(h.slice(i, i + 2), 16) / 255) * k).join(",");
    for (const o of ORBS) for (const c of [o.a, o.b]) {
      expect(set).toContain(hex(c));
      expect(set).toContain(hex(c, 0.92));
    }
    for (const g of AMB_GRADIENT) expect(set).toContain(hex(g));
  });

  for (const s of SURFACES) {
    for (const t of s.text) {
      it(`S-26-11: chữ ${t} trên ${s.name} (α ${s.alpha}) ≥ 4,5:1 ở nền xấu nhất`, () => {
        expect(worstRatio(s, TEXT[t])).toBeGreaterThanOrEqual(4.5);
      });
    }
  }

  it("S-26-11: muted và chữ nhấn #8E3B1F trên glass dưới 4,5:1 — lý do cấm (DESIGN.md v2.1: 2,72 / 3,33)", () => {
    const glass = SURFACES.find((s) => s.name === "glass")!;
    expect(glass.text).toEqual(["ink", "text"]);
    expect(worstRatio(glass, TEXT.muted)).toBeCloseTo(2.72, 2);
    expect(worstRatio(glass, TEXT.accentText)).toBeCloseTo(3.33, 2);
  });

  it("S-26-11: số tham chiếu DESIGN.md v2.1 (muted/tint 5,26; #8E3B1F/tint 6,44; ink/glass 7,50; text/glass 5,73)", () => {
    const by = (n: string) => SURFACES.find((s) => s.name === n)!;
    expect(worstRatio(by("tint"), TEXT.muted)).toBeCloseTo(5.26, 2);
    expect(worstRatio(by("tint"), TEXT.accentText)).toBeCloseTo(6.44, 2);
    expect(worstRatio(by("glass"), TEXT.ink)).toBeCloseTo(7.5, 2);
    expect(worstRatio(by("glass"), TEXT.text)).toBeCloseTo(5.73, 2);
  });

  it("S-26-11: α và màu nền trong glass.css khớp bảng tính (đổi CSS mà không đổi bảng thì test báo)", () => {
    const css = glassCss();
    const block = (name: string) => css.match(new RegExp(`@utility ${name} \\{([^}]*)\\}`))![1];
    const minAlpha = (b: string) => Math.min(...[...b.matchAll(/background:[^;]*/g)].flatMap((m) =>
      [...m[0].matchAll(/rgba\([^)]*,\s*([\d.]+)\)/g)].map((x) => Number(x[1]))));
    for (const s of SURFACES) expect(minAlpha(block(s.name)), s.name).toBeCloseTo(s.alpha, 5);
    const amb = css.match(/\.amb-root \{([^}]*)\}/)![1];
    const hexes = [...new Set([...amb.matchAll(/#[0-9A-Fa-f]{6}/g)].map((m) => m[0].toUpperCase()))];
    expect(hexes.sort()).toEqual([...AMB_GRADIENT].sort());
  });
});
