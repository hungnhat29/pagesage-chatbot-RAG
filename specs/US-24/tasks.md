# Tasks — US-24 (theo thứ tự TDD)

Nhánh `feat/US-24-nap-ben-cache`. Commit `test(US-24): S-24-n …` (đỏ) đi trước `feat(US-24): S-24-n …` (xanh).

## 0. Nền
- [x] Spec `approved` (v2, 2026-12-07), kèm US-01 v6 (S-01-14 được thay) → commit `spec(US-24): …`
- [x] Hạ tầng test: `FakeClock` (`AppClock` của profile test), `ScriptedEmbeddingModel` (kịch bản 429/503/400/403 theo văn bản, theo thời gian ảo, đếm lời gọi), `ScaledEmbeddingModel`, `FixturePdfFactory.blankPages`

## 1. Dữ liệu
- [x] S-24-2 – test contract `V6MigrationTest` (đỏ) → `V6__resumable_ingest_cache.sql` + placeholder Flyway (xanh)
- [x] S-24-2 (dump thật) – khôi phục `backups/S3.sql.gz` vào DB dev (đã sao lưu trước ở `backups/2026-12-07-before-v6.sql.gz`) → migrate → ghi kết quả vào SO-DO

## 2. Khối đơn vị (không cần DB)
- [x] S-24-8 – unit `BackoffPolicyTest` → `BackoffPolicy`
- [x] S-24-9, S-24-15 (phân loại) – unit `GeminiErrorsTest` (JSON 429 thật của ngày 07/12, 503, 400, 403, Retry-After) → `GeminiErrors`
- [x] S-24-B (DST), S-24-15 (giờ reset) – unit `QuotaResetTest` → `QuotaReset.nextReset(now, zone)`
- [x] S-24-24 – unit `EmbeddingBatcherTest` → `EmbeddingBatcher`
- [x] S-24-22, 23 (khóa) – unit `EmbeddingCacheKeyTest` → `EmbeddingCacheKey`
- [x] S-24-9, 12, 13, 15, 16, 25 (cấp `Embedder`) – unit `EmbedderTest` với `FakeClock` → viết lại `Embedder`, `QuotaGate`, chuẩn hóa L2; `AiConfig` `maxRetries(0)`

## 3. Hàng đợi + worker
- [x] S-24-5, 6 – contract `EmbeddingQueueTest` → `EmbeddingQueue` (SKIP LOCKED + lease)
- [x] S-24-1, 27, E – contract `ResumableIngestContractTest` → `IndexRepository.insertChunks` (PENDING), `EmbeddingWorker`, `IngestPipeline`, `JobRepository` (trường mới)
- [x] S-24-10, 11, 25 – contract (tiếp) → chia lô khi 400, dừng khi 401/403, vector rỗng
- [x] S-24-12, 13 – contract (tiếp) → `waitReason`, `stage` chờ, tạm dừng khi quá tải
- [x] S-24-14, 15, 16 – contract (tiếp) → `PAUSED`/`PARTIAL`, `QuotaGate`
- [x] S-24-3, 7 – contract → `JobService.retry` (đã có đoạn thì embed phần thiếu)
- [x] S-24-17 – contract → `ResumeScheduler` + `@EnableScheduling`
- [x] S-24-18 – contract `JobResumeContractTest` → `POST /api/jobs/{id}/resume`
- [x] S-24-4 – contract `StartupResumeContractTest` → khôi phục lúc khởi động (`INGEST` được submit lại, loại khác giữ `FAILED`)
- [x] S-24-B (thay thế hoặc xóa khi đang giữ lô, lô cuối lẻ) – contract
- [x] S-01-14 → đổi kỳ vọng `IngestJobContractTest.rateLimitGivesUp` theo US-01 v6 (commit `test(US-01): …` riêng, ghi lý do)
- [x] Slide: `SlideIngestPipeline` bắt `DailyQuotaException` → `FAILED` có giờ (test contract `SlideUploadContractTest.slidesDailyQuotaFails`)

## 4. Cache
- [x] S-24-26 – contract `DocumentUploadContractTest` (202 khi latch còn chặn, `content_sha256`) → `DigestInputStream`
- [x] S-24-20, 21 – contract `IndexCacheContractTest` → `IndexReuse`
- [x] S-24-22 – contract → cache cấp đoạn trong `EmbeddingWorker`
- [x] S-24-23 – contract với `app.ai.embedding-model=test-model-b` → `index_signature`
- [x] `DocumentHashBackfill` – contract (tài liệu cũ có `content_sha256` NULL, tệp còn → được tính)

## 4b. Độ phủ (R-24-10)
- [x] S-24-30 – contract `CoverageContractTest` → `CoverageService`, `FeatureRules`, `GET /api/documents/{id}/coverage`
- [x] S-24-31 – contract (toc `indexState`) → `DocumentController.toc`

## 5. Giao diện
- [x] S-24-19, 28, 31, 32, E – `/e2e-from-spec US-24` → `frontend/e2e/US-24.spec.ts` (đỏ)
- [x] `formatVnTime`, `IndexCoverage`, `TocTree` indexState – Vitest (đỏ) → `lib/time.ts`, `components/IndexCoverage.tsx`, `TocTree.tsx`
- [x] Trang môn + thư viện (xanh); `/design-guard`
- [x] Hồi quy e2e `US-01.spec.ts` (job-status, job-error không đổi)

## 6. Cổng + đo
- [x] Refactor; `make test` + `make e2e` xanh (cổng 9.2); `npx tsc --noEmit`, `npx eslint .`
- [~] S-24-29 – đo trên Docker dev (đã đo (1), (3) và V6 trên dump; (2) còn chờ hạn mức sau 15:00): (3) nạp lại cùng file vào môn khác: 0 lời gọi, ≤ 10 giây; (1) S-24-12 lấy từ test; (2) nạp lần đầu khi cache trống, sau 15:00 giờ Việt Nam (CẦN HẠN MỨC NGÀY) → `docs/sprints/v1.1/US-24-SO-DO.md`
- [ ] Commit + push nhánh → merge `--no-ff` vào `main` → push
- [ ] Báo cáo: bảng Scenario → test, số đo trước/sau, rủi ro còn lại
