# Tasks — US-26 (theo thứ tự TDD)

Nhánh `feat/US-26-glass-ui` (từ main 9f1f64f, sau chore luật + DESIGN.md v2.1).

## 0. Chuẩn bị
- [x] chore: CLAUDE.md luật nền trang trí, DESIGN.md mục "Kính và nền 3D (v2.1)", design-guard v2.1 — merge main 9f1f64f
- [x] Spec v2 `status: approved` (chủ dự án trả lời 5 câu hỏi, 2026-12-08)
- [x] Ảnh "trước": chụp Thư viện, Đối chiếu ở 1440×900 và 390×844 trên main → `docs/sprints/v1.2/evidence/before-*.png`
- [x] Project `glass-baseline` chụp `preview/` 2 trang × 2 khổ → `evidence/preview-*.png`

## 1. Unit (Vitest) — /tdd-cycle
- [x] S-26-11 – test unit tương phản (đỏ: `lib/contrast.ts` chưa có) → impl → refactor
- [x] S-26-3 – test unit so tệp với bàn giao (đỏ) → chép `AmbientBackground.tsx` (xanh)
- [x] S-26-10 – test unit fallback `PerformanceMonitor` — xanh ngay (hành vi đến từ tệp bàn giao chép ở S-26-3); WebGL lỗi → `BackdropBoundary` (đỏ → xanh trong AmbientShell.test)
- [x] S-26-X (localStorage), R-26-6/8 (công tắc 3 trạng thái) – test unit `AmbientShell` (đỏ) → impl → refactor

## 2. E2E (Playwright mock, swiftshader) — /e2e-from-spec US-26
- [x] Viết `e2e/US-26.spec.ts` + `e2e/support/ambient.ts`: S-26-1, 4, 5, 6, 7, 8, 10, 11 (quét màu), 12, E, L, X, B — chạy đỏ, commit `test(US-26)`

## 3. Code (xanh)
- [x] `app/page.tsx` → `app/(marketing)/page.tsx`; chạy US-23 (S-26-2) xanh, không cập nhật ảnh
- [x] `glass.css` vào `app/styles/`, `@import` trong `globals.css`; script nội tuyến `data-surface` trong root layout
- [x] `AmbientShell`, `AmbientToggles`, `lib/ambientPrefs.ts`; `app/(app)/layout.tsx` nav kính
- [x] `CourseHero` (glass/tint) + đổi lớp bề mặt 8 trang theo bảng Áp dụng; `ui.css` chữ nhấn → `accent-hover`
- [x] `qa-composer`, `qa-transcript` testid; kiểm hộp thoại ngoài kính (portal nếu cần)
- [x] S-26-1…12, E/L/X/B xanh
- [x] Sửa thêm khi chạy e2e: `key` tạo lại nền khi đổi chế độ; `PerformanceMonitor bounds [20, ∞)` (spec v5); kiểm WebGL đồng bộ trước khi gắn nền (S-26-10 chập chờn khi chạy cả bộ); US-23 spec v4 S-23-9
- Ghi chú: commit f7a7b5e (`test`) lỡ chứa luôn phần code giao diện 8 trang (đã stage từ trước); đã push nên không viết lại lịch sử. Thứ tự đỏ → xanh của e2e vẫn đúng (74772b9 đỏ trước).

## 4. Cổng
- [x] /design-guard (0 vi phạm chặn)
- [x] `make test` (backend + Vitest + eslint + tsc) xanh; `make e2e` (mock, gồm US-23 và test cũ) xanh: 143/143, 20,4 phút (US-26 7,2 phút); Vitest 65/65
- [x] So với `preview/` ở 1440×900 và 390×844; ảnh sau → `evidence/after-*.png`; chủ dự án duyệt → ảnh chuẩn hồi quy
- [x] Báo cáo: bảng Scenario → test, ảnh trước/sau, số `.glass` mỗi trang
- [ ] Commit + push nhánh, merge `--no-ff` vào main, push
