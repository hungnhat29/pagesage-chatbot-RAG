# Plan — US-25

## Hợp đồng API
```yaml
components:
  schemas:
    DocumentSummary:                 # trong Course.mainDocument / secondaryDocuments
      indexPercent: integer|null     # + mới: floor(100·DONE/đủ điều kiện); null khi PROCESSING hoặc chưa có đoạn
    Job:
      skippedChunks: integer         # + mới; totalChunks/embeddedChunks/failedChunks KHÔNG tính SKIPPED
    Coverage:                        # GET /api/documents/{id}/coverage (US-24)
      skippedChunks: integer         # + mới
      features: [{ key, label, available, reason, note: string|null }]   # + note
    QaRequest:                       # POST /api/courses/{id}/qa
      question: string
      history: [{ question: string, answer: string }]?   # + mới (R-25-10); server dùng 3 lượt cuối, answer cắt 1.500 ký tự
      sectionId: integer?            # + mới (R-25-11)
    QaResult:
      indexNote: string|null         # + mới (S-25-3..7, 24)
    AlignmentView:
      indexCoverage: integer|null    # + mới: độ phủ lúc chạy (null = chạy trước US-25, coi như 100)
      slides[].indexPending: boolean # + mới
    DiscrepancyView:
      indexCoverage: integer|null    # + mới
      items[].indexPartial: boolean  # + mới
    Job.type: + REEMBED              # R-25-9
    DocumentSummary.fallbackChunks: integer   # + mới (R-25-9)
    EmbedSkip: { sectionId: integer, title: string, printedPage: integer, chunks: integer, skipped: boolean }
paths:
  /api/documents/{id}/embed-skips:
    get:  { responses: { "200": [EmbedSkip], "404": Error(DOCUMENT_NOT_FOUND) } }
  /api/documents/{id}/embed-skips/{sectionId}:
    patch:
      requestBody: { skipped: boolean }
      responses:
        "202": EmbedSkip            # skipped:false → đoạn PENDING + submit job INGEST (như /resume, không cần job PAUSED)
        "404": Error(DOCUMENT_NOT_FOUND | SECTION_NOT_FOUND)
        "409": Error(NOT_SKIPPABLE "Mục này không thuộc phần đầu/cuối sách.")
  /api/courses/{id}/qa:                 # 409 NO_DOCUMENT khi CHÍNH không PARTIAL/READY
  /api/documents/{id}/alignments:       # POST: 409 NO_DOCUMENT khi CHÍNH không PARTIAL/READY
  /api/documents/{id}/discrepancies:    # như trên
```
Thông điệp mới trong `Messages`:
- `INDEX_NOTE = "Đang hoàn tất chỉ mục (%d%%) — kết quả có thể chưa đầy đủ"`
- `FEATURE_PARTIAL_NOTE = "Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong (%d%%)."`
- `NOT_SKIPPABLE = "Mục này không thuộc phần đầu/cuối sách."`, `SECTION_NOT_FOUND = "Không tìm thấy mục."`
- `FALLBACK_NOTE = "Một phần chỉ mục đang dùng model dự phòng — kết quả có thể chưa đầy đủ"`
- `STAGE_DONE_FALLBACK = "Xong — %d đoạn dùng model dự phòng, sẽ làm lại bằng model chính lúc %s (giờ Việt Nam)"`
- `INVALID_HISTORY = "Lịch sử hỏi đáp không hợp lệ."`, `SECTION_NOT_IN_COURSE = "Mục này không thuộc giáo trình của môn."`

