# Plan — US-24

## Quyết định: hàng đợi bằng bảng `job` + lease theo đoạn, KHÔNG dùng db-scheduler
| Tiêu chí | db-scheduler (starter Spring Boot 3) | Bảng `job` hiện có + `chunk.embed_lease_until` (chọn) |
|---|---|---|
| Phụ thuộc mới | Có (thư viện + bảng `scheduled_tasks`), phải kiểm tương thích với Spring Boot 3.5.16 | Không |
| Giao diện đang poll | `GET /api/jobs/{id}` vẫn phải đọc bảng `job`, tức phải đồng bộ hai nơi | Giữ nguyên một nguồn |
| Hồi sinh việc chết | Có sẵn (heartbeat) | Lease 10 phút trên từng đoạn, cộng `ApplicationReadyEvent` đưa job `INGEST` `PENDING`/`RUNNING` lại hàng đợi |
| Lịch chạy tiếp | Có sẵn | `@Scheduled(fixedDelay = 60 s)` `ResumeScheduler.tick()`: `PAUSED` và `resume_at <= now` thì chuyển `PENDING` rồi submit |
| Không trùng đoạn | Không liên quan (khóa ở cấp task) | `UPDATE … WHERE id IN (SELECT … FOR UPDATE SKIP LOCKED)` |

Lý do chọn: chỉ có một backend và một luồng `ingestExecutor` (vì free tier chỉ cho một luồng gọi embedding). Độ bền cần đặt ở **cấp đoạn**, không ở cấp task. Lease theo đoạn cộng với khôi phục lúc khởi động đã đủ, và không thêm thư viện hay bảng thứ hai cho trạng thái job.

## Hợp đồng API
```yaml
components:
  schemas:
    Job:            # mở rộng, các trường cũ giữ nguyên
      id: integer
      documentId: integer
      status: PENDING|RUNNING|PAUSED|DONE|FAILED          # + PAUSED
      progress: integer(0..100)
      stage: string
      error: string|null
      embeddedChunks: integer      # số đoạn DONE
      totalChunks: integer         # 0 khi chưa chia đoạn
      failedChunks: integer
      waitReason: RATE_LIMIT|OVERLOADED|DAILY_QUOTA|null
      resumeAt: string(date-time, UTC)|null
      apiCalls: integer            # số lời gọi embedAll tới Gemini của job này
    DocumentSummary:
      status: PROCESSING|READY|PARTIAL|FAILED               # + PARTIAL
paths:
  /api/jobs/{id}/resume:
    post:
      responses:
        "202": Job
        "409": Error(JOB_NOT_RESUMABLE "Không có phần nào cần chạy tiếp.")
        "404": Error(JOB_NOT_FOUND)
  /api/documents/{id}/coverage:          # R-24-10, S-24-30
    get:
      responses:
        "200": { documentId: integer, status: DocumentStatus, embeddedChunks: integer, totalChunks: integer,
                 failedChunks: integer, indexedThroughPrintedPage: integer|null, lastPrintedPage: integer|null,
                 chaptersComplete: integer, chaptersTotal: integer,
                 features: [{ key: TOC|QA|ALIGN|DISCREPANCY|STUDY_PATH, label: string, available: boolean, reason: string|null }] }
        "404": Error(DOCUMENT_NOT_FOUND)
  /api/documents/{id}/toc:               # TocSection thêm indexState: DONE|PARTIAL|PENDING|NONE (S-24-31)
  /api/jobs/{id}/retry:      # không đổi hợp đồng; FAILED + đã có đoạn → chỉ embed phần thiếu (S-24-3)
  /api/courses/{id}/documents:   # không đổi hợp đồng; 202 ngay (S-24-26)
```
Thông điệp mới trong `Messages`:
- `JOB_NOT_RESUMABLE = "Không có phần nào cần chạy tiếp."`
- `EMBEDDING_AUTH = "Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại."`
- Stage: `"Đã tạo chỉ mục %d/%d đoạn"`, `"Chờ hạn mức Gemini (429) — thử lại sau %d giây"`, `"Gemini đang quá tải (503) — thử lại sau %d giây"`, `"Hết hạn mức ngày của Gemini — tự chạy tiếp lúc %s (giờ Việt Nam)"`, `"Gemini quá tải kéo dài — tự chạy tiếp lúc %s (giờ Việt Nam)"`, `"Dùng lại chỉ mục có sẵn"`, `"Xong — %d đoạn chưa tạo được chỉ mục"`.
- Slide hết hạn mức ngày: `"Hết hạn mức ngày của Gemini. Bạn bấm Chạy lại sau %s (giờ Việt Nam)."`

