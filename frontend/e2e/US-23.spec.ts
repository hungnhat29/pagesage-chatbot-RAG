import { expect, test, type Page } from "@playwright/test";
import { json, mockApi } from "./support/mock-api";
import {
  HEADER, SIZES, STEP_COUNT, canvasShot, countWorkers, disableWebGL, distinctColors, frames, gotoStep, same, scrollToF,
  shotName, stableCanvas, waitStageReady,
} from "./support/landing3d";

/**
 * US-23 — Trang giới thiệu 3D kể chuyện theo cuộn (specs/US-23/spec.md v2).
 * Chromium chạy WebGL qua SwiftShader (playwright.config.ts). Lớp `gt-*` là tên cố định của mã bàn giao
 * (không có testid trong markup gốc) — chỉ dùng khi không có role tương đương.
 */
test.setTimeout(120_000);

const TL = ["Tổng quan", "Stacks 4", "Stacks 10", "Stacks 7", "Stacks 13", "Lists 7"];

async function open(page: Page, w = 1440, h = 900) {
  await page.setViewportSize({ width: w, height: h });
  await page.goto("/");
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible({ timeout: 30_000 });
  await waitStageReady(page);
}
const timeline = (page: Page) => page.getByRole("navigation", { name: "Các bước" });
const stats = (page: Page) => page.locator("aside");
const canvas = (page: Page) => page.locator("canvas").first();

