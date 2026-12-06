# Tasks — US-22 (theo thứ tự TDD)

- [x] S-22-1, 2, 3 – e2e mock `US-22.spec.ts` (đỏ) + chuyển đường dẫn thư viện trong e2e cũ → landing, `/courses`, demo giả lập 3 khổ (xanh)
- [x] S-22-4 – `@demo @live` (đỏ khi chưa có trang) → chạy 3 lần trên bản deploy: xanh 3/3 (2026-12-06, Docker máy dev; lần đầu đỏ ở bước 9 do image thiếu `public/` → sửa `chore/docker-public`)
- [x] S-22-B – e2e đỏ (bảng số liệu nằm trên hero ở 375 px) → `step-facts` dưới chữ (xanh)
- [x] S-08-6 (phát hiện qua demo giả lập) – e2e đỏ: nút đã chọn mất chữ khi hover → sửa `.choice:hover` (xanh)
- [x] `docs/DEMO.md` (kịch bản 10 phút), README (dựng lại, benchmark, Giới hạn), dump DB + `restore` (thử khôi phục vào DB riêng: 3 s, số dòng khớp)
- [x] Toàn bộ test xanh (backend 152, Vitest 13, Playwright mock 65, Python 30, tsc, eslint, design-guard), commit + push nhánh feat/US-22-demo, merge main