## Dữ liệu — `V6__resumable_ingest_cache.sql`
```sql
-- chunk: trạng thái từng đoạn (đoạn cũ có vector → DONE)
ALTER TABLE chunk ADD COLUMN embed_status VARCHAR(16) NOT NULL DEFAULT 'DONE'
    CHECK (embed_status IN ('PENDING','DONE','FAILED'));
UPDATE chunk SET embed_status = 'PENDING' WHERE embedding IS NULL;
ALTER TABLE chunk ALTER COLUMN embed_status SET DEFAULT 'PENDING';
ALTER TABLE chunk ADD COLUMN embed_attempts INT NOT NULL DEFAULT 0,
                  ADD COLUMN embed_error TEXT,
                  ADD COLUMN embed_lease_until TIMESTAMPTZ;
UPDATE chunk SET embed_attempts = 1 WHERE embed_status = 'DONE';
CREATE INDEX ix_chunk_embed_queue ON chunk (document_id, ord) WHERE embed_status <> 'DONE';
-- chuẩn hóa L2 vector cũ (pgvector 0.8.7 có l2_normalize; cosine không đổi)
UPDATE chunk SET embedding = l2_normalize(embedding) WHERE embedding IS NOT NULL;

-- document: PARTIAL, mã băm file, chữ ký chỉ mục
ALTER TABLE document DROP CONSTRAINT document_status_check;
ALTER TABLE document ADD CONSTRAINT document_status_check
    CHECK (status IN ('PROCESSING','READY','PARTIAL','FAILED'));
ALTER TABLE document ADD COLUMN content_sha256 CHAR(64), ADD COLUMN index_signature TEXT;
CREATE INDEX ix_document_sha ON document (content_sha256) WHERE content_sha256 IS NOT NULL;
UPDATE document SET index_signature = '${index_signature}' WHERE status = 'READY';

-- job: PAUSED + lý do chờ + giờ chạy tiếp + số lời gọi
ALTER TABLE job DROP CONSTRAINT job_status_check;
ALTER TABLE job ADD CONSTRAINT job_status_check
    CHECK (status IN ('PENDING','RUNNING','PAUSED','DONE','FAILED'));
ALTER TABLE job ADD COLUMN wait_reason VARCHAR(16), ADD COLUMN resume_at TIMESTAMPTZ,
                ADD COLUMN api_calls INT NOT NULL DEFAULT 0, ADD COLUMN heartbeat_at TIMESTAMPTZ;
CREATE INDEX ix_job_paused ON job (resume_at) WHERE status = 'PAUSED';

-- cache theo đoạn, dùng chung mọi tài liệu
CREATE TABLE embedding_cache (
    key        CHAR(64)    PRIMARY KEY,            -- hex(sha256(model|dim|task_type|text))
    model      VARCHAR(64) NOT NULL,
    dim        INT         NOT NULL,
    task_type  VARCHAR(32) NOT NULL,
    embedding  vector(768) NOT NULL,               -- đã chuẩn hóa L2
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO embedding_cache (key, model, dim, task_type, embedding)
SELECT DISTINCT ON (k) k, '${embedding_model}', ${embedding_dim}, 'NONE', embedding
FROM (SELECT encode(sha256(convert_to('${embedding_model}|${embedding_dim}|NONE|' || text, 'UTF8')), 'hex') AS k, embedding
      FROM chunk WHERE embedding IS NOT NULL) t
ON CONFLICT (key) DO NOTHING;
```
- Placeholder Flyway lấy từ cấu hình: `spring.flyway.placeholders.embedding_model=${app.ai.embedding-model}`, `embedding_dim=${app.ai.embedding-dim}`, `index_signature=pdf-1|chunk-1|${app.ai.embedding-model}|${app.ai.embedding-dim}|l2`.
- Tên constraint `document_status_check` và `job_status_check` đã kiểm trên DB dev (Postgres tự đặt tên). Dump demo dùng cùng V1 nên trùng tên.
- `content_sha256` của tài liệu cũ là NULL. `DocumentHashBackfill` (chạy lúc `ApplicationReadyEvent`, idempotent) tính lại từ `storage_path` nếu tệp còn. Nhờ vậy, tải lại cuốn sách demo đã có trong dump sẽ trúng cache cấp file.

