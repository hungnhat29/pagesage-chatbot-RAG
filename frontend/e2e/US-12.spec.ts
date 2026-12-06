import { expect, test } from "@playwright/test";
import path from "node:path";
import { fixture, json, mockApi } from "./support/mock-api";

const ready = { "GET /api/courses/1": json(fixture("course-with-slides")) };

async function ask(page: import("@playwright/test").Page, q: string) {
  await page.goto("/courses/1/qa");
  await page.getByLabel("Câu hỏi của bạn").fill(q);
  await page.getByRole("button", { name: "Hỏi" }).click();
}

test.describe("US-12 — Câu trả lời tin được: ưu tiên sách, biết từ chối", () => {
  test("S-12-4: trích dẫn slide → chip [2A-Stacks, slide 5]; ngăn đoạn gốc nhãn PHỤ + 'slide 5'; cột nguồn có PHỤ", async ({ page }) => {
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": json(fixture("qa-answer-secondary")),
      "GET /api/chunks/555": json(fixture("chunk-555")),
    });
    await ask(page, "Khi gọi pop() trên stack rỗng thì sao?");
    await expect(page.getByTestId("qa-answer")).toContainText("Slide nói khác");
    const chip = page.getByTestId("citation-chip").filter({ hasText: "[2A-Stacks, slide 5]" });
    await expect(chip).toBeVisible();
    const row = page.getByTestId("source-row").filter({ hasText: "2A-Stacks" });
    await expect(row.getByTestId("source-role")).toHaveText("PHỤ");
    await expect(row).toContainText("2A-Stacks · slide 5");
    await chip.click();
    const drawer = page.getByTestId("citation-drawer");
    await expect(drawer.getByTestId("badge-main")).toHaveText("PHỤ");
    await expect(drawer).toContainText("Stack Exceptions");
    await expect(drawer.getByTestId("chunk-location")).toHaveText("slide 5");
  });

  test("S-12-6: câu trả lời từ chối → nhãn 'Không tìm thấy trong giáo trình', không cảnh báo thiếu trích dẫn", async ({ page }) => {
    await mockApi(page, { ...ready, "POST /api/courses/1/qa": json(fixture("qa-not-found")) });
    await ask(page, "Kubernetes là gì?");
    await expect(page.getByText("Không tìm thấy trong giáo trình")).toBeVisible();
    await expect(page.getByTestId("qa-answer")).toHaveText(
      "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.");
    await expect(page.getByTestId("qa-no-citation")).toHaveCount(0);
    await expect(page.getByTestId("citation-chip")).toHaveCount(0);
  });

  test("S-12-7: mất mạng khi hỏi → 'Không kết nối được máy chủ…'; nút Hỏi dùng lại được", async ({ page }) => {
    await mockApi(page, { ...ready, "POST /api/courses/1/qa": (route) => route.abort("internetdisconnected") });
    await ask(page, "Stack là gì?");
    await expect(page.getByTestId("qa-error")).toHaveText("Không kết nối được máy chủ. Bạn kiểm tra mạng rồi thử lại.");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    await expect(page.getByRole("button", { name: "Hỏi" })).toBeEnabled();
  });
});

const LIVE_PDF_12 = process.env.LIVE_PDF ?? path.join(__dirname, "..", "..", "backend", "src", "test", "resources", "fixtures", "sample-goodrich-like.pdf");

test.describe("US-12 @live — từ chối trên bản deploy", () => {
  test("S-12-5 @live: hỏi 'Kubernetes là gì và dùng để làm gì?' → câu từ chối, không chip trích dẫn, ≤ 20 s", async ({ page }) => {
    test.setTimeout(30 * 60_000);
    await page.goto("/courses");
    await page.getByLabel("Tên môn học").fill(`QA từ chối live ${Date.now()}`);
    await page.getByRole("button", { name: "Tạo môn học" }).click();
    await expect(page).toHaveURL(/\/courses\/\d+$/);
    await page.getByLabel("Chọn tệp PDF").setInputFiles(LIVE_PDF_12);
    await expect(page.getByTestId("toc-tree")).toBeVisible({ timeout: 25 * 60_000 });
    await page.getByRole("link", { name: "Hỏi đáp" }).click();
    await page.getByLabel("Câu hỏi của bạn").fill("Kubernetes là gì và dùng để làm gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toHaveText(
      "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.", { timeout: 20_000 });
    await expect(page.getByTestId("citation-chip")).toHaveCount(0);
  });
});
