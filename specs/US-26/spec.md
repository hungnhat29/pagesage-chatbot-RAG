---
id: US-26
title: Giao diện kính (liquid glass) trên nền 3D quả cầu mờ cho mọi trang trừ trang giới thiệu
sprint: Sau S3 (v1.2)
status: approved     # draft → review → approved
version: 5
owner: Claude
reviewer: Chủ dự án (duyệt 2026-12-08 qua trả lời 5 câu hỏi của v1)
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
  (8 route). Môn dùng trong test: môn 1 của fixture mock `course-with-slides` (`e2e/fixtures/api`, như kịch bản demo US-22).
- **Nền:** phần tử `.amb-root` (`position: fixed`, `aria-hidden="true"`, `pointer-events: none`) chứa gradient CSS và,
  khi bật, đúng 1 `<canvas>` WebGL (`.amb-canvas`).
- **Khung tĩnh:** canvas vẫn có nhưng quả cầu ở vị trí t = 0 và không vẽ lại theo thời gian (`AmbientScene still`).
- **Ảnh canvas giống nhau / khác nhau (v4):** so riêng phần tử `.amb-root` (ẩn `.app-content` khi chụp); điểm lệch khi
  sai khác YIQ > 0,2 (như S-23-8). **Giống nhau (đứng yên)** khi số điểm lệch ≤ 0,01 %; **khác nhau (đang trôi)** khi
  > 0,1 %. Không dùng mốc 1 % của US-23: quả cầu trôi chậm và mép mờ, đo trên swiftshader 1440×900 được 0,30 % sau
  1 000 ms khi đang trôi và đúng 0 khi đứng yên (2026-12-08).
- **Trường hợp xấu nhất (tương phản):** màu nền hiệu dụng `α·kem + (1−α)·C`, kem = `#FFFDF6` (tầng 2, 3) hoặc trắng
  `#FFFFFF` (tầng 1; C tính cả khi đã qua `saturate(1.4)` của kính, lấy giá trị nhỏ hơn), C chạy qua mọi màu `a`/`b` của `ORBS`, bản tối 0,92× của chúng (hệ số sáng nhỏ nhất của shader)
  và 4 màu gradient `.amb-root` (#FBF1CF, #BFE3C6, #EEF4DF, #CFE8D2). α nhỏ nhất của mỗi tầng: `glass` 0,20 (v2: kính trong hơn, gradient trắng 44 % → 20 %);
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
  `frameloop="demand"` + nhịp 30 khung/giây, dừng khi tab ẩn, `PerformanceMonitor flipflops={3}`), **chỉ khác 1 dòng**:
  `PerformanceMonitor` thêm `bounds={() => [20, Infinity]}` (v5). Lý do: drei tăng `flipped` ở mọi lần đánh giá
  giảm/tăng, ngưỡng mặc định [40, 60] (màn 60 Hz) hoặc [60, 100] (≥ 100 Hz) luôn cao hơn nhịp 30 khung/giây của bàn giao →
  4 lần "giảm" ≈ 10 s → `onFallback` trên **mọi** máy (đo trên swiftshader: canvas mất sau 8–10 s). Với [20, ∞): chỉ máy
  không giữ nổi 20 khung/giây mới về nền CSS. Không dùng `MeshTransmissionMaterial`, hậu kỳ DOF, khúc xạ SVG.
- **R-26-4 (3 tầng bề mặt theo trang):** Mỗi trang PHẢI dùng lớp `glass` / `tint` / `surface` / `surface-solid`
  đúng bảng "Áp dụng" bên dưới. Bảng dữ liệu, khung đọc tiểu mục, bản ghi hỏi đáp PHẢI nằm trong phần tử
  `surface-solid`.
- **R-26-5 (giới hạn kính):** Ở mọi trạng thái của mọi route trong nhóm (app), số phần tử `.glass` PHẢI ≤ 3; không
  phần tử `.glass` nào có tổ tiên là `.glass` hoặc có `filter`/`backdrop-filter` khác `none`. Hộp thoại, ngăn kéo
  trích dẫn, toast (`role="dialog"`, `position: fixed`) PHẢI không nằm trong `.glass`.
