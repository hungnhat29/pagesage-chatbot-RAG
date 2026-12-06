# Plan — US-22

## Thay đổi đường dẫn
- `/` → landing (`app/page.tsx`); thư viện chuyển `app/courses/page.tsx`. `MainNav` "Thư viện môn học" → `/courses`; `CourseHeader` "← Thư viện môn học" → `/courses`; logo → `/`.
- e2e cũ: `page.goto("/")` của thư viện → `/courses` (US-01, US-11/06/12 @live, US-19). Spec US-01 ghi lịch sử.

## Landing (artboard Landing, không canvas)
- `story-step` ×6 (`data-step`), `story-stat` (số lớn `t-stat`, `story-tag`, bảng khóa/giá trị), `story-timeline` (6 nút, `aria-current="step"`), minh họa phẳng `stage-art` (CSS, `aria-hidden`), 3 `feature`, khối CTA. IntersectionObserver đổi bước; bấm timeline → `scrollIntoView` (giảm chuyển động khi `prefers-reduced-motion`).

## Kịch bản demo
- `docs/DEMO.md`: 9 bước, câu nói, thời gian, phương án dự phòng, dựng môn demo (seed + đối chiếu + rà soát), dump/khôi phục.
- `e2e/US-22.spec.ts`: giả lập (mock) 3 khổ 375/768/1440 + `@demo @live` trên môn dựng sẵn (`DEMO_COURSE`).
- `e2e/support/layout.ts`: `expectNoHorizontalOverflow(page)`, gom lỗi console.

## Tài liệu
- README: dựng lại, demo, benchmark (`make eval-*`, `results`), Giới hạn.
