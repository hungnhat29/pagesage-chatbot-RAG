# Tasks — US-25 (theo thứ tự TDD)

Nhánh `feat/US-25-dung-duoc-ngay`. Commit `test(US-25): S-25-n …` (đỏ) đi trước `feat(US-25): S-25-n …` (xanh).

## 0. Nền
- [ ] Spec `approved` (v1) cùng US-24 v4 → commit `spec(US-25): …`
- [ ] `FixturePdfFactory.frontBackBook(tag)`

## 1. Dữ liệu + luật
- [ ] V7 – contract `V7MigrationTest` (đỏ) → `V7__usable_partial.sql`
- [ ] S-25-15 (luật) – unit `FrontBackMatterTest` → `FrontBackMatter`

## 2. Dùng được ngay + bỏ phần đầu/cuối
- [ ] S-25-1, 2, E, B – contract `UsablePartialContractTest` → `IngestPipeline` (PARTIAL sau lưu đoạn, PARTIAL khi hỏng có đoạn), `CoverageService`/`FeatureRules` (note, skipped), `DocumentRepository.indexPercent`
- [ ] US-24 v4 – đổi kỳ vọng `authStopsJob`, `uploadReturnsImmediatelyWithHash`, `coveragePartial` (commit `test(US-24): … theo US-25`, ghi lý do)
- [ ] S-25-15 – contract → `IndexRepository.insertChunks` (SKIPPED), `EmbeddingQueue.counts`
- [ ] S-25-16 – contract `EmbedSkipContractTest` → `EmbedSkipController`/`Service`, `JobService.reindex`

## 3. Thứ tự embed
- [ ] S-25-12, 13, 14 – contract `EmbedPriorityContractTest` → `EmbeddingPriority`, `EmbeddingQueue.claim` order, `ReadingListController`, `IndexReuse`

## 4. Tìm khi thiếu vector
- [ ] S-25-3..7 – contract `QaPartialIndexContractTest` → `QueryEmbedder`, `QaService` (gate, tầng 1, `indexNote`)
- [ ] S-25-8 – contract → `featureExecutor`, gate `isUsable` ở 2 controller + 2 pipeline
- [ ] S-25-9 – contract `AlignmentPartialContractTest` → `AlignmentPipeline` (`indexPending`, `index_coverage`)
- [ ] S-25-10 – contract `DiscrepancyPartialContractTest` → `DiscrepancyPipeline` (`QueryEmbedder`, `index_partial`)

## 5. Giao diện
- [ ] S-25-11, 17, 18 – `/e2e-from-spec US-25` → `frontend/e2e/US-25.spec.ts` (đỏ)
- [ ] `DocStatusTag`, `EmbedSkips` – Vitest (đỏ) → component
- [ ] Trang môn, thư viện, QA, đối chiếu, rà soát, lộ trình (xanh); hồi quy `US-24.spec.ts` (nhãn mới); `/design-guard`

## 6. Eval + đo
- [ ] S-25-19 – commit `eval(US-25): ngưỡng qa_no_vector, qa_partial_30` (chỉ `thresholds.yaml`) TRƯỚC khi chạy
- [ ] S-25-19 – unit `test_eval_qa.py` (đỏ) → `vector_mode.py`, `eval_qa.py --vector-mode`
- [ ] S-25-19 – chạy thật 2 chế độ (CẦN hạn mức chat Gemini) → `eval/results/qa/*_novec-*.json` + ghi kết quả
- [ ] S-25-20 – đo tải lên → PARTIAL, → 100 % (cache đoạn); → 100 % khi cache trống sau 15:00 → `docs/sprints/v1.1/US-25-SO-DO.md`

## 7. Cổng
- [ ] Refactor; `make test` + `make e2e` xanh; `npx tsc --noEmit`, `npx eslint .`
- [ ] Commit + push nhánh → merge `--no-ff` vào `main` → push
- [ ] Báo cáo: bảng Scenario → test, số đo, rủi ro còn lại
