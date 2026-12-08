---
id: US-23
title: Trang giới thiệu 3D kể chuyện theo cuộn
sprint: Sau S3 (v1.1)
status: approved     # draft → review → approved
version: 4
owner: Claude
reviewer: Chủ dự án (duyệt 2026-12-06: phương án A, đồng ý câu 2–4)
priority: Should
replaces: US-22 R-22-6 (landing CSS phẳng)
---

# US-23 — Trang giới thiệu 3D kể chuyện theo cuộn

## Bối cảnh
Là sinh viên lần đầu vào Giấy Ôn Tập, tôi muốn trang giới thiệu cho tôi **thấy** giáo trình như một "thị trấn". Mỗi tiểu mục là một ô đất có số trang, mỗi slide là một biển nhỏ cắm vào ô đất của nó. Camera đi qua từng ví dụ thật khi tôi cuộn, để tôi hiểu hệ thống làm gì trước khi mở môn học.

**US-23 thay R-22-6** (landing minh họa CSS phẳng, "không có `<canvas>`"). Các phần khác của US-22 giữ nguyên: thư viện `/courses` (S-22-2), landing không gọi API (S-22-L), demo giả lập và demo thật (S-22-3/4).

**Nguồn:**
- `design/handoff/landing-3d/README.md`, mục "Bản này làm khác thế nào" và "Lưu ý khi nhúng".
- Bản chuẩn về hình và chuyển động: `design/handoff/landing-3d/preview/index.html`.
- `design/DESIGN.md`, mục "3D — Thị trấn giáo trình".

**Cách demo khi xong:** mở `http://localhost:3000/` ở 1440×900, cuộn qua 6 bước. Camera trôi liên tục theo vị trí cuộn và đứng yên khi thẻ ở giữa màn. Bảng số và timeline đổi theo bước. Thu cửa sổ còn 390 px thì thẻ chữ thành tấm đáy.

**Phụ thuộc:** US-22 (route `/courses`, `/results`, kịch bản demo), DESIGN.md v2.

## Requirement
- **R-23-1 (sân khấu):** Trang `/` PHẢI có sân khấu 3D `position: sticky`, `top` = chiều cao header (64 px), cao `100svh − 64px`. Canvas WebGL luôn bằng khung sân khấu (rộng = bề rộng cửa sổ, cao = cửa sổ − 64 px) ở 1440×900, 2200×1200 và 390×844, và vẫn dính khi cuộn qua cả 6 bước.
- **R-23-2 (camera theo cuộn):** Camera PHẢI chạy liên tục theo tiến độ cuộn thực p ∈ [0, 5], nội suy smoothstep giữa hai tư thế rồi giảm chấn mũ (hệ số 6/giây). Camera đứng yên khi thẻ chữ ở vùng giữ (22% hai đầu mỗi quãng giữa hai thẻ). Khung hình dời bằng `camera.setViewOffset`, vật lệch phải trên màn rộng, lệch lên trên màn hẹp.
- **R-23-3 (nhấn mượt):** Viền chọn, độ mờ vật không liên quan (về màu `sky` 60%) và biển nâng lên PHẢI là hàm liên tục của p. Giữa hai bước, hình thay đổi dần, không nhảy.
- **R-23-4 (HUD):** Lớp HUD gồm pill Stacks/Lists, bảng số và timeline PHẢI nằm trên thẻ chữ (theo thứ tự lớp). Bảng số đổi theo bước đang xem. Thanh timeline chạy liên tục theo p. Bấm một nút timeline thì cuộn tới đúng bước đó. Bấm pill Stacks tới bước 1, pill Lists tới bước 5.
- **R-23-5 (màn hẹp):** Ở bề rộng ≤ 760 px, thẻ chữ PHẢI thành tấm đáy (rộng = cửa sổ − 24 px, đáy cách cửa sổ 92 px). Bảng số chỉ còn 2 dòng, không có dòng ghi chú. Ẩn pill Stacks/Lists. Timeline chỉ hiện nhãn của bước hiện tại. Thanh điều hướng chỉ còn nút "Mở môn học".
- **R-23-6 (giảm chuyển động, dự phòng):** Khi `prefers-reduced-motion: reduce`, camera PHẢI nhảy thẳng tới đích, thẻ chữ, canvas và bảng số không có chuyển tiếp. Khi trình duyệt không tạo được WebGL, sân khấu PHẢI hiện minh họa CSS (`.gt-fallback`), còn thẻ chữ, HUD và liên kết vẫn dùng được.
- **R-23-7 (chữ 3D):** Chữ trong cảnh PHẢI dùng tệp cùng nguồn `/fonts/BeVietnamPro_600SemiBold.ttf`, troika dựng chữ ở luồng chính (`configureTextBuilder({ useWorker: false })`, không tạo Worker), mỗi nhãn chữ có `Suspense` riêng. Font lỗi chỉ làm mất chữ, cảnh vẫn hiện.
- **R-23-8 (đúng bản chuẩn):** Ở 3 khổ của R-23-1, ảnh chụp 6 bước của trang PHẢI khớp ảnh chụp cùng bước từ `preview/index.html` (sai khác ≤ 1% điểm ảnh, xem S-23-8).
- **R-23-9 (nội dung, liên kết, token):** Trang PHẢI có nội dung 6 bước, 3 tính năng, ghi chú Gemini và câu "Số liệu từ mô phỏng…" của bản chuẩn, với số liệu đã sửa theo DB (mục Quyết định). "Mở thư viện môn học", "Mở môn học", "Bắt đầu với môn của bạn" dẫn `/courses`. "Kết quả benchmark" dẫn `/results`. Logo dẫn `/`. CSS chỉ dùng token DESIGN.md (CSS module). Trang không gọi `/api`.

