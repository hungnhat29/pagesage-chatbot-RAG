# Plan — US-26 Giao diện kính + nền cầu mờ

## Hợp đồng API
Không đổi API, không đổi backend. Các trang vẫn gọi đúng những endpoint đã có (US-01…US-25).

## Dữ liệu
- Không migration. Trạng thái người dùng chỉ ở trình duyệt: `localStorage["ambient"] = {"motion": boolean, "solid": boolean}`.

## Frontend

### Cấu trúc route (R-26-2)
```
frontend/app/
  layout.tsx                  # root layout duy nhất: html (suppressHydrationWarning), body, font, globals.css
                              #   + <script> nội tuyến đặt html[data-surface] từ localStorage trước lần vẽ đầu (R-26-7)
  (marketing)/page.tsx        # chuyển từ app/page.tsx (US-23), không đổi nội dung
  (app)/layout.tsx            # <AmbientShell> + nav kính + <main className="app-content">
  (app)/courses/...           # giữ nguyên vị trí
  (app)/results/page.tsx
  styles/glass.css            # chép từ design/handoff/glass-ui/src/glass.css, @import trong globals.css;
                              #   khác bàn giao 1 chỗ: gradient .glass 44 % → 20 % (quyết định 1)
```
- `<body className="page-bg">` giữ nguyên vì landing cần nền cũ; trong (app), `.amb-root` (fixed) phủ lên `page-bg`.

### Component mới
| Tệp | Nội dung |
|---|---|
| `components/ambient/AmbientBackground.tsx` | Chép nguyên bàn giao (S-26-3). |
| `components/ambient/AmbientShell.tsx` | Theo mẫu README mục 3, thêm: (a) chỉ render `AmbientBackground` sau khi đọc xong `localStorage` (`ready`) để không trôi rồi mới dừng; (b) `AmbientErrorBoundary` bọc nền — WebGL lỗi thì thay bằng `<div className="amb-root" aria-hidden>`; (c) `try/catch` khi đọc/ghi `localStorage` (S-26-X); (d) `motion` 3 trạng thái (`null` = theo hệ thống): truyền cho `AmbientBackground` `reduced={false}` và `mode = (motion ?? !reducedOS) ? 'on' : 'still'` để lựa chọn người dùng thắng reduce (R-26-8 v2) mà không sửa tệp bàn giao; (e) gán `data-amb-id` cho canvas để test S-26-1. Context `useAmbient()` → `{ motion, effectiveMotion, solid, set }`. Không có prop `off` (quyết định 2). |
| `components/ambient/AmbientToggles.tsx` | 2 checkbox có nhãn "Nền chuyển động" (checked = `effectiveMotion`, luôn bấm được), "Mặt nền đặc" (`role="group" aria-label="Hiển thị nền"`). `data-testid="ambient-motion"`, `"ambient-solid"`. |
| `lib/ambientPrefs.ts` | `readPrefs()`/`writePrefs()` an toàn lỗi; dùng chung cho script nội tuyến (chuỗi nhỏ) và shell. |
| `lib/contrast.ts` | `ratio()`, `over()`, `worstCase(layer, text)` cho S-26-11 (dùng lại được trong design-guard). |

### Nav (R-26-6, R-26-7, S-26-B)
- `app/(app)/layout.tsx`: `<header className="g-nav glass">` (viên kính `rounded-full` ở ≥ 761 px, bo 20 px và xuống
  dòng ở ≤ 760 px) chứa logo, `MainNav`, `AmbientToggles`. Sticky `top: 16px`.
- `MainNav`: liên kết giữ `aria-current`; mục đang chọn nền `ink` chữ trắng (như `.links .on` của preview).

