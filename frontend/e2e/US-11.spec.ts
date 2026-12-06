import { expect, test } from "@playwright/test";
import path from "node:path";
import { deferred, error, fixture, json, mockApi } from "./support/mock-api";

const PDF = process.env.LIVE_PDF ?? path.join(__dirname, "..", "..", "backend", "src", "test", "resources", "fixtures", "sample-goodrich-like.pdf");

const ready = {
  "GET /api/courses/1": json(fixture("course-ready")),
};

test.describe("US-11 — Hỏi bằng tiếng Việt, nhận trả lời có số trang", () => {
  test("S-11-E: môn chưa có giáo trình xử lý xong → thông báo, không có ô hỏi", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(fixture("course-processing")) });
    await page.goto("/courses/1/qa");
    await expect(page.getByTestId("qa-empty")).toContainText(
      "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi.");
    await expect(page.getByLabel("Câu hỏi của bạn")).toHaveCount(0);
  });

  test("S-11-E: nút Hỏi bị vô hiệu khi ô trống", async ({ page }) => {
    await mockApi(page, ready);
    await page.goto("/courses/1/qa");
    const ask = page.getByRole("button", { name: "Hỏi" });
    await expect(ask).toBeDisabled();
    await page.getByLabel("Câu hỏi của bạn").fill("   ");
    await expect(ask).toBeDisabled();
  });

  test("S-11-1 / S-11-L / S-12-L: hỏi 'Stack khác queue thế nào?' → đang xử lý → trả lời có [6.1, tr. 226]", async ({ page }) => {
    const slow = deferred(fixture("qa-answer"));
    let sent: unknown = null;
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": async (route) => {
        sent = route.request().postDataJSON();
        await slow.handler(route);
      },
    });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack khác queue thế nào?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-loading")).toBeVisible();
    await expect(page.getByRole("button", { name: "Đang xử lý…" })).toBeVisible();
    slow.release();
    const answer = page.getByTestId("qa-answer");
    await expect(answer).toContainText("LIFO");
    await expect(answer).toContainText("[6.1, tr. 226]");
    await expect(page.getByTestId("citation-chip")).toHaveCount(2);
    await expect(page.getByTestId("citation-chip").first()).toHaveText("[6.1, tr. 226]");
    await expect(page.getByTestId("chat-bubble-user")).toHaveText("Stack khác queue thế nào?");
    expect(sent).toEqual({ question: "Stack khác queue thế nào?" });
  });

  test("S-11-4: bấm chip trích dẫn → ngăn đoạn gốc có CHÍNH, 6.1 Stacks, tr. 226; Đóng thì ẩn", async ({ page }) => {
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": json(fixture("qa-answer")),
      "GET /api/chunks/101": json(fixture("chunk-101")),
    });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await page.getByTestId("citation-chip").first().click();
    const drawer = page.getByTestId("citation-drawer");
    await expect(drawer.getByTestId("badge-main")).toHaveText("CHÍNH");
    await expect(drawer).toContainText("6.1 Stacks");
    await expect(drawer).toContainText("tr. 226");
    await expect(drawer).toContainText("the last object inserted is the first one removed");
    await drawer.getByRole("button", { name: "Đóng" }).click();
    await expect(drawer).toBeHidden();
  });

  test("S-11-X: hết hạn mức → 'Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé.'", async ({ page }) => {
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": json(error("QUOTA_EXCEEDED", "Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé."), 429),
    });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-error")).toHaveText("Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé.");
    await expect(page.getByRole("button", { name: "Hỏi" })).toBeEnabled();
  });

  test("S-11-X: thiếu khóa Gemini → 'Chưa cấu hình khóa Gemini trên máy chủ.'", async ({ page }) => {
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": json(error("AI_NOT_CONFIGURED", "Chưa cấu hình khóa Gemini trên máy chủ."), 503),
    });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-error")).toHaveText("Chưa cấu hình khóa Gemini trên máy chủ.");
  });

  test("S-11-B: câu hỏi quá 1000 ký tự → thông báo rút gọn", async ({ page }) => {
    await mockApi(page, {
      ...ready,
      "POST /api/courses/1/qa": json(error("QUESTION_TOO_LONG", "Câu hỏi dài quá 1000 ký tự. Bạn rút gọn giúp mình nhé."), 400),
    });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("s".repeat(1001));
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-error")).toHaveText("Câu hỏi dài quá 1000 ký tự. Bạn rút gọn giúp mình nhé.");
  });

  test("S-11-B: trả lời không có trích dẫn hợp lệ → nhắc kiểm tra lại", async ({ page }) => {
    await mockApi(page, { ...ready, "POST /api/courses/1/qa": json(fixture("qa-no-citation")) });
    await page.goto("/courses/1/qa");
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-no-citation")).toHaveText(
      "Câu trả lời này chưa có trích dẫn hợp lệ — bạn nên kiểm tra lại trong giáo trình.");
  });
});

test.describe("US-11 @live — hỏi trên bản deploy", () => {
  test("S-11-1/S-11-5 @live: hỏi 'Stack là gì?' → trả lời có trích dẫn trong ≤ 20 s", async ({ page }) => {
    test.setTimeout(30 * 60_000);
    await page.goto("/courses");
    await page.getByLabel("Tên môn học").fill(`QA live ${Date.now()}`);
    await page.getByRole("button", { name: "Tạo môn học" }).click();
    await expect(page).toHaveURL(/\/courses\/\d+$/);
    await page.getByLabel("Chọn tệp PDF").setInputFiles(PDF);
    await expect(page.getByTestId("toc-tree")).toBeVisible({ timeout: 25 * 60_000 });
    await page.getByRole("link", { name: "Hỏi đáp" }).click();
    await page.getByLabel("Câu hỏi của bạn").fill("Stack là gì?");
    const started = Date.now();
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toBeVisible({ timeout: 20_000 });
    expect(Date.now() - started).toBeLessThanOrEqual(20_000);
    await expect(page.getByTestId("citation-chip").first()).toHaveText(/^\[[^,]+, tr\. \d+\]$/);
    await page.getByTestId("citation-chip").first().click();
    await expect(page.getByTestId("citation-drawer").getByTestId("badge-main")).toHaveText("CHÍNH");
  });
});
