import { expect, test, type Page } from "@playwright/test";
import { error, fixture, json, mockApi } from "./support/mock-api";

const withSlides = fixture<Record<string, unknown>>("course-with-slides");
type Item = { id: number; status: string; follow: string | null; label: string };

function base(list: unknown = fixture("discrepancy-done"), estimate: unknown = fixture("discrepancy-estimate-cached")) {
  return {
    "GET /api/courses/1": json(withSlides),
    "GET /api/documents/21/discrepancies": json(list),
    "GET /api/documents/21/discrepancies/estimate": json(estimate),
  };
}

const card = (page: Page, slide: number) => page.locator(`[data-testid="discrepancy-card"][data-slide="${slide}"]`);

test.describe("US-08 — Rà soát chỗ slide lệch so với sách", () => {
  test("S-08-E: môn chưa có slide → nhắc sang tab Tài liệu phụ", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(fixture("course-ready")) });
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-no-slides")).toContainText("Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước.");
  });

  test("S-08-E / S-08-1: chưa rà → thẻ ước lượng lượt gọi + nút Rà soát; tab Kiểm tra lệch đang chọn", async ({ page }) => {
    await mockApi(page, base(fixture("discrepancy-none"), fixture("discrepancy-estimate")));
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-estimate")).toHaveText("Rà soát 18 slide nội dung cần khoảng 36 lượt gọi Gemini.");
    await expect(page.getByRole("button", { name: "Rà soát", exact: true })).toBeEnabled();
    await expect(page.getByRole("link", { name: /Kiểm tra lệch/ })).toHaveAttribute("aria-current", "page");
  });

  test("S-08-1 / S-08-L: bấm Rà soát → POST; đang rà 40% (nút vô hiệu) → xong thì hiện thẻ", async ({ page }) => {
    let posted = false;
    let gets = 0;
    await mockApi(page, {
      ...base(),
      "GET /api/documents/21/discrepancies/estimate": json(fixture("discrepancy-estimate")),
      "POST /api/documents/21/discrepancies": async (route) => {
        posted = true;
        await route.fulfill({ status: 202, json: { jobId: 51 } });
      },
      "GET /api/documents/21/discrepancies": (route) => {
        gets += 1;
        return route.fulfill({ json: !posted ? fixture("discrepancy-none") : gets < 4 ? fixture("discrepancy-running") : fixture("discrepancy-done") });
      },
    });
    await page.goto("/courses/1/discrepancy");
    await page.getByRole("button", { name: "Rà soát", exact: true }).click();
    await expect(page.getByTestId("discrepancy-status")).toHaveText("Đang rà soát… 40%");
    await expect(page.getByTestId("discrepancy-progress")).toHaveAttribute("aria-valuenow", "40");
    await expect(page.getByTestId("discrepancy-run")).toBeDisabled();
    await expect(page.getByTestId("discrepancy-card").first()).toBeVisible({ timeout: 10_000 });
  });

  test("S-08-5: mặc định lọc Lệch sách — câu slide và câu sách cạnh nhau, trang, 'Cần người xác nhận'", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-card")).toHaveCount(2);
    const c5 = card(page, 5);
    await expect(c5.getByTestId("label-tag")).toHaveText("Lệch sách");
    await expect(c5.getByTestId("slide-quote")).toContainText("PHỤ");
    await expect(c5.getByTestId("slide-quote")).toContainText("Slide 5");
    await expect(c5.getByTestId("slide-quote")).toContainText("throws an StackEmptyException");
    await expect(c5.getByTestId("book-quote")).toContainText("CHÍNH");
    await expect(c5.getByTestId("book-quote")).toContainText("6.1.1 The Stack Abstract Data Type · tr. 227");
    await expect(c5.getByTestId("book-quote")).toContainText("or null if the stack is empty");
    await expect(c5.getByTestId("review-state")).toHaveText("Cần người xác nhận");
    // slide không có câu trích nguyên văn → hiện câu khẳng định
    await expect(card(page, 10).getByTestId("slide-quote")).toContainText("grow() tăng kích thước mảng lên 1,5 lần khi đầy.");
    await expect(page.getByTestId("discrepancy-pending")).toHaveText("3 chỗ cần xác nhận");
  });

  test("S-08-5 / S-08-7: lọc 'Không tìm thấy trong sách' → thẻ trung tính, không cột câu sách, vẫn cần xác nhận", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/discrepancy");
    await page.getByTestId("label-filter").getByRole("button", { name: "Không tìm thấy trong sách" }).click();
    await expect(page.getByTestId("discrepancy-card")).toHaveCount(1);
    const c13 = card(page, 13);
    await expect(c13.getByTestId("label-tag")).toHaveText("Không tìm thấy trong sách");
    await expect(c13.getByTestId("book-quote")).toHaveText("Không tìm thấy đoạn tương ứng trong sách.");
    await expect(c13.getByTestId("review-state")).toHaveText("Cần người xác nhận");
    await page.getByTestId("label-filter").getByRole("button", { name: "Tất cả" }).click();
    await expect(page.getByTestId("discrepancy-card")).toHaveCount(4);
  });

  test("S-08-6: Theo sách → PATCH CONFIRMED/BOOK, nút được chọn; Không phải lệch → REJECTED; tải lại vẫn giữ", async ({ page }) => {
    const state = structuredClone(fixture<{ items: Item[]; counts: Record<string, number> }>("discrepancy-done"));
    const bodies: unknown[] = [];
    await mockApi(page, {
      ...base(),
      "GET /api/documents/21/discrepancies": (route) => route.fulfill({ json: state }),
      "PATCH /api/discrepancies/2": async (route) => {
        const b = route.request().postDataJSON() as { status: string; follow?: string };
        bodies.push(b);
        Object.assign(state.items[1], { status: b.status, follow: b.follow ?? null });
        await route.fulfill({ json: state.items[1] });
      },
      "PATCH /api/discrepancies/3": async (route) => {
        const b = route.request().postDataJSON() as { status: string };
        bodies.push(b);
        Object.assign(state.items[2], { status: b.status, follow: null });
        await route.fulfill({ json: state.items[2] });
      },
    });
    await page.goto("/courses/1/discrepancy");
    await card(page, 5).getByRole("button", { name: "Theo sách" }).click();
    await expect(card(page, 5).getByRole("button", { name: "Theo sách" })).toHaveAttribute("aria-pressed", "true");
    await expect(card(page, 5).getByTestId("review-state")).toHaveText("Đã chọn: ôn theo sách");
    await card(page, 10).getByRole("button", { name: "Không phải lệch" }).click();
    await expect(card(page, 10).getByTestId("review-state")).toHaveText("Đã bác bỏ: không phải lệch");
    expect(bodies).toEqual([{ status: "CONFIRMED", follow: "BOOK" }, { status: "REJECTED" }]);
    await page.reload();
    await expect(card(page, 5).getByRole("button", { name: "Theo sách" })).toHaveAttribute("aria-pressed", "true");
    await expect(card(page, 10).getByRole("button", { name: "Không phải lệch" })).toHaveAttribute("aria-pressed", "true");
  });

  test("S-08-6: nút đã chọn vẫn đọc được khi chuột còn đè lên (hover không làm mất trạng thái chọn)", async ({ page }) => {
    const state = structuredClone(fixture<{ items: Item[]; counts: Record<string, number> }>("discrepancy-done"));
    await mockApi(page, {
      ...base(),
      "GET /api/documents/21/discrepancies": (route) => route.fulfill({ json: state }),
      "PATCH /api/discrepancies/2": async (route) => {
        Object.assign(state.items[1], { status: "CONFIRMED", follow: "BOOK" });
        await route.fulfill({ json: state.items[1] });
      },
    });
    await page.goto("/courses/1/discrepancy");
    const btn = card(page, 5).getByRole("button", { name: "Theo sách" });
    await btn.click();
    await expect(btn).toHaveAttribute("aria-pressed", "true");
    const style = () => btn.evaluate((el) => { const s = getComputedStyle(el); return { bg: s.backgroundColor, fg: s.color }; });
    await btn.hover();
    const hovered = await style();
    await page.mouse.move(0, 0);
    const idle = await style();
    expect(hovered.bg).toBe(idle.bg);
    expect(hovered.fg).not.toBe(hovered.bg);
  });

  test("S-08-5: 'Hỏi thêm về chỗ này' dẫn sang trang Hỏi đáp", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/discrepancy");
    await expect(card(page, 5).getByRole("link", { name: "Hỏi thêm về chỗ này" })).toHaveAttribute("href", "/courses/1/qa");
  });

  test("S-08-1: đã rà xong → ước lượng báo lần này cần 0 lượt", async ({ page }) => {
    await mockApi(page, base());
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-estimate")).toHaveText(
      "Rà soát 18 slide nội dung cần khoảng 36 lượt gọi Gemini, đã có sẵn 36 — lần này cần 0 lượt.");
    await expect(page.getByRole("button", { name: "Rà soát lại" })).toBeEnabled();
  });

  test("S-08-X: hết hạn mức → thông báo + nút Rà soát lại", async ({ page }) => {
    await mockApi(page, base(fixture("discrepancy-failed"), fixture("discrepancy-estimate")));
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-error")).toHaveText(
      "Hết hạn mức Gemini. Phần đã rà được giữ lại — bạn bấm Rà soát lại sau để làm tiếp.");
    await expect(page.getByRole("button", { name: "Rà soát lại" })).toBeEnabled();
  });

  test("S-08-X: máy chủ từ chối (CHÍNH chưa xong) → hiện đúng thông điệp", async ({ page }) => {
    await mockApi(page, {
      ...base(fixture("discrepancy-none"), fixture("discrepancy-estimate")),
      "POST /api/documents/21/discrepancies": json(error("NO_DOCUMENT", "Môn chưa có giáo trình CHÍNH đã xử lý xong để rà soát."), 409),
    });
    await page.goto("/courses/1/discrepancy");
    await page.getByRole("button", { name: "Rà soát", exact: true }).click();
    await expect(page.getByTestId("discrepancy-error")).toHaveText("Môn chưa có giáo trình CHÍNH đã xử lý xong để rà soát.");
  });

  test("S-08-E: rà xong không có lệch → câu báo trống", async ({ page }) => {
    const empty = { ...fixture<Record<string, unknown>>("discrepancy-done"), counts: { CONFLICT: 0, NOT_FOUND: 0, CONSISTENT: 1, pending: 0 },
      items: [fixture<{ items: unknown[] }>("discrepancy-done").items[0]] };
    await mockApi(page, base(empty));
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-none")).toHaveText("Chưa thấy chỗ nào slide khác sách trong bộ này.");
  });
});
