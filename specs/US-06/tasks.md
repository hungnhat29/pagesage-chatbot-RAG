# Tasks — US-06 (theo thứ tự TDD)

- [x] S-06-5 – test unit `HybridRankerTest` (đỏ) → `HybridRanker`, `ScopeLabel` (xanh)
- [x] S-06-1..4, 6, 7, E, X, B – test contract `AlignmentContractTest` 12 test (đỏ) → `SearchRepository`, `AlignmentPipeline/Repository/Controller`, `V3__alignment.sql` (xanh)
- [x] S-06-2 (dữ liệu thật) – `ContentRuleTest` (đỏ) → slide nội dung theo phần thân (spec v5)
- [x] Kiểm thật trên sách Goodrich + 2A-Stacks.ppt + 1-ListDataStructures.ppt (docs/demo): hiệu chỉnh boost 0,002 / ngưỡng 0,68 trên 35 slide dev → Hit@1 30/35, Hit@3 31/35; R-06-4 đạt (slide 7 → 15.1.1 OUT_OF_LIST, slide 13 NOT_IN_BOOK); R-06-1: 19 slide < 10 giây
- [x] S-06-1/2/6/E/L/X – test e2e mock `e2e/US-06.spec.ts` 8 test (đỏ) → trang Đối chiếu (xanh) — Claude làm thay T-28/T-33
- [ ] R-06-3 trên tập độc lập (`split=test`) đo bằng `/rag-eval align` (US-17)
- [x] Toàn bộ test xanh (cổng 9.2), đã commit + push nhánh feat/US-06-alignment và merge vào main
- [ ] Chạy trên bản deploy, ghi bằng chứng vào ACCEPTANCE.md (pha 6)
