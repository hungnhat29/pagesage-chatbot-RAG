# Tasks — US-23 (theo thứ tự TDD)

- [ ] Spec approved; nhánh `feat/US-23-landing-3d` từ `main`; US-22 spec v5 (R-22-6 → US-23); `CLAUDE.md`, DESIGN.md (Motion), design-guard theo quyết định câu hỏi mở
- [ ] Cấu hình Playwright swiftshader; xác nhận WebGL tạo được trong Chromium test (test mồi `getContext('webgl2') !== null`)
- [ ] S-23-8 – sinh ảnh chuẩn 3 khổ × 6 bước từ `preview/index.html` (font `@fontsource`); nếu chọn phương án A thì build lại preview với dữ liệu đã sửa trước
- [ ] S-23-1/2/3/4/5/6/7/8/9/E/L/X1/X2/B – e2e mock `US-23.spec.ts` (đỏ: trang `/` còn là landing CSS phẳng)
- [ ] Cài three@0.185.1, @react-three/fiber@9.7.0, @react-three/drei@10.7.8, -D @types/three@0.185.4
- [ ] Chép `src/` → `components/landing3d/` (giữ nguyên StoryWorld, data, logic cuộn/camera); `'use client'`; `styles.ts` → `StoryLanding.module.css` theo token; href theo route; font vào `public/fonts/`
- [ ] Route group `(app)` cho `courses/`, `results/`; `app/page.tsx` dynamic `ssr: false` + `loading` (S-23-L) → e2e US-23 xanh
- [ ] Sửa test US-22 theo spec v5 (S-22-2/L/3/4); toàn bộ e2e mock, Vitest, tsc, eslint xanh
- [ ] `/design-guard`; `make test`, `make e2e` xanh; Docker build + `@demo` live 1 lượt
- [ ] So bằng mắt với `preview/index.html` ở 1440×900, 2200×1200, 390×844 (6 bước); ảnh vào `docs/sprints/v1.1/evidence/`
- [ ] Commit + push nhánh; cổng 9.2; merge `--no-ff` vào `main`
