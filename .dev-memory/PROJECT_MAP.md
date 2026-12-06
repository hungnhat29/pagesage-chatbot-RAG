# PROJECT MAP
Cập nhật: 2026-12-01 (cuối Sprint 1) | Đọc file này thay vì quét lại repo.

## Sản phẩm
Web ôn thi cho SV IT: giáo trình tiếng Anh (CHÍNH) + slide (PHỤ, từ S2) → mục lục có trang in, hỏi đáp tiếng Việt có trích dẫn [mục, tr. trang]. 3 sprint × 2 ngày, SDD + TDD. Luật cứng ở `CLAUDE.md` (spec approved trước code, test trước, không gọi Gemini thật trong test, không sửa `eval/thresholds.yaml`, theo `design/DESIGN.md`).

## Stack (đã ghim)
- Backend: Java 21, Spring Boot **3.5.16** (không dùng 4.x), JdbcTemplate (không JPA), Flyway, PostgreSQL 16 + pgvector (`pgvector/pgvector:pg16`), PDFBox 3.0.8, LangChain4j **1.24.1** (`langchain4j` + `langchain4j-google-ai-gemini`, cấu hình tay, không dùng spring-boot-starter của LC4j), springdoc 2.8.17 (`/api-docs`). [backend/pom.xml]
- Frontend: Next.js 16.4.6 App Router (`output: standalone`), React 19.3, Tailwind 4.3 (`@tailwindcss/postcss`), Vitest 5 + Testing Library + jsdom, Playwright 1.65, ESLint 9 flat (`eslint-config-next`). Font Fontsource tự host. [frontend/package.json]
- Hạ tầng: `docker-compose.yml` (postgres, backend:8080, frontend:3000), `.env.example`, `scripts/seed.sh`, `.github/workflows/ci.yml`.

## Lệnh
- Backend test: `cd backend && mvn -B test` (hoặc `./mvnw`) — cần Docker chạy. 49 test, ~1–2 phút.
- Frontend (Windows: PowerShell `Set-Location 'D:\duanlinhtinh\mockprj\frontend'` — ổ CHỮ HOA): `npx vitest run`, `npx eslint .`, `npx tsc --noEmit`, `npm run build`, `npx playwright test --project=mock` (tự build + `next start -p 3100`).
- Deploy dev: `cp .env.example .env && docker compose up -d --build`; seed: `make seed SEED_PDF=...`; live e2e: `BASE_URL=http://localhost:3000 npx playwright test --project=live`.
- Javap không có trong PATH: `"/c/Program Files/Java/jdk-21/bin/javap"`; Maven repo cục bộ `D:\DevCache\m2\repository`.

## Backend `backend/src/main/java/vn/ontap/`
- `OntapApplication` (@EnableAsync, @ConfigurationPropertiesScan)
- `common/` ApiException(status, code, message) · `Messages` (MỌI thông điệp tiếng Việt, trích từ spec) · GlobalExceptionHandler → `{code, message}`
- `health/HealthController` GET /health → {status, db} (503 khi DB chết)
- `ai/` AiProperties (`app.ai.*`) · AiConfig (bean Gemini khi `app.ai.provider=gemini`; thiếu khóa → Unconfigured*Model ném AiNotConfiguredException; TokenLoggingListener) · AiErrors (RateLimit→429 QUOTA_EXCEEDED, NotConfigured→503, khác→502)
- `course/` CourseController (/api/courses CRUD tối thiểu) · CourseRepository
- `document/` DocumentController (upload multipart `file, role=MAIN, replace`; GET /api/documents/{id}/toc dựng cây từ parent_id) · DocumentService (magic `%PDF-`, `app.upload.max-bytes`, 1 MAIN/môn, replace xóa cascade, lưu `doc-<id>.pdf` ở `app.storage.dir`) · DocumentRepository (findMainSummary kèm jobId mới nhất)
- `job/` JobRepository (progress GREATEST → không lùi; failInterrupted) · JobService (submit vào `ingestExecutor` 1 luồng; retry chỉ khi FAILED; ApplicationReady → job dở thành FAILED "Máy chủ khởi động lại…") · JobController · ExecutorConfig
- `ingest/` PdfOutlineParser (bookmark ≤3 cấp, số mục regex `^(Chapter )?\d+(\.\d+)*`, không bookmark → "Trang a–b" mỗi 10 trang + cảnh báo) · PrintedPageResolver (page label số → offset suy từ số đầu/cuối trang ≥20% trang → trang PDF) · Chunker (ranh giới = vị trí tiêu đề trên trang; ≤400 từ, chia đều) · CamelCaseSplitter · IndexRepository (section, chunk + `?::vector` + `to_tsvector('english', text+camel)`) · IngestPipeline (0–30 đọc, 35 chia, 40–100 embedding theo lô)
- `qa/` QaController (POST /api/courses/{id}/qa, GET /api/chunks/{id}) · QaService (validate → MAIN READY → 0 đoạn thì từ chối không gọi LLM → top-5 cosine → QaAssistant → lọc chunkIds ⊂ retrieved → thay `[#id]` bằng `[mục, tr. trang]`) · QaAssistant (AiService, prompt `resources/prompts/qa-system.md` + `qa-answer.md`, có dòng phiên bản) · ChunkRepository (topKByVector, set `hnsw.iterative_scan`)
- DB: `resources/db/migration/V1__init.sql` — course, document (unique MAIN/course), job, section, chunk (`vector(768)` HNSW cosine, `tsv` GIN). Thêm cột/bảng → `V2__...sql`.