## Dữ liệu — `V7__usable_partial.sql`
```sql
ALTER TABLE chunk DROP CONSTRAINT chunk_embed_status_check;          -- tên do Postgres đặt ở V6 (đã kiểm trên DB dev 2026-12-07)
ALTER TABLE chunk ADD CONSTRAINT chunk_embed_status_check
    CHECK (embed_status IN ('PENDING','DONE','FAILED','SKIPPED'));
ALTER TABLE chunk ADD COLUMN embed_priority SMALLINT NOT NULL DEFAULT 0;   -- 1 = thuộc danh sách đọc
DROP INDEX ix_chunk_embed_queue;
CREATE INDEX ix_chunk_embed_queue ON chunk (document_id, embed_priority DESC, ord) WHERE embed_status = 'PENDING';
ALTER TABLE alignment_slide ADD COLUMN index_pending BOOLEAN NOT NULL DEFAULT false,
                            ADD COLUMN index_coverage SMALLINT;
ALTER TABLE chunk ADD COLUMN embed_model VARCHAR(64);                -- NULL = chưa có vector
UPDATE chunk SET embed_model = '${embedding_model}' WHERE embedding IS NOT NULL;
CREATE INDEX ix_chunk_fallback ON chunk (document_id) WHERE embed_model IS NOT NULL AND embed_model <> '${embedding_model}';
-- job.type là VARCHAR(32) không có CHECK (V1): thêm loại 'REEMBED' không cần đổi schema
ALTER TABLE claim ADD COLUMN index_partial BOOLEAN NOT NULL DEFAULT false,
                  ADD COLUMN index_coverage SMALLINT;
```
- Dữ liệu cũ: không đánh `SKIPPED` lại các đoạn đã `DONE` của sách demo. Phần đầu/cuối đã có vector thì giữ nguyên: việc "bỏ" chỉ để tiết kiệm lời gọi, không xóa vector có sẵn. Việc nhận diện chỉ chạy khi đọc PDF mới.

## Backend
| Lớp | Việc |
|---|---|
| `ingest/FrontBackMatter` | `isSkippable(number, title)` (unit S-25-15); `skippedSectionIds(sections)` gồm cả mục con. |
| `ingest/IndexRepository.insertChunks` | Ghi `embed_status = 'SKIPPED'` cho đoạn thuộc mục bị bỏ, `embed_priority` theo danh sách đọc. |
| `ingest/EmbeddingPriority` | `recompute(documentId, ReadingList)`: `UPDATE chunk SET embed_priority = CASE WHEN section_id = ANY(?) THEN 1 ELSE 0 END WHERE document_id = ? AND embed_status = 'PENDING'`, với tập mục lấy theo `ReadingList.contains(section.number)`. Gọi sau `insertChunks`, sau `IndexReuse.copy`, và khi `ReadingListController` lưu (cho tài liệu CHÍNH của môn). |
| `ingest/EmbeddingQueue.claim` | `ORDER BY embed_priority DESC, ord`; `counts` thêm `skipped`, và `total` không tính `SKIPPED`. |
| `ingest/IngestPipeline` | Sau transaction lưu đoạn: tài liệu → `PARTIAL`. Lỗi `Stop` hoặc lỗi lạ khi đã có đoạn → `PARTIAL` + job `FAILED`. Chưa có đoạn → `FAILED` như cũ. Không có đoạn đủ điều kiện → `READY`. |
| `ingest/IndexReuse` | Chép `SKIPPED` giữ `SKIPPED`, rồi `EmbeddingPriority.recompute` theo môn đích. |
| `document/CoverageService`, `FeatureRules` | Tính độ phủ theo định nghĩa chung; `note` cho `PARTIAL`; `skippedChunks`. |
| `document/DocumentRepository` | `findMainSummary`/`findSecondarySummaries` trả thêm `indexPercent` (subquery `count filter`). Có thêm `isUsable(status)`. |
| `document/EmbedSkipController` + `EmbedSkipService` | GET/PATCH (S-25-16). Bật lại → `PENDING` + `JobService.reindex(documentId)` (submit lại job INGEST mới nhất: `resetForResume` + `submit(…, false)`; khi job đang `RUNNING` thì không submit, vì worker sẽ nhận ở lô sau). |
| `qa/QaService` | Gate `isUsable`. `IndexCoverage cov = coverage.percent(mainId)`. `q = cov == 0 or gate.blockedUntil(now) present ? null : embedSafely(query, cov)`. Nhánh vector chỉ chạy khi `q != null`. Tầng 1: `maxSim ≥ min` hoặc (`cov < 100` và `mainKw` không rỗng). `indexNote` khi `cov < 100`. |
| `qa/QueryEmbedder` (mới, dùng chung QA + rà soát) | `Optional<float[]> embed(text, coverage)`: cổng đóng → empty; lỗi 429/5xx/timeout khi `coverage < 100` → empty + log; khi `coverage = 100` thì ném lại lỗi như cũ. |
| `align/AlignmentPipeline` | Gate `isUsable`. `cov < 100`: `maxSim < 0,68` và từ khóa không rỗng → xếp hạng hybrid, `notInBook=false`; từ khóa rỗng → `indexPending=true`, `notInBook=false`. Lưu `index_coverage`. |
| `discrepancy/DiscrepancyPipeline` | Gate `isUsable`. Embed khẳng định qua `QueryEmbedder`. Verdict `NOT_FOUND` khi `cov < 100` → `index_partial=true`. Lưu `index_coverage`. |
| `align/AlignmentController`, `discrepancy/DiscrepancyController` | Gate `isUsable`; view thêm các trường mới. |
| `job/ExecutorConfig`, `JobService.submit` | Bean `featureExecutor` (1 luồng) cho `ALIGN`, `ALIGN_KEYWORD`, `DISCREPANCY`. `INGEST` và `INGEST_SLIDES` vẫn chạy trên `ingestExecutor`. |
| `course/ReadingListController` | Sau khi lưu thì `EmbeddingPriority.recompute` cho CHÍNH của môn. |

