import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { test } from "@playwright/test";
import { PREVIEW, SIZES, STEP_COUNT, gotoStep, routeGoogleFonts, shotName, stableViewport, waitStageReady } from "./support/landing3d";

/**
 * US-23 S-23-8 — sinh ảnh chuẩn từ bản mẫu design/handoff/landing-3d/preview (KHÔNG từ trang /).
 * Chạy tay: npx playwright test --project=landing-baseline
 * Ghi vào e2e/US-23.spec.ts-snapshots/ đúng tên mà toHaveScreenshot của project mock tìm.
 */
const OUT = path.resolve(__dirname, "US-23.spec.ts-snapshots");

test.use({ reducedMotion: "reduce" });
test.setTimeout(180_000);

for (const { w, h } of SIZES) {
  test(`ảnh chuẩn preview ${w}×${h} × ${STEP_COUNT} bước`, async ({ page }) => {
    fs.mkdirSync(OUT, { recursive: true });
    await page.setViewportSize({ width: w, height: h });
    await routeGoogleFonts(page);
    await page.goto(pathToFileURL(PREVIEW).href);
    await page.evaluate(() => document.fonts.ready);
    await waitStageReady(page);
    for (let i = 0; i < STEP_COUNT; i++) {
      await gotoStep(page, i);
      const png = await stableViewport(page);
      const file = path.join(OUT, shotName(w, h, i).replace(/\.png$/, `-mock-${process.platform}.png`));
      fs.writeFileSync(file, png);
    }
  });
}
