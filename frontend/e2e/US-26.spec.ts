import fs from "node:fs";
import path from "node:path";
import { expect, test, type Page } from "@playwright/test";
import { deferred, error, fixture, json } from "./support/mock-api";
import { collectErrors, expectNoHorizontalOverflow } from "./support/layout";
import { disableWebGL } from "./support/landing3d";
import {
  APP_ROUTES, SIZES, driftOver1s, glassAudit, mockApp, motionBox, openRoute, solidBox, textColorAudit, waitCanvas,
} from "./support/ambient";

/**
 * US-26 — giao diện kính trên nền 3D quả cầu mờ (specs/US-26/spec.md v3).
 * Project mock: reducedMotion 'reduce' chung → nền là khung tĩnh; scenario cần chuyển động đặt 'no-preference'.
 * Ảnh canvas (spec v4): đứng yên ≤ 0,01 % điểm ảnh lệch, đang trôi > 0,1 % (YIQ 0,2). Đo: trôi 0,30 %/1 s, tĩnh 0.
 */
const SAME = 0.0001;
const MOVING = 0.001;
const SHOTS = process.env.GLASS_SHOTS; // thư mục lưu ảnh "sau" cho báo cáo (S-26-12)
const route = (name: string) => APP_ROUTES.find((r) => r.name === name)!;
const cls = (p: Page, sel: string, nearest: string) =>
  p.locator(sel).first().evaluate((e, n) => e.closest(n)?.className ?? "", nearest);
const NEAREST = ".glass, .tint, .surface, .surface-solid";