## Scenario
Dữ liệu dùng chung: `STEPS` trong `components/landing3d/story/data.ts` (6 bước, chép từ bản chuẩn). Bước i có `id="buoc-i"`. Header cao 64 px. Mọi khổ chạy trên Chromium có WebGL (swiftshader) trừ S-23-X1. **f** là vị trí của mốc giữa màn (50% cao cửa sổ) trong quãng từ tâm thẻ bước i tới tâm thẻ bước i+1 (0 = tâm bước i, 1 = tâm bước i+1), đúng cách `StoryLanding.update` tính p.

### S-23-1 (R-23-1) — Canvas bằng khung, sân khấu dính
- **Given** cửa sổ 1440×900 / 2200×1200 / 390×844
- **When** mở `/` và chờ sân khấu có lớp `is-ready`
- **Then** `canvas.clientWidth` = bề rộng cửa sổ (sai số ≤ 1 px), `canvas.clientHeight` = cao cửa sổ − 64 (≤ 1 px), `canvas.width` = `clientWidth × min(devicePixelRatio, 2)`.
- **When** cuộn tới giữa bước 3 (`#buoc-3`) **Then** `getBoundingClientRect().top` của `.gt-stage` = 64 (≤ 1 px), canvas vẫn đúng kích thước như trên.
- **When** đổi cỡ cửa sổ từ 1440×900 sang 390×844 không tải lại **Then** canvas theo kích thước mới.

