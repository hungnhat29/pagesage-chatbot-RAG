---
id: US-26
title: Giao diện kính (liquid glass) trên nền 3D quả cầu mờ cho mọi trang trừ trang giới thiệu
sprint: Sau S3 (v1.2)
status: review       # draft → review → approved
version: 1
owner: Claude
reviewer: Chủ dự án
priority: Should
depends: US-23 (route group (app), landing `/`), DESIGN.md v2.1 (mục "Kính và nền 3D")
---

# US-26 — Giao diện kính trên nền 3D quả cầu mờ

## Bối cảnh
Là sinh viên dùng Giấy Ôn Tập hằng ngày, tôi muốn các trang làm việc (thư viện, giáo trình, đối chiếu, hỏi đáp…)
có cùng chất "sáng, mềm, có chiều sâu" như trang giới thiệu, nhưng chữ trong bảng, khung đọc và hội thoại vẫn
dễ đọc như nền đặc. Tôi cũng muốn tắt được nền chuyển động và chuyển sang mặt nền đặc khi cần tập trung.

US-26 không có trong `docs/backlog/Backlog-3-sprint.xlsx` (thêm sau S3 theo yêu cầu chủ dự án, 2026-12-07).
AC lấy từ `design/handoff/glass-ui/README.md` mục 2–4.

**Nguồn:**
- `design/handoff/glass-ui/README.md` (3 tầng bề mặt, bảng áp dụng từng trang, cấu trúc Next.js, test).
- Bản chuẩn mã: `design/handoff/glass-ui/src/AmbientBackground.tsx`, `src/glass.css`, `src/preview.tsx`.
- Bản chuẩn hình và hành vi: `design/handoff/glass-ui/preview/index.html` (Thư viện) và `?p=table` (Đối chiếu).
- `design/DESIGN.md` mục "Kính và nền 3D (v2.1)" (đã merge main 9f1f64f), `CLAUDE.md` luật cứng (đã sửa).
- `docs/research/Liquid glass và nền 3D cho UI.md` (lý do, nguồn, lỗi trình duyệt).
- Thiết kế từng màn: `design/claude-design/project/*.dc.html` (trừ `Landing.dc.html`).

**Cách demo khi xong:** mở `http://localhost:3000/courses` ở 1440×900: nền gradient kem → xanh có 7 quả cầu mờ trôi
chậm, thanh điều hướng là viên kính nổi có 2 công tắc. Mở một môn → tab Đối chiếu: đầu trang môn là kính, bảng nằm
trên mặt kem gần đặc. Bỏ tick "Nền chuyển động" → quả cầu đứng yên; tick "Mặt nền đặc" → mọi lớp thành kem đặc.
Tải lại trang → lựa chọn còn nguyên. Mở `/` → trang giới thiệu 3D như cũ, không có nền cầu.

## Định nghĩa dùng trong spec
- **Nhóm (app):** mọi route trong `frontend/app/(app)/`: `/courses`, `/courses/[id]`, `/courses/[id]/slides`,
  `/courses/[id]/alignment`, `/courses/[id]/discrepancy`, `/courses/[id]/qa`, `/courses/[id]/study-path`, `/results`
  (8 route). Môn dùng trong test: môn 5 của fixture mock (`e2e/fixtures/api`).
- **Nền:** phần tử `.amb-root` (`position: fixed`, `aria-hidden="true"`, `pointer-events: none`) chứa gradient CSS và,
  khi bật, đúng 1 `<canvas>` WebGL (`.amb-canvas`).
- **Khung tĩnh:** canvas vẫn có nhưng quả cầu ở vị trí t = 0 và không vẽ lại theo thời gian (`AmbientScene still`).
- **Ảnh canvas giống nhau / khác nhau:** so riêng phần tử `.amb-root` (ẩn `.app-content` khi chụp), tiêu chí như
  S-23-8: điểm lệch khi sai khác YIQ > 0,2; giống nhau khi số điểm lệch ≤ 1 %, khác nhau khi > 1 %.