test.describe("US-26 — nền và cấu trúc", () => {
  test.setTimeout(120_000);

  test("S-26-1: mỗi route (app) có đúng 1 .amb-root cố định, aria-hidden, không nhận chuột, ≤ 1 canvas, nội dung nằm trên nền; / không có", async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await mockApp(page);
    for (const r of APP_ROUTES) {
      await openRoute(page, r);
      const amb = page.locator(".amb-root");
      await expect(amb, r.path).toHaveCount(1);
      await expect(amb).toHaveAttribute("aria-hidden", "true");
      // Nền CSS tạm (khi chunk WebGL chưa về) được thay bằng nền thật → đọc lại tới khi phần tử ổn định.
      await expect.poll(() => amb.evaluate((e) => ({ pe: getComputedStyle(e).pointerEvents, pos: getComputedStyle(e).position })), { message: r.path })
        .toEqual({ pe: "none", pos: "fixed" });
      expect(await page.locator("canvas").count(), r.path).toBeLessThanOrEqual(1);
      const onTop = await page.getByRole("heading", { level: 1 }).first().evaluate((h) => {
        const b = h.getBoundingClientRect();
        const hit = document.elementFromPoint(b.left + b.width / 2, b.top + b.height / 2);
        return !!hit && !hit.closest(".amb-root") && hit.tagName !== "CANVAS";
      });
      expect(onTop, r.path).toBe(true);
    }
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toBeVisible({ timeout: 30_000 });
    await expect(page.locator(".amb-root")).toHaveCount(0);
    await expect(page.locator("canvas")).toHaveCount(1);
  });

  test("S-26-1: chuyển route trong (app) bằng liên kết không tải lại trang, không tạo lại canvas nền", async ({ page }) => {
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await page.evaluate(() => {
      (window as unknown as { __marker: number }).__marker = 1;
      document.querySelector(".amb-root canvas")!.setAttribute("data-amb-id", "giu-nguyen");
    });
    await page.getByTestId("course-card").first().click();
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    await page.getByRole("link", { name: "Đối chiếu" }).click();
    await expect(page.getByTestId("alignment-row").first()).toBeVisible();
    expect(await page.evaluate(() => (window as unknown as { __marker?: number }).__marker)).toBe(1);
    await expect(page.locator('.amb-root canvas[data-amb-id="giu-nguyen"]')).toHaveCount(1);
  });

  test("S-26-4: bảng, khung đọc, bản ghi hỏi đáp trên surface-solid; thẻ, panel là tint; ô nhập là kính", async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    expect(await cls(page, '[data-testid="course-card"]', NEAREST)).toContain("tint");
    expect(await page.getByRole("heading", { level: 1 }).evaluate((h) => !!h.closest(".tint"))).toBe(true);

    await openRoute(page, route("giao-trinh"));
    await page.locator('[data-number="6.1"]').getByRole("button").first().click();
    await expect(page.getByTestId("section-detail")).toHaveClass(/\bsurface-solid\b/);

    await openRoute(page, route("doi-chieu"));
    expect(await cls(page, "table", NEAREST)).toMatch(/\bsurface-solid\b/);

    await openRoute(page, route("kiem-tra-lech"));
    for (const card of await page.getByTestId("discrepancy-card").all()) await expect(card).toHaveClass(/\btint\b/);
    const c = page.getByTestId("discrepancy-card").first();
    for (const q of ["book-quote", "slide-quote"]) {
      expect(await c.getByTestId(q).evaluate((e, n) => e.closest(n)?.className ?? "", NEAREST), q).toMatch(/\bsurface-solid\b/);
    }

    await openRoute(page, route("hoi-dap"));
    await expect(page.getByTestId("qa-composer")).toHaveClass(/\bglass\b/);
    await page.getByLabel("Câu hỏi của bạn").fill("Khi gọi pop() trên stack rỗng thì sao?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toBeVisible();
    await expect(page.getByTestId("qa-transcript")).toHaveClass(/\bsurface-solid\b/);
    expect(await page.getByTestId("qa-answer").evaluate((e) => !!e.closest(".surface-solid"))).toBe(true);

    await openRoute(page, route("ket-qua"));
    expect(await cls(page, '[data-testid="results-align"]', ".tint")).toContain("tint");
    expect(await cls(page, '[data-testid="results-align"] table', NEAREST)).toMatch(/\bsurface-solid\b/);
  });

  for (const { w, h } of SIZES) {
    test(`S-26-5: ${w}×${h} — số .glass đúng bảng Áp dụng (≤ 3), không lồng kính, hộp thoại ngoài kính`, async ({ page }) => {
      await page.setViewportSize({ width: w, height: h });
      await mockApp(page, {
        // US-01: môn đã có giáo trình CHÍNH → 409 → hộp thoại thay giáo trình
        "POST /api/courses/1/documents": (r) => r.fulfill({ status: 409, json: error("MAIN_EXISTS", "Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?") }),
      });
      const counts: Record<string, number> = {};
      for (const r of APP_ROUTES) {
        await openRoute(page, r);
        const a = await glassAudit(page);
        counts[r.name] = a.count;
        expect(a.count, r.path).toBe(r.glass);
        expect(a.count).toBeLessThanOrEqual(3);
        expect(a.nested, r.path).toEqual([]);
      }
      test.info().annotations.push({ type: "glass-count", description: JSON.stringify(counts) });

      // Hỏi đáp đang mở ngăn trích dẫn
      await openRoute(page, route("hoi-dap"));
      await page.getByLabel("Câu hỏi của bạn").fill("Khi gọi pop() trên stack rỗng thì sao?");
      await page.getByRole("button", { name: "Hỏi" }).click();
      await page.getByTestId("citation-chip").filter({ hasText: "[2A-Stacks, slide 5]" }).click();
      await expect(page.getByTestId("citation-drawer")).toBeVisible();
      expect(await glassAudit(page)).toEqual({ count: 2, nested: [], dialogsInGlass: 0 });

      // Giáo trình đang mở hộp thoại thay giáo trình
      await openRoute(page, route("giao-trinh"));
      await page.getByLabel("Tải giáo trình khác").setInputFiles({ name: "goodrich-2.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.7 x") });
      await expect(page.getByTestId("replace-dialog")).toBeVisible();
      expect(await glassAudit(page)).toEqual({ count: 2, nested: [], dialogsInGlass: 0 });
    });
  }

  test("S-26-11: không chữ nào màu #B5532F; chữ trên kính chỉ ink/text (8 route, 1440 và 390)", async ({ page }) => {
    await mockApp(page);
    for (const { w, h } of SIZES) {
      await page.setViewportSize({ width: w, height: h });
      for (const r of APP_ROUTES) {
        await openRoute(page, r);
        expect(await textColorAudit(page), `${w} ${r.path}`).toEqual([]);
      }
    }
  });
});