### S-23-2 (R-23-2) — Camera liên tục, đứng yên ở vùng giữ (chuyển động bật)
- **Given** 1440×900, `reducedMotion: no-preference`
- **When** cuộn để mốc giữa màn (50% cao cửa sổ) nằm ở các vị trí f = 0,10 rồi 0,18 của quãng bước 1 → 2, mỗi lần chờ canvas ổn định
- **Then** hai ảnh canvas giống nhau (vùng giữ).
- *Phép so ảnh (S-23-2, S-23-3, từ v3):* "ảnh canvas" là riêng hình WebGL (ẩn thẻ chữ `.gt-steps` và HUD `.gt-hud-wrap` đang đè lên vùng canvas khi chụp). "Giống nhau" / "khác nhau" theo cùng tiêu chí S-23-8: điểm ảnh lệch khi sai khác YIQ > 0,2 (cách so của pixelmatch/Playwright), hai ảnh giống nhau khi số điểm lệch ≤ 1%. Lý do: giảm chấn (logic bàn giao, giữ nguyên) ngừng vẽ khi camera còn cách đích ≤ 0,002 và mỗi sự kiện cuộn vẽ lại một khung, nên ở vùng giữ khi bật chuyển động ảnh chỉ lệch dưới 1 điểm ảnh ở cạnh, không trùng từng bit. S-23-6 (reduced-motion, camera nhảy thẳng) vẫn so trùng từng bit.
- **When** f = 0,40 và f = 0,60 **Then** hai ảnh khác nhau, và khác ảnh ở f = 0,10 và ở giữa bước 2 (camera đang chuyển).
- **When** cuộn thẳng từ giữa bước 1 tới giữa bước 2 **Then** ảnh canvas chụp 50 ms sau khi cuộn khác ảnh khi đã ổn định (có giảm chấn, không nhảy thẳng).

### S-23-3 (R-23-3) — Nhấn mượt
- **Given** như S-23-2
- **When** chụp canvas ở f = 0,40, 0,50, 0,60 của quãng bước 2 → 3
- **Then** 3 ảnh đôi một khác nhau, nên độ nhấn (viền, độ mờ, biển nâng) thay đổi qua nhiều mức chứ không đổi một lần.

### S-23-4 (R-23-4) — HUD trên thẻ, bảng số, timeline
- **Given** 1440×900
- **When** mở `/`
- **Then** bảng số `.gt-stats` có "CTDL&GT", nhãn "Môn mẫu" và 5 dòng (Giáo trình 738 trang …). Timeline có 6 nút theo thứ tự "Tổng quan, Stacks 4, Stacks 10, Stacks 7, Stacks 13, Lists 7"; nút 0 có `aria-current="step"`. Pill "Stacks" có `aria-pressed="true"`.
- **When** bấm nút timeline "Stacks 7"
- **Then** `#buoc-3` nằm giữa màn (tâm thẻ cách tâm cửa sổ ≤ 10% cao cửa sổ); nút "Stacks 7" có `aria-current="step"`; bảng số có "15.1.1", nhãn "Ngoài phần đọc", dòng "Trang 688".
- **When** bấm pill "Lists" **Then** tới `#buoc-5`, bảng số có "3.2", pill "Lists" `aria-pressed="true"`.
- **Then (thứ tự lớp)** ở cả 1440×900 và 390×844, tại mọi điểm nằm trong cả `.gt-stats` (hoặc timeline) và `.gt-card` của bước đang xem, `document.elementFromPoint` trả về phần tử thuộc HUD.
- **Then (thanh chạy)** tỉ lệ `scaleX` của `.gt-fill` ở giữa bước 3 bằng 3/5 (sai số ≤ 0,02).

### S-23-5 (R-23-5) — Màn hẹp ≤ 760 px
- **Given** 390×844
- **When** mở `/` và tới bước 2
- **Then** `.gt-card` của bước 2 rộng 366 px (±1), đáy thẻ cách đáy của chính khối bước `#buoc-2` 92 px (±2). Khi bước chiếm trọn sân khấu, đó cũng là khoảng cách tới đáy cửa sổ, nên thẻ nằm trên timeline. `.gt-stats dl` có đúng 2 dòng hiển thị, `small` bị ẩn. `.gt-pills` bị ẩn. Trong timeline chỉ nhãn "Stacks 10" hiển thị. Thanh điều hướng chỉ thấy nút "Mở môn học". Trang không tràn ngang.
- **Given** 761×900 **Then** dạng màn rộng (pill hiện, bảng số đủ dòng).