test.describe("US-23 — sân khấu, HUD, nội dung", () => {
  for (const { w, h } of SIZES) {
    test(`S-23-1: ${w}×${h} — canvas bằng khung sân khấu, sân khấu dính dưới header`, async ({ page }) => {
      await open(page, w, h);
      const size = () => canvas(page).evaluate((c: HTMLCanvasElement) =>
        ({ cw: c.clientWidth, ch: c.clientHeight, w: c.width, dpr: Math.min(window.devicePixelRatio, 2) }));
      let s = await size();
      expect(Math.abs(s.cw - w)).toBeLessThanOrEqual(1);
      expect(Math.abs(s.ch - (h - HEADER))).toBeLessThanOrEqual(1);
      expect(s.w).toBe(Math.round(s.cw * s.dpr));
      await gotoStep(page, 3);
      const top = await page.locator(".gt-stage").evaluate((e) => e.getBoundingClientRect().top);
      expect(Math.abs(top - HEADER)).toBeLessThanOrEqual(1);
      s = await size();
      expect(Math.abs(s.cw - w)).toBeLessThanOrEqual(1);
      expect(Math.abs(s.ch - (h - HEADER))).toBeLessThanOrEqual(1);
    });
  }

  test("S-23-1: đổi cỡ 1440×900 → 390×844 không tải lại — canvas theo khung mới", async ({ page }) => {
    await open(page);
    await page.setViewportSize({ width: 390, height: 844 });
    await expect.poll(() => canvas(page).evaluate((c: HTMLCanvasElement) => [c.clientWidth, c.clientHeight]))
      .toEqual([390, 844 - HEADER]);
  });

  test("S-23-4: bảng số, timeline, pill — bấm timeline/pill cuộn đúng bước; thanh chạy theo p", async ({ page }) => {
    await open(page);
    await expect(stats(page)).toContainText("CTDL&GT");
    await expect(stats(page)).toContainText("Môn mẫu");
    await expect(stats(page).locator("dl > div")).toHaveCount(5);
    const btns = timeline(page).getByRole("button");
    await expect(btns).toHaveText(TL);
    await expect(btns.nth(0)).toHaveAttribute("aria-current", "step");
    const pills = page.getByRole("group", { name: "Bộ slide" });
    await expect(pills.getByRole("button", { name: "Stacks" })).toHaveAttribute("aria-pressed", "true");

    await timeline(page).getByRole("button", { name: "Stacks 7" }).click();
    await expect(timeline(page).getByRole("button", { name: "Stacks 7" })).toHaveAttribute("aria-current", "step");
    const off = await page.locator("#buoc-3 .gt-card").evaluate((c) => {
      const r = c.getBoundingClientRect(); return Math.abs(r.top + r.height / 2 - window.innerHeight / 2) / window.innerHeight;
    });
    expect(off).toBeLessThanOrEqual(0.1);
    await expect(stats(page)).toContainText("15.1.1");
    await expect(stats(page)).toContainText("Ngoài phần đọc");
    await expect(stats(page).locator("dl > div", { hasText: "Trang" })).toContainText("688");
    const scale = await page.locator(".gt-fill").evaluate((e) => new DOMMatrix(getComputedStyle(e).transform).a);
    expect(Math.abs(scale - 3 / 5)).toBeLessThanOrEqual(0.02);

    await pills.getByRole("button", { name: "Lists" }).click();
    await expect(pills.getByRole("button", { name: "Lists" })).toHaveAttribute("aria-pressed", "true");
    await expect(stats(page)).toContainText("3.2");
    await expect(timeline(page).getByRole("button", { name: "Lists 7" })).toHaveAttribute("aria-current", "step");
  });

  for (const { w, h } of [SIZES[0], SIZES[2]]) {
    test(`S-23-4: ${w}×${h} — HUD luôn nằm trên thẻ chữ (cả khi thẻ trượt qua)`, async ({ page }) => {
      await open(page, w, h);
      for (let i = 0; i < STEP_COUNT - 1; i++) {
        for (const f of [0, 0.5]) {
          await scrollToF(page, i, f);
          const bad = await page.evaluate(() => {
            const hud = [...document.querySelectorAll("aside, nav[aria-label='Các bước'] button, [aria-label='Bộ slide'] button")]
              .filter((e) => (e as HTMLElement).offsetParent !== null);
            return hud.filter((e) => {
              const r = e.getBoundingClientRect(); const x = r.left + r.width / 2, y = r.top + r.height / 2;
              const hit = document.elementFromPoint(x, y); return !(hit && (e === hit || e.contains(hit)));
            }).map((e) => e.textContent?.slice(0, 20));
          });
          expect(bad, `bước ${i} f=${f}: HUD bị che`).toEqual([]);
        }
      }
    });
  }

  test("S-23-5: 390×844 — thẻ chữ thành tấm đáy, bảng số 2 dòng, ẩn pill, timeline chỉ nhãn hiện tại, không tràn", async ({ page }) => {
    await open(page, 390, 844);
    await timeline(page).getByRole("button", { name: "Stacks 10" }).click();
    await expect(timeline(page).getByRole("button", { name: "Stacks 10" })).toHaveAttribute("aria-current", "step");
    const g = await page.evaluate(() => {
      const sec = document.getElementById("buoc-2")!.getBoundingClientRect();
      const card = document.querySelector("#buoc-2 .gt-card")!.getBoundingClientRect();
      return { width: card.width, gap: sec.bottom - card.bottom };
    });
    expect(Math.abs(g.width - 366)).toBeLessThanOrEqual(1);
    expect(Math.abs(g.gap - 92)).toBeLessThanOrEqual(2);
    const rows = stats(page).locator("dl > div");
    await expect(rows.nth(0)).toBeVisible();
    await expect(rows.nth(1)).toBeVisible();
    await expect(rows.nth(2)).toBeHidden();
    await expect(stats(page).locator("small")).toBeHidden();
    await expect(page.getByRole("group", { name: "Bộ slide" })).toBeHidden();
    await expect(timeline(page).getByText("Stacks 10", { exact: true })).toBeVisible();
    await expect(timeline(page).getByText("Stacks 4", { exact: true })).toBeHidden();
    const nav = page.getByRole("navigation", { name: "Điều hướng chính" });
    await expect(nav.getByRole("link", { name: "Mở môn học" })).toBeVisible();
    await expect(nav.getByRole("link", { name: "Thư viện môn học" })).toBeHidden();
    expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
  });

  test("S-23-B: 761 px vẫn dạng màn rộng; 760 px đổi sang màn hẹp", async ({ page }) => {
    await open(page, 761, 900);
    await expect(page.getByRole("group", { name: "Bộ slide" })).toBeVisible();
    await expect(stats(page).locator("dl > div").nth(4)).toBeVisible();
    await page.setViewportSize({ width: 760, height: 900 });
    await expect(page.getByRole("group", { name: "Bộ slide" })).toBeHidden();
    await expect(stats(page).locator("dl > div").nth(2)).toBeHidden();
  });

  test("S-23-B: 2200×1200 DPR 1 — canvas rộng 2200; cuộn quá bước cuối dừng ở Lists 7, về đầu là Tổng quan", async ({ page }) => {
    await open(page, 2200, 1200);
    expect(await canvas(page).evaluate((c: HTMLCanvasElement) => c.width)).toBe(2200);
    await page.evaluate(() => window.scrollTo({ top: document.documentElement.scrollHeight, behavior: "instant" }));
    await expect(timeline(page).getByRole("button", { name: "Lists 7" })).toHaveAttribute("aria-current", "step");
    const scale = await page.locator(".gt-fill").evaluate((e) => new DOMMatrix(getComputedStyle(e).transform).a);
    expect(scale).toBeLessThanOrEqual(1);
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
    await expect(timeline(page).getByRole("button", { name: "Tổng quan" })).toHaveAttribute("aria-current", "step");
  });

  test("S-23-9: nội dung 6 bước + 3 tính năng; liên kết theo route thật; một header; không gọi /api", async ({ page }) => {
    const api: string[] = [];
    page.on("request", (r) => { if (new URL(r.url()).pathname.startsWith("/api/")) api.push(r.url()); });
    await open(page);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Ôn thi từ đúng trang sách, không lạc giữa các slide");
    await expect(page.getByRole("heading", { level: 1 })).toHaveCount(1);
    for (const t of ["Stacks 4 nằm ở 6.1.1, trang 227", "Stacks 10: code trên slide khác sách", "Stacks 7 dẫn tới chương 15",
      "Stacks 13 không có trong sách", "Bộ Lists cũng được gắn vào sách"]) {
      await expect(page.getByRole("heading", { level: 2, name: t })).toHaveCount(1);
    }
    for (const t of ["Slide nào ứng với trang nào", "Chỗ slide khác sách", "Hỏi bằng tiếng Việt"]) {
      await expect(page.getByRole("heading", { level: 3, name: t })).toBeVisible();
    }
    await expect(page.getByText("Câu của slide và câu nguyên văn của sách đặt cạnh nhau.")).toBeVisible();
    await expect(page.getByText(/chạy thử code/)).toHaveCount(0);
    await expect(page.getByText("Giáo trình và câu hỏi được gửi tới Gemini để xử lý.", { exact: false })).toBeVisible();
    await expect(page.getByText("Số liệu từ mô phỏng trên sách Goodrich 6th và slide FPT.")).toBeVisible();

    await expect(page.getByRole("navigation", { name: "Điều hướng chính" })).toHaveCount(1);
    for (const name of ["Mở thư viện môn học", "Mở môn học", "Bắt đầu với môn của bạn", "Thư viện môn học"]) {
      await expect(page.getByRole("link", { name, exact: true })).toHaveAttribute("href", "/courses");
    }
    await expect(page.getByRole("link", { name: "Kết quả benchmark" })).toHaveAttribute("href", "/results");
    await expect(page.getByRole("link", { name: "Giấy Ôn Tập" })).toHaveAttribute("href", "/");
    await page.getByRole("link", { name: "Xem từng bước" }).click();
    await expect(timeline(page).getByRole("button", { name: "Stacks 4" })).toHaveAttribute("aria-current", "step");
    expect(api).toEqual([]);
  });

  test("S-23-9: /courses và /results vẫn có header ứng dụng; không có sân khấu landing, canvas chỉ là nền .amb-root (v4)", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json([]) });
    await page.route("**/eval/results.json", (r) => r.fulfill({ json: { lockedOn: "", lockedBy: "", commit: "x", sections: [] } }));
    for (const url of ["/courses", "/results"]) {
      await page.goto(url);
      const nav = page.getByRole("navigation", { name: "Điều hướng chính" });
      await expect(nav).toHaveCount(1);
      await expect(nav.getByRole("link", { name: "Kết quả benchmark" })).toBeVisible();
      await expect(page.locator(".gt-stage")).toHaveCount(0);
      await expect(page.locator("canvas:not(.amb-root canvas)")).toHaveCount(0);
    }
  });
});

