# Tasks — US-25 (theo thứ tự TDD)

Nhánh `feat/US-25-dung-duoc-ngay`. Commit `test(US-25): S-25-n …` (đỏ) đi trước `feat(US-25): S-25-n …` (xanh).

## 0. Nền
- [x] Spec `approved` (v2, 2026-12-07, duyệt kèm R-25-9..11) cùng US-24 v4 → commit `spec(US-25): …`
- [x] `FixturePdfFactory.frontBackBook(tag)`

## 1. Dữ liệu + luật
- [x] V7 – contract `V7MigrationTest` (đỏ) → `V7__usable_partial.sql`
- [x] S-25-15 (luật) – unit `FrontBackMatterTest` → `FrontBackMatter`

## 2. Dùng được ngay + bỏ phần đầu/cuối
- [x] S-25-1, 2, E, B – contract `UsablePartialContractTest` → `IngestPipeline` (PARTIAL sau lưu đoạn, PARTIAL khi hỏng có đoạn), `CoverageService`/`FeatureRules` (note, skipped), `DocumentRepository.indexPercent`
- [x] US-24 v4 – đổi kỳ vọng `authStopsJob`, `uploadReturnsImmediatelyWithHash`, `coveragePartial` (commit `test(US-24): … theo US-25`, ghi lý do)
- [x] S-25-15 – contract → `IndexRepository.insertChunks` (SKIPPED), `EmbeddingQueue.counts`
- [x] S-25-16 – contract `EmbedSkipContractTest` → `EmbedSkipController`/`Service`, `JobService.reindex`

## 3. Thứ tự embed
- [x] S-25-12, 13, 14 – contract `EmbedPriorityContractTest` → `EmbeddingPriority`, `EmbeddingQueue.claim` order, `ReadingListController`, `IndexReuse`

## 4. Tìm khi thiếu vector
- [x] S-25-3..7 – contract `QaPartialIndexContractTest` → `QueryEmbedder`, `QaService` (gate, tầng 1, `indexNote`)
- [x] S-25-8 – contract → `featureExecutor`, gate `isUsable` ở 2 controller + 2 pipeline
- [x] S-25-9 – contract `AlignmentPartialContractTest` → `AlignmentPipeline` (`indexPending`, `index_coverage`)
- [x] S-25-10 – contract `DiscrepancyPartialContractTest` → `DiscrepancyPipeline` (`QueryEmbedder`, `index_partial`)

## 4b. Model dự phòng (R-25-9)
- [x] Kiểm id + `outputDimensionality=768` của `gemini-embedding-2` bằng ListModels (khóa dev, 1 lần, không trong test) → `.env.example`
- [x] S-25-21, 23 – contract `FallbackEmbeddingContractTest` → `EmbeddingModels`, `QuotaGate` theo model, `EmbeddingWorker` chuyển model, `embed_model`
- [x] S-25-22 – contract `ReembedContractTest` → `ResumeScheduler` tạo `REEMBED`, `ReembedPipeline`, slide dùng model dự phòng
- [x] S-25-24 – contract `QaFallbackSearchContractTest` → `SearchRepository` theo model, `QueryEmbedder`, đối chiếu/rà soát cùng model

## 4c. Hỏi đáp nối tiếp + theo mục (R-25-10, R-25-11)
- [x] S-25-25 – contract `QaChatContractTest` → `QaController.Ask`, `FollowUpRewriter`, `qa-answer-chat.md`, cắt history
- [x] S-25-27 – contract (tiếp) → phạm vi mục, bù đoạn, `SECTION_NOT_IN_COURSE`

## 5. Giao diện
- [x] S-25-11, 17, 18, 26, 28 – `/e2e-from-spec US-25` → `frontend/e2e/US-25.spec.ts` (đỏ)
- [x] `DocStatusTag`, `EmbedSkips` – Vitest (đỏ) → component
- [x] Trang môn, thư viện, QA (trò chuyện + chip mục), đối chiếu, rà soát, lộ trình (xanh); hồi quy `US-11/12/24.spec.ts`; `/design-guard`

## 6. Eval + đo
- [x] S-25-19 – commit `eval(US-25): ngưỡng qa_no_vector, qa_partial_30` (chỉ `thresholds.yaml`) TRƯỚC khi chạy
- [x] S-25-19 – unit `test_eval_qa.py` (đỏ) → `vector_mode.py`, `eval_qa.py --vector-mode`
- [x] S-25-19 – chạy thật 2 chế độ (CẦN hạn mức chat Gemini) → `eval/results/qa/*_novec-*.json` + ghi kết quả
- [x] Kiểm tay 5 cặp câu hỏi tiếp (Gemini thật) → `US-25-SO-DO.md`
- [ ] S-25-20 – đo tải lên → PARTIAL, → 100 % (cache đoạn); → 100 % khi cache trống sau 15:00 → `docs/sprints/v1.1/US-25-SO-DO.md`

## 7. Cổng
- [ ] Refactor; `make test` + `make e2e` xanh; `npx tsc --noEmit`, `npx eslint .`
- [ ] Commit + push nhánh → merge `--no-ff` vào `main` → push
- [ ] Báo cáo: bảng Scenario → test, số đo, rủi ro còn lại
