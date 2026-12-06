import { expect, test, type Page } from "@playwright/test";
import { fixture, json, mockApi } from "./support/mock-api";
import { collectErrors, expectNoHorizontalOverflow } from "./support/layout";
import fs from "node:fs";
import path from "node:path";

const SHOTS = process.env.DEMO_SHOTS;

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: true });
}

test.describe("US-22 — Landing", () => {
  test("S-22-1: hero, 6 bước kể chuyện, bảng số liệu theo bước, timeline bấm được, 3 tính năng, không canvas", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Ôn thi từ đúng trang sách, không lạc giữa các slide");
    await expect(page.getByText("Giáo trình là CHÍNH · slide là PHỤ")).toBeVisible();
    await expect(page.getByTestId("story-step")).toHaveCount(6);
    for (const t of ["Stacks 4 nằm ở 6.1.1, trang 227", "Stacks 10: code trên slide khác sách", "Stacks 7 dẫn tới chương 15",
      "Stacks 13 không có trong sách", "Bộ Lists cũng được gắn vào sách"]) {
      await expect(page.getByRole("heading", { level: 2, name: t })).toBeAttached();
    }
    const timeline = page.getByTestId("story-timeline");
    await expect(timeline.getByRole("button")).toHaveCount(6);
    await expect(timeline.getByRole("button", { name: "Tổng quan" })).toHaveAttribute("aria-current", "step");
    await timeline.getByRole("button", { name: "Stacks 4" }).click();
    await expect(page.getByTestId("story-stat")).toContainText("Operations on a stack");

    await timeline.getByRole("button", { name: "Stacks 7" }).click();
    await expect(timeline.getByRole("button", { name: "Stacks 7" })).toHaveAttribute("aria-current", "step");
    const stat = page.getByTestId("story-stat");
    await expect(stat).toContainText("15.1.1");
    await expect(stat).toContainText("688");
    await expect(stat.getByTestId("story-tag")).toHaveText("Ngoài danh sách đọc");

    await timeline.getByRole("button", { name: "Stacks 13" }).click();
    await expect(stat.getByTestId("story-tag")).toHaveText("Không có trong sách");
    await expect(page.getByTestId("feature")).toHaveCount(3);
    await expect(page.locator("canvas")).toHaveCount(0);
  });

  test("S-22-B: 375 px — landing xếp dọc, bảng số liệu dưới đoạn chữ hero, mỗi bước có số liệu ngay dưới chữ", async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 800 });
    await page.goto("/");
    const h1 = await page.getByRole("heading", { level: 1 }).boundingBox();
    const stat = await page.getByTestId("story-stat").boundingBox();
    expect(h1 && stat && stat.y > h1.y + h1.height, "story-stat phải nằm dưới h1").toBe(true);
    const step3 = page.locator('[data-testid="story-step"][data-step="3"]');
    const facts = step3.getByTestId("step-facts");
    await expect(facts).toBeVisible();
    await expect(facts).toContainText("15.1.1");
    await expect(facts).toContainText("Ngoài danh sách đọc");
    const title = await step3.getByRole("heading", { level: 2 }).boundingBox();
    const fb = await facts.boundingBox();
    expect(title && fb && fb.y > title.y, "số liệu bước nằm dưới tiêu đề").toBe(true);
    await expectNoHorizontalOverflow(page, "landing-375");
  });

  test("S-22-B: ≥1024 px — số liệu từng bước chỉ ở bảng dính bên cạnh", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByTestId("step-facts").first()).toBeHidden();
  });

  test("S-22-L: landing tĩnh — không gọi /api nào, h1 hiện ngay", async ({ page }) => {
    const calls: string[] = [];
    page.on("request", (r) => { if (new URL(r.url()).pathname.startsWith("/api/")) calls.push(r.url()); });
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
    await page.waitForLoadState("networkidle");
    expect(calls).toEqual([]);
  });

  test("S-22-2: 'Mở thư viện môn học' → /courses; điều hướng chính trỏ /courses; quay lại từ trang môn về /courses", async ({ page }) => {
    await mockApi(page, {
      "GET /api/courses": json([fixture("course-with-slides")]),
      "GET /api/courses/1": json(fixture("course-with-slides")),
      "GET /api/documents/11/toc": json(fixture("toc")),
    });
    await page.goto("/");
    await page.getByRole("link", { name: "Mở thư viện môn học" }).click();
    await expect(page).toHaveURL(/\/courses$/);
    await expect(page.getByRole("heading", { level: 1, name: "Thư viện môn học" })).toBeVisible();
    await expect(page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name: "Thư viện môn học" }))
      .toHaveAttribute("href", "/courses");
    await page.getByTestId("course-card").first().click();
    await page.getByRole("link", { name: "← Thư viện môn học" }).click();
    await expect(page).toHaveURL(/\/courses$/);
  });
});

