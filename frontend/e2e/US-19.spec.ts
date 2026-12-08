import { expect, test, type Page } from "@playwright/test";
import { fixture, json, mockApi } from "./support/mock-api";

async function results(page: Page, body: unknown, status = 200) {
  await page.route("**/eval/results.json", (route) => route.fulfill({ status, json: body }));
}

test.describe("US-19 — Trang Kết quả benchmark", () => {
  test("S-19-3: 3 bảng có ngưỡng đã khóa, kết quả, nhãn Đạt/Không đạt/Chờ; khối meta chỉ có khóa ngày (v4)", async ({ page }) => {
    await results(page, fixture("results"));
    await page.goto("/results");
    await expect(page.getByRole("heading", { level: 1, name: "Kết quả benchmark" })).toBeVisible();
    const meta = page.getByTestId("results-meta");
    await expect(meta).toContainText("Khóa ngày");
    await expect(meta).toContainText("2026-12-06");
    await expect(meta).not.toContainText("Người khóa");
    await expect(meta).not.toContainText("Claude (ủy quyền chủ dự án)");
    await expect(meta).not.toContainText("Commit");
    await expect(meta).not.toContainText("abc1234");
    const align = page.getByTestId("results-align");
    await expect(align.getByRole("row", { name: /Hit@3/ })).toContainText("≥ 0,85 (mục tiêu 0,90)");
    await expect(align.getByRole("row", { name: /Hit@3/ })).toContainText("0,833");
    await expect(align.getByRole("row", { name: /Hit@3/ }).getByTestId("verdict")).toHaveText("Không đạt");
    await expect(align.getByRole("row", { name: /Kappa/ }).getByTestId("verdict")).toHaveText("Chưa chạy");
    await expect(page.getByTestId("results-discrepancy").getByRole("row", { name: /Precision/ }).getByTestId("verdict")).toHaveText("Chờ tập test");
    const qa = page.getByTestId("results-qa");
    await expect(qa.getByRole("row", { name: /Trả lời đúng/ }).getByTestId("verdict")).toHaveText("Chờ người chấm");
    await expect(qa.getByRole("row", { name: /Từ chối đúng/ }).getByTestId("verdict")).toHaveText("Đạt");
    await expect(qa.getByRole("row", { name: /NotebookLM/ }).getByTestId("verdict")).toHaveText("Chưa chạy");
    await expect(align).toContainText("Chạy 2026-12-06 · commit c15483b");
  });

  test("S-19-4: liên kết 'Kết quả benchmark' trên thanh điều hướng → /results, aria-current", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json([]) });
    await results(page, fixture("results"));
    await page.goto("/courses");
    await page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name: "Kết quả benchmark" }).click();
    await expect(page).toHaveURL(/\/results$/);
    await expect(page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name: "Kết quả benchmark" }))
      .toHaveAttribute("aria-current", "page");
  });

  test("S-19-E: chưa có kết quả → thông báo cách chạy", async ({ page }) => {
    await results(page, { lockedOn: "2026-12-06", lockedBy: "", commit: "x", sections: [] });
    await page.goto("/results");
    await expect(page.getByTestId("results-empty")).toHaveText(
      "Chưa có kết quả benchmark nào. Chạy make eval-align / eval-discrepancy / eval-qa rồi dựng lại trang.");
  });

  test("S-19-L / S-19-X: đang tải khung xám; tải lỗi → câu chung", async ({ page }) => {
    let release!: () => void;
    const gate = new Promise<void>((r) => (release = r));
    await page.route("**/eval/results.json", async (route) => {
      await gate;
      await route.fulfill({ status: 500, body: "x" });
    });
    await page.goto("/results");
    await expect(page.getByTestId("results-loading")).toBeVisible();
    release();
    await expect(page.getByTestId("page-error")).toHaveText("Không tải được dữ liệu. Bạn thử tải lại trang.");
  });

  test("S-19-B: mỗi bảng có ghi chú mẫu nhỏ", async ({ page }) => {
    await results(page, fixture("results"));
    await page.goto("/results");
    await expect(page.getByTestId("results-qa")).toContainText("Mẫu nhỏ — chỉ báo");
  });

  test("S-19-R: 375 px — mỗi hàng xếp dọc, 4 ô và nhãn nằm trọn trong thẻ, không cuộn ngang; header còn cho trình đọc màn hình", async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 800 });
    await results(page, fixture("results"));
    await page.goto("/results");
    for (const id of ["align", "discrepancy", "qa"]) {
      const card = page.getByTestId(`results-${id}`);
      await expect(card).toBeVisible();
      const box = (await card.boundingBox())!;
      const scrolls = await card.evaluate((el) =>
        // bỏ qua phần tử ẩn thị giác (sr-only, rộng 1 px) — header bảng cho trình đọc màn hình theo spec
        [...el.querySelectorAll("*")].filter((n) => n.clientWidth > 1 && n.scrollWidth > n.clientWidth + 1 && getComputedStyle(n).overflowX !== "visible").length);
      expect(scrolls, `${id}: có khung cuộn ngang`).toBe(0);
      await expect(card.getByRole("columnheader", { name: "Kết quả" })).toHaveCount(1);
      const rows = card.locator("tbody tr");
      const n = await rows.count();
      expect(n).toBeGreaterThan(0);
      for (let i = 0; i < n; i++) {
        const row = rows.nth(i);
        await expect(row.getByText("Ngưỡng đã khóa", { exact: true })).toBeVisible();
        await expect(row.getByText("Kết quả", { exact: true })).toBeVisible();
        const cells = row.locator("th, td");
        await expect(cells).toHaveCount(4);
        const parts = [cells.nth(0), cells.nth(1), cells.nth(2), cells.nth(3), row.getByTestId("verdict")];
        for (const part of parts) {
          if ((await part.count()) === 0) continue;
          const b = (await part.boundingBox())!;
          expect(b.x, `${id} hàng ${i}: lệch trái`).toBeGreaterThanOrEqual(box.x - 1);
          expect(b.x + b.width, `${id} hàng ${i}: bị cắt bên phải`).toBeLessThanOrEqual(box.x + box.width + 1);
        }
      }
    }
  });

  test("S-19-R: ≥ 640 px — dạng bảng 4 cột có hàng tiêu đề, không hiện nhãn ô", async ({ page }) => {
    await page.setViewportSize({ width: 1024, height: 800 });
    await results(page, fixture("results"));
    await page.goto("/results");
    const qa = page.getByTestId("results-qa");
    await expect(qa.getByRole("columnheader", { name: "Ghi chú" })).toBeVisible();
    await expect(qa.locator("tbody tr").first().getByText("Kết quả", { exact: true })).toBeHidden();
  });
});