test.describe("US-26 — công tắc nền (chuyển động bật ở hệ thống)", () => {
  test.use({ reducedMotion: "no-preference" });
  test.setTimeout(120_000);

  test("S-26-6: nền trôi; bỏ tick 'Nền chuyển động' → khung tĩnh; tải lại vẫn tĩnh; tick lại → trôi; dùng được bằng bàn phím", async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await expect(motionBox(page)).toBeChecked();
    expect(await driftOver1s(page)).toBeGreaterThan(MOVING);

    await motionBox(page).uncheck();
    await page.waitForTimeout(1_000); // spec: khung tĩnh trong ≤ 1 s
    expect(await driftOver1s(page)).toBeLessThanOrEqual(SAME);

    await page.reload();
    await expect(route("thu-vien").ready(page)).toBeVisible();
    await waitCanvas(page);
    await expect(motionBox(page)).not.toBeChecked();
    expect(await page.evaluate(() => JSON.parse(localStorage.getItem("ambient")!))).toEqual({ motion: false, solid: false });
    expect(await driftOver1s(page)).toBeLessThanOrEqual(SAME);

    await motionBox(page).focus();
    await page.keyboard.press("Space");
    await expect(motionBox(page)).toBeChecked();
    await expect.poll(() => driftOver1s(page), { timeout: 30_000 }).toBeGreaterThan(MOVING); // chụp 2 ảnh ≈ 6–8 s trên swiftshader
  });

  test("S-26-6: nền chạy 15 s liền vẫn còn canvas (PerformanceMonitor không coi nhịp 30 khung/giây là máy yếu)", async ({ page }) => {
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await page.waitForTimeout(15_000); // spec v5: quá 4 chu kỳ đo 2,5 s của PerformanceMonitor
    await expect(page.locator(".amb-root canvas")).toHaveCount(1);
  });

  test("S-26-8: hệ thống chuyển sang reduce khi đang mở, chưa chọn → khung tĩnh, công tắc bỏ tick", async ({ page }) => {
    await mockApp(page);
    await page.addInitScript(() => localStorage.setItem("ambient", JSON.stringify({ motion: null, solid: false })));
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await expect(motionBox(page)).toBeChecked();
    await page.emulateMedia({ reducedMotion: "reduce" });
    await expect(motionBox(page)).not.toBeChecked();
    await page.waitForTimeout(1_000);
    expect(await driftOver1s(page)).toBeLessThanOrEqual(SAME);
  });

  test("S-26-B: tab ẩn → không vẽ khung mới", async ({ page }) => {
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await page.evaluate(() => Object.defineProperty(document, "visibilityState", { configurable: true, get: () => "hidden" }));
    await page.waitForTimeout(500);
    expect(await driftOver1s(page)).toBeLessThanOrEqual(SAME);
  });

  test("S-26-X: localStorage hỏng → mặc định (chuyển động bật, nền không đặc), không lỗi trang", async ({ page }) => {
    const errors: string[] = [];
    page.on("pageerror", (e) => errors.push(String(e)));
    await page.addInitScript(() => localStorage.setItem("ambient", "{x"));
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await expect(motionBox(page)).toBeChecked();
    await expect(solidBox(page)).not.toBeChecked();
    expect(await page.evaluate(() => document.documentElement.dataset.surface ?? "")).toBe("");
    expect(errors).toEqual([]);
  });
});