### Lớp bề mặt theo trang (R-26-4, bảng Áp dụng trong spec)
| Trang (tệp) | Đổi |
|---|---|
| `courses/page.tsx` | khối tiêu đề + form tạo môn → `tint`; `course-card` `.card` → `tint` (bo 24), hộp nguồn trong thẻ → `surface` |
| `courses/[id]/page.tsx` | `CourseHeader` + `CourseTabs` gói trong `CourseHero` `glass` (tab dùng `glass-inner`); `document-card`, panel mục lục → `tint`; `section-detail` → `surface-solid` |
| `slides/page.tsx` | đầu trang `glass`; danh sách bộ slide, lưới slide → `tint` |
| `alignment/page.tsx` | đầu trang `glass`; panel → `tint`; `table` trong `surface-solid table-wrap` |
| `discrepancy/page.tsx` | đầu trang `glass`; mỗi chỗ lệch `tint`; 2 `quote-box` → `surface-solid` |
| `qa/page.tsx` | đầu trang `tint` (không kính, giữ 2 kính); ô nhập `glass` (`qa-composer`, mới); bản ghi `surface-solid` (`qa-transcript`, mới); panel nguồn `tint` |
| `study-path/page.tsx` | đầu trang `glass`; thẻ buổi ôn, panel câu hỏi → `tint` |
| `results/page.tsx` | mỗi nhóm `tint`; bảng chỉ số trong `surface-solid` |

- `CourseHero` (mới, `components/CourseHero.tsx`): `variant="glass" | "tint"`, gộp `CourseHeader` + `CourseTabs`.
- Chữ màu nhấn: `.t-eyebrow`, `.back-link`, `.btn-link`, `.nav-link:hover` trong `ui.css` đổi từ `--color-accent` sang
  `--color-accent-hover` (#8E3B1F). Trong `.glass`: `.back-link` và nhãn công tắc dùng `--color-text` (R-26-11).
- Hộp thoại (`ReplaceDialog`, `CitationDrawer`) đã là `position: fixed` ngoài vùng đầu trang; kiểm S-26-5, nếu nằm
  trong `.glass` thì đưa qua `createPortal(document.body)`.

### Token
- Chỉ dùng token đã có trong `tokens.css` và `glass.css` (DESIGN.md v2.1). Không thêm màu/bóng mới.

## Test
| Scenario | Loại | Tệp |
|---|---|---|
| S-26-3 | unit | `frontend/components/ambient/AmbientBackground.handoff.test.ts` |
| S-26-X (localStorage hỏng), R-26-6/8 (công tắc 3 trạng thái) | unit | `frontend/components/ambient/AmbientShell.test.tsx` |
| S-26-10 (fallback) | unit | `frontend/components/ambient/AmbientBackground.test.tsx` (giả lập fiber/drei) |
| S-26-11 (tính) | unit | `frontend/lib/contrast.test.ts` |
| S-26-1, 2 (US-23 có sẵn), 4, 5, 6, 7, 8, 10 (e2e), 11 (quét màu), 12, E, L, X, B | e2e mock | `frontend/e2e/US-26.spec.ts`, hỗ trợ `e2e/support/ambient.ts` |
| S-26-12 ảnh preview | chạy tay | `frontend/e2e/glass.baseline.ts`, project `glass-baseline` |

Ghi chú test:
- `playwright.config.ts` đặt `reducedMotion: 'reduce'` chung → S-26-6 và nửa sau S-26-8 dùng `test.use({ reducedMotion: 'no-preference' })` / `emulateMedia`.
- Ảnh canvas: `locator('.amb-root').screenshot()` sau khi ẩn `.app-content` (`visibility: hidden`), so bằng hàm tỉ lệ điểm lệch
  kiểu pixelmatch có sẵn ở `e2e/support/landing3d.ts` (US-23), ngưỡng YIQ 0,2, tỉ lệ 1 %.
- Test hiện có dựa vào `.card`, `.nav-bar` (nếu có) sẽ được cập nhật trong cùng commit `test(US-26)` và ghi rõ lý do.

## Rủi ro
- **Thời gian e2e:** swiftshader vẽ nền ở mọi test (app) → bộ 99 test mock có thể chậm thêm. Giảm: `reducedMotion: reduce`
  chung (khung tĩnh, Ticker không chạy), canvas `dpr ≤ 1`. Đo trước/sau, ghi vào báo cáo.
- **Blur + canvas động tốn GPU** (Firefox ~2× Chrome): giới hạn 3 kính; đo FPS khi nghiệm thu.
- **Lồng `backdrop-filter`** (WebKit/Firefox) và `position: fixed` trong kính: chặn bằng S-26-5.
- **Hydration:** `data-surface` đặt bởi script trước React → `suppressHydrationWarning` trên `<html>`.
- **Next 16 route group:** chuyển `app/page.tsx` vào `(marketing)` không đổi URL; kiểm bằng S-26-2 (US-23 xanh).
