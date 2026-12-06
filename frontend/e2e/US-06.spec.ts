import { expect, test } from "@playwright/test";
import path from "node:path";
import { error, fixture, json, mockApi } from "./support/mock-api";

const withSlides = fixture<Record<string, unknown>>("course-with-slides");

function base(alignments: unknown = fixture("alignment-done")) {
  return {
    "GET /api/courses/1": json(withSlides),
    "GET /api/documents/21/alignments": json(alignments),
  };
}

test.describe("US-06 — Bản đồ đối chiếu slide → mục sách", () => {
  test("S-06-E: môn chưa có slide → nhắc sang tab Tài liệu phụ", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(fixture("course-ready")) });
    await page.goto("/courses/1/alignment");
    const empty = page.getByTestId("alignment-no-slides");
    await expect(empty).toContainText("Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước.");
    await expect(empty.getByRole("link", { name: "Tài liệu phụ" })).toHaveAttribute("href", "/courses/1/slides");
  });

  test("S-06-E: chưa đối chiếu → lời nhắc + nút Chạy đối chiếu; tab Đối chiếu đang chọn", async ({ page }) => {
    await mockApi(page, base(fixture("alignment-none")));
    await page.goto("/courses/1/alignment");
    await expect(page.getByTestId("alignment-empty")).toHaveText(
      "Chưa đối chiếu bộ slide này. Bấm Chạy đối chiếu để xem mỗi slide ứng với mục nào trong sách.");
    await expect(page.getByRole("button", { name: "Chạy đối chiếu" })).toBeEnabled();
    await expect(page.getByRole("link", { name: "Đối chiếu" })).toHaveAttribute("aria-current", "page");
    // chỉ bộ slide READY được chọn
    await expect(page.getByTestId("deck-select").getByRole("button", { name: "2A-Stacks.ppt" })).toHaveAttribute("aria-pressed", "true");
    await expect(page.getByTestId("deck-select").getByRole("button", { name: "broken.pptx" })).toHaveCount(0);
  });

  test("S-06-1 / S-06-L: bấm Chạy đối chiếu → POST; đang chạy 40% (nút vô hiệu) → xong thì hiện bảng", async ({ page }) => {
    let posted = false;
    let gets = 0;
    await mockApi(page, {
      ...base(),
      "POST /api/documents/21/alignments": async (route) => {
        posted = true;
        await route.fulfill({ status: 202, json: { jobId: 41 } });
      },
      "GET /api/documents/21/alignments": (route) => {
        gets += 1;
        const body = !posted ? fixture("alignment-none") : gets < 4 ? fixture("alignment-running") : fixture("alignment-done");
        return route.fulfill({ json: body });
      },
    });
    await page.goto("/courses/1/alignment");
    await page.getByRole("button", { name: "Chạy đối chiếu" }).click();
    await expect(page.getByTestId("alignment-status")).toHaveText("Đang đối chiếu… 40%");
    await expect(page.getByTestId("alignment-progress")).toHaveAttribute("aria-valuenow", "40");
    await expect(page.getByTestId("align-run")).toBeDisabled();
    await expect(page.getByTestId("alignment-row")).toHaveCount(5, { timeout: 10_000 });
    expect(posted).toBe(true);
  });

  test("S-06-2: bảng có tối đa 3 mục gợi ý kèm trang; nhãn phạm vi; slide không nội dung ghi rõ", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/alignment");
    const row2 = page.locator('[data-testid="alignment-row"][data-number="2"]');
    await expect(row2).toContainText("What is a stack?");
    await expect(row2.getByTestId("suggestion")).toHaveCount(3);
    await expect(row2.getByTestId("suggestion").first()).toHaveText("6.1 Stacks · tr. 226");
    await expect(row2.getByTestId("scope-tag")).toHaveText("Trong danh sách đọc");
    await expect(page.locator('[data-testid="alignment-row"][data-number="3"]').getByTestId("scope-tag")).toHaveText("Ngoài danh sách đọc");
    const row4 = page.locator('[data-testid="alignment-row"][data-number="4"]');
    await expect(row4.getByTestId("scope-tag")).toHaveText("Không có trong sách");
    await expect(row4.getByTestId("suggestion")).toHaveCount(0);
    await expect(page.locator('[data-testid="alignment-row"][data-number="1"]')).toContainText("Slide không có nội dung chữ");
  });

  test("S-06-6: lọc 'Ngoài danh sách đọc' chỉ còn slide 3; 'Tất cả' hiện lại", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/alignment");
    const filter = page.getByTestId("label-filter");
    await filter.getByRole("button", { name: "Ngoài danh sách đọc" }).click();
    await expect(filter.getByRole("button", { name: "Ngoài danh sách đọc" })).toHaveAttribute("aria-pressed", "true");
    await expect(page.getByTestId("alignment-row")).toHaveCount(1);
    await expect(page.getByTestId("alignment-row")).toHaveAttribute("data-number", "3");
    await filter.getByRole("button", { name: "Không có trong sách" }).click();
    await expect(page.getByTestId("alignment-row")).toHaveAttribute("data-number", "4");
    await filter.getByRole("button", { name: "Tất cả" }).click();
    await expect(page.getByTestId("alignment-row")).toHaveCount(5);
  });

  test("S-06-X: job lỗi → thông báo + Chạy lại gửi POST", async ({ page }) => {
    let posted = false;
    await mockApi(page, {
      ...base(fixture("alignment-failed")),
      "POST /api/documents/21/alignments": async (route) => {
        posted = true;
        await route.fulfill({ status: 202, json: { jobId: 42 } });
      },
    });
    await page.goto("/courses/1/alignment");
    await expect(page.getByTestId("alignment-error")).toHaveText("Có lỗi khi đối chiếu. Bạn bấm Chạy lại.");
    await page.getByRole("button", { name: "Chạy lại" }).click();
    await expect.poll(() => posted).toBe(true);
  });

  test("S-06-X: máy chủ từ chối (giáo trình CHÍNH chưa xong) → hiện đúng thông điệp", async ({ page }) => {
    await mockApi(page, {
      ...base(fixture("alignment-none")),
      "POST /api/documents/21/alignments": json(error("NO_DOCUMENT", "Môn chưa có giáo trình CHÍNH đã xử lý xong để đối chiếu."), 409),
    });
    await page.goto("/courses/1/alignment");
    await page.getByRole("button", { name: "Chạy đối chiếu" }).click();
    await expect(page.getByTestId("alignment-error")).toHaveText("Môn chưa có giáo trình CHÍNH đã xử lý xong để đối chiếu.");
  });

  test("S-06-X: tải môn lỗi 500 → câu chung", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(error("INTERNAL", "boom"), 500) });
    await page.goto("/courses/1/alignment");
    await expect(page.getByTestId("page-error")).toHaveText("Không tải được dữ liệu. Bạn thử tải lại trang.");
  });
});