## Backend
| Lớp | Việc |
|---|---|
| `common/AppClock` | `now()`, `sleep(ms)`. Bean hệ thống; test tiêm `FakeClock`. `EmbeddingRateLimiter.Clock` dùng lại lớp này. |
| `ingest/BackoffPolicy` | 2 s × 2^k, trần 60 s, jitter ±20 % (`Random` tiêm vào). Hàm `reset()`. |
| `ingest/GeminiErrors` | Phân loại lỗi: `RATE_LIMIT`, `DAILY_QUOTA` (quotaId chứa `PerDay`, hoặc `retryDelay` > 300 s), `TRANSIENT` (5xx, `InternalServerException`, `TimeoutException`, `HttpException` 408/500/502/503/504), `BAD_REQUEST` (400, `InvalidRequestException`), `AUTH` (401/403, `AuthenticationException`), `NOT_CONFIGURED`. Đọc `retryDelay` ("34s", "17815s"), "Please retry in 4h56m55.6s" và `Retry-After` từ chuỗi message hoặc cause. |
| `ingest/QuotaGate` | Cổng dùng chung: `blockedUntil`. Khi gặp `DAILY_QUOTA` thì đóng tới `resumeAt`. Gọi `embed` trong lúc cổng đóng ném `DailyQuotaException` ngay, không gọi API (S-24-16). `/resume` mở cổng. |
| `ingest/Embedder` (viết lại) | `embedAll(texts, tokens, listener)`: rate limiter → `QuotaGate` → gọi model → chuẩn hóa L2. Khi lỗi: `RATE_LIMIT`/`TRANSIENT` thì chờ `max(backoff, retryDelay)` và báo `listener.waiting(reason, seconds)`. 8 lần 429 liên tiếp thì `DailyQuotaException(resumeAt = 00:00 America/Los_Angeles kế tiếp + 60 s)`. 5xx liên tục > 15 phút thì `OverloadPauseException(now + 15 phút)`. `BAD_REQUEST`/`AUTH` ném ngay. Mỗi lần gọi thì `listener.apiCall()`. Bỏ `rate-limit-retries` và `rate-limit-wait-ms`. |
| `ingest/EmbeddingBatcher` | Cắt danh sách đoạn thành lô ≤ `batch-size` (100), ≤ TPM token, ≤ RPM đoạn (S-24-24). |
| `ingest/EmbeddingCacheKey` + `EmbeddingCacheRepository` | `key = hex(sha256(model|dim|task|text))`, `findAll(keys)`, `putAll`. |
| `ingest/EmbeddingQueue` | `claim(documentId, limit, includeFailed)`: `UPDATE chunk SET embed_lease_until = now()+10 min WHERE id IN (SELECT id FROM chunk WHERE document_id=? AND embed_status IN (…) AND (embed_lease_until IS NULL OR embed_lease_until < now()) ORDER BY ord LIMIT ? FOR UPDATE SKIP LOCKED) RETURNING id, ord, text, token_count`. Có thêm `markDone(id, vector)` (bỏ lease, `attempts+1`), `markFailed(id, error)`, `release(ids)`, `counts(documentId)`. |
| `ingest/EmbeddingWorker` | `drain(jobId, documentId, includeFailed)`: claim → tra cache → `EmbeddingBatcher` cho phần trượt → `Embedder` → ghi vector, `DONE` và cache trong một transaction mỗi lô. Với 400 thì chia lô thành từng đoạn. Cập nhật `job.stage`, `progress`, `heartbeat_at`, `api_calls`. Kết quả trả về: `COMPLETED`, `COMPLETED_WITH_FAILURES`, `PAUSED(reason, resumeAt)` hoặc `AUTH_FAILED`. |
| `ingest/IngestPipeline` (sửa) | (1) Tài liệu đã có đoạn thì bỏ qua đọc PDF. (2) Chưa có đoạn: thử `IndexReuse` (cache cấp file); không được thì đọc PDF, rồi lưu section và đoạn `PENDING` trong **một** transaction. (3) `EmbeddingWorker.drain`. (4) Kết thúc: `READY`/`DONE`, hoặc `PARTIAL`/`DONE` (có đoạn lỗi), hoặc `PARTIAL`/`PAUSED`, hoặc `FAILED`. |
| `ingest/IndexReuse` | Tìm nguồn: cùng `content_sha256`, cùng `index_signature`, `status IN ('READY','PARTIAL')`, không có job `RUNNING`; ưu tiên READY, rồi nhiều đoạn `DONE` nhất. Sao chép `section` (đổi `parent_id` theo ánh xạ id), `chunk` (`embedding`, `tsv`, `embed_status`), `page_count`, `warning`. Đoạn `FAILED` của nguồn được chép thành `PENDING`. |
| `ingest/IndexRepository` (sửa) | `insertChunks` không còn tham số vector, ghi `embedding NULL`, `PENDING`. Có thêm `hasChunks(documentId)`. |
| `document/DocumentService` (sửa) | Ghi tệp qua `DigestInputStream`, lưu `content_sha256` và `index_signature`. |
| `document/DocumentHashBackfill` | Lúc khởi động, tính `content_sha256` cho tài liệu MAIN còn NULL nếu tệp vẫn còn. |
| `job/JobRepository` (sửa) | `pause(id, reason, resumeAt, stage)`, `waiting(id, reason, stage)`, `countApiCall(id)`, `resumable(…)`. `failInterrupted` chỉ áp cho loại khác `INGEST`. `findById` trả thêm các trường mới (đếm đoạn bằng `count(*) filter`). |
| `job/JobService` (sửa) | `resume(id)` (S-24-18). `retry` với `INGEST` đã có đoạn thì embed cả `FAILED`. `ApplicationReadyEvent`: `INGEST` `PENDING`/`RUNNING` thì submit lại (S-24-4). |
| `job/ResumeScheduler` | `@EnableScheduling` + `@Scheduled(fixedDelayString="${app.embedding.resume-poll-ms:60000}")`. Hàm `tick()` có thể gọi trực tiếp trong test. |
| `job/JobController` | `POST /api/jobs/{id}/resume`. |
| `ai/AiConfig` | `GoogleAiEmbeddingModel.maxRetries(0)`: việc thử lại do `Embedder` lo. Bỏ kiểu 3 × 5 = 24 lời gọi mỗi lô. |
| `document/CoverageService` + `CoverageController` | Tính độ phủ (S-24-30): dãy `DONE` liên tục theo `ord` (`ord` nhỏ nhất chưa DONE), chương đầy đủ (section cấp 1 + con), `features` qua `FeatureRules` (US-24: chỉ `TOC` khi `totalChunks>0`; tất cả khi `READY`). `DocumentController.toc` thêm `indexState` (gộp số đoạn DONE/tổng theo mục và con). |
| `slides/SlideIngestPipeline` | Bắt `DailyQuotaException`/`OverloadPauseException` thì `FAILED` với thông điệp kèm giờ. |