## Backend test `backend/src/test/java/vn/ontap/`
- `support/` IntegrationTest (base: @SpringBootTest + MockMvc + Testcontainers, helper createCourse/upload/awaitJobEnd/courseWithDocument) · TestSupportConfig (container + Fake beans) · FakeChatModel (respondWith/failWith/lastRequest/calls) · FakeEmbeddingModel (bag-of-words băm 768 chiều, câu giống hệt → cosine 1) · FixturePdfFactory (PDF tổng hợp kiểu Goodrich 288 trang, offset 18, 6.1→226; noBookmarks; blankPages; broken)
- Fixture xuất sẵn: `src/test/resources/fixtures/sample-goodrich-like.pdf`, `sample-no-bookmark.pdf`, `broken.pdf` (dùng cho seed + e2e live).
- `application-test.yml`: `app.ai.provider=fake`, batch-delay 0.

## Frontend `frontend/`
- `app/layout.tsx` (nav, font) · `app/page.tsx` Thư viện · `app/courses/[id]/page.tsx` Giáo trình (upload, job poll 1,5 s, chạy lại, thay thế, mục lục + chi tiết) · `app/courses/[id]/qa/page.tsx` Hỏi đáp (chip → ngăn đoạn gốc). Tất cả client component, fetch phía client (để Playwright mock bằng page.route).
- `lib/api.ts` (ApiError, loadErrorMessage: 5xx → câu chung), `lib/types.ts` (hợp đồng API)
- `components/` ProgressBar, TocTree, CitationChip, CitationDrawer, UploadTray, ReplaceDialog, CourseTabs, PaperLoader (+ *.test.tsx)
- `app/styles/tokens.css` (copy từ `design/tokens.css` — CLI design.md không chạy được trên máy này), `paper.css` (motion/elevation/class thành phần viết tay theo DESIGN.md), `globals.css` (`@import tokens.css theme(static)`).
- `e2e/US-01.spec.ts`, `e2e/US-11.spec.ts` (mock + `@live`), `e2e/support/mock-api.ts` (bảng "METHOD path" → handler; request lạ → 599), `e2e/fixtures/api/*.json`.
- `next.config.ts`: rewrites `/api/*`, `/health` → `BACKEND_URL` (chốt lúc BUILD), `experimental.proxyClientMaxBodySize: 101mb`.

## Quy ước
- Tên test chứa Scenario ID (`@DisplayName("S-01-3: …")`, `test("S-11-4: …")`). data-testid theo plan.md.
- Thông điệp lỗi/trạng thái lấy nguyên văn từ spec; backend tập trung ở `Messages`.
- Trích dẫn: mô hình chỉ trả ID đoạn; số trang/mục luôn lấy từ DB.
- UI: chỉ class token (`bg-paper-*`, `text-ink-*`, `p-md`, `w-70`…) + class trong paper.css; không hex, không `[...]`, chuyển động `steps()`.

