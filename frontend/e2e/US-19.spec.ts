import { expect, test, type Page } from "@playwright/test";
import { fixture, json, mockApi } from "./support/mock-api";

async function results(page: Page, body: unknown, status = 200) {
  await page.route("**/eval/results.json", (route) => route.fulfill({ status, json: body }));
}

test.describe("US-19 — Trang Kết quả benchmark", () => {
  test("S-19-3: 3 bảng có ngưỡng đã khóa, kết quả, nhãn Đạt/Không đạt/Chờ; khối khóa ngày, người khóa, commit", async ({ page }) => {
    await results(page, fixture("results"));
    await page.goto("/results");
    await expect(page.getByRole("heading", { level: 1, name: "Kết quả benchmark" })).toBeVisible();
    const meta = page.getByTestId("results-meta");
    await expect(meta).toContainText("2026-12-06");
    await expect(meta).toContainText("Claude (ủy quyền chủ dự án)");
    await expect(meta).toContainText("abc1234");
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
});
