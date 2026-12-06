import { expect, test, type Page, type Route } from "@playwright/test";
import { deferred, error, fixture, json, mockApi } from "./support/mock-api";
import { collectErrors, expectNoHorizontalOverflow } from "./support/layout";

type Item = { sectionId: number; number: string; done: boolean };
type Path = { status: string; items: Item[]; outside: Item[]; notInBook: number[] };

const COURSE = {
  "GET /api/courses/1": json(fixture("course-with-slides")),
};

/** API lộ trình có trạng thái: PATCH cập nhật bản sao để GET sau (tải lại) thấy tick. */
function statefulPath() {
  const state = structuredClone(fixture<Path>("study-path-done"));
  const bodies: unknown[] = [];
  return {
    bodies,
    table: {
      ...COURSE,
      "GET /api/courses/1/study-path": (route: Route) => route.fulfill({ json: state }),
      ...Object.fromEntries([...state.items, ...state.outside].map((it) => [
        `PATCH /api/courses/1/study-path/${it.sectionId}`,
        async (route: Route) => {
          const b = route.request().postDataJSON() as { done: boolean };
          bodies.push(b);
          for (const x of [...state.items, ...state.outside]) if (x.sectionId === it.sectionId) x.done = b.done;
          await route.fulfill({ json: { sectionId: it.sectionId, done: b.done } });
        },
      ])),
    },
  };
}

const row = (page: Page, number: string) => page.getByTestId("path-list").locator(`[data-testid="path-item"][data-number="${number}"]`);