### S-23-6 (R-23-6) — Giảm chuyển động
- **Given** 1440×900, `reducedMotion: reduce`
- **When** bấm timeline "Stacks 13" (cuộn ngay, không mượt)
- **Then** ảnh canvas chụp sau 2 khung hình (`requestAnimationFrame` × 2) giống ảnh sau 1 giây (camera nhảy thẳng). `.gt-card` có `transition-duration: 0s`.

### S-23-7 (R-23-7) — Chữ 3D
- **When** mở `/`
- **Then** có request `GET /fonts/BeVietnamPro_600SemiBold.ttf` trả 200; không có request `data:` hay `blob:` cho font; không tạo `Worker` nào (đếm bằng init script); các nhãn trên ô đất hiện (ảnh canvas ở bước 1 khớp bản chuẩn S-23-8).

### S-23-8 (R-23-8) — Khớp bản chuẩn preview
- **Given** ảnh chuẩn chụp từ `design/handoff/landing-3d/preview/index.html`: 3 khổ × 6 bước (giữa mỗi `#buoc-i`), `reducedMotion: reduce`, cùng Chromium swiftshader, font trang lấy từ `@fontsource` thay cho Google Fonts
- **When** chụp trang `/` cùng khổ, cùng bước
- **Then** `toHaveScreenshot` với `maxDiffPixelRatio: 0.01` đạt ở cả 18 ảnh. Ảnh chuẩn lưu ở `frontend/e2e/US-23.spec.ts-snapshots/` và chỉ sinh lại từ preview, không bao giờ từ trang.

### S-23-9 (R-23-9) — Nội dung, liên kết, không gọi API
- **When** mở `/`
- **Then** có đúng một h1 "Ôn thi từ đúng trang sách, không lạc giữa các slide"; 6 thẻ bước với tiêu đề lấy từ `STEPS`; 3 tính năng "Slide nào ứng với trang nào", "Chỗ slide khác sách", "Hỏi bằng tiếng Việt"; ghi chú "Giáo trình và câu hỏi được gửi tới Gemini…".
- **Then** "Mở thư viện môn học", "Mở môn học", "Bắt đầu với môn của bạn" có `href="/courses"`; "Kết quả benchmark" có `href="/results"`; logo có `href="/"`; "Xem từng bước" cuộn tới `#buoc-1`.
- **Then** không có request nào tới `/api/`. Trên trang `/` không có header thứ hai của ứng dụng (đúng một `nav` "Điều hướng chính"). Các trang khác (`/courses`, `/results`) vẫn có header ứng dụng (đúng một `nav` "Điều hướng chính" có "Kết quả benchmark") và không có sân khấu kể chuyện của landing (`.gt-stage`); `<canvas>` nếu có chỉ là nền trang trí của US-26 nằm trong `.amb-root` (từ v4, theo US-26 R-26-1).

### Trạng thái bắt buộc
- **S-23-E (rỗng):** không áp dụng. Trang dùng dữ liệu tĩnh `STEPS`, không có trạng thái thiếu dữ liệu.
- **S-23-L (đang tải):** khi chunk JS của landing (tải `ssr: false`) chưa về, trang hiện khung chờ `landing-loading` nền `sky` cao `100svh` (không trắng, không nhảy bố cục). Canvas chỉ hiện (opacity 1) sau khi WebGL tạo xong (`.gt-stage.is-ready`).
- **S-23-X1 (không WebGL):** init script làm `getContext('webgl'|'webgl2')` trả `null` → `.gt-fallback` hiển thị, `.gt-stage` không lỗi; h1, 6 thẻ, bảng số, timeline vẫn hiện; bấm timeline vẫn cuộn đúng; không có `pageerror`.
- **S-23-X2 (font lỗi):** request `/fonts/BeVietnamPro_600SemiBold.ttf` bị hủy → sân khấu vẫn `is-ready`, canvas có hình (không trống một màu), không có `pageerror`.
- **S-23-B (biên):** 2200×1200 (canvas rộng 2200, DPR 1); bề rộng 760/761 px (đổi dạng đúng ngưỡng); cuộn qua bước cuối thì p dừng ở 5, không vượt; cuộn ngược về đầu thì p = 0, timeline về "Tổng quan".