### Model dự phòng (R-25-9)
| Lớp | Việc |
|---|---|
| `ai/AiConfig` | Bean `fallbackEmbeddingModel` (`GoogleAiEmbeddingModel`, `modelName=${app.ai.embedding-fallback-model}`, `outputDimensionality=768`, `maxRetries(0)`). Rỗng thì không tạo bean. Id model kiểm một lần bằng ListModels với khóa dev khi bắt đầu làm (`gemini-embedding-2` hoặc `gemini-embedding-2-preview`), rồi ghi vào `.env.example`. |
| `ingest/EmbeddingModels` | Danh sách `[chính, dự phòng?]` với tên model. `QuotaGate` đổi thành cổng theo tên model. |
| `ingest/Embedder` | `embedAll(texts, tokens, listener, model)`. Bộ giới hạn TPM/RPM tách riêng cho từng model. |
| `ingest/EmbeddingWorker` | Khi gặp `EmbeddingPausedException(DAILY_QUOTA)` từ model chính: nếu có model dự phòng và cổng của nó mở thì embed lại lô đó bằng model dự phòng; nếu không thì `Paused`. Chế độ `upgrade` (job `REEMBED`) nhận đoạn `DONE` có `embed_model ≠ chính` (claim bằng SKIP LOCKED như cũ) và chỉ dùng model chính. Cache tra theo đúng model đang dùng. `markDone` ghi thêm `embed_model`. |
| `job/ResumeScheduler.tick` | Ngoài việc chạy tiếp job `PAUSED`: khi cổng model chính mở thì tạo job `REEMBED` cho mỗi tài liệu có đoạn dự phòng mà không có job `PENDING`/`RUNNING`/`PAUSED` nào. |
| `ingest/ReembedPipeline` | Chạy job `REEMBED` trên `ingestExecutor`. Xong thì giáo trình chuyển `READY` (nếu đủ điều kiện), slide giữ `READY`. |
| `align/SearchRepository` | `vectorTopK(docIds, model, q, k)` lọc theo `embed_model = ?`. `vectorTopKForSlide` chỉ so với đoạn sách cùng `embed_model` với vector của slide. |
| `qa/QueryEmbedder` | `Map<model, float[]> embedAll(text, models có đoạn trong phạm vi)`. Mỗi model 1 lời gọi; cổng của model nào đóng thì bỏ model đó. |

### Hỏi đáp nối tiếp + theo mục (R-25-10, R-25-11)
| Lớp | Việc |
|---|---|
| `qa/QaController` | `record Ask(String question, List<Turn> history, Long sectionId)`. Nếu `history` không phải mảng thì Jackson lỗi → 400 `INVALID_HISTORY` (handler riêng cho request này). |
| `qa/FollowUpRewriter` (AiService) | Prompt `prompts/qa-rewrite-followup.md` (có dòng phiên bản): biến câu hỏi tiếp + `history` (+ mục) thành truy vấn tiếng Anh độc lập. |
| `qa/QaAssistant` | Thêm `answerChat(question, history, scope, context)` dùng `prompts/qa-answer-chat.md` (cùng `qa-system.md`). Câu hỏi đơn lẻ vẫn gọi `answer(question, context)`. |
| `qa/QaService` | Cắt `history` (3 lượt cuối, 1.500 ký tự). `sectionId` → kiểm thuộc CHÍNH của môn, lấy tập id mục con (CTE đệ quy), tìm kiếm lọc `section_id = ANY(?)`, không dùng slide, bù đoạn theo `ord`, bỏ tầng 1. Hậu kiểm trích dẫn giữ nguyên. |
| `align/SearchRepository` | `vectorTopK`/`keywordTopK` có thêm tham số `sectionIds` (null = không lọc). |