Cấu hình `app.embedding` (mới hoặc đổi):
```yaml
batch-size: ${EMBEDDING_BATCH_SIZE:100}          # trước: 16
tokens-per-minute: ${EMBEDDING_TPM:27000}          # giữ
requests-per-minute: ${EMBEDDING_RPM:90}           # giữ
backoff-initial-ms: ${EMBEDDING_BACKOFF_INITIAL_MS:2000}
backoff-max-ms: ${EMBEDDING_BACKOFF_MAX_MS:60000}
backoff-jitter: 0.2
daily-quota-after-429: 8
daily-quota-retry-delay-s: 300                     # retryDelay > 300 s → hạn mức ngày
overload-pause-after-ms: 900000                    # 15 phút 5xx liên tục → PAUSED 15 phút
quota-reset-zone: America/Los_Angeles
display-zone: Asia/Ho_Chi_Minh
lease-minutes: 10
resume-poll-ms: 60000
# bỏ: rate-limit-retries, rate-limit-wait-ms, batch-delay-ms
```

## Frontend
- `lib/types.ts`: `DocumentStatus` thêm `"PARTIAL"`; `JobStatus` thêm `"PAUSED"`; `Job` thêm `embeddedChunks`, `totalChunks`, `failedChunks`, `waitReason`, `resumeAt`, `apiCalls`. `lib/api.ts`: `resumeJob(id)`.
- `lib/time.ts`: `formatVnTime(iso)` trả về `"HH:mm dd/MM"`, dùng `Intl.DateTimeFormat` với `timeZone: "Asia/Ho_Chi_Minh"`, làm tròn lên phút.
- `app/(app)/courses/[id]/page.tsx`:
  - Khi đang chạy: giữ `job-progress` và `job-status`. Thêm `job-detail` (`t-body-sm text-muted`) và `job-wait` (`notice-warning t-body-sm`, `aria-live="polite"`).
  - Tài liệu `PARTIAL`: `document-partial` (`notice-info t-body-sm`) với `resume-button` (`btn btn-primary`, "Chạy tiếp ngay"; lúc đang gửi hiện `<Loader/> Đang xử lý…`). Mục lục hiện khi `READY` hoặc `PARTIAL`.
  - Poll thêm trạng thái `PAUSED` mỗi 30 giây (để thấy job tự chạy tiếp lúc 15:01). `RUNNING` vẫn poll mỗi 1,5 giây.