function demoMocks() {
  const disc = structuredClone(fixture<{ items: { id: number; status: string; follow: string | null }[] }>("discrepancy-done"));
  let asked = 0;
  return {
    "GET /api/courses": json([fixture("course-with-slides")]),
    "GET /api/courses/1": json(fixture("course-with-slides")),
    "GET /api/documents/11/toc": json(fixture("toc")),
    "GET /api/courses/1/reading-list": json({ text: "6.1; 3.1–3.4", items: [] }),
    "GET /api/documents/21/slides": json(fixture("slides-21")),
    "GET /api/jobs/32": json(fixture("job-slides-failed")),
    "GET /api/documents/21/alignments": json(fixture("alignment-done")),
    "GET /api/documents/21/discrepancies": (route: import("@playwright/test").Route) => route.fulfill({ json: disc }),
    "GET /api/documents/21/discrepancies/estimate": json(fixture("discrepancy-estimate-cached")),
    "PATCH /api/discrepancies/2": async (route: import("@playwright/test").Route) => {
      Object.assign(disc.items[1], { status: "CONFIRMED", follow: "BOOK" });
      await route.fulfill({ json: disc.items[1] });
    },
    "POST /api/courses/1/qa": (route: import("@playwright/test").Route) => {
      asked += 1;
      return route.fulfill({ json: asked === 1 ? fixture("qa-answer-secondary") : fixture("qa-not-found") });
    },
    "GET /api/chunks/555": json(fixture("chunk-555")),
  };
}

for (const width of [375, 768, 1440]) {
  test(`S-22-3: kịch bản demo giả lập trọn luồng ở ${width}px — đúng nội dung, không tràn ngang, không lỗi console`, async ({ page }) => {
    test.setTimeout(120_000);
    const errors = collectErrors(page);
    await page.setViewportSize({ width, height: 900 });
    await mockApi(page, demoMocks());
    await page.route("**/eval/results.json", (r) => r.fulfill({ json: fixture("results") }));
    const step = async (n: number, name: string) => {
      await expectNoHorizontalOverflow(page, `${n}-${name}`);
      await shot(page, `demo-${width}-${n}-${name}`);
    };

    // 1. Landing
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Ôn thi từ đúng trang sách, không lạc giữa các slide");
    await step(1, "landing");
    // 2. Thư viện
    await page.getByRole("link", { name: "Mở thư viện môn học" }).click();
    await expect(page.getByTestId("course-card").first()).toContainText("CTDL&GT Java");
    await step(2, "thu-vien");
    // 3. Giáo trình: 6.1 tr. 226
    await page.getByTestId("course-card").first().click();
    await page.locator('[data-number="6.1"]').getByRole("button").first().click();
    await expect(page.getByTestId("section-detail")).toContainText("tr. 226");
    await step(3, "giao-trinh");
    // 4. Tài liệu phụ
    await page.getByRole("link", { name: "Tài liệu phụ" }).click();
    await page.getByTestId("deck-card").filter({ hasText: "2A-Stacks.ppt" }).getByRole("button", { name: "Xem slide" }).click();
    await expect(page.getByTestId("slide-item")).toHaveCount(5);
    await expect(page.getByLabel("Danh sách đọc")).toHaveValue("6.1; 3.1–3.4");
    await step(4, "tai-lieu-phu");
    // 5. Đối chiếu
    await page.getByRole("link", { name: "Đối chiếu" }).click();
    await expect(page.locator('[data-testid="alignment-row"][data-number="3"]').getByTestId("scope-tag")).toHaveText("Ngoài danh sách đọc");
    await expect(page.locator('[data-testid="alignment-row"][data-number="4"]').getByTestId("scope-tag")).toHaveText("Không có trong sách");
    await step(5, "doi-chieu");
    // 6. Kiểm tra lệch → Theo sách
    await page.getByRole("link", { name: /Kiểm tra lệch/ }).click();
    const c5 = page.locator('[data-testid="discrepancy-card"][data-slide="5"]');
    await expect(c5.getByTestId("book-quote")).toContainText("tr. 227");
    await c5.getByRole("button", { name: "Theo sách" }).click();
    await expect(c5.getByTestId("review-state")).toHaveText("Đã chọn: ôn theo sách");
    await step(6, "kiem-tra-lech");
    // 7. Hỏi câu 1: pop() trên stack rỗng → theo sách, slide nói khác (PHỤ)
    await page.getByRole("link", { name: "Hỏi đáp" }).click();
    await page.getByLabel("Câu hỏi của bạn").fill("Khi gọi pop() trên stack rỗng thì sao? Slide và sách có nói khác nhau không?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toContainText("Slide nói khác");
    await expect(page.getByTestId("citation-chip").filter({ hasText: "[2A-Stacks, slide 5]" })).toBeVisible();
    await step(7, "hoi-dap-pop");
    // 8. Hỏi câu 2: Kubernetes → từ chối
    await page.getByLabel("Câu hỏi của bạn").fill("Kubernetes là gì và dùng để làm gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toContainText("Mình không thấy nội dung này trong tài liệu của môn.");
    await step(8, "hoi-dap-tu-choi");
    // 9. Kết quả benchmark
    await page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name: "Kết quả benchmark" }).click();
    await expect(page.getByTestId("results-align")).toBeVisible();
    await expect(page.getByTestId("results-qa")).toBeVisible();
    await step(9, "ket-qua");

    expect(errors, errors.join("\n")).toEqual([]);
  });
}

