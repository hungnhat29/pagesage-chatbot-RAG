# Tasks — US-12 (+ R-11-2) (theo thứ tự TDD)

- [ ] S-12-3, S-12-B – test unit `AnswerPostCheckTest` (đỏ) → hậu kiểm theo câu (xanh)
- [ ] S-12-1..6, B – test contract `TrustedQaContractTest` (đỏ) → `rewriteChatModel`, `QueryRewriter`, tìm kết hợp CHÍNH + PHỤ, từ chối 2 tầng, nhãn PHỤ, prompt v2 (xanh)
- [ ] S-12-4/6/7 – test e2e mock `e2e/US-12.spec.ts` (đỏ) → chip/ngăn/cột nguồn PHỤ, lỗi mạng (xanh)
- [ ] Hiệu chỉnh `app.qa.min-similarity` trên câu thử riêng (sách + slide thật ở docs/demo)
- [ ] T-35: 20 câu thật (`eval/manual/qa-s2-20.csv`) trên Gemini thật — Claude chấm sơ bộ, người dùng xác nhận
- [ ] Toàn bộ test xanh (cổng 9.2), đã commit + push nhánh feat/US-12-trusted-qa và merge vào main
- [ ] Chạy trên bản deploy, ghi bằng chứng vào ACCEPTANCE.md