## Spec & tài liệu
- Spec S1 đã approved (ủy quyền): `specs/US-00` v2, `US-01` v3, `US-11` v2. Spec S2/S3 còn draft: US-02, 06, 12, 17 (S2); US-08, 18, 19, 22, 14 (S3).
- Kế hoạch: `docs/sprints/sprint-<n>/IMPL_PLAN.md`; nghiệm thu S1: `docs/sprints/sprint-1/ACCEPTANCE.md`.
- Backlog Excel: `docs/backlog/Backlog-3-sprint.xlsx` (đọc bằng python openpyxl, `PYTHONIOENCODING=utf-8`).

## Điểm nhạy cảm
- `.env` (khóa Gemini) — không commit. `.gitignore` chặn `*.pdf` trừ `backend/src/test/resources/fixtures/**`.
- Thư mục chưa phải git repo → hook `check-spec-sync` tự bỏ qua (cần `git init` để hook có tác dụng). Quy trình Git + agent phụ: `docs/process/SDD-TDD.md` §8–9, `docs/process/AGENT_HANDOFF.md`.
- `_to_delete/_bundle.zip` — rác của bộ khung, chưa xóa (chờ người dùng).

## Bổ sung S2 (2026-12-06)
- Backend mới: `slides/` (SlideExtractor POI+PDFBox, SlideIngestPipeline, SlidesController), `course/ReadingList*`, `ingest/Embedder` (hạn mức dùng chung), `align/` (HybridRanker, ScopeLabel, SearchRepository, AlignmentPipeline/Repository/Controller), `qa/QueryRewriter`, `qa/Rrf`. Migration V2 (slide_unit, chunk.slide_id, reading_list), V3 (alignment, alignment_slide). Job type: INGEST, INGEST_SLIDES, ALIGN, ALIGN_KEYWORD.
- Bean AI: chatModel (@Primary), fallbackChatModel, rewriteChatModel; test có 3 FakeChatModel (fakeChat, fakeFallback, fakeRewrite).
- Frontend mới: `/courses/[id]/slides`, `/courses/[id]/alignment`; components ReadingListForm, CourseHeader, Loader; `app/styles/ui.css` (@layer components) thay paper.css.
- Eval: `eval/scripts/eval_align.py` (+ test), `eval/scripts/qa_live.py`; gold `eval/gold/align.csv` (60, dev/test), `qa.csv` (50); kết quả `eval/results/align/`, `eval/results/qa-s2/`.
- Cấu hình hiệu chỉnh: `app.align.reading-list-boost=0.002`, `not-in-book-similarity=0.68`; `app.qa.min-similarity=0.60` (test 0.05).

## Bổ sung S3 (2026-12-06)
- Backend mới: `discrepancy/` (CachedChat + bảng llm_cache, QuoteCheck, prompt v2, chờ-thử-lại 429; job DISCREPANCY; bảng claim), `studypath/` (StudyPathService thuần, Repository, Controller GET/PATCH `/api/courses/{id}/study-path`). Migration V4 (claim, llm_cache), V5 (study_progress).
- Frontend mới: landing `/` (kể chuyện 6 bước, CSS phẳng), thư viện `/courses`, `/courses/[id]/discrepancy`, `/courses/[id]/study-path` (tab "Lộ trình ôn"), `/results` (đọc tĩnh `public/eval/results.json`, dưới 640 px xếp dọc). `lib/ranges.ts`. `e2e/support/layout.ts`.
- Docker: `frontend/Dockerfile` phải chép `public/` (standalone không kèm) — L-009.
- Eval: `eval_discrepancy.py` (gold dev 30; test 70 ở `eval/gold/locked/` — Claude KHÔNG đọc), `eval_qa.py` (partial.json chạy tiếp; bảng `_grading.csv` + `_blind.csv`), `build_results.py` → `frontend/public/eval/results.json`. Kết quả `eval/results/{discrepancy,qa}/`.
- Script Windows: `dump.bat`, `restore.bat` (`scripts/windows/db-backup.ps1`), `eval-*.bat`; Makefile `restore`. Demo: `docs/DEMO.md` (9 bước, dự phòng, dựng môn demo). Backups: `backups/S3.sql.gz` (chỉ môn 5).
