import { expect, test } from "@playwright/test";
import { deferred, error, fixture, json, mockApi } from "./support/mock-api";

const EMPTY_LIST = { text: "", items: [] };
const withSlides = fixture<Record<string, unknown>>("course-with-slides");
const ready = fixture<Record<string, unknown>>("course-ready");

/** Bảng API chung cho trang Tài liệu phụ của môn 1. */
function base(course: unknown = withSlides) {
  return {
    "GET /api/courses/1": json(course),
    "GET /api/courses/1/reading-list": json(EMPTY_LIST),
    "GET /api/documents/21/slides": json(fixture("slides-21")),
    "GET /api/jobs/31": json(fixture("job-slides-done")),
    "GET /api/jobs/32": json(fixture("job-slides-failed")),
  };
}

test.describe("US-02 — Tải slide làm nguồn phụ và nhập danh sách đọc", () => {
  test("S-02-E: môn chưa có slide → lời nhắc; ô danh sách đọc trống có gợi ý", async ({ page }) => {
    await mockApi(page, base(ready));
    await page.goto("/courses/1/slides");
    await expect(page.getByTestId("slides-empty")).toHaveText(
      "Chưa có slide nào. Tải slide .ppt, .pptx hoặc .pdf của giảng viên làm nguồn PHỤ.");
    const input = page.getByLabel("Danh sách đọc");
    await expect(input).toHaveValue("");
    await expect(input).toHaveAttribute("placeholder", "Ví dụ: 6.1; 3.1–3.4");
  });

  test("S-02-L: đang tải môn → khung xám slides-loading", async ({ page }) => {
    const slow = deferred(ready);
    await mockApi(page, { ...base(), "GET /api/courses/1": slow.handler });
    await page.goto("/courses/1/slides");
    await expect(page.getByTestId("slides-loading")).toBeVisible();
    slow.release();
    await expect(page.getByTestId("slides-empty")).toBeVisible();
  });

  test("S-02-1: tab Tài liệu phụ có trong thanh tab của môn", async ({ page }) => {
    await mockApi(page, { ...base(), "GET /api/documents/11/toc": json(fixture("toc")) });
    await page.goto("/courses/1");
    await page.getByRole("link", { name: "Tài liệu phụ" }).click();
    await expect(page).toHaveURL(/\/courses\/1\/slides$/);
    await expect(page.getByRole("link", { name: "Tài liệu phụ" })).toHaveAttribute("aria-current", "page");
  });

  test("S-02-1 / S-02-L: tải .pptx → gửi role=SECONDARY; đang đọc slide 40% → xong thì hiện '5 slide' nhãn PHỤ", async ({ page }) => {
    let uploaded = false;
    let sentRole: string | null = null;
    let jobCalls = 0;
    const processing = { ...ready, secondaryDocuments: [{ id: 21, filename: "sample-stacks.pptx", role: "SECONDARY", status: "PROCESSING", pageCount: null, warning: null, jobId: 31 }] };
    const done = { ...ready, secondaryDocuments: [{ id: 21, filename: "sample-stacks.pptx", role: "SECONDARY", status: "READY", pageCount: 5, warning: null, jobId: 31 }] };
    await mockApi(page, {
      ...base(),
      "GET /api/courses/1": (route) => route.fulfill({ json: !uploaded ? ready : jobCalls < 2 ? processing : done }),
      "POST /api/courses/1/documents": async (route) => {
        sentRole = (route.request().postData() ?? "").match(/name="role"\r\n\r\n(\w+)/)?.[1] ?? null;
        uploaded = true;
        await route.fulfill({ status: 202, json: { documentId: 21, jobId: 31 } });
      },
      "GET /api/jobs/31": (route) => {
        jobCalls += 1;
        return route.fulfill({ json: jobCalls < 2
          ? { id: 31, documentId: 21, status: "RUNNING", progress: 40, stage: "Tạo chỉ mục", error: null }
          : fixture("job-slides-done") });
      },
    });
    await page.goto("/courses/1/slides");
    await page.getByLabel("Chọn tệp slide").setInputFiles({ name: "sample-stacks.pptx", mimeType: "application/octet-stream", buffer: Buffer.from("PK\u0003\u0004") });
    await expect(page.getByTestId("deck-status").first()).toHaveText("Đang đọc slide… 40%");
    await expect(page.getByTestId("deck-progress").first()).toHaveAttribute("aria-valuenow", "40");
    expect(sentRole).toBe("SECONDARY");
    const card = page.getByTestId("deck-card").first();
    await expect(card).toContainText("5 slide", { timeout: 10_000 });
    await expect(card.getByTestId("badge-secondary")).toHaveText("PHỤ");
  });

  test("S-02-3: chọn bộ slide → danh sách slide có số, tiêu đề và đủ dòng chữ", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/slides");
    await page.getByTestId("deck-card").filter({ hasText: "2A-Stacks.ppt" }).getByRole("button", { name: "Xem slide" }).click();
    const list = page.getByTestId("slide-list");
    await expect(list.getByTestId("slide-item")).toHaveCount(5);
    const s2 = list.locator('[data-testid="slide-item"][data-number="2"]');
    await expect(s2).toContainText("Stack ADT");
    await expect(s2).toContainText("push(e): insert e");
    await expect(s2).toContainText("pop(): remove top");
    await expect(s2).toContainText("top(): read top");
    await expect(list.locator('[data-testid="slide-item"][data-number="4"]')).toContainText("Slide chỉ có hình");
  });

  test("S-02-6: nhập '6.1; 3.1–3.4', Lưu → gửi PUT; tải lại trang vẫn còn", async ({ page }) => {
    let saved = EMPTY_LIST as { text: string; items: unknown[] };
    let body: unknown = null;
    await mockApi(page, {
      ...base(),
      "GET /api/courses/1/reading-list": (route) => route.fulfill({ json: saved }),
      "PUT /api/courses/1/reading-list": async (route) => {
        body = route.request().postDataJSON();
        saved = { text: "6.1; 3.1–3.4", items: [{ from: "6.1", to: "6.1" }, { from: "3.1", to: "3.4" }] };
        await route.fulfill({ json: saved });
      },
    });
    await page.goto("/courses/1/slides");
    await page.getByLabel("Danh sách đọc").fill("6.1; 3.1–3.4");
    await page.getByRole("button", { name: "Lưu" }).click();
    await expect(page.getByTestId("reading-list-saved")).toHaveText("Đã lưu.");
    expect(body).toEqual({ text: "6.1; 3.1–3.4" });
    await page.reload();
    await expect(page.getByLabel("Danh sách đọc")).toHaveValue("6.1; 3.1–3.4");
  });

  test("S-02-X: danh sách đọc sai định dạng → thông báo, giữ nguyên chữ đã nhập", async ({ page }) => {
    await mockApi(page, {
      ...base(),
      "PUT /api/courses/1/reading-list": json(error("READING_LIST_INVALID", "Danh sách đọc chưa đúng định dạng. Ví dụ: 6.1; 3.1–3.4"), 400),
    });
    await page.goto("/courses/1/slides");
    await page.getByLabel("Danh sách đọc").fill("chương sáu");
    await page.getByRole("button", { name: "Lưu" }).click();
    await expect(page.getByTestId("reading-list-error")).toHaveText("Danh sách đọc chưa đúng định dạng. Ví dụ: 6.1; 3.1–3.4");
    await expect(page.getByLabel("Danh sách đọc")).toHaveValue("chương sáu");
  });

  test("S-02-X: tải .docx → thông báo sai định dạng slide", async ({ page }) => {
    await mockApi(page, {
      ...base(ready),
      "POST /api/courses/1/documents": json(error("INVALID_SLIDE_FORMAT", "Tệp không phải slide hỗ trợ. Hãy chọn tệp .ppt, .pptx hoặc .pdf."), 400),
    });
    await page.goto("/courses/1/slides");
    await page.getByLabel("Chọn tệp slide").setInputFiles({ name: "notes.docx", mimeType: "application/octet-stream", buffer: Buffer.from("PK") });
    await expect(page.getByTestId("slide-upload-error")).toHaveText("Tệp không phải slide hỗ trợ. Hãy chọn tệp .ppt, .pptx hoặc .pdf.");
  });

  test("S-02-X: bộ slide hỏng → thẻ hiện lý do lỗi, bộ khác vẫn bình thường", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/slides");
    const broken = page.getByTestId("deck-card").filter({ hasText: "broken.pptx" });
    await expect(broken.getByTestId("deck-error")).toHaveText(
      "Không đọc được tệp slide (tệp có thể bị hỏng). Hãy xuất lại tệp rồi tải lên.");
    await expect(page.getByTestId("deck-card").filter({ hasText: "2A-Stacks.ppt" })).toContainText("5 slide");
  });

  test("S-02-X: tải môn lỗi 500 → câu chung", async ({ page }) => {
    await mockApi(page, { ...base(), "GET /api/courses/1": json(error("INTERNAL", "boom"), 500) });
    await page.goto("/courses/1/slides");
    await expect(page.getByTestId("page-error")).toHaveText("Không tải được dữ liệu. Bạn thử tải lại trang.");
  });
});