- **R-26-6 (công tắc "Nền chuyển động"):** Thanh điều hướng PHẢI có công tắc (checkbox có nhãn) "Nền chuyển động".
  Khi người dùng chưa chọn, công tắc theo hệ thống (bật nếu không có `prefers-reduced-motion: reduce`). Tắt → nền thành
  khung tĩnh trong ≤ 1 s, không cần tải lại. Lựa chọn lưu ở `localStorage["ambient"]`
  (`{"motion":true|false|null,"solid":bool}`, `null` = theo hệ thống) và được áp dụng ở lần tải sau trước khi canvas
  được tạo.
- **R-26-7 (công tắc "Mặt nền đặc"):** Thanh điều hướng PHẢI có công tắc "Mặt nền đặc", mặc định tắt. Bật →
  `<html data-surface="solid">`, mọi `.glass`, `.tint`, `.surface` có nền `#FFFDF6` (rgb(255, 253, 246)) và
  `backdrop-filter: none`. Lưu như R-26-6; khi tải lại, `data-surface` được đặt trước lần vẽ đầu tiên (script nội
  tuyến trong root layout), không nhấp nháy kính → đặc.
- **R-26-8 (giảm chuyển động, người dùng tự bật được):** Khi `prefers-reduced-motion: reduce` và người dùng chưa chọn
  (`motion` = `null`), nền PHẢI là khung tĩnh và công tắc "Nền chuyển động" hiện tắt nhưng vẫn bấm được. Người dùng tick
  → nền chuyển động, lưu `motion: true`, và lần tải sau vẫn chuyển động dù hệ thống bật reduce. Lựa chọn rõ của người
  dùng (`true`/`false`) luôn thắng cài đặt hệ thống.
