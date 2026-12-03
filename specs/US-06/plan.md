# Plan — US-06 (Đối chiếu slide → mục sách)

## Hợp đồng API
```yaml
POST /api/documents/{id}/alignments?mode=hybrid|keyword:   # mặc định hybrid
  202: { jobId }
  404: DOCUMENT_NOT_FOUND
  409: NO_DOCUMENT | NOT_SECONDARY | SLIDES_NOT_READY | ALIGN_RUNNING
GET /api/documents/{id}/alignments?mode=&label=IN_LIST|OUT_OF_LIST|NOT_IN_BOOK|IN_BOOK:
  200:
    documentId, filename, mode
    status: NONE|RUNNING|DONE|FAILED
    jobId: number|null
    progress: 0..100
    error: string|null
    readingList: string            # chuỗi hiện tại, "" nếu chưa có
    slides: [{ slideId, number, title, content: bool, label: string|null,
               suggestions: [{ rank, sectionId, number, title, printedPage, score }] }]
  400: INVALID_LABEL | INVALID_MODE
```

## Dữ liệu (`V3__alignment.sql`)
- `alignment(id, slide_id FK slide_unit cascade, mode varchar(16), section_id FK section cascade null, rank smallint, score double precision, unique(slide_id, mode, rank))`
- `alignment_slide(slide_id, mode, content bool, max_similarity double precision, not_in_book bool, primary key(slide_id, mode))` — lưu cờ để tính nhãn lúc đọc.
- Job `ALIGN` / `ALIGN_KEYWORD` gắn `document_id` = tài liệu slide.

## Backend
- `align/HybridRanker` (thuần, test unit S-06-5): `rank(vectorHits, keywordHits, sectionOf, readingList, boost)` → top-3 `SectionScore`.
- `align/SearchRepository` (dùng chung với US-12): `vectorTopK(documentId, float[], k)` trả `(chunkId, sectionId, similarity)`; `keywordTopK(documentId, String text, k)` dùng `to_tsquery` OR từ gốc (`tsvector_to_array(to_tsvector('english', ?))` nối bằng `|`).
- `align/AlignmentService` (POST, kiểm điều kiện, tạo job), `align/AlignmentPipeline` (từng slide → ranker → lưu; tiến độ theo slide), `align/AlignmentController`, `align/AlignmentRepository` (đọc kết quả + nhãn tính lúc đọc dùng `ReadingList.contains`).
- Cấu hình `app.align.vector-k=20`, `keyword-k=20`, `rrf-k=60`, `reading-list-boost=0.005`, `not-in-book-similarity=0.60`, `min-content-words=4`.

## Frontend
- Tab "Đối chiếu" `/courses/[id]/alignment` (artboard Alignment): chọn bộ slide (`deck-select`, pill khi ≤ 4 bộ), nút "Chạy đối chiếu" (`align-run`), `alignment-progress`, pill lọc `label-filter` (Tất cả / Trong danh sách đọc / Ngoài danh sách đọc / Không có trong sách) — lọc phía client trên kết quả đã tải; bảng `alignment-table` mỗi hàng `alignment-row` (`data-number`): "Slide <n>" + tiêu đề, tối đa 3 `suggestion` "6.1 Stacks · tr. 226", nhãn `scope-tag` (`tag-success` IN_LIST/IN_BOOK, `tag-warning` OUT_OF_LIST, `tag-info` NOT_IN_BOOK); `alignment-empty`, `alignment-no-slides`, `alignment-error`.
- Văn bản nhãn: IN_LIST "Trong danh sách đọc", OUT_OF_LIST "Ngoài danh sách đọc", NOT_IN_BOOK "Không có trong sách", IN_BOOK "Có trong sách".

## Test
- Unit: `HybridRankerTest` (S-06-5, ngưỡng, nhãn).
- Contract: `AlignmentContractTest` (S-06-1..4, 6, 7, E, X, B) với FixturePdfFactory + FixtureSlideFactory + FakeEmbedding.
- E2E mock `e2e/US-06.spec.ts`: S-06-1 (UI chạy + tiến độ), S-06-2 (bảng), S-06-6 (lọc), E, L, X.