test.describe("US-22 @live @demo — kịch bản demo trên môn dựng sẵn", () => {
  const COURSE = process.env.DEMO_COURSE ?? "5";
  test("S-22-4 @live @demo: landing → môn demo → giáo trình → tài liệu phụ → đối chiếu → kiểm tra lệch → hỏi 2 câu → kết quả", async ({ page }, info) => {
    test.setTimeout(10 * 60_000);
    const live = (name: string) => shot(page, `live-r${info.repeatEachIndex + 1}-${name}`);
    const started = Date.now();
    const errors = collectErrors(page);
    await page.goto("/");
    await page.getByRole("link", { name: "Mở thư viện môn học" }).click();
    await page.locator(`a[href="/courses/${COURSE}"]`).first().click();
    await expect(page.getByTestId("toc-tree")).toBeVisible({ timeout: 30_000 });
    await page.locator('[data-number="6.1"]').getByRole("button").first().click();
    await expect(page.getByTestId("section-detail")).toContainText("tr. 226");

    await page.getByRole("link", { name: "Tài liệu phụ" }).click();
    await expect(page.getByTestId("deck-card").filter({ hasText: "2A-Stacks.ppt" })).toContainText("19 slide");

    await page.getByRole("link", { name: "Đối chiếu" }).click();
    await page.getByTestId("deck-select").getByRole("button", { name: "2A-Stacks.ppt" }).click();
    await expect(page.locator('[data-testid="alignment-row"][data-number="7"]').getByTestId("scope-tag")).toHaveText("Ngoài danh sách đọc");
    await expect(page.locator('[data-testid="alignment-row"][data-number="13"]').getByTestId("scope-tag")).toHaveText("Không có trong sách");
    await live("doi-chieu");

    await page.getByRole("link", { name: /Kiểm tra lệch/ }).click();
    await page.getByTestId("deck-select").getByRole("button", { name: "2A-Stacks.ppt" }).click();
    const c5 = page.locator('[data-testid="discrepancy-card"][data-slide="5"]').first();
    await expect(c5.getByTestId("label-tag")).toHaveText("Lệch sách");
    await c5.getByRole("button", { name: "Theo sách" }).click();
    await expect(c5.getByTestId("review-state")).toHaveText("Đã chọn: ôn theo sách");
    await live("kiem-tra-lech");

    await page.getByRole("link", { name: "Hỏi đáp" }).click();
    await page.getByLabel("Câu hỏi của bạn").fill("Khi gọi pop() trên stack rỗng thì sao? Slide và sách có nói khác nhau không?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toBeVisible({ timeout: 30_000 });
    await expect(page.getByTestId("citation-chip").first()).toBeVisible();
    await live("hoi-dap-pop");
    await page.getByLabel("Câu hỏi của bạn").fill("Kubernetes là gì và dùng để làm gì?");
    await page.getByRole("button", { name: "Hỏi" }).click();
    await expect(page.getByTestId("qa-answer")).toContainText("Mình không thấy nội dung này trong tài liệu của môn.", { timeout: 30_000 });
    await live("hoi-dap-tu-choi");

    await page.getByRole("navigation", { name: "Điều hướng chính" }).getByRole("link", { name: "Kết quả benchmark" }).click();
    await expect(page.getByTestId("results-align")).toBeVisible();
    expect(Date.now() - started).toBeLessThanOrEqual(10 * 60_000);
    expect(errors, errors.join("\n")).toEqual([]);
  });
});

test.describe("US-22 — Kịch bản demo (docs/DEMO.md)", () => {
  const demo = fs.readFileSync(path.join(__dirname, "..", "..", "docs", "DEMO.md"), "utf-8");
  const section = (title: string) => {
    const i = demo.indexOf(title);
    expect(i, `thiếu mục "${title}"`).toBeGreaterThanOrEqual(0);
    const j = demo.indexOf("\n## ", i + title.length);
    return demo.slice(i, j < 0 ? undefined : j);
  };

  test("S-22-E: có mục dựng môn demo — khôi phục từ dump và dựng từ đầu (seed + đối chiếu + rà soát)", () => {
    const s = section("## 4. Dựng môn demo (S-22-E)");
    for (const t of ["restore.bat -Dump", "make restore DUMP=", "seed.bat", "Đối chiếu", "Rà soát", "dump.bat"]) expect(s).toContain(t);
  });

  test("S-22-X: có phương án dự phòng khi Gemini quá tải — mô hình dự phòng, ảnh câu đã hỏi trước, video", () => {
    const s = section("## 3. Phương án dự phòng (S-22-X)");
    for (const t of ["gemini-3.5-flash-lite", "live-r1-hoi-dap-pop.png", "video"]) expect(s).toContain(t);
  });

  test("S-22-3: kịch bản DEMO.md có đúng 9 bước như spec", () => {
    const rows = section("## 2. Chín bước").split("\n").filter((l) => /^\| [1-9] \|/.test(l));
    expect(rows).toHaveLength(9);
  });
});