- **R-26-9:** *(bỏ ở v2 — chủ dự án bỏ qua Bản đồ 3D; ứng dụng chưa có trang WebGL riêng. Giới hạn "tối đa 1 canvas
  WebGL mỗi trang" vẫn kiểm ở S-26-1.)*
- **R-26-10 (máy yếu, không WebGL):** Khi `PerformanceMonitor` gọi `onFallback`, canvas PHẢI bị gỡ và chỉ còn gradient
  CSS `.amb-root`. Khi trình duyệt không tạo được WebGL, trang PHẢI hiện gradient CSS, nội dung dùng được, không có
  lỗi trang (`pageerror`).
- **R-26-11 (tương phản):** Trên trường hợp xấu nhất, `ink` #231B16, `text` #3B2F27, `muted` #6E5F53 và chữ nhấn
  #8E3B1F PHẢI đạt ≥ 4,5:1 trên `tint`, `surface`, `surface-solid`; trên `glass` (α 0,20) chỉ `ink` và `text` được
  dùng và PHẢI đạt ≥ 4,5:1. Chữ nằm thẳng trên nền (không thuộc bề mặt nào, không có nền riêng) cũng chỉ được
  `ink`/`text` (α 0: 5,92 / 4,53:1; `muted` chỉ 2,14:1). Không phần tử nào trong nhóm (app) dùng #B5532F
  (rgb(181, 83, 47)) làm màu chữ.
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
- **When** lần lượt mở 8 route của nhóm (app) (môn 1)
- **Then** mỗi trang: `.amb-root` đếm = 1, có `aria-hidden="true"`, `getComputedStyle.pointerEvents` = `none`,
  `position` = `fixed`; số `canvas` trên trang ≤ 1; nội dung chính (`h1`) nằm trên nền (`elementFromPoint` tại tâm
  `h1` không phải `.amb-root` hay canvas).
- **When** mở `/` **Then** `.amb-root` đếm = 0; chỉ có canvas của cảnh US-23 (`canvas[data-r3f-scene]` hoặc
  `.gt-stage canvas`) = 1.
- **When** đứng ở `/courses`, đặt `window.__marker = 1` và gắn thuộc tính `data-amb-id` lên canvas nền, bấm liên kết sang
  môn 1, rồi tab "Đối chiếu"
  **Then** `window.__marker` vẫn = 1 (không tải lại) và canvas nền vẫn mang `data-amb-id` đã gắn (cùng một nút DOM).

### S-26-2 (R-26-1) — Trang giới thiệu không đổi
- **Given** 18 ảnh chuẩn `e2e/US-23.spec.ts-snapshots/landing-*`
- **When** chạy lại `e2e/US-23.spec.ts` sau khi chuyển `app/page.tsx` → `app/(marketing)/page.tsx`
- **Then** toàn bộ 22 test US-23 xanh, không cập nhật ảnh chuẩn.

### S-26-3 (R-26-3) — Mã nền giống bàn giao
- **Given** `design/handoff/glass-ui/src/AmbientBackground.tsx`
- **When** chạy unit test so nội dung với `frontend/components/ambient/AmbientBackground.tsx` (bỏ khác biệt xuống dòng CRLF/LF)
- **Then** hai tệp giống nhau từng dòng, trừ đúng dòng `<PerformanceMonitor …>` (thêm `bounds={() => [20, Infinity]}`).
- **And** (unit, `PerformanceMonitor` giả lập) `bounds(60)` và `bounds(120)` có cận dưới ≤ 24 (80 % của 30) và cận trên > 30
  (nhịp 30 khung/giây đều đặn không bị tính là giảm hay tăng).

### S-26-4 (R-26-4) — Bảng, khung đọc, hội thoại nằm trên `surface-solid`
- **Given** 1440×900, môn 1 có dữ liệu fixture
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
- **When** tick lại **Then** đo ngay sau đó, 2 ảnh cách 1 000 ms khác nhau (không đo mốc ≤ 2 s: trên swiftshader mỗi lần
  chụp 2 ảnh mất 6–8 s).
- **And** (v5) để nền chạy 15 s liền (không chụp ảnh) → vẫn còn 1 canvas trong `.amb-root` (không tự rơi về nền CSS).
- Bàn phím: Tab tới checkbox, nhấn Space đổi trạng thái (công tắc dùng được bằng bàn phím).

### S-26-7 (R-26-7) — "Mặt nền đặc"
- **Given** 1440×900, môn 1, tab Đối chiếu
- **When** tick "Mặt nền đặc"
- **Then** `document.documentElement.dataset.surface` = `solid`; mọi `.glass`, `.tint`, `.surface`:
  `backgroundColor` = `rgb(255, 253, 246)`, `backdropFilter` = `none`.
- **When** tải lại trang có chèn kiểm tra trước vẽ (`addInitScript` đọc `data-surface` ở `DOMContentLoaded`)
  **Then** giá trị đã là `solid` ở `DOMContentLoaded` (script nội tuyến chạy trước React).
- **When** bỏ tick **Then** `data-surface` rỗng và `.glass` có lại `backdropFilter` chứa `blur(16px)`.

### S-26-8 (R-26-8) — Giảm chuyển động, người dùng tự bật
- **Given** `reducedMotion: 'reduce'`, `localStorage` trống
- **When** mở `/courses`, chờ canvas vẽ
- **Then** 2 ảnh canvas cách 1 000 ms giống nhau; checkbox "Nền chuyển động" không tick và **không** `disabled`.
- **When** tick checkbox **Then** đo ngay sau đó, 2 ảnh cách 1 000 ms khác nhau; `localStorage["ambient"]` có `"motion":true`.
- **When** tải lại (vẫn `reduce`) **Then** checkbox tick, 2 ảnh cách 1 000 ms khác nhau.
- **Given** `reducedMotion: 'no-preference'`, `localStorage["ambient"]` = `{"motion":null,"solid":false}`
  **When** `page.emulateMedia({ reducedMotion: 'reduce' })` (không tải lại) **Then** checkbox bỏ tick, nền thành khung tĩnh.

### S-26-9 — *(bỏ ở v2, xem R-26-9)*

### S-26-10 (R-26-10) — Máy yếu và không có WebGL
- **Given** unit test: `@react-three/fiber` `Canvas` và `@react-three/drei` `PerformanceMonitor` giả lập (giả lập gọi `onFallback`)
- **When** render `AmbientBackground mode="on"` rồi kích `onFallback`
- **Then** `.amb-root` còn, phần tử canvas giả không còn.
- **Given** e2e, `addInitScript` làm `HTMLCanvasElement.prototype.getContext` trả `null` cho `webgl`/`webgl2` (như S-23-X1)
- **When** mở `/courses` và Đối chiếu môn 1
- **Then** `.amb-root` hiện, có gradient (`backgroundImage` chứa `linear-gradient`), không có canvas, `h1` hiện,
  bấm được tab "Hỏi đáp", và `pageerror` rỗng.

### S-26-11 (R-26-11) — Tương phản trường hợp xấu nhất (unit, Vitest)
- **Given** bảng tầng `{glass: trắng α 0,20 (cả có và không `saturate(1.4)`), chữ cho phép [ink, text]}`, `{tint: kem α 0,85, [ink, text, muted, #8E3B1F]}`,
  `{surface: 0,86, …}`, `{surface-solid: 0,96, …}`; màu C như mục Định nghĩa (lấy từ `ORBS` import trực tiếp)
- **When** tính tỉ lệ WCAG 2.x cho mọi (tầng, chữ cho phép, C)
- **Then** mọi tỉ lệ ≥ 4,5. Kỳ vọng tham chiếu (DESIGN.md v2.1): nhỏ nhất `muted` trên `tint` 5,26; `#8E3B1F` trên `tint` 6,44;
  `ink` trên `glass` 7,50; `text` trên `glass` 5,73.
- **And** test chặn: `muted` và `#8E3B1F` trên `glass` < 4,5 (2,72 / 3,33) — xác nhận lý do cấm, nếu ai đổi α kính thì test báo.
- **Given** e2e 8 route (app) **When** quét `getComputedStyle(el).color` của mọi phần tử có chữ
  **Then** không phần tử nào có màu `rgb(181, 83, 47)`; mọi phần tử có chữ bên trong `.glass` hoặc nằm thẳng trên nền
  có màu ink hoặc text (trừ chữ có nền riêng đặc ≥ 90 %: nút, nhãn trạng thái, thông báo, ô nhập).

### S-26-12 (R-26-12) — Ảnh đối chiếu với `preview/`
- Nội dung `preview/` là dữ liệu mẫu (3 môn, 6 dòng bảng, nút "Mở môn học" trên nav), khác dữ liệu fixture, nên
  **không so điểm ảnh app ↔ preview** (khác hẳn S-23-8). Cách so:
  1. Project `glass-baseline` (chạy tay, như `landing-baseline`) chụp `preview/index.html` và `?p=table` ở 1440×900
     và 390×844 với nền tĩnh → `docs/sprints/v1.2/evidence/preview-*.png`.
  2. Test `S-26-12` chụp app (Thư viện, Đối chiếu môn 1, `reducedMotion: reduce`) cùng 2 khổ → `app-*.png`, và kiểm
     bằng số những gì phải giống bản chuẩn: nav là viên kính (`border-radius` ≥ 20 px ở 390, 9999 px ở 1440),
     cách mép trên 16 px; khung nội dung rộng tối đa 1240 px; thẻ môn bo 24 px; lưới thẻ 3 cột ở 1440, 1 cột ở 390;
     bảng Đối chiếu nằm trong `.surface-solid` bo 16 px, cuộn ngang được ở 390 (không tràn trang:
     `document.documentElement.scrollWidth` = 390).
  3. Ảnh app sau khi chủ dự án duyệt cạnh ảnh preview trở thành ảnh chuẩn hồi quy `toHaveScreenshot`
     (`maxDiffPixelRatio: 0.01`).
- Ảnh trước/sau (giao diện v2 hiện tại ↔ v2.1) lưu cùng thư mục cho báo cáo.

### Trạng thái bắt buộc
- **S-26-E (rỗng):** Thư viện chưa có môn (fixture rỗng) → khối tiêu đề `tint` + trạng thái rỗng hiện trên nền, vẫn
  đúng 1 `.amb-root`, 1 `.glass`. Hỏi đáp chưa có lượt → khung `surface-solid` (`qa-transcript`) hiện lời mời "Hỏi về giáo trình bằng tiếng Việt"
  (`qa-empty` của app là trạng thái "môn chưa có giáo trình", không phải "chưa có lượt").
- **S-26-L (đang tải):** Trong lúc chờ API (giả lập trễ 2 s), skeleton của trang nằm trên nền; nền đã có gradient
  ngay từ lần vẽ đầu (`.amb-root` có trong HTML máy chủ trả về, trước khi JS chạy — canvas tải sau qua `dynamic(ssr:false)`).
- **S-26-X (lỗi):** API trả 500 → thông báo `page-error` (`notice-error`) hiện trên nền, đọc được (`notice-error` có
  nền đặc riêng). Không WebGL / máy yếu → S-26-10. `localStorage` hỏng (`"ambient"` = `"{x"`) hoặc bị chặn (ném lỗi)
  → dùng mặc định (chuyển động bật, nền không đặc), không `pageerror`.
- **S-26-B (biên):** 390×844: nav kính vẫn chứa 2 công tắc (xuống dòng thứ hai trong viên kính, không ẩn như `preview/`
  — quyết định 3), không tràn ngang; tab ẩn (`visibilityState = hidden`) → không vẽ khung mới (Ticker bỏ qua);
  Hỏi đáp hỏi 21 lượt → hiện 20 lượt (giới hạn `MAX_TURNS` của US-25), chỉ ô nhập và nav là `.glass`, bản ghi nằm trong
  `surface-solid`.

## Đo bằng eval (không phải unit test)
- Không áp dụng (không gọi LLM, không đổi `eval/thresholds.yaml`).
- Hiệu năng ghi nhận khi nghiệm thu (không phải ngưỡng chặn): FPS trang Đối chiếu khi cuộn trên Chrome và Firefox máy
  dev (Performance panel), so bật/tắt nền.

## Ngoài phạm vi
- Trang giới thiệu `/` (US-23): không đổi hình, không thêm nền cầu.
- Trang Bản đồ 3D (artboard `Alignment-Map`) và chế độ nền `off` cho nó (quyết định 2).
- Chế độ tối, `prefers-reduced-transparency` riêng ngoài CSS có sẵn trong `glass.css`.
- `MeshTransmissionMaterial`, hậu kỳ DOF, khúc xạ SVG `feDisplacementMap`.
- Đổi nội dung, luồng hay API của các trang (chỉ đổi lớp bề mặt, thanh điều hướng, công tắc).

## Quyết định của chủ dự án (2026-12-08, trả lời 5 câu hỏi của v1)
1. **Chữ trên kính:** tăng độ trong suốt của kính ngoài (nav, đầu trang môn, ô nhập): gradient trắng 62 % → 34 % đổi thành
   **44 % → 20 %** (`glass.css`, DESIGN.md v2.1). Chữ trên kính vẫn chỉ `ink`/`text` (ở 20 %: 7,50 / 5,73:1; ngay cả
   kính trong hoàn toàn vẫn 5,92 / 4,53:1). `muted` và chữ nhấn không đặt trên kính.
2. **Bản đồ 3D:** bỏ qua — không xây trang, không làm chế độ `off` (R-26-9, S-26-9 bỏ).
3. **Màn hẹp:** đồng ý giữ liên kết + 2 công tắc, xuống dòng trong viên kính bo 20 px.
4. **Giảm chuyển động:** cho người dùng tự bật (R-26-8 v2): reduce chỉ là mặc định khi chưa chọn.
5. **So ảnh:** đồng ý cách so ở S-26-12 (số đo bố cục + ảnh đặt cạnh để duyệt, không so điểm ảnh app ↔ preview).

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | 2026-12-07 | Tạo mới từ `design/handoff/glass-ui/README.md` mục 2–4 | — |
| 2 | 2026-12-08 | Theo 5 quyết định: kính 44→20 %, bỏ R-26-9/S-26-9, R-26-6/8 công tắc 3 trạng thái (null = theo hệ thống), số tương phản mới | Chủ dự án |
| 3 | 2026-12-08 | Dữ liệu test: môn 1 (`course-with-slides`) thay môn 5; S-26-B hỏi 21 lượt / hiện 20 (US-25 `MAX_TURNS` = 20); S-26-1 gắn `data-amb-id` bằng test, không cần mã; S-26-E hỏi đáp chưa có lượt = lời mời (không phải `qa-empty`); R-26-11/S-26-11 thêm chữ nằm thẳng trên nền chỉ ink/text (phát hiện khi viết test: `muted` 2,14:1) | Claude (sửa dữ liệu, không đổi hành vi) |
| 4 | 2026-12-08 | Ngưỡng ảnh canvas: đứng yên ≤ 0,01 %, đang trôi > 0,1 % (đo: trôi 0,30 %/1 s, tĩnh 0); S-26-6 thêm: tắt rồi bật lại nền phải trôi tiếp (lỗi tìm ra: PerformanceMonitor gỡ canvas khi nhịp vẽ nhảy từ ~0 lên 30) | Claude (cách đo, không đổi hành vi yêu cầu) |
| 5 | 2026-12-08 | R-26-3: mã nền khác bàn giao 1 dòng — `PerformanceMonitor bounds={() => [20, Infinity]}` (lỗi bàn giao: nền tự tắt sau ~10 s trên mọi máy vì 30 khung/giây < cận dưới 40 của drei); S-26-3 cho phép đúng dòng đó + test bounds; S-26-6 nền còn sau 15 s; bỏ mốc "≤ 2 s" khi bật lại (không đo được: chụp 2 ảnh mất 6–8 s trên swiftshader) | Claude (sửa lỗi bàn giao, cần chủ dự án xác nhận) |
