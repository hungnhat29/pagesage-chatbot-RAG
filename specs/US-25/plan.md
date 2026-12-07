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
    QaResult:
      indexNote: string|null         # + mới (S-25-3..7)
    AlignmentView:
      indexCoverage: integer|null    # + mới: độ phủ lúc chạy (null = chạy trước US-25, coi như 100)
      slides[].indexPending: boolean # + mới
    DiscrepancyView:
      indexCoverage: integer|null    # + mới
      items[].indexPartial: boolean  # + mới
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

## Frontend
- `lib/types.ts`:
  - `DocumentSummary.indexPercent`, `Job.skippedChunks`, `Coverage.skippedChunks` và `features[].note`.
  - `QaResult.indexNote`, `AlignmentView.indexCoverage` và `AlignmentSlide.indexPending`, `DiscrepancyView.indexCoverage` và `DiscrepancyItem.indexPartial`.
  - Thêm kiểu `EmbedSkip`.
- `lib/api.ts`: `getEmbedSkips`, `setEmbedSkip`.
- `components/DocStatusTag.tsx`: dùng chung cho thư viện và trang môn (`data-testid="doc-status-tag"`), theo S-25-18.
- `components/EmbedSkips.tsx`: `embed-skips` / `embed-skip-item`. Đặt dưới mục lục trên trang môn khi tài liệu dùng được.
- Trang môn: mục lục hiện khi `PARTIAL` dù job `RUNNING`. `IndexCoverage` hiện `note` của tính năng ở nhóm "Dùng được ngay:".
- Trang QA: điều kiện mở ô hỏi là `READY || PARTIAL`; `qa-index-note` hiện dưới câu trả lời.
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
| S-25-19 | unit Python + chạy thật | `eval/scripts/test_eval_qa.py`, `eval/results/qa/*_novec-*.json` |
| S-25-20 | đo tay | `docs/sprints/v1.1/US-25-SO-DO.md` |
| Đổi theo US-24 v4 | contract | `ResumableIngestContractTest.authStopsJob`, `DocumentUploadContractTest.uploadReturnsImmediatelyWithHash`, `CoverageContractTest.coveragePartial` |

Fixture mới: `FixturePdfFactory.frontBackBook(tag)`. Đây là outline 2 cấp, mỗi mục lá có 1 trang chữ ngắn chứa `tag` (mỗi mục lá cho đúng 1 đoạn).

## Rủi ro
- **Từ chối nhầm hoặc trả lời lạc đề khi 0 % vector:** nhánh từ khóa OR mọi từ gốc nên gần như câu nào cũng có kết quả, tức tầng 1 sẽ hầu như không từ chối khi `PARTIAL`. Lớp chặn còn lại là LLM tự từ chối kèm hậu kiểm trích dẫn của US-12. Mức chất lượng thật đo bằng S-25-19. Nếu `abstain` < 6/10 thì xem xét thêm ngưỡng `ts_rank` (spec mới, không sửa ngưỡng đã ghi).
- **Gemini chat vẫn tốn hạn mức** khi hỏi lúc `PARTIAL`. Hạn mức chat tách khỏi hạn mức embedding, nên không ảnh hưởng tiến độ tạo chỉ mục.
- **Rà soát chạy song song với job INGEST** dùng chung hạn mức embedding/phút. `QueryEmbedder` rơi về từ khóa khi bị 429, nên job rà soát không hỏng, nhưng có thể làm lô INGEST gặp 429 nhiều hơn (đã có backoff của US-24).
- **Tên constraint `chunk_embed_status_check`** do Postgres đặt ở V6: đã kiểm trên DB dev (2026-12-07). `V7MigrationTest` kiểm lại trên DB mới.
- **Bản sao eval trên DB demo:** script tạo thêm môn "eval-novec-*" vào DB demo. Script phải xóa môn đó sau khi chạy (cờ `--keep` để giữ lại khi cần soi), và không đụng môn 5.