- Component `IndexCoverage` (`components/IndexCoverage.tsx`): `index-coverage` + `coverage-features`/`coverage-feature` (S-24-32). Hiện khi tài liệu `PARTIAL`, hoặc `FAILED` với `totalChunks>0`. Gọi `GET /coverage` khi tải trang và mỗi khi job đổi trạng thái. Mục lục cũng hiện trong hai trường hợp này.
- `TocTree`: `data-index-state` + `toc-index-pending` "chờ chỉ mục" khi tài liệu chưa `READY` (S-24-31).
- `app/(app)/courses/page.tsx` `StatusTag`: `PARTIAL` → `pill-tag tag-info` "Đang hoàn tất".
- Token: chỉ dùng lớp có sẵn trong `ui.css` (`notice-info`, `notice-warning`, `pill-tag`, `tag-info`, `btn-primary`, `t-body-sm`, `text-muted`). Không thêm màu, font hay hiệu ứng. Chạy `/design-guard` trước khi merge.
- Các tab Hỏi đáp, Đối chiếu, Rà soát vẫn chặn khi chưa `READY` (US-25 sẽ mở).

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-24-1, 3, 7, 10, 11, 12, 13, 14, 15, 16, 17, 27, E, B | contract (Testcontainers + `ScriptedEmbeddingModel` + `FakeClock`) | `backend/src/test/java/vn/ontap/ingest/ResumableIngestContractTest.java` |
| S-24-2 | contract (Flyway target 5 → 6) | `backend/src/test/java/vn/ontap/db/V6MigrationTest.java` |
| S-24-4 | contract | `backend/src/test/java/vn/ontap/job/StartupResumeContractTest.java` |
| S-24-5, 6 | contract (2 luồng, `CountDownLatch`) | `backend/src/test/java/vn/ontap/ingest/EmbeddingQueueTest.java` |
| S-24-8 | unit | `ingest/BackoffPolicyTest.java` |
| S-24-9, 15 (phân loại), B (DST) | unit | `ingest/GeminiErrorsTest.java`, `ingest/QuotaResetTest.java` |
| S-24-18 | contract | `job/JobResumeContractTest.java` |
| S-24-20, 21, 22, 23 | contract + unit (`EmbeddingCacheKeyTest`) | `ingest/IndexCacheContractTest.java`, `ingest/EmbeddingCacheKeyTest.java` |
| S-24-24 | unit | `ingest/EmbeddingBatcherTest.java` |
| S-24-25 | contract | `ingest/ResumableIngestContractTest.java` (`ScaledEmbeddingModel`) |
| S-24-26 | contract | `document/DocumentUploadContractTest.java` (thêm case) |
| S-24-30, 31 | contract | `document/CoverageContractTest.java` |
| S-24-19, 28, 31, 32, E (giao diện) | e2e mock | `frontend/e2e/US-24.spec.ts` |
| `formatVnTime`, `IndexCoverage`, `TocTree` (indexState) | unit (Vitest) | `frontend/lib/time.test.ts`, `components/IndexCoverage.test.tsx`, `components/TocTree.test.tsx` |
| S-24-29 | đo tay | `docs/sprints/v1.1/US-24-SO-DO.md` |
| S-01-14 (đổi theo US-01 v6) | contract | `job/IngestJobContractTest.java`: `rateLimitGivesUp` đổi sang `PAUSED` |

