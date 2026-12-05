# Tasks — US-12 (+ R-11-2) (theo thứ tự TDD)

- [x] S-12-3, S-12-B – test unit `AnswerPostCheckTest` 7 test (đỏ) → hậu kiểm theo câu + dấu gộp nhiều ID (xanh)
- [x] S-12-1..6, B – test contract `TrustedQaContractTest` 8 test (đỏ) → `rewriteChatModel`, `QueryRewriter`, tìm kết hợp CHÍNH + PHỤ, từ chối 2 tầng, nhãn PHỤ, prompt v2 (xanh)
- [x] S-12-4/6/7 – test e2e mock `e2e/US-12.spec.ts` 3 test + Vitest lỗi mạng (đỏ) → chip/ngăn/cột nguồn PHỤ, lỗi mạng (xanh) — Claude làm thay T-33 phần US-11
- [x] Hiệu chỉnh `app.qa.min-similarity` = 0,60 trên `eval/manual/qa-calib-10.csv` (sách + slide thật ở docs/demo); prompt viết lại v2
- [x] T-35: 20 câu thật (`eval/results/qa-s2/GRADING.md`) — 15/15 đúng, 5/5 từ chối, R-11-2 10/10 (Claude chấm sơ bộ) — **chờ người dùng xác nhận**
- [x] Toàn bộ test xanh (cổng 9.2): backend 133/133, Vitest 13/13, e2e mock 41/41; đã commit + push nhánh feat/US-12-trusted-qa và merge vào main
- [ ] Chạy trên bản deploy, ghi bằng chứng vào ACCEPTANCE.md