test.describe("US-23 — camera và độ nhấn theo cuộn (chuyển động bật)", () => {
  test.use({ reducedMotion: "no-preference" });
  // ~7 lần chờ cảnh đứng yên, mỗi lần tới ~15 s trên swiftshader (xem stableCanvas).
  test.beforeEach(() => test.setTimeout(300_000));

  // Phép so theo spec v3: ảnh chỉ hình WebGL; giống/khác theo tiêu chí S-23-8 (same ≤ 1% điểm ảnh lệch YIQ > 0,2).
  test("S-23-2: đứng yên ở vùng giữ, chuyển liên tục giữa hai bước, có giảm chấn", async ({ page }) => {
    await open(page);
    await scrollToF(page, 1, 0.1); const a = await stableCanvas(page);
    await scrollToF(page, 1, 0.18); const b = await stableCanvas(page);
    expect(await same(page, a, b), "vùng giữ f=0,10 ↔ 0,18 phải giống nhau").toBe(true);
    await scrollToF(page, 1, 0.4); const c = await stableCanvas(page);
    await scrollToF(page, 1, 0.6); const d = await stableCanvas(page);
    await gotoStep(page, 2); const end = await stableCanvas(page);
    expect(await same(page, c, d)).toBe(false);
    expect(await same(page, c, a)).toBe(false);
    expect(await same(page, c, end)).toBe(false);
    expect(await same(page, d, a)).toBe(false);
    expect(await same(page, d, end)).toBe(false);

    await gotoStep(page, 1); await stableCanvas(page);
    await page.evaluate(() => document.getElementById("buoc-2")!.scrollIntoView({ block: "center", behavior: "instant" }));
    await frames(page, 2);
    const early = await canvasShot(page);
    const settled = await stableCanvas(page);
    expect(await same(page, early, settled), "camera phải trôi (giảm chấn), không nhảy thẳng").toBe(false);
    expect(await same(page, settled, end)).toBe(true);
  });

  test("S-23-3: viền, độ mờ, biển nâng đổi dần — f 0,40 / 0,50 / 0,60 cho 3 hình khác nhau", async ({ page }) => {
    await open(page);
    const shots: Buffer[] = [];
    for (const f of [0.4, 0.5, 0.6]) { await scrollToF(page, 2, f); shots.push(await stableCanvas(page)); }
    expect(await same(page, shots[0], shots[1])).toBe(false);
    expect(await same(page, shots[1], shots[2])).toBe(false);
    expect(await same(page, shots[0], shots[2])).toBe(false);
  });
});

