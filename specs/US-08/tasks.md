# Tasks — US-08 (theo thứ tự TDD)

- [x] S-08-4, B – test unit `QuoteCheckTest` 4 test (đỏ) → `QuoteCheck` (xanh)
- [x] S-08-1..4, 6..8, E, X, B – test contract `DiscrepancyContractTest` 12 test (đỏ) → V4, CachedChat, pipeline, API (xanh); thêm chờ-thử-lại 429 và ước lượng slide 0 khẳng định (kiểm thật phát hiện)
- [x] S-08-1, 5..7, E, L, X – test e2e mock `e2e/US-08.spec.ts` 11 test (đỏ) → trang Kiểm tra lệch theo artboard Discrepancy (xanh) — Claude làm thay T-45/T-48
- [x] R-08-4 kiểm thật trên 2A-Stacks.ppt + sách (docs/demo): 2/3 lệch đã biết (`eval/results/discrepancy/known-stacks-2026-12-06.md`); prompt v2
- [x] Toàn bộ test xanh (cổng 9.2): backend 152, Vitest 13, e2e mock 54; design-guard tự động 0 vi phạm; commit + push nhánh feat/US-08-discrepancy, merge main
