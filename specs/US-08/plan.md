# Plan — US-08

## Hợp đồng API
```yaml
GET /api/documents/{id}/discrepancies/estimate:
  200: { contentSlides, calls, cachedCalls, callsNeeded }
POST /api/documents/{id}/discrepancies:
  202: { jobId }
  409: NO_DOCUMENT | NOT_SECONDARY | SLIDES_NOT_READY | DISCREPANCY_RUNNING
GET /api/documents/{id}/discrepancies?label=CONFLICT|NOT_FOUND|CONSISTENT:
  200:
    documentId, filename, status: NONE|RUNNING|DONE|FAILED, jobId, progress, error
    counts: { CONFLICT, NOT_FOUND, CONSISTENT, pending }
    items: [{ id, slideNumber, slideTitle, claim, slideQuote, label, bookQuote, chunkId,
              section, sectionTitle, page, explanation, status: PENDING|CONFIRMED|REJECTED, follow: BOOK|SLIDE|null }]
PATCH /api/discrepancies/{id}: { status: CONFIRMED|REJECTED|PENDING, follow?: BOOK|SLIDE }
  200: item · 400 INVALID_STATUS · 404 CLAIM_NOT_FOUND
```

## Dữ liệu — `V4__discrepancy.sql`
- `claim(id, slide_id FK cascade, ord, text_vi, text_en, slide_quote, label, chunk_id FK chunk on delete set null, book_quote, explanation, status, follow, prompt_version, created_at, updated_at)`
- `llm_cache(key varchar(64) PK, kind, response text, created_at)`
- Job type `DISCREPANCY` (không đổi trạng thái tài liệu).

## Backend (`vn.ontap.discrepancy`)
- `ClaimExtractor`, `ClaimJudge` (AiService trả String JSON, prompt `prompts/discrepancy-extract.md`, `discrepancy-judge.md`), `CachedChat` (cache + chính/dự phòng), `QuoteCheck` (thuần), `DiscrepancyPipeline`, `DiscrepancyRepository`, `DiscrepancyController`.

## Frontend (artboard Discrepancy)
- Tab "Kiểm tra lệch" `/courses/[id]/discrepancy` (giữa "Đối chiếu" và "Hỏi đáp"), số `pending` trên tab trang này.
- `deck-select`, `discrepancy-estimate`, nút "Rà soát"/"Rà soát lại" (`discrepancy-run`), `discrepancy-progress`, `discrepancy-error`, `discrepancy-empty`, `discrepancy-no-slides`, `discrepancy-none`, pill lọc `label-filter` (Lệch sách / Không tìm thấy trong sách / Khớp sách / Tất cả), thẻ `discrepancy-card` (`data-label`, `data-slide`): đầu thẻ "Slide n · tiêu đề", `label-tag`, `review-state`; cột `slide-quote` (badge PHỤ + "Slide n"), cột `book-quote` (badge CHÍNH + "mục tiêu đề · tr. n", câu trích nền `accent-tint`); `explanation`; nhóm "Bạn ôn theo" 3 nút; link "Hỏi thêm về chỗ này".

## Test
| Scenario | Loại | File |
|---|---|---|
| S-08-4, B (kiểm câu trích, chuẩn hóa) | unit | `QuoteCheckTest` |
| S-08-1..4, 6..8, X, B | contract | `DiscrepancyContractTest` |
| S-08-5, 6, 7, E, L, X | e2e mock | `e2e/US-08.spec.ts` |
| R-08-4 | kiểm thật | `eval/results/discrepancy/` |
