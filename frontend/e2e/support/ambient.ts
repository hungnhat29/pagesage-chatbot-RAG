import { expect, type Locator, type Page, type Route } from "@playwright/test";
import { fixture, json, mockApi } from "./mock-api";
import { diffRatio, frames } from "./landing3d";

/** US-26 — hỗ trợ e2e nền cầu mờ + kính. Môn 1 = fixture course-with-slides (giống kịch bản demo US-22). */
export const SIZES = [{ w: 1440, h: 900 }, { w: 390, h: 844 }] as const;

export type AppRoute = { name: string; path: string; glass: number; ready: (p: Page) => Locator };

/** 8 route của nhóm (app) và số `.glass` mong đợi (bảng Áp dụng, spec US-26). */
export const APP_ROUTES: AppRoute[] = [
  { name: "thu-vien", path: "/courses", glass: 1, ready: (p) => p.getByTestId("course-card").first() },
  { name: "giao-trinh", path: "/courses/1", glass: 2, ready: (p) => p.getByTestId("toc-tree") },
  { name: "tai-lieu-phu", path: "/courses/1/slides", glass: 2, ready: (p) => p.getByTestId("deck-card").first() },
  { name: "doi-chieu", path: "/courses/1/alignment", glass: 2, ready: (p) => p.getByTestId("alignment-row").first() },
  { name: "kiem-tra-lech", path: "/courses/1/discrepancy", glass: 2, ready: (p) => p.getByTestId("discrepancy-card").first() },
  { name: "hoi-dap", path: "/courses/1/qa", glass: 2, ready: (p) => p.getByLabel("Câu hỏi của bạn") },
  { name: "lo-trinh", path: "/courses/1/study-path", glass: 2, ready: (p) => p.getByTestId("path-list") },
  { name: "ket-qua", path: "/results", glass: 1, ready: (p) => p.getByTestId("results-align") },
];

/** API giả lập đủ cho 8 route (theo demoMocks của US-22 + lộ trình ôn US-14). */
export function appMocks(extra: Record<string, (r: Route) => Promise<void> | void> = {}) {
  let asked = 0;
  return {
    "GET /api/courses": json([fixture("course-with-slides")]),
    "GET /api/courses/1": json(fixture("course-with-slides")),
    "GET /api/documents/11/toc": json(fixture("toc")),
    "GET /api/courses/1/reading-list": json({ text: "6.1; 3.1–3.4", items: [] }),
    "GET /api/documents/21/slides": json(fixture("slides-21")),
    "GET /api/jobs/32": json(fixture("job-slides-failed")),
    "GET /api/documents/21/alignments": json(fixture("alignment-done")),
    "GET /api/documents/21/discrepancies": json(fixture("discrepancy-done")),
    "GET /api/documents/21/discrepancies/estimate": json(fixture("discrepancy-estimate-cached")),
    "GET /api/courses/1/study-path": json(fixture("study-path-done")),
    "POST /api/courses/1/qa": (route: Route) => {
      asked += 1;
      return route.fulfill({ json: asked % 2 === 1 ? fixture("qa-answer-secondary") : fixture("qa-not-found") });
    },
    "GET /api/chunks/555": json(fixture("chunk-555")),
    ...extra,
  };
}

export async function mockApp(page: Page, extra?: Parameters<typeof appMocks>[0]) {
  await mockApi(page, appMocks(extra));
  await page.route("**/eval/results.json", (r) => r.fulfill({ json: fixture("results") }));
}

export async function openRoute(page: Page, r: AppRoute) {
  await page.goto(r.path);
  await expect(r.ready(page)).toBeVisible({ timeout: 30_000 });
}

/** Chờ canvas nền có mặt và đã vẽ vài khung. */
export async function waitCanvas(page: Page) {
  await expect(page.locator(".amb-root canvas")).toHaveCount(1, { timeout: 30_000 });
  await expect.poll(() => page.locator(".amb-root canvas").evaluate((c: HTMLCanvasElement) => c.width), { timeout: 30_000 })
    .toBeGreaterThan(0);
  await frames(page, 6);
}