test.describe("US-23 — giảm chuyển động, chữ 3D, dự phòng", () => {
  test("S-23-6: reduced-motion — camera nhảy thẳng tới bước, thẻ không chuyển tiếp", async ({ page }) => {
    await open(page);
    await stableCanvas(page);
    await timeline(page).getByRole("button", { name: "Stacks 13" }).click();
    await frames(page, 2);
    const first = await canvasShot(page);
    const settled = await stableCanvas(page);
    expect(first.equals(settled), "camera phải tới đích ngay").toBe(true);
    expect(await page.locator("#buoc-4 .gt-card").evaluate((e) => getComputedStyle(e).transitionDuration)).toBe("0s");
  });

  test("S-23-7: font chữ 3D là tệp cùng nguồn, không Worker, không data:/blob: cho font", async ({ page }) => {
    await page.addInitScript(countWorkers);
    const fonts: { url: string; status: number }[] = [];
    const bad: string[] = [];
    page.on("response", (r) => { if (r.url().includes("/fonts/")) fonts.push({ url: new URL(r.url()).pathname, status: r.status() }); });
    page.on("request", (r) => { if (/^(data|blob):/.test(r.url()) && /font|ttf|woff/i.test(r.url().slice(0, 80))) bad.push(r.url().slice(0, 60)); });
    await open(page);
    await stableCanvas(page);
    expect(fonts).toContainEqual({ url: "/fonts/BeVietnamPro_600SemiBold.ttf", status: 200 });
    expect(bad).toEqual([]);
    expect(await page.evaluate(() => (window as unknown as { __workers: number }).__workers)).toBe(0);
  });

  test("S-23-X1: không có WebGL — hiện minh họa CSS, nội dung và timeline vẫn dùng được, không lỗi trang", async ({ page }) => {
    const errors: string[] = [];
    page.on("pageerror", (e) => errors.push(String(e)));
    await page.addInitScript(disableWebGL);
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toBeVisible({ timeout: 30_000 });
    const fb = page.locator(".gt-fallback");
    await expect(fb).toBeVisible();
    const box = (await fb.boundingBox())!;
    expect(box.width).toBeGreaterThan(1000);
    await expect(page.getByRole("heading", { level: 2 })).toHaveCount(5 + 1);
    await timeline(page).getByRole("button", { name: "Stacks 7" }).click();
    await expect(timeline(page).getByRole("button", { name: "Stacks 7" })).toHaveAttribute("aria-current", "step");
    await expect(stats(page)).toContainText("15.1.1");
    expect(errors).toEqual([]);
  });

  test("S-23-X2: font chữ 3D lỗi — cảnh vẫn hiện (có hình), không lỗi trang", async ({ page }) => {
    const errors: string[] = [];
    page.on("pageerror", (e) => errors.push(String(e)));
    await page.route("**/fonts/BeVietnamPro_600SemiBold.ttf", (r) => r.abort());
    await open(page);
    const png = await stableCanvas(page);
    expect(await distinctColors(page, png)).toBeGreaterThan(50);
    expect(errors).toEqual([]);
  });

  test("S-23-L: chunk landing chưa về — khung chờ landing-loading nền sky, rồi tới trang", async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    let release!: () => void;
    const gate = new Promise<void>((r) => { release = r; });
    // Giữ mọi chunk JS (CSS vẫn về — Next 16 cũng đặt .css trong chunks/): khung chờ phải có sẵn trong HTML
    // (dynamic ssr:false + loading), không cần JS.
    await page.route((u) => u.pathname.startsWith("/_next/static/chunks/") && u.pathname.endsWith(".js"),
      async (route) => { await gate; await route.continue(); });
    await page.goto("/", { waitUntil: "commit" });
    const loading = page.getByTestId("landing-loading");
    await expect(loading).toBeVisible();
    const h = await loading.evaluate((e) => e.getBoundingClientRect().height);
    expect(h).toBeGreaterThanOrEqual(900 - HEADER - 1);
    release();
    await expect(page.getByRole("heading", { level: 1 })).toBeVisible({ timeout: 30_000 });
    await expect(loading).toHaveCount(0);
  });
});

test.describe("US-23 — khớp bản chuẩn preview (S-23-8)", () => {
  for (const { w, h } of SIZES) {
    test(`S-23-8: ${w}×${h} × 6 bước khớp ảnh chụp từ preview (≤ 1% điểm ảnh)`, async ({ page }) => {
      await open(page, w, h);
      await page.evaluate(() => document.fonts.ready);
      for (let i = 0; i < STEP_COUNT; i++) {
        await gotoStep(page, i);
        await expect(page).toHaveScreenshot(shotName(w, h, i), { maxDiffPixelRatio: 0.01, timeout: 20_000 });
      }
    });
  }
});