test.describe("US-14 — Lộ trình ôn", () => {
  test("S-14-2: 5 tiểu mục trong phần đọc theo thứ tự sách, trang, slide gộp khoảng, cờ lệch, liên kết; khung ngoài phần đọc; chỉ có trên slide", async ({ page }) => {
    const s = statefulPath();
    await mockApi(page, s.table);
    await page.goto("/courses/1/study-path");
    await expect(page.getByRole("navigation", { name: "Phần của môn học" }).getByRole("link", { name: "Lộ trình ôn" }))
      .toHaveAttribute("aria-current", "page");
    await expect(page.getByTestId("deck-select").getByRole("button", { name: "2A-Stacks.ppt" })).toHaveAttribute("aria-pressed", "true");

    const items = page.getByTestId("path-list").getByTestId("path-item");
    await expect(items).toHaveCount(5);
    await expect(items.nth(0)).toHaveAttribute("data-number", "6.1");
    await expect(items.nth(4)).toHaveAttribute("data-number", "6.1.5");

    const r611 = row(page, "6.1.1");
    await expect(r611).toContainText("6.1.1 The Stack Abstract Data Type");
    await expect(r611.getByTestId("path-meta")).toHaveText("tr. 227–229 · Slide 4–5, 12, 17");
    await expect(r611.getByTestId("path-flag")).toHaveText("Lệch sách ở slide 5, 12 — cần người xác nhận");
    await expect(row(page, "6.1").getByTestId("path-meta")).toHaveText("tr. 226 · Slide 3, 6, 18");
    await expect(row(page, "6.1").getByTestId("path-flag")).toHaveCount(0);
    await expect(row(page, "6.1.5").getByTestId("path-meta")).toHaveText("tr. 235–237 · Slide 14–16");
    await expect(row(page, "6.1.2").getByTestId("path-flag")).toHaveText("Lệch sách ở slide 10 — đã chọn ôn theo sách");
    await expect(r611.getByRole("link", { name: "Xem đối chiếu" })).toHaveAttribute("href", "/courses/1/alignment");
    await expect(r611.getByRole("link", { name: "Hỏi về mục này" })).toHaveAttribute("href", "/courses/1/qa");

    const outside = page.getByTestId("path-outside");
    await expect(outside).toContainText("Ngoài phần đọc, nên xem nếu còn thời gian");
    await expect(outside.locator('[data-testid="path-item"][data-number="15.1.1"]').getByTestId("path-meta"))
      .toHaveText("tr. 688–690 · Slide 7");
    await expect(page.getByTestId("path-not-in-book")).toHaveText("Chỉ có trên slide (không có trong sách): slide 13");
  });

  test("S-14-3: tick 'Đã ôn' → PATCH done=true, nhãn Đã ôn, dòng kế là Đang ôn, tiến độ 1/5; tải lại vẫn giữ; bỏ tick", async ({ page }) => {
    const s = statefulPath();
    await mockApi(page, s.table);
    await page.goto("/courses/1/study-path");
    await expect(row(page, "6.1")).toHaveAttribute("aria-current", "step");
    await expect(row(page, "6.1").getByTestId("path-status")).toHaveText("Đang ôn");
    await expect(page.getByTestId("path-progress")).toContainText("Đã ôn 0/5 mục trong phần đọc");

    await row(page, "6.1").getByRole("checkbox", { name: "Đã ôn" }).check();
    await expect(row(page, "6.1").getByTestId("path-status")).toHaveText("Đã ôn");
    await expect(row(page, "6.1.1")).toHaveAttribute("aria-current", "step");
    await expect(row(page, "6.1.1").getByTestId("path-status")).toHaveText("Đang ôn");
    await expect(row(page, "6.1.2").getByTestId("path-status")).toHaveText("Chưa ôn");
    await expect(page.getByTestId("path-progress")).toContainText("Đã ôn 1/5 mục trong phần đọc");
    expect(s.bodies).toEqual([{ done: true }]);

    await page.reload();
    await expect(row(page, "6.1").getByRole("checkbox", { name: "Đã ôn" })).toBeChecked();
    await expect(page.getByTestId("path-progress")).toContainText("Đã ôn 1/5 mục trong phần đọc");

    await row(page, "6.1").getByRole("checkbox", { name: "Đã ôn" }).uncheck();
    await expect(row(page, "6.1").getByTestId("path-status")).toHaveText("Đang ôn");
    expect(s.bodies).toEqual([{ done: true }, { done: false }]);
  });

  test("S-14-E: môn chưa có slide READY → nhắc sang Tài liệu phụ", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(fixture("course-ready")) });
    await page.goto("/courses/1/study-path");
    await expect(page.getByTestId("path-empty")).toContainText("Môn này chưa có slide. Tải slide ở tab Tài liệu phụ để có lộ trình.");
    await expect(page.getByTestId("path-empty").getByRole("link", { name: "Tài liệu phụ" })).toHaveAttribute("href", "/courses/1/slides");
  });

  test("S-14-E: bộ slide chưa đối chiếu → nhắc sang Đối chiếu", async ({ page }) => {
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json(fixture("study-path-none")) });
    await page.goto("/courses/1/study-path");
    await expect(page.getByTestId("path-empty")).toContainText("Bộ slide này chưa được đối chiếu với giáo trình.");
    await expect(page.getByTestId("path-empty").getByRole("link", { name: "Đối chiếu" })).toHaveAttribute("href", "/courses/1/alignment");
  });

  test("S-14-L: đang tải lộ trình → 'Đang tải lộ trình…'; đối chiếu đang chạy → câu chờ + nút Đối chiếu", async ({ page }) => {
    const slow = deferred(fixture("study-path-done"));
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": slow.handler });
    await page.goto("/courses/1/study-path");
    await expect(page.getByTestId("path-loading")).toContainText("Đang tải lộ trình…");
    slow.release();
    await expect(page.getByTestId("path-list").getByTestId("path-item")).toHaveCount(5);

    const running = { ...fixture<Path>("study-path-none"), status: "RUNNING" };
    await page.unrouteAll();
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json(running) });
    await page.reload();
    await expect(page.getByTestId("path-empty")).toContainText("Đang đối chiếu bộ slide này, quay lại khi xong.");
    await expect(page.getByTestId("path-empty").getByRole("link", { name: "Đối chiếu" })).toBeVisible();
  });

  test("S-14-L: đang lưu tick → checkbox vô hiệu tới khi PATCH trả về", async ({ page }) => {
    const slow = deferred({ sectionId: 124, done: true });
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json(fixture("study-path-done")), "PATCH /api/courses/1/study-path/124": slow.handler });
    await page.goto("/courses/1/study-path");
    const box = row(page, "6.1").getByRole("checkbox", { name: "Đã ôn" });
    await box.check();
    await expect(box).toBeDisabled();
    slow.release();
    await expect(box).toBeEnabled();
    await expect(box).toBeChecked();
  });

  test("S-14-X: GET lỗi → page-error; đối chiếu lỗi → câu báo + nút Đối chiếu", async ({ page }) => {
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json(error("INTERNAL", "x"), 500) });
    await page.goto("/courses/1/study-path");
    await expect(page.getByTestId("page-error")).toBeVisible();

    await page.unrouteAll();
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json({ ...fixture<Path>("study-path-none"), status: "FAILED" }) });
    await page.reload();
    await expect(page.getByTestId("path-empty")).toContainText("Đối chiếu bộ slide này bị lỗi.");
    await expect(page.getByTestId("path-empty").getByRole("link", { name: "Đối chiếu" })).toBeVisible();
  });

  test("S-14-X: PATCH lỗi → checkbox trở lại, 'Chưa lưu được tiến độ. Thử lại.'", async ({ page }) => {
    await mockApi(page, {
      ...COURSE,
      "GET /api/courses/1/study-path": json(fixture("study-path-done")),
      "PATCH /api/courses/1/study-path/124": json(error("INTERNAL", "x"), 500),
    });
    await page.goto("/courses/1/study-path");
    const box = row(page, "6.1").getByRole("checkbox", { name: "Đã ôn" });
    await box.click();
    await expect(page.getByTestId("path-save-error")).toHaveText("Chưa lưu được tiến độ. Thử lại.");
    await expect(page.getByTestId("path-save-error")).toHaveAttribute("role", "alert");
    await expect(box).not.toBeChecked();
    await expect(row(page, "6.1").getByTestId("path-status")).toHaveText("Đang ôn");
  });

  test("S-14-B: mọi slide không có trong sách → câu báo + danh sách slide; 375 px không tràn, không lỗi console", async ({ page }) => {
    const errors = collectErrors(page);
    await page.setViewportSize({ width: 375, height: 800 });
    await mockApi(page, { ...COURSE, "GET /api/courses/1/study-path": json(fixture("study-path-not-in-book")) });
    await page.goto("/courses/1/study-path");
    await expect(page.getByTestId("path-empty")).toContainText("Không slide nào của bộ này ứng với giáo trình.");
    await expect(page.getByTestId("path-not-in-book")).toHaveText("Chỉ có trên slide (không có trong sách): slide 2, 3, 5");
    await expectNoHorizontalOverflow(page, "not-in-book-375");

    await page.unrouteAll();
    await mockApi(page, statefulPath().table);
    await page.reload();
    await expect(page.getByTestId("path-list").getByTestId("path-item")).toHaveCount(5);
    await expectNoHorizontalOverflow(page, "path-375");
    expect(errors, errors.join("\n")).toEqual([]);
  });
});