## Frontend
- `lib/types.ts`:
  - `DocumentSummary.indexPercent`, `Job.skippedChunks`, `Coverage.skippedChunks` và `features[].note`.
  - `QaResult.indexNote`, `AlignmentView.indexCoverage` và `AlignmentSlide.indexPending`, `DiscrepancyView.indexCoverage` và `DiscrepancyItem.indexPartial`.
  - Thêm kiểu `EmbedSkip`.
- `lib/api.ts`: `getEmbedSkips`, `setEmbedSkip`.
- `components/DocStatusTag.tsx`: dùng chung cho thư viện và trang môn (`data-testid="doc-status-tag"`), theo S-25-18.
- `components/EmbedSkips.tsx`: `embed-skips` / `embed-skip-item`. Đặt dưới mục lục trên trang môn khi tài liệu dùng được.
- Trang môn: mục lục hiện khi `PARTIAL` dù job `RUNNING`. `IndexCoverage` hiện `note` của tính năng ở nhóm "Dùng được ngay:".
- Trang QA chuyển thành cuộc trò chuyện:
  - Danh sách `qa-turn`, mỗi lượt có `chat-bubble-user`, `qa-answer`, chip trích dẫn, `qa-index-note`, `qa-error`.
  - Lưu ở `localStorage` khóa `qa-chat-<courseId>` dạng `{sectionId, turns: [{question, result|error}]}`, tối đa 20 lượt.
  - Nút `qa-new-chat`.
  - `qa-section-chip` đọc `?section=` (tìm trong `getToc(main.id)`), có nút "Bỏ chọn mục" (`router.replace` bỏ query).
  - Ô hỏi mở khi `READY || PARTIAL`.
- Trang môn: link "Hỏi về mục này" thành `/courses/{id}/qa?section={selected.id}`.
- Trang đối chiếu, rà soát, lộ trình: điều kiện mở theo `isUsable(main)`; `index-partial-banner`; nhãn "chờ chỉ mục" và "Chưa thấy — chờ chỉ mục".
- Token: chỉ dùng `pill-tag`, `tag-warning|info|success|neutral|conflict`, `notice-info`, `card`, `btn-secondary btn-sm`, `t-body-sm`, `text-muted`. Chạy `/design-guard`.

## Eval
- `eval/scripts/vector_mode.py`:
  - `select_kept(chunks, pct)`: sắp theo (`embed_priority DESC`, `ord`), giữ `ceil(pct·N/100)` đoạn đầu.
  - `prepare(base, course, mode)`: tải lại PDF của môn 5 vào môn "eval-novec-<mode>" (đường dẫn PDF đọc từ `storage_path` trong container, hoặc lấy qua `--pdf`), rồi chạy SQL qua `docker compose exec -T postgres psql`.
