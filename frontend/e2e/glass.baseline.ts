import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { expect, test } from "@playwright/test";
import { fixture, json } from "./support/mock-api";
import { routeGoogleFonts, stableViewport } from "./support/landing3d";
import { SIZES, mockApp, openRoute, APP_ROUTES } from "./support/ambient";

/**
 * US-26 S-26-12 — ảnh đặt cạnh nhau cho chủ dự án duyệt (không so điểm ảnh app ↔ preview: dữ liệu khác nhau).
 * Chạy tay: npx playwright test --project=glass-baseline
 *   - preview: design/handoff/glass-ui/preview (Thư viện, ?p=table) → preview-*.png
 *   - app: SHOT_TAG=before|after → <tag>-thu-vien-*.png, <tag>-doi-chieu-*.png (nền tĩnh: reducedMotion reduce)
 */
const OUT = path.resolve(__dirname, "..", "..", "docs", "sprints", "v1.2", "evidence");
const PREVIEW = path.resolve(__dirname, "..", "..", "design", "handoff", "glass-ui", "preview", "index.html");
const TAG = process.env.SHOT_TAG ?? "after";

test.use({ reducedMotion: "reduce" });
test.setTimeout(180_000);

for (const { w, h } of SIZES) {
  test(`preview ${w}×${h}`, async ({ page }) => {
    fs.mkdirSync(OUT, { recursive: true });
    await page.setViewportSize({ width: w, height: h });
    await routeGoogleFonts(page);
    for (const [name, q] of [["thu-vien", ""], ["doi-chieu", "?p=table"]] as const) {
      await page.goto(pathToFileURL(PREVIEW).href + q);
      await page.evaluate(() => document.fonts.ready);
      await expect(page.locator(".amb-root canvas")).toHaveCount(1, { timeout: 30_000 });
      fs.writeFileSync(path.join(OUT, `preview-${name}-${w}x${h}.png`), await stableViewport(page, 45_000));
    }
  });

  test(`app ${TAG} ${w}×${h}`, async ({ page }) => {
    fs.mkdirSync(OUT, { recursive: true });
    await page.setViewportSize({ width: w, height: h });
    await mockApp(page, { "GET /api/courses": json(fixture("courses-3-states")) });
    await openRoute(page, APP_ROUTES[0]);
    fs.writeFileSync(path.join(OUT, `${TAG}-thu-vien-${w}x${h}.png`), await stableViewport(page, 45_000));
    await mockApp(page);
    await openRoute(page, APP_ROUTES.find((r) => r.name === "doi-chieu")!);
    fs.writeFileSync(path.join(OUT, `${TAG}-doi-chieu-${w}x${h}.png`), await stableViewport(page, 45_000));
  });
}
