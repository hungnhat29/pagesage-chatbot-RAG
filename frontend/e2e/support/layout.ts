import { expect, type Page } from "@playwright/test";

/** S-22-3: trang không tràn ngang (bảng dài phải cuộn bên trong thẻ). */
export async function expectNoHorizontalOverflow(page: Page, step: string) {
  const { scroll, width } = await page.evaluate(() => ({
    scroll: document.documentElement.scrollWidth,
    width: document.documentElement.clientWidth,
  }));
  expect(scroll, `${step}: tràn ngang ${scroll} > ${width}`).toBeLessThanOrEqual(width + 1);
}

/** Gom lỗi console + lỗi trang để kiểm "không lỗi" sau kịch bản. */
export function collectErrors(page: Page) {
  const errors: string[] = [];
  page.on("console", (m) => {
    if (m.type() === "error" && !/Failed to load resource/.test(m.text())) errors.push(m.text());
  });
  page.on("pageerror", (e) => errors.push(String(e)));
  return errors;
}
