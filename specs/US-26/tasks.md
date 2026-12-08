# Tasks — US-26 (theo thứ tự TDD)

Nhánh `feat/US-26-glass-ui` (từ main 9f1f64f, sau chore luật + DESIGN.md v2.1).

## 0. Chuẩn bị
- [x] chore: CLAUDE.md luật nền trang trí, DESIGN.md mục "Kính và nền 3D (v2.1)", design-guard v2.1 — merge main 9f1f64f
- [x] Spec v2 `status: approved` (chủ dự án trả lời 5 câu hỏi, 2026-12-08)
- [ ] Ảnh "trước": chụp Thư viện, Đối chiếu ở 1440×900 và 390×844 trên main → `docs/sprints/v1.2/evidence/before-*.png`
- [ ] Project `glass-baseline` chụp `preview/` 2 trang × 2 khổ → `evidence/preview-*.png`

## 1. Unit (Vitest) — /tdd-cycle
- [x] S-26-11 – test unit tương phản (đỏ: `lib/contrast.ts` chưa có) → impl → refactor
- [x] S-26-3 – test unit so tệp với bàn giao (đỏ) → chép `AmbientBackground.tsx` (xanh)
- [x] S-26-10 – test unit fallback `PerformanceMonitor` — xanh ngay (hành vi đến từ tệp bàn giao chép ở S-26-3); WebGL lỗi → `BackdropBoundary` (đỏ → xanh trong AmbientShell.test)
- [x] S-26-X (localStorage), R-26-6/8 (công tắc 3 trạng thái) – test unit `AmbientShell` (đỏ) → impl → refactor

## 2. E2E (Playwright mock, swiftshader) — /e2e-from-spec US-26
- [ ] Viết `e2e/US-26.spec.ts` + `e2e/support/ambient.ts`: S-26-1, 4, 5, 6, 7, 8, 10, 11 (quét màu), 12, E, L, X, B — chạy đỏ, commit `test(US-26)`

## 3. Code (xanh)
- [ ] `app/page.tsx` → `app/(marketing)/page.tsx`; chạy US-23 (S-26-2) xanh, không cập nhật ảnh
- [ ] `glass.css` vào `app/styles/`, `@import` trong `globals.css`; script nội tuyến `data-surface` trong root layout
- [ ] `AmbientShell`, `AmbientToggles`, `lib/ambientPrefs.ts`; `app/(app)/layout.tsx` nav kính
- [ ] `CourseHero` (glass/tint) + đổi lớp bề mặt 8 trang theo bảng Áp dụng; `ui.css` chữ nhấn → `accent-hover`
- [ ] `qa-composer`, `qa-transcript` testid; kiểm hộp thoại ngoài kính (portal nếu cần)
- [ ] S-26-1…12, E/L/X/B xanh

## 4. Cổng
- [ ] /design-guard (0 vi phạm chặn)
- [ ] `make test` (backend + Vitest + eslint + tsc) xanh; `make e2e` (mock, gồm US-23 và test cũ) xanh; ghi thời gian chạy trước/sau
- [ ] So với `preview/` ở 1440×900 và 390×844; ảnh sau → `evidence/after-*.png`; chủ dự án duyệt → ảnh chuẩn hồi quy
- [ ] Báo cáo: bảng Scenario → test, ảnh trước/sau, số `.glass` mỗi trang
- [ ] Commit + push nhánh, merge `--no-ff` vào main, push