test.describe("US-26 — mặt nền đặc, giảm chuyển động, dự phòng", () => {
  test.setTimeout(120_000);

  test("S-26-7: tick 'Mặt nền đặc' → html[data-surface=solid], kính/tint/surface thành kem đặc không blur; đặt trước React khi tải lại", async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 });
    await mockApp(page);
    await page.addInitScript(() => document.addEventListener("DOMContentLoaded", () => {
      (window as unknown as { __dcl: string }).__dcl = document.documentElement.dataset.surface ?? "";
    }));
    await openRoute(page, route("doi-chieu"));
    await solidBox(page).check();
    expect(await page.evaluate(() => document.documentElement.dataset.surface)).toBe("solid");
    const styles = () => page.evaluate(() => [...document.querySelectorAll(".glass, .tint, .surface")].map((e) => ({
      bg: getComputedStyle(e).backgroundColor, img: getComputedStyle(e).backgroundImage, bf: getComputedStyle(e).backdropFilter,
    })));
    const solid = await styles();
    expect(solid.length).toBeGreaterThan(2);
    for (const s of solid) expect(s).toEqual({ bg: "rgb(255, 253, 246)", img: "none", bf: "none" });

    await page.reload();
    await expect(route("doi-chieu").ready(page)).toBeVisible();
    expect(await page.evaluate(() => (window as unknown as { __dcl: string }).__dcl)).toBe("solid");
    await expect(solidBox(page)).toBeChecked();

    await solidBox(page).uncheck();
    expect(await page.evaluate(() => document.documentElement.dataset.surface ?? "")).toBe("");
    expect(await page.locator(".glass").first().evaluate((e) => getComputedStyle(e).backdropFilter)).toContain("blur(16px)");
  });

  test("S-26-8: reduce + chưa chọn → khung tĩnh, công tắc tắt nhưng bấm được; tick → trôi, lưu; tải lại vẫn trôi", async ({ page }) => {
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    await waitCanvas(page);
    await expect(motionBox(page)).not.toBeChecked();
    await expect(motionBox(page)).toBeEnabled();
    expect(await driftOver1s(page)).toBeLessThanOrEqual(SAME);

    await motionBox(page).check();
    await expect.poll(() => driftOver1s(page), { timeout: 30_000 }).toBeGreaterThan(MOVING); // chụp 2 ảnh ≈ 6–8 s trên swiftshader
    expect(await page.evaluate(() => JSON.parse(localStorage.getItem("ambient")!).motion)).toBe(true);

    await page.reload();
    await expect(route("thu-vien").ready(page)).toBeVisible();
    await waitCanvas(page);
    await expect(motionBox(page)).toBeChecked();
    expect(await driftOver1s(page)).toBeGreaterThan(MOVING);
  });

  test("S-26-10: không có WebGL → gradient CSS, không canvas, nội dung và tab dùng được, không lỗi trang", async ({ page }) => {
    const errors: string[] = [];
    page.on("pageerror", (e) => errors.push(String(e)));
    await page.addInitScript(disableWebGL);
    await mockApp(page);
    for (const r of [route("thu-vien"), route("doi-chieu")]) {
      await openRoute(page, r);
      const amb = page.locator(".amb-root");
      await expect(amb).toHaveCount(1);
      expect(await amb.evaluate((e) => getComputedStyle(e).backgroundImage)).toContain("linear-gradient");
      await expect(page.locator("canvas")).toHaveCount(0);
      await expect(page.getByRole("heading", { level: 1 }).first()).toBeVisible();
    }
    await page.getByRole("link", { name: "Hỏi đáp" }).click();
    await expect(page).toHaveURL(/\/courses\/1\/qa$/);
    await expect(page.getByLabel("Câu hỏi của bạn")).toBeVisible();
    expect(errors).toEqual([]);
  });

  for (const { w, h } of SIZES) {
    test(`S-26-12: ${w}×${h} — bố cục khớp preview (nav kính nổi, khung 1240, thẻ bo 24, lưới, bảng trong surface-solid)`, async ({ page }) => {
      await page.setViewportSize({ width: w, height: h });
      await mockApp(page, { "GET /api/courses": json(fixture("courses-3-states")) });
      await openRoute(page, route("thu-vien"));
      const nav = page.locator("header.glass");
      await expect(nav).toHaveCount(1);
      const n = await nav.evaluate((e) => ({ top: e.getBoundingClientRect().top, r: parseFloat(getComputedStyle(e).borderTopLeftRadius) }));
      expect(n.top).toBeCloseTo(16, 0);
      expect(n.r).toBeGreaterThanOrEqual(w > 760 ? 999 : 20);
      expect(await page.locator("main").evaluate((e) => e.getBoundingClientRect().width)).toBeLessThanOrEqual(1240);
      const cards = await page.getByTestId("course-card").evaluateAll((es) => es.map((e) => {
        const b = e.getBoundingClientRect();
        return { x: Math.round(b.left), y: Math.round(b.top), r: parseFloat(getComputedStyle(e).borderTopLeftRadius) };
      }));
      expect(cards).toHaveLength(3);
      for (const c of cards) expect(c.r).toBe(24);
      expect(new Set(cards.map((c) => c.x)).size).toBe(w > 760 ? 3 : 1);
      await expectNoHorizontalOverflow(page, "thu-vien");
      if (SHOTS) await page.screenshot({ path: path.join(SHOTS, `after-thu-vien-${w}x${h}.png`), animations: "disabled" });

      await mockApp(page);
      await openRoute(page, route("doi-chieu"));
      const t = await page.locator("table").first().evaluate((e) => {
        const s = e.closest(".surface-solid")!;
        return { r: parseFloat(getComputedStyle(s).borderTopLeftRadius), ox: getComputedStyle(s).overflowX };
      });
      expect(t.r).toBe(16);
      if (w <= 760) expect(t.ox).toBe("auto");
      await expectNoHorizontalOverflow(page, "doi-chieu");
      if (SHOTS) await page.screenshot({ path: path.join(SHOTS, `after-doi-chieu-${w}x${h}.png`), animations: "disabled" });
    });
  }
});

