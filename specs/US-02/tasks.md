# Tasks — US-02 (theo thứ tự TDD)

- [x] S-02-6, S-02-7, S-02-B – test unit `ReadingListTest` (đỏ) → `ReadingList.parse/contains` (xanh) → refactor
- [x] S-02-1..3, S-02-5 – test unit `SlideExtractorTest` + `FixtureSlideFactory` (đỏ) → `SlideExtractor` (xanh)
- [x] S-02-1, 2, 4, 5, B – test contract `SlideUploadContractTest` (đỏ) → V2 migration, upload SECONDARY, `SlideIngestPipeline`, `GET /slides`, `secondaryDocuments` (xanh)
- [x] S-02-6, X, B – test contract `ReadingListContractTest` (đỏ) → API danh sách đọc (xanh)
- [x] `RealSlidesTest` cục bộ trên 2A-Stacks.ppt (19), 1-ListDataStructures.ppt (23), 2B-Queues.ppt (21), 4A-Trees1.ppt (34) → phát hiện chân trang lặp + slide thiếu tiêu đề → spec v3
- [x] S-02-1/3/6/E/L/X – test e2e mock `e2e/US-02.spec.ts` (đỏ) → trang Tài liệu phụ (xanh) — Claude làm thay T-28/T-32 (xem IMPL_PLAN §9)
- [x] Toàn bộ test xanh (cổng 9.2): backend 99/99, Vitest 12/12, e2e mock 30/30, tsc + eslint sạch, design-guard tự động 0 vi phạm; đã commit + push nhánh feat/US-02-slides và merge vào main
- [ ] Chạy trên bản deploy, ghi bằng chứng vào ACCEPTANCE.md (pha 6) — kèm kiểm tay 10 slide (R-02-2)
