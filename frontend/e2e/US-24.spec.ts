import { expect, test } from "@playwright/test";
import { fixture, json, mockApi } from "./support/mock-api";

type Obj = Record<string, unknown>;
const job = (patch: Obj = {}) => ({ ...fixture<Obj>("job-running-index"), ...patch });

const COVERAGE_TEXT =
  "Phần đã xử lý được giữ lại: đã tạo chỉ mục 433/864 đoạn, liên tục từ đầu sách tới trang 226 (5/22 chương đầy đủ). " +
  "Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu.";

test.describe("US-24 — Nạp giáo trình bền, chạy tiếp được", () => {
  test("S-24-19: tài liệu PARTIAL, job PAUSED hạn mức ngày → thông báo giờ chạy tiếp, nút Chạy tiếp ngay, mục lục", async ({ page }) => {
    let resumed = false;
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-partial")),
      "GET /api/jobs/7": (route) => route.fulfill({ json: resumed ? job() : fixture("job-paused-daily") }),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json(fixture("coverage-partial")),
      "POST /api/jobs/7/resume": (route) => {
        resumed = true;
        return route.fulfill({ status: 202, json: job({ status: "PENDING" }) });
      },
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("document-partial")).toContainText(
      "Đang hoàn tất: đã tạo chỉ mục 432/864 đoạn. Phần còn lại tự chạy sau khi hạn mức Gemini reset lúc 15:01 07/12 (giờ Việt Nam).");
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    await expect(page.getByTestId("job-error")).toHaveCount(0);
    const resume = page.getByTestId("resume-button");
    await expect(resume).toHaveText("Chạy tiếp ngay");
    await resume.click();
    await expect(page.getByTestId("job-progress")).toBeVisible();
    expect(resumed).toBe(true);
  });

  test("S-24-19: PAUSED vì quá tải → câu \"Gemini đang quá tải…\"; DONE còn 1 đoạn lỗi → \"1 đoạn chưa tạo được chỉ mục\"", async ({ page }) => {
    let current: Obj = { ...fixture<Obj>("job-paused-daily"), waitReason: "OVERLOADED", resumeAt: "2026-12-07T03:15:00Z" };
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-partial")),
      "GET /api/jobs/7": (route) => route.fulfill({ json: current }),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json(fixture("coverage-partial")),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("document-partial")).toContainText(
      "Đang hoàn tất: đã tạo chỉ mục 432/864 đoạn. Gemini đang quá tải, tự chạy tiếp lúc 10:15 07/12 (giờ Việt Nam).");

    current = job({ status: "DONE", progress: 100, stage: "Xong — 1 đoạn chưa tạo được chỉ mục", embeddedChunks: 863, failedChunks: 1 });
    await page.reload();
    await expect(page.getByTestId("document-partial")).toContainText("Đang hoàn tất: 1 đoạn chưa tạo được chỉ mục.");
    await expect(page.getByTestId("resume-button")).toHaveText("Chạy tiếp ngay");
  });

  test("S-24-19 (v4, theo US-25 S-25-18): thư viện gắn nhãn \"Dùng được — đang hoàn tất x%\" cho môn có giáo trình PARTIAL", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json([fixture("course-partial-37")]) });
    await page.goto("/courses");
    await expect(page.getByText("Dùng được — đang hoàn tất 37%", { exact: true })).toBeVisible();
  });

  test("S-24-28: đang tạo chỉ mục → job-detail x/N; lý do chờ 429 rồi 503 hiện ở job-wait; hết chờ thì ẩn", async ({ page }) => {
    const seq: Obj[] = [job(), job({ waitReason: "RATE_LIMIT" }), job({ waitReason: "OVERLOADED" }), job({ waitReason: null })];
    let i = 0;
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-processing")),
      "GET /api/jobs/7": (route) => route.fulfill({ json: seq[Math.min(i++, seq.length - 1)] }),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("job-status")).toHaveText("Đang xử lý giáo trình… 70%");
    await expect(page.getByTestId("job-detail")).toHaveText("Đã tạo chỉ mục 432/864 đoạn");
    const wait = page.getByTestId("job-wait");
    await expect(wait).toHaveText("Đang chờ hạn mức Gemini (429), hệ thống tự thử lại.");
    await expect(wait).toHaveAttribute("aria-live", "polite");
    await expect(wait).toHaveText("Gemini đang quá tải (503), hệ thống tự thử lại.");
    await expect(wait).toHaveCount(0);
    await expect(page.getByTestId("job-status")).toHaveText("Đang xử lý giáo trình… 70%");
  });

  test("S-24-E: đang đọc PDF (totalChunks 0) → không có job-detail", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-processing")),
      "GET /api/jobs/7": json(job({ progress: 10, stage: "Đọc PDF", embeddedChunks: 0, totalChunks: 0, apiCalls: 0 })),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("job-status")).toHaveText("Đang xử lý giáo trình… 10%");
    await expect(page.getByTestId("job-detail")).toHaveCount(0);
  });

  test("S-24-31: mục lục khi chưa READY có data-index-state và chữ \"chờ chỉ mục\" cho mục PENDING/PARTIAL", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-partial")),
      "GET /api/jobs/7": json(fixture("job-paused-daily")),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json(fixture("coverage-partial")),
    });
    await page.goto("/courses/1");
    const items = page.getByTestId("toc-item");
    await expect(items).toHaveCount(4);
    await expect(items.nth(0)).toHaveAttribute("data-index-state", "DONE");
    await expect(items.nth(0).getByTestId("toc-index-pending")).toHaveCount(0);
    await expect(items.nth(1)).toHaveAttribute("data-index-state", "PENDING");
    await expect(items.nth(1).getByTestId("toc-index-pending")).toHaveText("chờ chỉ mục");
    await expect(items.nth(3)).toHaveAttribute("data-index-state", "PARTIAL");
    await expect(items.nth(3).getByTestId("toc-index-pending")).toHaveText("chờ chỉ mục");
  });

  test("S-24-31: tài liệu READY → không có chữ \"chờ chỉ mục\"", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-ready")),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    await expect(page.getByTestId("toc-index-pending")).toHaveCount(0);
  });

  test("S-24-32 (a): job hỏng giữa chừng (403) → job-error + index-coverage + tính năng dùng được/chưa + mục lục + Chạy lại", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-failed")),
      "GET /api/jobs/7": json(fixture("job-failed-auth")),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json({ ...fixture<Obj>("coverage-partial"), status: "FAILED" }),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("job-error")).toHaveText(
      "Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại.");
    await expect(page.getByTestId("index-coverage")).toContainText(COVERAGE_TEXT);
    const features = page.getByTestId("coverage-features");
    await expect(features).toContainText("Dùng được ngay:");
    await expect(features).toContainText("Chưa dùng được:");
    const toc = page.locator('[data-testid="coverage-feature"][data-key="TOC"]');
    await expect(toc).toHaveAttribute("data-available", "true");
    await expect(toc).toContainText("Mục lục và trang của từng tiểu mục");
    const qa = page.locator('[data-testid="coverage-feature"][data-key="QA"]');
    await expect(qa).toHaveAttribute("data-available", "false");
    await expect(qa).toContainText("Hỏi đáp có trích dẫn");
    await expect(qa).toContainText("Cần chỉ mục đầy đủ — tự mở khi tạo chỉ mục xong.");
    await expect(page.getByTestId("coverage-feature")).toHaveCount(5);
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    await expect(page.getByTestId("toc-index-pending").first()).toBeVisible();
    await expect(page.getByRole("button", { name: "Chạy lại" })).toBeVisible();
  });

  test("S-24-32 (b): PARTIAL + PAUSED → index-coverage dưới document-partial; bỏ vế \"liên tục…\" khi indexedThroughPrintedPage null", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-partial")),
      "GET /api/jobs/7": json(fixture("job-paused-daily")),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json({ ...fixture<Obj>("coverage-partial"), indexedThroughPrintedPage: null }),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("index-coverage")).toContainText(
      "Phần đã xử lý được giữ lại: đã tạo chỉ mục 433/864 đoạn (5/22 chương đầy đủ). " +
        "Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu.");
    await expect(page.getByTestId("resume-button")).toBeVisible();
  });

  test("S-24-32 (c): PDF hỏng, 0 đoạn → không có index-coverage, không có mục lục (giữ S-01-5)", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(fixture("course-failed")),
      "GET /api/jobs/7": json({ ...fixture<Obj>("job-failed"), embeddedChunks: 0, totalChunks: 0, failedChunks: 0,
        waitReason: null, resumeAt: null, apiCalls: 0 }),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("job-error")).toHaveText(
      "Không đọc được tệp PDF (tệp hỏng hoặc có mật khẩu). Hãy kiểm tra tệp rồi bấm Chạy lại.");
    await expect(page.getByTestId("index-coverage")).toHaveCount(0);
    await expect(page.getByTestId("toc-tree")).toHaveCount(0);
  });
});