test.describe("US-26 — trạng thái bắt buộc", () => {
  test.setTimeout(120_000);

  test("S-26-E: thư viện rỗng và hỏi đáp chưa có lượt — nền + kính đúng, trạng thái rỗng nằm trên mặt nội dung", async ({ page }) => {
    await mockApp(page, { "GET /api/courses": json([]) });
    await page.goto("/courses");
    await expect(page.getByTestId("library-empty")).toBeVisible({ timeout: 30_000 });
    await expect(page.locator(".amb-root")).toHaveCount(1);
    expect((await glassAudit(page)).count).toBe(1);
    expect(await page.getByRole("heading", { level: 1 }).evaluate((h) => !!h.closest(".tint"))).toBe(true);

    await openRoute(page, route("hoi-dap"));
    await expect(page.getByTestId("qa-transcript").getByRole("heading", { name: "Hỏi về giáo trình bằng tiếng Việt" })).toBeVisible();
    await expect(page.getByTestId("qa-transcript")).toHaveClass(/\bsurface-solid\b/);
  });

  test("S-26-L: HTML máy chủ đã có .amb-root (gradient trước JS); đang tải → skeleton trên nền", async ({ page, request }) => {
    const html = await (await request.get("/courses")).text();
    expect(html).toContain("amb-root");
    const slow = deferred([fixture("course-with-slides")]);
    await mockApp(page, { "GET /api/courses": slow.handler });
    await page.goto("/courses");
    await expect(page.getByTestId("library-loading")).toBeVisible({ timeout: 30_000 });
    await expect(page.locator(".amb-root")).toHaveCount(1);
    slow.release();
    await expect(page.getByTestId("course-card")).toHaveCount(1);
  });

  test("S-26-X: API 500 → thông báo lỗi hiện trên nền, đọc được", async ({ page }) => {
    await mockApp(page, { "GET /api/courses": json(error("INTERNAL", "Lỗi máy chủ"), 500) });
    await page.goto("/courses");
    await expect(page.getByTestId("page-error")).toBeVisible({ timeout: 30_000 });
    await expect(page.locator(".amb-root")).toHaveCount(1);
    expect(await textColorAudit(page)).toEqual([]);
  });

  test("S-26-B: 390×844 — 2 công tắc vẫn trong viên kính, không tràn ngang; hỏi 21 lượt → 20 lượt, chỉ 2 kính", async ({ page }) => {
    test.setTimeout(240_000);
    const errors = collectErrors(page);
    await page.setViewportSize({ width: 390, height: 844 });
    await mockApp(page);
    await openRoute(page, route("thu-vien"));
    for (const box of [motionBox(page), solidBox(page)]) {
      await expect(box).toBeVisible();
      expect(await box.evaluate((e) => !!e.closest("header.glass"))).toBe(true);
    }
    await expectNoHorizontalOverflow(page, "nav-390");

    await openRoute(page, route("hoi-dap"));
    for (let i = 1; i <= 21; i++) {
      await page.getByLabel("Câu hỏi của bạn").fill(`Câu hỏi số ${i} về stack?`);
      await page.getByRole("button", { name: "Hỏi" }).click();
      await expect(page.getByTestId("qa-answer")).toHaveCount(Math.min(i, 20));
    }
    await expect(page.getByTestId("qa-turn")).toHaveCount(20);
    expect((await glassAudit(page)).count).toBe(2);
    await expect(page.getByTestId("qa-transcript")).toHaveClass(/\bsurface-solid\b/);
    await expectNoHorizontalOverflow(page, "qa-390");
    expect(errors.filter((e) => !/UNMOCKED|599/.test(e))).toEqual([]);
  });
});

// Ảnh trước/sau cho báo cáo: GLASS_SHOTS=<thư mục> → S-26-12 ghi after-*.png. Ảnh preview/before: e2e/glass.baseline.ts.
if (SHOTS) fs.mkdirSync(SHOTS, { recursive: true });