/** "Ảnh canvas" (spec US-26, mục Định nghĩa): riêng .amb-root, ẩn nội dung đè lên. */
export const ambShot = (page: Page) =>
  page.locator(".amb-root").screenshot({ style: ".app-content { visibility: hidden !important; }", animations: "allow" });

/** 2 ảnh canvas cách 1 000 ms (khoảng thời gian do spec quy định) → tỉ lệ điểm ảnh lệch. */
export async function driftOver1s(page: Page) {
  const a = await ambShot(page);
  await page.waitForTimeout(1_000);
  const b = await ambShot(page);
  return diffRatio(page, a, b);
}

export const motionBox = (p: Page) => p.getByRole("checkbox", { name: "Nền chuyển động" });
export const solidBox = (p: Page) => p.getByRole("checkbox", { name: "Mặt nền đặc" });

/** Kiểm R-26-5 trong trang: số .glass, không lồng kính, không tổ tiên có filter, hộp thoại ngoài kính. */
export function glassAudit(page: Page) {
  return page.evaluate(() => {
    const glass = [...document.querySelectorAll(".glass")];
    const nested: string[] = [];
    for (const g of glass) {
      for (let a = g.parentElement; a; a = a.parentElement) {
        const cs = getComputedStyle(a);
        if (a.classList.contains("glass") || (cs.backdropFilter && cs.backdropFilter !== "none") || cs.filter !== "none") {
          nested.push(`${g.className} ⊂ ${a.tagName}.${a.className}`);
          break;
        }
      }
    }
    const dialogsInGlass = [...document.querySelectorAll('[role="dialog"]')].filter((d) => d.closest(".glass")).length;
    return { count: glass.length, nested, dialogsInGlass };
  });
}

/** R-26-11: quét màu chữ. Vi phạm: chữ màu #B5532F ở bất kỳ đâu; chữ trên kính hoặc thẳng trên nền không phải ink/text. */
export function textColorAudit(page: Page) {
  return page.evaluate(() => {
    const INK = "rgb(35, 27, 22)", TEXT = "rgb(59, 47, 39)", ACCENT = "rgb(181, 83, 47)";
    const opaqueOwnBg = (el: Element) => {
      const cs = getComputedStyle(el);
      const m = cs.backgroundColor.match(/rgba?\(([^)]+)\)/);
      const alpha = m ? (m[1].split(",")[3] === undefined ? 1 : Number(m[1].split(",")[3])) : 0;
      return alpha >= 0.9;
    };
    const bad: string[] = [];
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    for (let n = walker.nextNode(); n; n = walker.nextNode()) {
      if (!n.textContent?.trim()) continue;
      const el = n.parentElement!;
      if (el.closest(".amb-root, script, style, noscript")) continue;
      const r = el.getBoundingClientRect();
      if (r.width === 0 || r.height === 0 || getComputedStyle(el).visibility === "hidden") continue;
      const color = getComputedStyle(el).color;
      const label = `${el.tagName}.${el.className} "${n.textContent.trim().slice(0, 30)}" ${color}`;
      if (color === ACCENT) bad.push("accent-text: " + label);
      // Bề mặt gần nhất: .glass (kính mỏng) → chỉ ink/text; .tint/.surface* → mọi màu token đạt; không có → nền trần.
      const host = el.closest(".glass, .tint, .surface, .surface-solid");
      if (host && !host.classList.contains("glass")) continue;
      let exempt = false;
      for (let a: Element | null = el; a && a !== host && a !== document.body; a = a.parentElement) {
        if (!a.classList.contains("glass-inner") && opaqueOwnBg(a)) { exempt = true; break; }
      }
      if (!exempt && color !== INK && color !== TEXT) bad.push((host ? "on-glass: " : "on-backdrop: ") + label);
    }
    return bad;
  });
}