const LIVE_PDF = process.env.LIVE_PDF ?? path.join(__dirname, "..", "..", "backend", "src", "test", "resources", "fixtures", "sample-goodrich-like.pdf");
// Slide thật (vd 2A-Stacks.ppt giải nén từ docs/demo/1_CSD201.zip); mặc định dùng PDF fixture làm bộ slide (mỗi trang = 1 slide).
const LIVE_SLIDES = process.env.LIVE_SLIDES ?? path.join(__dirname, "..", "..", "backend", "src", "test", "resources", "fixtures", "sample-no-bookmark.pdf");

test.describe("US-02 + US-06 @live — slide PHỤ, danh sách đọc, đối chiếu trên bản deploy", () => {
  test("S-02-1/S-02-6/S-06-1/S-06-2 @live: tải giáo trình + slide → lưu danh sách đọc → chạy đối chiếu ra bảng", async ({ page }) => {
    test.setTimeout(30 * 60_000);
    await page.goto("/courses");
    await page.getByLabel("Tên môn học").fill(`S2 live ${Date.now()}`);
    await page.getByRole("button", { name: "Tạo môn học" }).click();
    await expect(page).toHaveURL(/\/courses\/\d+$/);
    await page.getByLabel("Chọn tệp PDF").setInputFiles(LIVE_PDF);
    await expect(page.getByTestId("toc-tree")).toBeVisible({ timeout: 25 * 60_000 });

    await page.getByRole("link", { name: "Tài liệu phụ" }).click();
    await page.getByLabel("Chọn tệp slide").setInputFiles(LIVE_SLIDES);
    const card = page.getByTestId("deck-card").first();
    await expect(card).toContainText(/\d+ slide/, { timeout: 10 * 60_000 });
    await expect(card.getByTestId("badge-secondary")).toHaveText("PHỤ");
    await page.getByLabel("Danh sách đọc").fill("6.1; 3.1–3.4");
    await page.getByRole("button", { name: "Lưu" }).click();
    await expect(page.getByTestId("reading-list-saved")).toBeVisible();
    await page.reload();
    await expect(page.getByLabel("Danh sách đọc")).toHaveValue("6.1; 3.1–3.4");

    await page.getByRole("link", { name: "Đối chiếu" }).click();
    await page.getByRole("button", { name: "Chạy đối chiếu" }).click();
    await expect(page.getByTestId("alignment-row").first()).toBeVisible({ timeout: 2 * 60_000 });
    expect(await page.getByTestId("alignment-row").count()).toBeGreaterThan(0);
  });
});