- `eval/scripts/eval_qa.py --vector-mode none|30`: gọi `prepare`, chạy 50 câu, `auto_metrics`, so với ngưỡng `qa_no_vector` / `qa_partial_30`. Nếu thiếu khóa ngưỡng thì dừng trước khi gọi API.
- Thứ tự commit: `eval(US-25): ngưỡng qa_no_vector, qa_partial_30` (chỉ sửa `thresholds.yaml`) đứng trước mọi commit `eval(US-25): kết quả …`.

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-25-1, 2, 15, 16, E, B | contract | `backend/src/test/java/vn/ontap/ingest/UsablePartialContractTest.java`, `document/EmbedSkipContractTest.java` |
| S-25-3..7 | contract (fake embedding/chat, `QuotaGate`) | `qa/QaPartialIndexContractTest.java` |
| S-25-8, 9 | contract | `align/AlignmentPartialContractTest.java` |
| S-25-10 | contract | `discrepancy/DiscrepancyPartialContractTest.java` |
| S-25-12..14 | contract | `ingest/EmbedPriorityContractTest.java` |
| S-25-15 (luật tiêu đề) | unit | `ingest/FrontBackMatterTest.java` |
| S-25-11, 17, 18 | e2e mock | `frontend/e2e/US-25.spec.ts` |
| `DocStatusTag`, `EmbedSkips` | unit (Vitest) | `components/DocStatusTag.test.tsx`, `components/EmbedSkips.test.tsx` |
| S-25-21..24 | contract (2 `FakeEmbeddingModel`, `@TestPropertySource` bật model dự phòng) | `ingest/FallbackEmbeddingContractTest.java`, `job/ReembedContractTest.java`, `qa/QaFallbackSearchContractTest.java` |
| S-25-25, 27 | contract (`FakeChatModel` ghi prompt) | `qa/QaChatContractTest.java` |
| S-25-26, 28 | e2e mock | `frontend/e2e/US-25.spec.ts` |
| S-25-19 | unit Python + chạy thật | `eval/scripts/test_eval_qa.py`, `eval/results/qa/*_novec-*.json` |
| S-25-20 | đo tay | `docs/sprints/v1.1/US-25-SO-DO.md` |
| Đổi theo US-24 v4 | contract | `ResumableIngestContractTest.authStopsJob`, `DocumentUploadContractTest.uploadReturnsImmediatelyWithHash`, `CoverageContractTest.coveragePartial` |

Fixture mới: `FixturePdfFactory.frontBackBook(tag)`. Đây là outline 2 cấp, mỗi mục lá có 1 trang chữ ngắn chứa `tag` (mỗi mục lá cho đúng 1 đoạn).

## Rủi ro
- **Id và hạn mức của `gemini-embedding-2` chưa kiểm trên khóa dev:** các nguồn ghi khác nhau (`gemini-embedding-2` hay `-preview`, RPM/TPM). Kiểm bằng ListModels và ghi lại khi bắt đầu làm. Nếu model đó không cho `outputDimensionality=768` thì dừng lại hỏi người dùng (không đổi số chiều cột).
- **Hai không gian vector:** sai một chỗ lọc `embed_model` là cosine vô nghĩa. Mọi truy vấn vector đi qua `SearchRepository` có tham số model bắt buộc. Có test S-25-24 cho từng nhánh: QA, đối chiếu, rà soát.
- **Tốn lời gọi:** hỏi đáp lúc có đoạn dự phòng tốn 2 lời gọi embedding mỗi câu hỏi. `REEMBED` tốn lại hạn mức của model chính cho các đoạn dự phòng, nhưng làm ở mức ưu tiên thấp và lấy từ cache trước.
- **Lịch sử hội thoại làm lệch truy vấn:** câu hỏi mới đổi chủ đề có thể bị viết lại theo chủ đề cũ. Prompt viết lại dặn "nếu câu hỏi tự đủ nghĩa thì bỏ qua lịch sử"; kiểm tay 5 cặp câu.
- **Từ chối nhầm hoặc trả lời lạc đề khi 0 % vector:** nhánh từ khóa OR mọi từ gốc nên gần như câu nào cũng có kết quả, tức tầng 1 sẽ hầu như không từ chối khi `PARTIAL`. Lớp chặn còn lại là LLM tự từ chối kèm hậu kiểm trích dẫn của US-12. Mức chất lượng thật đo bằng S-25-19. Nếu `abstain` < 6/10 thì xem xét thêm ngưỡng `ts_rank` (spec mới, không sửa ngưỡng đã ghi).
- **Gemini chat vẫn tốn hạn mức** khi hỏi lúc `PARTIAL`. Hạn mức chat tách khỏi hạn mức embedding, nên không ảnh hưởng tiến độ tạo chỉ mục.
- **Rà soát chạy song song với job INGEST** dùng chung hạn mức embedding/phút. `QueryEmbedder` rơi về từ khóa khi bị 429, nên job rà soát không hỏng, nhưng có thể làm lô INGEST gặp 429 nhiều hơn (đã có backoff của US-24).
- **Tên constraint `chunk_embed_status_check`** do Postgres đặt ở V6: đã kiểm trên DB dev (2026-12-07). `V7MigrationTest` kiểm lại trên DB mới.
- **Bản sao eval trên DB demo:** script tạo thêm môn "eval-novec-*" vào DB demo. Script phải xóa môn đó sau khi chạy (cờ `--keep` để giữ lại khi cần soi), và không đụng môn 5.