Dùng `FakeClock` trong test contract: bean `@Primary AppClock` của profile test cho `sleep(ms)` cộng dồn thời gian ảo và trả về ngay, nên test 503 kéo dài 3 phút chạy dưới 1 giây.

## Rủi ro
- **Hạn mức ngày 1.000 đoạn, sách cần 864 đoạn:** mỗi ngày chỉ nạp trọn được 1 cuốn. US-24 không giảm số này (US-25 bỏ front/back matter). Đo nạp lần đầu (S-24-29) phải đợi sau 15:00 và cache phải trống, tức là tốn hạn mức của cả ngày đó.
- **Phân loại 429 bằng chuỗi message:** định dạng lỗi của Gemini có thể đổi. Nếu không đọc được, 8 lần 429 liên tiếp vẫn đưa về `DAILY_QUOTA`. Test dùng đúng JSON thật trong log 2026-12-07.
- **Tính RPD theo lời gọi hay theo đoạn:** chưa rõ. Lô ≤ 48 đoạn (bị TPM chặn) cho khoảng 18 lời gọi mỗi cuốn. Nếu RPD tính theo đoạn thì batch 100 không giúp gì, chỉ cache mới giúp.
- **`l2_normalize` khi migrate** cập nhật mọi vector và làm HNSW dựng lại các dòng bị đổi. Với khoảng 1.000 đoạn của dump demo thì tốn dưới 5 giây. Đã kiểm bằng S-24-2 trên dump thật.
- **Migration với placeholder:** khi chạy trên dump, `app.ai.embedding-model` phải là `gemini-embedding-001` (mặc định) thì cache mới đúng. Nếu sai thì cache chỉ bị trượt, không sai kết quả.
- **Sao chép chỉ mục giữa các môn** nhân đôi dung lượng vector. Chấp nhận, vì đổi lại các môn hoàn toàn độc lập khi xóa.
