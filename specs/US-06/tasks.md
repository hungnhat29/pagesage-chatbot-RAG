# Tasks — US-06 (theo thứ tự TDD)

- [ ] S-06-5 – test unit `HybridRankerTest` (đỏ) → `HybridRanker` (xanh) → refactor
- [ ] S-06-1..4, 6, 7, E, X, B – test contract `AlignmentContractTest` (đỏ) → `SearchRepository`, `AlignmentService/Pipeline/Repository/Controller`, migration bảng alignment (xanh)
- [ ] S-06-1/2/6/E/L/X – test e2e mock `e2e/US-06.spec.ts` (đỏ; T-28 Gemini) → trang Đối chiếu (xanh; T-33)
- [ ] R-06-3 đo bằng `/rag-eval align` (US-17); R-06-1, R-06-4 kiểm ở nghiệm thu
- [ ] Toàn bộ test xanh (cổng 9.2), đã commit + push nhánh feat/US-06-… và merge vào main
- [ ] Chạy trên bản deploy, ghi bằng chứng vào ACCEPTANCE.md
