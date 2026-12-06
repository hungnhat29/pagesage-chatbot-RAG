import { expect, test } from "@playwright/test";
import path from "node:path";
import { deferred, error, fixture, json, mockApi } from "./support/mock-api";

const PDF = process.env.LIVE_PDF ?? path.join(__dirname, "..", "..", "backend", "src", "test", "resources", "fixtures", "sample-goodrich-like.pdf");

test.describe("US-01 — Tạo môn học, tải giáo trình chính và xem mục lục", () => {
  test("S-01-E: thư viện trống hiện giấy nhớ; nút Tạo môn học bị vô hiệu khi ô trống", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json([]) });
    await page.goto("/courses");
    await expect(page.getByTestId("library-empty")).toContainText("Bàn học còn trống. Tải giáo trình đầu tiên để bắt đầu.");
    const create = page.getByRole("button", { name: "Tạo môn học" });
    await expect(create).toBeDisabled();
    await page.getByLabel("Tên môn học").fill("   ");
    await expect(create).toBeDisabled();
  });

  test("S-01-L: đang tải danh sách môn hiện khung xám, không spinner", async ({ page }) => {
    const slow = deferred([]);
    await mockApi(page, { "GET /api/courses": slow.handler });
    await page.goto("/courses");
    await expect(page.getByTestId("library-loading")).toBeVisible();
    slow.release();
    await expect(page.getByTestId("library-empty")).toBeVisible();
  });

  test("S-01-1: tạo môn 'CTDL&GT Java' → vào trang môn, thấy khay tải giáo trình", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses": json([]),
      "POST /api/courses": json(fixture("course-empty"), 201),
      "GET /api/courses/1": json(fixture("course-empty")),
    });
    await page.goto("/courses");
    await page.getByLabel("Tên môn học").fill("CTDL&GT Java");
    await page.getByRole("button", { name: "Tạo môn học" }).click();
    await expect(page).toHaveURL(/\/courses\/1$/);
    await expect(page.getByRole("heading", { name: "CTDL&GT Java" })).toBeVisible();
    await expect(page.getByTestId("upload-tray")).toContainText(
      "Môn này chưa có giáo trình. Kéo thả hoặc chọn tệp PDF (tối đa 100 MB).");
  });

  test("S-01-X: API danh sách môn lỗi 500 → thông báo tải lại trang", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json(error("INTERNAL_ERROR", "x"), 500) });
    await page.goto("/courses");
    await expect(page.getByTestId("page-error")).toContainText("Không tải được dữ liệu. Bạn thử tải lại trang.");
  });

  test("S-01-X: môn không tồn tại → 'Không tìm thấy môn học.'", async ({ page }) => {
    await mockApi(page, { "GET /api/courses/1": json(error("COURSE_NOT_FOUND", "Không tìm thấy môn học."), 404) });
    await page.goto("/courses/1");
    await expect(page.getByTestId("page-error")).toContainText("Không tìm thấy môn học.");
  });

  test("S-01-2: tải .docx → hiện lý do sai định dạng", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-empty")),
      "POST /api/courses/1/documents": json(
        error("INVALID_FORMAT", "Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf."), 400),
    });
    await page.goto("/courses/1");
    await page.getByLabel("Chọn tệp PDF").setInputFiles({
      name: "notes.docx", mimeType: "application/octet-stream", buffer: Buffer.from("PK\u0003\u0004 word"),
    });
    await expect(page.getByTestId("upload-error")).toHaveText("Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf.");
  });

  test("S-01-3: máy chủ báo quá 100 MB → hiện cách sửa", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-empty")),
      "POST /api/courses/1/documents": json(
        error("FILE_TOO_LARGE", "Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại."), 413),
    });
    await page.goto("/courses/1");
    await page.getByLabel("Chọn tệp PDF").setInputFiles({
      name: "big.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.7 small"),
    });
    await expect(page.getByTestId("upload-error")).toHaveText("Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại.");
  });

  test("S-01-4 / S-01-L: job 40% → thanh tiến độ 40%; tải lại trang vẫn 40%", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-processing")),
      "GET /api/jobs/7": json(fixture("job-running-40")),
    });
    await page.goto("/courses/1");
    const bar = page.getByTestId("job-progress");
    await expect(bar).toHaveAttribute("aria-valuenow", "40");
    await expect(page.getByTestId("job-status")).toHaveText("Đang xử lý giáo trình… 40%");
    await expect(page.getByTestId("badge-main")).toHaveText("CHÍNH");
    await page.reload();
    await expect(page.getByTestId("job-progress")).toHaveAttribute("aria-valuenow", "40");
  });

  test("S-01-5: job lỗi → hiện lý do + nút Chạy lại; bấm thì job chạy lại", async ({ page }) => {
    let retried = false;
    await mockApi(page, {
      "GET /api/courses/1": json(fixture(retried ? "course-processing" : "course-failed")),
      "GET /api/jobs/7": (route) =>
        route.fulfill({ json: retried ? fixture("job-running-40") : fixture("job-failed") }),
      "POST /api/jobs/7/retry": (route) => {
        retried = true;
        return route.fulfill({ status: 202, json: { ...fixture<object>("job-running-40"), status: "PENDING", progress: 0 } });
      },
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("job-error")).toHaveText(
      "Không đọc được tệp PDF (tệp hỏng hoặc có mật khẩu). Hãy kiểm tra tệp rồi bấm Chạy lại.");
    await page.getByRole("button", { name: "Chạy lại" }).click();
    await expect(page.getByTestId("job-error")).toBeHidden();
    await expect(page.getByTestId("job-progress")).toHaveAttribute("aria-valuenow", "40");
  });

  test("S-01-6: đã có CHÍNH → tải cái thứ hai hỏi thay thế; Giữ thì đóng, Thay thế thì gửi replace=true", async ({ page }) => {
    const uploads: string[] = [];
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-ready")),
      "GET /api/documents/11/toc": json(fixture("toc")),
      "GET /api/jobs/7": json(fixture("job-running-40")),
      "POST /api/courses/1/documents": async (route) => {
        const url = new URL(route.request().url());
        const body = route.request().postDataBuffer()?.toString("latin1") ?? "";
        const replace = url.searchParams.get("replace") === "true" || /name="replace"\r\n\r\ntrue/.test(body);
        uploads.push(replace ? "replace" : "plain");
        if (!replace) {
          await route.fulfill({ status: 409, json: error("MAIN_EXISTS", "Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?") });
        } else {
          await route.fulfill({ status: 202, json: { documentId: 12, jobId: 7 } });
        }
      },
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    const file = { name: "goodrich-2.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.7 second") };

    await page.getByLabel("Tải giáo trình khác").setInputFiles(file);
    const dialog = page.getByTestId("replace-dialog");
    await expect(dialog).toContainText("Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?");
    await dialog.getByRole("button", { name: "Giữ giáo trình cũ" }).click();
    await expect(dialog).toBeHidden();

    await page.getByLabel("Tải giáo trình khác").setInputFiles(file);
    await page.getByTestId("replace-dialog").getByRole("button", { name: "Thay thế" }).click();
    await expect(page.getByTestId("replace-dialog")).toBeHidden();
    expect(uploads).toEqual(["plain", "plain", "replace"]);
  });

  test("S-01-9: sách không bookmark → hiện cảnh báo và các phần 10 trang", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-ready-no-bookmark")),
      "GET /api/documents/11/toc": json(fixture("toc-no-bookmark")),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("toc-warning")).toHaveText(
      "Giáo trình không có mục lục (bookmark). Hệ thống chia theo trang, mỗi phần 10 trang.");
    await expect(page.getByTestId("toc-item")).toHaveCount(3);
    await expect(page.getByTestId("toc-item").nth(2)).toContainText("Trang 21–25");
  });

  test("S-01-11: mục lục 3 cấp có trang in, nhãn CHÍNH; bấm 6.1 thấy tr. 226", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-ready")),
      "GET /api/documents/11/toc": json(fixture("toc")),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("badge-main")).toHaveText("CHÍNH");
    const tree = page.getByTestId("toc-tree");
    await expect(tree.locator('[data-level="1"]')).toHaveCount(2);
    await expect(tree.locator('[data-level="2"]')).toHaveCount(2);
    await expect(tree.locator('[data-level="3"]')).toHaveCount(2);
    const s61 = tree.locator('[data-number="6.1"]');
    await expect(s61.getByTestId("toc-page")).toHaveText("tr. 226");
    await s61.getByRole("button").first().click();
    const detail = page.getByTestId("section-detail");
    await expect(detail).toContainText("6.1 Stacks");
    await expect(detail).toContainText("tr. 226");
  });
});

test.describe("US-01 @live — luồng chính trên bản deploy", () => {
  test("S-01-1/4/11 @live: tạo môn → tải PDF → xử lý xong → mục lục có 6.1 tr. 226", async ({ page }) => {
    test.setTimeout(30 * 60_000);
    await page.goto("/courses");
    await page.getByLabel("Tên môn học").fill(`CTDL&GT Java ${Date.now()}`);
    await page.getByRole("button", { name: "Tạo môn học" }).click();
    await expect(page).toHaveURL(/\/courses\/\d+$/);
    await page.getByLabel("Chọn tệp PDF").setInputFiles(PDF);
    await expect(page.getByTestId("job-progress")).toBeVisible();
    await page.reload();
    await expect(page.getByTestId("toc-tree")).toBeVisible({ timeout: 25 * 60_000 });
    await expect(page.getByTestId("badge-main")).toHaveText("CHÍNH");
    await expect(page.locator('[data-number="6.1"]').getByTestId("toc-page").first()).toHaveText("tr. 226");
  });
});