## Quyết định khi duyệt (v2, chủ dự án 2026-12-06)
- **Câu 1 → phương án A:** chỉ sửa **giá trị dữ liệu**, không sửa logic. Mọi giá trị đã truy vấn môn 5 (đối chiếu hybrid hạng 1, bảng `claim`, chunk 6.1.2):
  - `data.ts` bước 0: dòng "Slide nội dung đã đối chiếu" = **40**; "Chỗ slide khác sách" → "Chỗ slide khác sách (đã biết)" = 3.
  - `data.ts` bước 1: `focus 'S4'`, `tl 'Stacks 4'`, dòng Slide "Stacks 4 · Operations on a stack", tiêu đề **"Stacks 4 nằm ở 6.1.1, trang 227"**, thân "Slide “Operations on a stack” ứng với mục *The Stack Abstract Data Type*…" (câu sau giữ nguyên).
  - `data.ts` bước 2: bỏ dòng "Chạy code slide"; thêm dòng "Sách khi đầy" = "IllegalStateException". Câu thứ hai đổi thành "Hệ thống đặt câu nguyên văn của sách cạnh dòng code trên slide. Bạn chọn ôn theo sách hay theo slide."
  - `data.ts` bước 5: câu đổi thành "Lists 7 ứng với 3.2 *Singly Linked Lists*, trang 122. Lists 21 về `ArrayList` dẫn tới 7.2, ngoài phần đọc."
  - `mapData.ts`: thêm mục `6.1 Stacks` tr. 226 (trong phần đọc); `7.5` → `7.2 Array Lists` tr. 260 (ngoài phần đọc); S3 → 6.1; L19 → 3.4 (không cờ); L21 → 7.2 (cờ ngoài phần đọc).
  - Tính năng thứ 2 trong `StoryLanding` (chữ, không phải logic): "Câu của slide và câu nguyên văn của sách đặt cạnh nhau. Bạn quyết định ôn theo bên nào."
  - Ảnh chuẩn S-23-8 chụp từ preview **build lại** bằng dữ liệu đã sửa (lệnh build trong README bàn giao). Bản dựng lại nằm trong `design/handoff/landing-3d/` (cùng nguồn với app).
- **Câu 2 → route group `(app)`** cho `courses/`, `results/`.
- **Câu 3 → 6/giây** theo bản chuẩn; sửa DESIGN.md mục Motion cho khớp.
- **Câu 4 → miễn trừ design-guard** cho màu vật liệu/đèn trong `components/landing3d/*.ts(x)`. `StoryLanding.module.css` vẫn chỉ dùng token.

### Câu hỏi đã nêu ở v1
1. **Số liệu `data.ts` / `mapData.ts` lệch DB thật.** Lệnh bàn giao yêu cầu giữ nguyên, nhưng L-008 và mục Voice của DESIGN.md ("không bịa số liệu") đòi số trên landing phải truy được về DB. Tôi đã truy vấn môn 5 (đối chiếu hybrid hạng 1) và `eval/gold/align.csv`:

   | Chỗ trong bản chuẩn | Thực tế | Đề xuất |
   |---|---|---|
   | Bước 1 "Stacks 3 nằm ở 6.1.1, trang 227" (`focus: 'S3'`) | Stacks 3 → **6.1** tr. 226 (cả hệ thống lẫn gold). Stacks 4 "Operations on a stack" → 6.1.1 tr. 227 | Đổi sang **Stacks 4** như US-22 v4 đã làm. `mapData`: S3 → 6.1 hoặc bỏ S3 |
   | Tổng quan "Slide nội dung đã đối chiếu: 35" | 2A-Stacks 18 + 1-ListDataStructures 22 = **40** (35 là số slide tập gold dev) | Ghi 40 |
   | Bước 2 "Chạy code slide: Lỗi ở lần push thứ 4", câu "Chạy thử code slide…", tính năng "chạy thử code khi cần" | Sản phẩm **không có** tính năng chạy code | Bỏ dòng/câu này, hoặc ghi rõ là việc người học tự làm |
   | Bước 5 "Hai slide về `java.util` dẫn tới 7.5" | Hệ thống: Lists 19 → 3.4.1, Lists 21 → 7.2. Gold: 19 → 7.5, 21 → 7.2 | Sửa câu cho đúng, ví dụ "Lists 21 dẫn tới 7.2, ngoài phần đọc" |
   | Tổng quan "Chỗ slide khác sách: 3" | 3 lệch đã biết (slide 5, 10, 17); hệ thống bắt 2/3 | Ghi "3 (đã biết)" hoặc giữ, vì dòng cuối đã ghi "mô phỏng" |

   Phương án A (đề xuất): chỉ sửa **dữ liệu** trong `data.ts`/`mapData.ts`, không đụng logic. Ảnh chuẩn S-23-8 khi đó chụp từ preview **build lại** bằng dữ liệu đã sửa (lệnh build trong README bàn giao). Phương án B: giữ nguyên như bàn giao và ghi lệch vào Giới hạn của README.
