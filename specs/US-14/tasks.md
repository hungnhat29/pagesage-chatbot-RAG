# Tasks — US-14 (theo thứ tự TDD)

- [x] S-14-1/2/B – test unit `StudyPathServiceTest` (đỏ): khoảng trang, gom theo hạng 1, tách trong/ngoài danh sách đọc, cờ lệch, mục cuối → impl `StudyPathService` (xanh)
- [x] S-14-1/2/3/X – test contract `StudyPathContractTest` (đỏ) → V5 + repository + controller (xanh); spec v3 sửa dữ liệu fixture (slide Queues → 7.2)
- [x] S-14-2 – Vitest `slideRanges` (đỏ) → `lib/ranges.ts` (xanh)
- [x] S-14-2/3/E/L/X/B – e2e mock `US-14.spec.ts` (đỏ) → trang `study-path` + tab "Lộ trình ôn" (xanh)
- [x] Soát với DB thật môn 5 (2A-Stacks) theo "Cách demo" (khớp: 5 mục tr. 226–237, cờ 6.1.1/6.1.2/6.1.3, 15.1.1 ngoài phần đọc, slide 13; tick + tải lại trên Docker); design-guard; toàn bộ test xanh (backend 164, Vitest 15, e2e mock 74); commit + push nhánh `feat/US-14-study-path`, merge main