- **Trường hợp xấu nhất (tương phản):** màu nền hiệu dụng `α·kem + (1−α)·C`, kem = `#FFFDF6` (tầng 2, 3) hoặc trắng
  `#FFFFFF` (tầng 1), C chạy qua mọi màu `a`/`b` của `ORBS`, bản tối 0,92× của chúng (hệ số sáng nhỏ nhất của shader)
  và 4 màu gradient `.amb-root` (#FBF1CF, #BFE3C6, #EEF4DF, #CFE8D2). α nhỏ nhất của mỗi tầng: `glass` 0,34;
  `tint` 0,85; `surface` 0,86; `surface-solid` 0,96.

## Requirement
- **R-26-1 (một nền, đúng chỗ):** Mỗi route trong nhóm (app) PHẢI có đúng 1 phần tử `.amb-root` nằm sau mọi nội dung
  (`z-index` 0, nội dung ở lớp `z-index` 1), `aria-hidden="true"`, `pointer-events: none`, và tối đa 1 `<canvas>` WebGL
  trên toàn trang. Trang `/` PHẢI không có `.amb-root` và giữ nguyên hình của US-23 (18 ảnh chuẩn S-23-8 vẫn đạt).
  Chuyển giữa các route trong nhóm (app) bằng liên kết PHẢI không tải lại trang và không tạo lại canvas.
- **R-26-2 (cấu trúc route):** Trang giới thiệu PHẢI nằm ở `app/(marketing)/page.tsx`, các route còn lại trong
  `app/(app)/` dùng `app/(app)/layout.tsx` bọc bằng `AmbientShell`. Chỉ có 1 root layout (`app/layout.tsx`). URL của
  9 trang (gồm `/`) không đổi.
- **R-26-3 (mã nền chép nguyên):** `components/ambient/AmbientBackground.tsx` PHẢI giống `src/AmbientBackground.tsx`
  của bàn giao (shader, `ORBS`, `flat`, `dpr [0.75, 1]`, `antialias: false`, `powerPreference: 'low-power'`,
  `frameloop="demand"` + nhịp 30 khung/giây, dừng khi tab ẩn, `PerformanceMonitor flipflops={3}`), chỉ khác dòng
  `'use client'` đã có sẵn. Không dùng `MeshTransmissionMaterial`, hậu kỳ DOF, khúc xạ SVG.
- **R-26-4 (3 tầng bề mặt theo trang):** Mỗi trang PHẢI dùng lớp `glass` / `tint` / `surface` / `surface-solid`
  đúng bảng "Áp dụng" bên dưới. Bảng dữ liệu, khung đọc tiểu mục, bản ghi hỏi đáp PHẢI nằm trong phần tử
  `surface-solid`.
- **R-26-5 (giới hạn kính):** Ở mọi trạng thái của mọi route trong nhóm (app), số phần tử `.glass` PHẢI ≤ 3; không
  phần tử `.glass` nào có tổ tiên là `.glass` hoặc có `filter`/`backdrop-filter` khác `none`. Hộp thoại, ngăn kéo
  trích dẫn, toast (`role="dialog"`, `position: fixed`) PHẢI không nằm trong `.glass`.
- **R-26-6 (công tắc "Nền chuyển động"):** Thanh điều hướng PHẢI có công tắc (checkbox có nhãn) "Nền chuyển động",
  mặc định bật. Tắt → nền thành khung tĩnh trong ≤ 1 s, không cần tải lại. Lựa chọn lưu ở `localStorage["ambient"]`
  (`{"motion":bool,"solid":bool}`) và được áp dụng ở lần tải sau trước khi canvas được tạo.
- **R-26-7 (công tắc "Mặt nền đặc"):** Thanh điều hướng PHẢI có công tắc "Mặt nền đặc", mặc định tắt. Bật →
  `<html data-surface="solid">`, mọi `.glass`, `.tint`, `.surface` có nền `#FFFDF6` (rgb(255, 253, 246)) và
  `backdrop-filter: none`. Lưu như R-26-6; khi tải lại, `data-surface` được đặt trước lần vẽ đầu tiên (script nội
  tuyến trong root layout), không nhấp nháy kính → đặc.
- **R-26-8 (giảm chuyển động):** Khi `prefers-reduced-motion: reduce`, nền PHẢI là khung tĩnh dù công tắc lưu gì;
  công tắc "Nền chuyển động" hiện ở trạng thái tắt, bị khóa (`disabled`) và có chú thích "Hệ thống đang bật giảm
  chuyển động". Bỏ reduce (không tải lại) → nền theo lựa chọn đã lưu.
- **R-26-9 (tắt nền cho trang có WebGL riêng):** `AmbientShell` PHẢI có chế độ `off` (chỉ gradient CSS, không canvas).
  Trang nào hiển thị canvas WebGL riêng (Bản đồ 3D, artboard `Alignment-Map`) PHẢI bật chế độ này để chỉ có 1 WebGL.
  *Hiện ứng dụng chưa có trang Bản đồ 3D* — xem Câu hỏi 2.
- **R-26-10 (máy yếu, không WebGL):** Khi `PerformanceMonitor` gọi `onFallback`, canvas PHẢI bị gỡ và chỉ còn gradient
  CSS `.amb-root`. Khi trình duyệt không tạo được WebGL, trang PHẢI hiện gradient CSS, nội dung dùng được, không có
  lỗi trang (`pageerror`).
- **R-26-11 (tương phản):** Trên trường hợp xấu nhất, `ink` #231B16, `text` #3B2F27, `muted` #6E5F53 và chữ nhấn
  #8E3B1F PHẢI đạt ≥ 4,5:1 trên `tint`, `surface`, `surface-solid`; trên `glass` chỉ `ink` và `text` được dùng và
  PHẢI đạt ≥ 4,5:1. Không phần tử nào trong nhóm (app) dùng #B5532F (rgb(181, 83, 47)) làm màu chữ.
- **R-26-12 (khớp bản chuẩn):** Ở 1440×900 và 390×844, trang Thư viện và trang Đối chiếu (nền tĩnh) PHẢI giống
  `preview/` về bố cục và lớp bề mặt (xem S-26-12 cho cách so).

### Áp dụng (từ README mục 2)

| Trang | `glass` | `tint` | `surface-solid` | Số `.glass` |
|---|---|---|---|---|
| Thư viện `/courses` | nav | khối tiêu đề + tạo môn, thẻ môn học | — | 1 |
| Giáo trình `/courses/[id]` | nav, đầu trang môn (tên + tab) | thẻ giáo trình, panel mục lục | khung đọc tiểu mục | 2 |
| Tài liệu phụ `/slides` | nav, đầu trang môn | danh sách bộ slide, lưới slide | — | 2 |
| Đối chiếu `/alignment` | nav, đầu trang môn | panel | bảng | 2 |
| Kiểm tra lệch `/discrepancy` | nav, đầu trang môn | thẻ mỗi chỗ lệch | 2 khung trích dẫn | 2 |
| Hỏi đáp `/qa` | nav, ô nhập câu hỏi | đầu trang môn, panel nguồn | bản ghi hội thoại | 2 |
| Lộ trình ôn `/study-path` | nav, đầu trang môn | thẻ buổi ôn, panel câu hỏi | — | 2 |
| Kết quả `/results` | nav | thẻ mỗi nhóm | bảng chỉ số | 1 |

Hộp thông tin nhỏ trong thẻ dùng `surface`. Pill/tab bên trong kính dùng `glass-inner`. Chữ trên `.glass` chỉ màu
`ink`/`text`: liên kết "← Thư viện môn học" và nhãn công tắc trên kính dùng `text` (khác `preview/`, nơi chúng dùng
`accent`/`muted` — xem DESIGN.md v2.1, tương phản 3,89:1 và 3,18:1 không đạt).

## Scenario
Mọi e2e chạy Chromium `--use-angle=swiftshader --enable-unsafe-swiftshader`, project `mock`, API giả lập. Cấu hình
chung của project `mock` là `reducedMotion: 'reduce'`; scenario nào cần chuyển động ghi rõ `no-preference`.

### S-26-1 (R-26-1, R-26-2) — Mỗi trang (app) có đúng 1 nền, trang `/` không có
- **Given** 1440×900, `localStorage` trống
- **When** lần lượt mở 8 route của nhóm (app) (môn 5)
- **Then** mỗi trang: `.amb-root` đếm = 1, có `aria-hidden="true"`, `getComputedStyle.pointerEvents` = `none`,
  `position` = `fixed`; số `canvas` trên trang ≤ 1; nội dung chính (`h1`) nằm trên nền (`elementFromPoint` tại tâm
  `h1` không phải `.amb-root` hay canvas).
- **When** mở `/` **Then** `.amb-root` đếm = 0; chỉ có canvas của cảnh US-23 (`canvas[data-r3f-scene]` hoặc
  `.gt-stage canvas`) = 1.
- **When** đứng ở `/courses`, đặt `window.__marker = 1`, bấm liên kết sang môn 5, rồi tab "Đối chiếu"
  **Then** `window.__marker` vẫn = 1 (không tải lại) và phần tử canvas nền là cùng một nút DOM (so bằng
  thuộc tính `data-amb-id` gán lúc đầu).

### S-26-2 (R-26-1) — Trang giới thiệu không đổi
- **Given** 18 ảnh chuẩn `e2e/US-23.spec.ts-snapshots/landing-*`
- **When** chạy lại `e2e/US-23.spec.ts` sau khi chuyển `app/page.tsx` → `app/(marketing)/page.tsx`
- **Then** toàn bộ 22 test US-23 xanh, không cập nhật ảnh chuẩn.

### S-26-3 (R-26-3) — Mã nền giống bàn giao
- **Given** `design/handoff/glass-ui/src/AmbientBackground.tsx`
- **When** chạy unit test so nội dung với `frontend/components/ambient/AmbientBackground.tsx` (bỏ khác biệt xuống dòng CRLF/LF)
- **Then** hai tệp giống nhau từng dòng.

### S-26-4 (R-26-4) — Bảng, khung đọc, hội thoại nằm trên `surface-solid`
- **Given** 1440×900, môn 5 có dữ liệu fixture
- **When** mở Đối chiếu **Then** `table` có tổ tiên gần nhất trong {`.glass`,`.tint`,`.surface`,`.surface-solid`} là `.surface-solid`.
- **When** mở Giáo trình và chọn tiểu mục 6.1.1 **Then** khung đọc tiểu mục (`data-testid="section-detail"`) có lớp `surface-solid`.
- **When** mở Hỏi đáp, gửi 1 câu (API giả lập trả lời) **Then** danh sách lượt hỏi đáp (`data-testid="qa-transcript"`)
  có lớp `surface-solid`, ô nhập (`data-testid="qa-composer"`) có lớp `glass`.
- **When** mở Kiểm tra lệch **Then** mỗi chỗ lệch là `.tint`, 2 khung trích dẫn trong đó là `.surface-solid`.
- **When** mở Kết quả **Then** bảng chỉ số nằm trong `.surface-solid`; mỗi nhóm là `.tint`.
- **When** mở Thư viện **Then** mỗi thẻ môn (`data-testid="course-card"`) có lớp `tint`, khối tiêu đề có lớp `tint`.

### S-26-5 (R-26-5) — Tối đa 3 kính, không lồng kính, hộp thoại ngoài kính
- **Given** 1440×900 và 390×844
- **When** mở từng route (app) ở trạng thái có dữ liệu; thêm các trạng thái: Đối chiếu đang mở chi tiết một slide,
  Hỏi đáp đang mở ngăn trích dẫn, Thư viện đang mở hộp thoại thay giáo trình (nếu route có)
- **Then** `document.querySelectorAll('.glass').length` ≤ 3 và bằng cột "Số `.glass`" của bảng Áp dụng; với mọi `.glass`,
  không tổ tiên nào là `.glass` hoặc có `backdrop-filter`/`filter` ≠ `none`; mọi `[role=dialog]` không có tổ tiên `.glass`.
  Ghi số `.glass` mỗi trang vào báo cáo.

### S-26-6 (R-26-6) — Tắt "Nền chuyển động" → khung tĩnh, lưu lại
- **Given** `reducedMotion: 'no-preference'`, 1440×900, `/courses`, canvas đã vẽ (chờ `.amb-canvas` có kích thước > 0)
- **When** chụp ảnh canvas 2 lần cách 1 000 ms **Then** hai ảnh khác nhau (nền đang trôi).
- **When** bỏ tick checkbox "Nền chuyển động", chờ 1 000 ms, chụp 2 lần cách 1 000 ms **Then** hai ảnh giống nhau.
- **When** tải lại trang **Then** checkbox vẫn bỏ tick, `localStorage["ambient"]` = `{"motion":false,"solid":false}`,
  và 2 ảnh cách 1 000 ms giống nhau.
- **When** tick lại **Then** trong ≤ 2 s, 2 ảnh cách 1 000 ms khác nhau.
- Bàn phím: Tab tới checkbox, nhấn Space đổi trạng thái (công tắc dùng được bằng bàn phím).

### S-26-7 (R-26-7) — "Mặt nền đặc"
- **Given** 1440×900, môn 5, tab Đối chiếu
- **When** tick "Mặt nền đặc"
- **Then** `document.documentElement.dataset.surface` = `solid`; mọi `.glass`, `.tint`, `.surface`:
  `backgroundColor` = `rgb(255, 253, 246)`, `backdropFilter` = `none`.
- **When** tải lại trang có chèn kiểm tra trước vẽ (`addInitScript` đọc `data-surface` ở `DOMContentLoaded`)
  **Then** giá trị đã là `solid` ở `DOMContentLoaded` (script nội tuyến chạy trước React).
- **When** bỏ tick **Then** `data-surface` rỗng và `.glass` có lại `backdropFilter` chứa `blur(16px)`.

### S-26-8 (R-26-8) — Giảm chuyển động
- **Given** `reducedMotion: 'reduce'`, `localStorage["ambient"]` = `{"motion":true,"solid":false}`
- **When** mở `/courses`, chờ canvas vẽ
- **Then** 2 ảnh canvas cách 1 000 ms giống nhau; checkbox "Nền chuyển động" không tick, `disabled`, có mô tả
  (`aria-describedby`) chứa "giảm chuyển động".
- **When** `page.emulateMedia({ reducedMotion: 'no-preference' })` (không tải lại)
  **Then** checkbox tick, bật được, và 2 ảnh cách 1 000 ms khác nhau.

### S-26-9 (R-26-9) — Chế độ `off`
- **Given** `AmbientShell off` (unit test, Vitest + Testing Library, `AmbientBackground` giả lập)
- **When** render **Then** có 1 `.amb-root`, không có phần tử `AmbientBackground`/canvas.
- **Given** e2e mọi route (app) **Then** số `canvas` WebGL trên trang ≤ 1 (đã gộp vào S-26-1).

### S-26-10 (R-26-10) — Máy yếu và không có WebGL
- **Given** unit test: `@react-three/fiber` `Canvas` và `@react-three/drei` `PerformanceMonitor` giả lập (giả lập gọi `onFallback`)
- **When** render `AmbientBackground mode="on"` rồi kích `onFallback`
- **Then** `.amb-root` còn, phần tử canvas giả không còn.
- **Given** e2e, `addInitScript` làm `HTMLCanvasElement.prototype.getContext` trả `null` cho `webgl`/`webgl2` (như S-23-X1)
- **When** mở `/courses` và Đối chiếu môn 5
- **Then** `.amb-root` hiện, có gradient (`backgroundImage` chứa `linear-gradient`), không có canvas, `h1` hiện,
  bấm được tab "Hỏi đáp", và `pageerror` rỗng.

### S-26-11 (R-26-11) — Tương phản trường hợp xấu nhất (unit, Vitest)
- **Given** bảng tầng `{glass: trắng α 0,34, chữ cho phép [ink, text]}`, `{tint: kem α 0,85, [ink, text, muted, #8E3B1F]}`,
  `{surface: 0,86, …}`, `{surface-solid: 0,96, …}`; màu C như mục Định nghĩa (lấy từ `ORBS` import trực tiếp)
- **When** tính tỉ lệ WCAG 2.x cho mọi (tầng, chữ cho phép, C)
- **Then** mọi tỉ lệ ≥ 4,5. Kỳ vọng tham chiếu (DESIGN.md v2.1): nhỏ nhất `muted` trên `tint` 5,26; `#8E3B1F` trên `tint` 6,44;
  `text` trên `glass` 6,71.
- **And** test chặn: `muted` và `#8E3B1F` trên `glass` < 4,5 (3,18 / 3,89) — xác nhận lý do cấm, nếu ai đổi α kính thì test báo.
- **Given** e2e 8 route (app) **When** quét `getComputedStyle(el).color` của mọi phần tử có chữ
  **Then** không phần tử nào có màu `rgb(181, 83, 47)`; mọi phần tử có chữ bên trong `.glass` có màu ink hoặc text
  (trừ chữ trắng trên nút nền `accent`/`ink` và nhãn trạng thái có nền riêng).

### S-26-12 (R-26-12) — Ảnh đối chiếu với `preview/`
- Nội dung `preview/` là dữ liệu mẫu (3 môn, 6 dòng bảng, nút "Mở môn học" trên nav), khác dữ liệu fixture, nên
  **không so điểm ảnh app ↔ preview** (khác hẳn S-23-8). Cách so:
  1. Project `glass-baseline` (chạy tay, như `landing-baseline`) chụp `preview/index.html` và `?p=table` ở 1440×900
     và 390×844 với nền tĩnh → `docs/sprints/v1.2/evidence/preview-*.png`.
  2. Test `S-26-12` chụp app (Thư viện, Đối chiếu môn 5, `reducedMotion: reduce`) cùng 2 khổ → `app-*.png`, và kiểm
     bằng số những gì phải giống bản chuẩn: nav là viên kính (`border-radius` ≥ 20 px ở 390, 9999 px ở 1440),
     cách mép trên 16 px; khung nội dung rộng tối đa 1240 px; thẻ môn bo 24 px; lưới thẻ 3 cột ở 1440, 1 cột ở 390;
     bảng Đối chiếu nằm trong `.surface-solid` bo 16 px, cuộn ngang được ở 390 (không tràn trang:
     `document.documentElement.scrollWidth` = 390).
  3. Ảnh app sau khi chủ dự án duyệt cạnh ảnh preview trở thành ảnh chuẩn hồi quy `toHaveScreenshot`
     (`maxDiffPixelRatio: 0.01`).
- Ảnh trước/sau (giao diện v2 hiện tại ↔ v2.1) lưu cùng thư mục cho báo cáo.

### Trạng thái bắt buộc
- **S-26-E (rỗng):** Thư viện chưa có môn (fixture rỗng) → khối tiêu đề `tint` + trạng thái rỗng hiện trên nền, vẫn
  đúng 1 `.amb-root`, 1 `.glass`. Hỏi đáp chưa có lượt → khung `surface-solid` hiện trạng thái rỗng `qa-empty`.
- **S-26-L (đang tải):** Trong lúc chờ API (giả lập trễ 2 s), skeleton của trang nằm trên nền; nền đã có gradient
  ngay từ lần vẽ đầu (`.amb-root` có trong HTML máy chủ trả về, trước khi JS chạy — canvas tải sau qua `dynamic(ssr:false)`).
- **S-26-X (lỗi):** API trả 500 → thông báo `page-error` (`notice-error`) hiện trên nền, đọc được (`notice-error` có
  nền đặc riêng). Không WebGL / máy yếu → S-26-10. `localStorage` hỏng (`"ambient"` = `"{x"`) hoặc bị chặn (ném lỗi)
  → dùng mặc định (chuyển động bật, nền không đặc), không `pageerror`.
- **S-26-B (biên):** 390×844: nav kính vẫn chứa 2 công tắc (xuống dòng thứ hai trong viên kính, không ẩn như `preview/`
  — xem Câu hỏi 3), không tràn ngang; tab ẩn (`visibilityState = hidden`) → không vẽ khung mới (Ticker bỏ qua);
  Hỏi đáp có 30 lượt → chỉ ô nhập và nav là `.glass`, bản ghi cuộn trong `surface-solid`.

## Đo bằng eval (không phải unit test)
- Không áp dụng (không gọi LLM, không đổi `eval/thresholds.yaml`).
- Hiệu năng ghi nhận khi nghiệm thu (không phải ngưỡng chặn): FPS trang Đối chiếu khi cuộn trên Chrome và Firefox máy
  dev (Performance panel), so bật/tắt nền.

## Ngoài phạm vi
- Trang giới thiệu `/` (US-23): không đổi hình, không thêm nền cầu.
- Trang Bản đồ 3D (artboard `Alignment-Map`): chưa có trong ứng dụng, US-26 không xây (chỉ chuẩn bị chế độ `off`).
- Chế độ tối, `prefers-reduced-transparency` riêng ngoài CSS có sẵn trong `glass.css`.
- `MeshTransmissionMaterial`, hậu kỳ DOF, khúc xạ SVG `feDisplacementMap`.
- Đổi nội dung, luồng hay API của các trang (chỉ đổi lớp bề mặt, thanh điều hướng, công tắc).

## Câu hỏi cho chủ dự án (cần trả lời khi duyệt)
1. **Chữ trên kính:** tính tương phản cho thấy `muted` (3,18:1) và `#8E3B1F` (3,89:1) không đạt trên `glass` ở chỗ kính
   mỏng nhất (34 %) đè quả cầu xanh tối. Spec chọn: chữ trên kính chỉ dùng `ink`/`text`, giữ nguyên `glass.css`
   (liên kết quay lại và nhãn công tắc thành màu `text`). Phương án khác: tăng độ đục kính lên ≥ 68 % (đổi `glass.css`).
2. **Bản đồ 3D:** ứng dụng chưa có trang này. Spec chỉ làm chế độ `off` + test đơn vị, và e2e kiểm "≤ 1 canvas" trên mọi
   route. Đồng ý không xây trang Bản đồ 3D trong US-26?
3. **Màn hẹp:** `preview/` ẩn liên kết và 2 công tắc khi ≤ 760 px. Ứng dụng thật cần liên kết để điều hướng và WCAG 2.2.2
   cần nút dừng ở mọi khổ, nên spec giữ chúng và cho xuống dòng trong viên kính (bo 20 px). Đồng ý?
4. **Giảm chuyển động:** spec khóa công tắc "Nền chuyển động" khi hệ thống bật reduce (R-26-8). Đồng ý, hay cho phép
   người dùng bật chuyển động dù hệ thống bật reduce?
5. **So ảnh:** vì dữ liệu khác nhau, spec không so điểm ảnh app ↔ preview (S-26-12) mà kiểm số đo bố cục + ảnh đặt cạnh
   nhau để chủ dự án duyệt. Đồng ý?

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | 2026-12-07 | Tạo mới từ `design/handoff/glass-ui/README.md` mục 2–4 | (chờ) |