2. **Hai header.** `app/layout.tsx` bọc mọi trang bằng header và `<main>` giới hạn 1240 px, còn bản chuẩn có header riêng và sân khấu tràn màn. Đề xuất: dùng route group, chuyển `courses/`, `results/` vào `app/(app)/` (layout có header như cũ), `/` dùng layout gốc trống. URL không đổi.
3. **Hệ số giảm chấn camera.** DESIGN.md mục Motion ghi 3,2/giây (khoảng 0,9 s), bản chuẩn dùng 6/giây. Spec theo bản chuẩn (6/giây) và đề xuất sửa DESIGN.md cho khớp.
4. **Màu hex trong cảnh 3D.** three.js cần giá trị màu trong JS (`World.tsx` `W`, `#CFC4A3` cho đèn bán cầu, `#FFFFFF`). Hầu hết trùng token, trừ `paper #FFFDF6` và `mustardSoft #F3E3BA`. Đề xuất: design-guard miễn trừ thư mục `components/landing3d/**` cho màu vật liệu/đèn 3D (DESIGN.md mục 3D là nguồn). Phần CSS DOM vẫn chỉ dùng token.

## Ngoài phạm vi
- Bản đồ 3D trên trang dữ liệu (Đối chiếu), OrbitControls, chọn vật bằng chuột (`r3f-select`).
- Lấy số liệu landing từ API lúc chạy (landing vẫn tĩnh).
- SSR nội dung landing (theo lệnh bàn giao: `ssr: false`).
- Sửa ánh xạ tay, ngày thi, câu hỏi luyện.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | 2026-12-06 | Tạo mới từ `design/handoff/landing-3d` (README + preview); thay US-22 R-22-6 | |
| 2 | 2026-12-06 | Approved: phương án A (sửa giá trị data theo DB), route group, camera 6/giây + sửa DESIGN.md, miễn trừ màu 3D | Chủ dự án |
| 3 | 2026-12-06 | Làm rõ phép so ảnh ở S-23-2/3 (chỉ hình WebGL; giống/khác theo tiêu chí S-23-8) — đo trên app: vùng giữ lệch 3,2% điểm ảnh ở mức bit nhưng tối đa 47/255 ở cạnh, do camera giảm chấn dừng ở sai số 0,002. Không đổi requirement. | Chờ chủ dự án xác nhận khi nghiệm thu |
| 4 | 2026-12-08 | S-23-9: bỏ điều kiện "`/courses`, `/results` không có `<canvas>`" vì US-26 R-26-1 (đã duyệt) thêm một canvas nền trang trí `.amb-root` cho mọi trang trừ `/`. Thay bằng: không có `.gt-stage`, mọi canvas nằm trong `.amb-root`. Landing không đổi. | Theo quyết định duyệt US-26 của chủ dự án |
