import { expect, test, type Page } from "@playwright/test";
import { error, fixture, json, mockApi } from "./support/mock-api";

type Obj = Record<string, unknown>;
const partial = fixture<Obj>("course-partial-37");
const ready = fixture<Obj>("course-ready");
const withSlides = fixture<Obj>("course-with-slides");
const withSlidesPartial = { ...withSlides, mainDocument: { ...(withSlides.mainDocument as Obj), status: "PARTIAL", indexPercent: 37 } };
const runningJob = fixture<Obj>("job-running-index");
const CHAT_KEY = "qa-chat-1";

/** Hỏi một câu trên trang hỏi đáp rồi chờ câu trả lời của lượt đó. */
async function ask(page: Page, question: string, turns: number) {
  await page.getByLabel("Câu hỏi của bạn").fill(question);
  await page.getByRole("button", { name: "Hỏi", exact: true }).click();
  await expect(page.getByTestId("qa-turn")).toHaveCount(turns);
}

test.describe("US-25 — Dùng được ngay khi chỉ mục chưa xong", () => {
  test("S-25-18: thư viện có 3 nhãn Đang đọc PDF / Dùng được — đang hoàn tất 37% / Sẵn sàng", async ({ page }) => {
    await mockApi(page, { "GET /api/courses": json(fixture("courses-3-states")) });
    await page.goto("/courses");
    const tags = page.getByTestId("doc-status-tag");
    await expect(tags).toHaveCount(3);
    await expect(tags.nth(0)).toHaveText("Đang đọc PDF");
    await expect(tags.nth(0)).toHaveClass(/pill-tag/);
    await expect(tags.nth(0)).toHaveClass(/tag-warning/);
    await expect(tags.nth(1)).toHaveText("Dùng được — đang hoàn tất 37%");
    await expect(tags.nth(1)).toHaveClass(/tag-info/);
    await expect(tags.nth(2)).toHaveText("Sẵn sàng");
    await expect(tags.nth(2)).toHaveClass(/tag-success/);
  });

  test("S-25-18: trang môn — PROCESSING có nhãn Đang đọc PDF; READY có nhãn Sẵn sàng", async ({ page }) => {
    const courses = fixture<Obj[]>("courses-3-states");
    await mockApi(page, {
      "GET /api/courses/1": json({ ...courses[0], id: 1 }),
      "GET /api/jobs/7": json({ ...fixture<Obj>("job-running-40"), totalChunks: 0 }),
      "GET /api/courses/3": json({ ...courses[2], id: 3 }),
      "GET /api/documents/13/toc": json({ ...fixture<Obj>("toc"), documentId: 13 }),
      "GET /api/documents/13/embed-skips": json([]),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("document-card").getByTestId("doc-status-tag")).toHaveText("Đang đọc PDF");
    await expect(page.getByTestId("document-card").getByText("Đang xử lý", { exact: true })).toHaveCount(0);
    await page.goto("/courses/3");
    await expect(page.getByTestId("document-card").getByTestId("doc-status-tag")).toHaveText("Sẵn sàng");
  });

  test("S-25-L / S-25-18: PARTIAL khi job RUNNING → cùng lúc job-progress, mục lục, nhãn Dùng được — đang hoàn tất 37%", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(partial),
      "GET /api/jobs/7": json(runningJob),
      "GET /api/documents/11/toc": json(fixture("toc-partial")),
      "GET /api/documents/11/coverage": json(fixture("coverage-partial")),
      "GET /api/documents/11/embed-skips": json([]),
    });
    await page.goto("/courses/1");
    await expect(page.getByTestId("document-card").getByTestId("doc-status-tag")).toHaveText("Dùng được — đang hoàn tất 37%");
    await expect(page.getByTestId("job-progress")).toBeVisible();
    await expect(page.getByTestId("toc-tree")).toBeVisible();
    // S-25-E: không có phần bị bỏ → không hiện khối
    await expect(page.getByTestId("embed-skips")).toHaveCount(0);
  });

  test("S-25-17: khối Phần không tạo chỉ mục — 4 mục; bấm Tạo chỉ mục cho phần này → PATCH skipped:false, hiện job-progress, mục hiện Bỏ qua lại", async ({ page }) => {
    let patched: unknown = null;
    let afterPatch = false;
    const skips = fixture<Obj[]>("embed-skips");
    await mockApi(page, {
      "GET /api/courses/1": (route) => route.fulfill({ json: afterPatch ? { ...partial, mainDocument: { ...(partial.mainDocument as Obj), jobId: 8 } } : ready }),
      "GET /api/jobs/8": json({ ...runningJob, id: 8 }),
      "GET /api/documents/11/toc": json(fixture("toc")),
      "GET /api/documents/11/coverage": json(fixture("coverage-partial")),
      "GET /api/documents/11/embed-skips": (route) =>
        route.fulfill({ json: afterPatch ? skips.map((s) => (s.sectionId === 904 ? { ...s, skipped: false } : s)) : skips }),
      "PATCH /api/documents/11/embed-skips/904": (route) => {
        patched = route.request().postDataJSON();
        afterPatch = true;
        return route.fulfill({ status: 202, json: { ...skips[3], skipped: false } });
      },
    });
    await page.goto("/courses/1");
    const block = page.getByTestId("embed-skips");
    await expect(block).toHaveClass(/card/);
    await expect(block).toContainText("Phần không tạo chỉ mục (vẫn đọc và tìm theo từ khóa được)");
    const items = page.getByTestId("embed-skip-item");
    await expect(items).toHaveCount(4);
    await expect(items.nth(3)).toContainText("Index");
    await expect(items.nth(3)).toContainText("tr. 719");
    await expect(items.nth(3)).toContainText("12 đoạn");
    const button = items.nth(3).getByRole("button", { name: "Tạo chỉ mục cho phần này" });
    await expect(button).toHaveClass(/btn-secondary/);
    await button.click();
    await expect(page.getByTestId("job-progress")).toBeVisible();
    expect(patched).toEqual({ skipped: false });
    await expect(items.nth(3).getByRole("button", { name: "Bỏ qua lại" })).toBeVisible();
    await expect(items.nth(0).getByRole("button", { name: "Tạo chỉ mục cho phần này" })).toBeVisible();
  });

  test("S-25-11: hỏi đáp khi PARTIAL → ô hỏi dùng được; sau khi hỏi hiện qa-index-note", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(partial),
      "POST /api/courses/1/qa": json(fixture("qa-answer-partial")),
    });
    await page.goto("/courses/1/qa");
    await expect(page.getByTestId("qa-empty")).toHaveCount(0);
    await ask(page, "Stack là gì?", 1);
    const note = page.getByTestId("qa-index-note");
    await expect(note).toHaveText("Đang hoàn tất chỉ mục (37%) — kết quả có thể chưa đầy đủ");
    await expect(note).toHaveClass(/text-muted/);
  });

  test("S-25-11: đối chiếu khi PARTIAL → nút chạy; banner chỉ mục 37%; slide indexPending có nhãn chờ chỉ mục", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(withSlidesPartial),
      "GET /api/documents/21/alignments": json(fixture("alignment-partial")),
    });
    await page.goto("/courses/1/alignment");
    await expect(page.getByTestId("align-run")).toBeEnabled();
    const banner = page.getByTestId("index-partial-banner");
    await expect(banner).toHaveText(
      "Kết quả này chạy khi chỉ mục mới 37%. Bấm Đối chiếu lại khi giáo trình Sẵn sàng để có kết quả đầy đủ.");
    await expect(banner).toHaveClass(/notice-info/);
    const row = page.locator('[data-testid="alignment-row"][data-number="4"]');
    await expect(row.getByTestId("scope-tag")).toHaveText("chờ chỉ mục");
    await expect(row.getByTestId("scope-tag")).toHaveClass(/tag-neutral/);
  });

  test("S-25-11: rà soát khi PARTIAL → nút chạy; banner Rà soát lại; khẳng định indexPartial hiện Chưa thấy — chờ chỉ mục", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(withSlidesPartial),
      "GET /api/documents/21/discrepancies": json(fixture("discrepancy-partial")),
      "GET /api/documents/21/discrepancies/estimate": json(fixture("discrepancy-estimate-cached")),
    });
    await page.goto("/courses/1/discrepancy");
    await expect(page.getByTestId("discrepancy-run")).toBeEnabled();
    await expect(page.getByTestId("index-partial-banner")).toHaveText(
      "Kết quả này chạy khi chỉ mục mới 37%. Bấm Rà soát lại khi giáo trình Sẵn sàng để có kết quả đầy đủ.");
    await page.getByTestId("label-filter").getByRole("button", { name: "Không tìm thấy trong sách" }).click();
    const card = page.locator('[data-testid="discrepancy-card"][data-slide="13"]');
    await expect(card.getByTestId("label-tag")).toHaveText("Chưa thấy — chờ chỉ mục");
  });

  test("S-25-11: kết quả chạy khi chỉ mục đủ (indexCoverage 100) → không có banner", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(withSlides),
      "GET /api/documents/21/alignments": json({ ...fixture<Obj>("alignment-done"), indexCoverage: 100 }),
    });
    await page.goto("/courses/1/alignment");
    await expect(page.getByTestId("alignment-table")).toBeVisible();
    await expect(page.getByTestId("index-partial-banner")).toHaveCount(0);
  });

  test("S-25-26: hỏi rồi hỏi tiếp → 2 lượt theo thứ tự; request 2 có history; nguồn theo lượt mới nhất; tải lại vẫn còn; Cuộc trò chuyện mới xóa", async ({ page }) => {
    const sent: Obj[] = [];
    const answers = [fixture("qa-answer"), fixture("qa-answer-queue"), fixture("qa-answer")];
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "POST /api/courses/1/qa": (route) => {
        sent.push(route.request().postDataJSON() as Obj);
        return route.fulfill({ json: answers[sent.length - 1] });
      },
    });
    await page.goto("/courses/1/qa");
    await ask(page, "Stack là gì?", 1);
    await expect(page.getByLabel("Câu hỏi của bạn")).toBeEnabled();
    await ask(page, "Còn queue thì sao?", 2);

    const turns = page.getByTestId("qa-turn");
    await expect(turns.nth(0).getByTestId("chat-bubble-user")).toHaveText("Stack là gì?");
    await expect(turns.nth(0).getByTestId("qa-answer")).toContainText("LIFO");
    await expect(turns.nth(0).getByTestId("citation-chip")).toHaveCount(2);
    await expect(turns.nth(1).getByTestId("chat-bubble-user")).toHaveText("Còn queue thì sao?");
    await expect(turns.nth(1).getByTestId("qa-answer")).toContainText("FIFO");
    await expect(turns.nth(1).getByTestId("citation-chip")).toHaveText(["[6.2, tr. 238]"]);
    expect(sent[0]).toEqual({ question: "Stack là gì?" });
    expect(sent[1]).toEqual({
      question: "Còn queue thì sao?",
      history: [{ question: "Stack là gì?", answer: (fixture<Obj>("qa-answer").answer as string) }],
    });
    await expect(page.getByTestId("source-row")).toHaveCount(1);
    await expect(page.getByTestId("source-row")).toContainText("6.2 · tr. 238");

    await page.reload();
    await expect(page.getByTestId("qa-turn")).toHaveCount(2);
    await expect(page.getByTestId("qa-turn").nth(1).getByTestId("qa-answer")).toContainText("FIFO");

    const newChat = page.getByTestId("qa-new-chat");
    await expect(newChat).toHaveText("Cuộc trò chuyện mới");
    await expect(newChat).toHaveClass(/btn-secondary/);
    await newChat.click();
    await expect(page.getByTestId("qa-turn")).toHaveCount(0);
    await ask(page, "Stack là gì?", 1);
    expect(sent[2]).toEqual({ question: "Stack là gì?" });
  });

  test("S-25-26: lượt lỗi hiện qa-error dưới câu hỏi của lượt đó, lượt trước giữ nguyên", async ({ page }) => {
    let calls = 0;
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "POST /api/courses/1/qa": (route) => {
        calls += 1;
        return calls === 1 ? route.fulfill({ json: fixture("qa-answer") })
          : route.fulfill({ status: 429, json: error("QUOTA_EXCEEDED", "Hết hạn mức Gemini hôm nay. Bạn thử lại sau.") });
      },
    });
    await page.goto("/courses/1/qa");
    await ask(page, "Stack là gì?", 1);
    await ask(page, "Còn queue thì sao?", 2);
    const turns = page.getByTestId("qa-turn");
    await expect(turns.nth(1).getByTestId("qa-error")).toHaveText("Hết hạn mức Gemini hôm nay. Bạn thử lại sau.");
    await expect(turns.nth(0).getByTestId("qa-error")).toHaveCount(0);
    await expect(turns.nth(0).getByTestId("qa-answer")).toContainText("LIFO");
  });

  test("S-25-26: lượt thứ 21 → lượt cũ nhất bị bỏ khỏi localStorage", async ({ page }) => {
    const answer = fixture<Obj>("qa-answer");
    const seeded = { sectionId: null, turns: Array.from({ length: 20 }, (_, i) => ({ question: `Câu ${i + 1}`, result: answer })) };
    await page.addInitScript(([key, value]) => {
      if (!window.localStorage.getItem(key)) window.localStorage.setItem(key, value);
    }, [CHAT_KEY, JSON.stringify(seeded)] as const);
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "POST /api/courses/1/qa": json(fixture("qa-answer-queue")),
    });
    await page.goto("/courses/1/qa");
    await expect(page.getByTestId("qa-turn")).toHaveCount(20);
    await ask(page, "Câu 21", 20);
    await expect(page.getByTestId("qa-turn").last().getByTestId("qa-answer")).toContainText("FIFO");
    const stored = JSON.parse((await page.evaluate((k) => window.localStorage.getItem(k), CHAT_KEY)) ?? "{}");
    expect(stored.turns).toHaveLength(20);
    expect(stored.turns[0].question).toBe("Câu 2");
    expect(stored.turns[19].question).toBe("Câu 21");
  });

  test("S-25-28 / S-25-E: Hỏi về mục này → /qa?section=2, chip mục, placeholder, khung giới thiệu; câu đầu + câu tiếp gửi sectionId; Bỏ chọn mục", async ({ page }) => {
    const sent: Obj[] = [];
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "GET /api/documents/11/toc": json(fixture("toc")),
      "GET /api/documents/11/embed-skips": json([]),
      "POST /api/courses/1/qa": (route) => {
        sent.push(route.request().postDataJSON() as Obj);
        return route.fulfill({ json: fixture("qa-answer") });
      },
    });
    await page.goto("/courses/1");
    await page.locator('[data-testid="toc-item"][data-number="6.1"]').getByRole("button").click();
    await page.getByTestId("section-detail").getByRole("link", { name: "Hỏi về mục này" }).click();
    await expect(page).toHaveURL(/\/courses\/1\/qa\?section=2$/);

    const chip = page.getByTestId("qa-section-chip");
    await expect(chip).toContainText("Đang hỏi về: 6.1 Stacks · tr. 226");
    await expect(chip).toHaveClass(/pill-tag/);
    await expect(chip).toHaveClass(/tag-info/);
    await expect(page.getByRole("heading", { name: "Hỏi về mục 6.1 Stacks bằng tiếng Việt" })).toBeVisible();
    await expect(page.getByLabel("Câu hỏi của bạn")).toHaveAttribute("placeholder", "Hỏi về mục 6.1, ví dụ: Ý chính của mục này là gì?");

    await ask(page, "Ý chính của mục này là gì?", 1);
    await ask(page, "Cho ví dụ?", 2);
    expect(sent[0]).toEqual({ question: "Ý chính của mục này là gì?", sectionId: 2 });
    expect(sent[1]).toMatchObject({ question: "Cho ví dụ?", sectionId: 2 });
    expect((sent[1].history as unknown[]).length).toBe(1);

    await page.getByRole("button", { name: "Bỏ chọn mục" }).click();
    await expect(chip).toHaveCount(0);
    await expect(page).toHaveURL(/\/courses\/1\/qa$/);
    await ask(page, "Còn queue thì sao?", 3);
    expect(sent[2].sectionId).toBeUndefined();
  });

  test("S-25-28: Cuộc trò chuyện mới cũng bỏ chọn mục; mục được lưu cùng cuộc trò chuyện khi tải lại", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "GET /api/documents/11/toc": json(fixture("toc")),
      "POST /api/courses/1/qa": json(fixture("qa-answer")),
    });
    await page.goto("/courses/1/qa?section=2");
    await expect(page.getByTestId("qa-section-chip")).toBeVisible();
    await ask(page, "Ý chính của mục này là gì?", 1);
    await page.goto("/courses/1/qa");
    await expect(page.getByTestId("qa-section-chip")).toContainText("Đang hỏi về: 6.1 Stacks · tr. 226");
    await page.getByTestId("qa-new-chat").click();
    await expect(page.getByTestId("qa-section-chip")).toHaveCount(0);
    await expect(page.getByTestId("qa-turn")).toHaveCount(0);
  });

  test("S-25-28: ?section không có trong mục lục → không chip, hỏi trên toàn giáo trình", async ({ page }) => {
    const sent: Obj[] = [];
    await mockApi(page, {
      "GET /api/courses/1": json(ready),
      "GET /api/documents/11/toc": json(fixture("toc")),
      "POST /api/courses/1/qa": (route) => {
        sent.push(route.request().postDataJSON() as Obj);
        return route.fulfill({ json: fixture("qa-answer") });
      },
    });
    await page.goto("/courses/1/qa?section=999");
    await expect(page.getByRole("heading", { name: "Hỏi về giáo trình bằng tiếng Việt" })).toBeVisible();
    await expect(page.getByTestId("qa-section-chip")).toHaveCount(0);
    await ask(page, "Stack là gì?", 1);
    expect(sent[0]).toEqual({ question: "Stack là gì?" });
  });
});
