---
version: "2.0"
name: Giấy Ôn Tập (Thị trấn giáo trình)
description: >-
  Hệ thiết kế v2 cho web trợ lý ôn tập RAG (Next.js + React Three Fiber). Giao diện sáng, thẻ trắng
  nổi bo tròn, nút dạng viên thuốc, một màu nhấn đất nung. Cảnh 3D là "thị trấn giáo trình" low-poly
  mềm: tiểu mục là ô đất, slide là biển nhỏ, có cây, sương và bóng mềm. Giữ 4 màu gốc #654D3E,
  #8D9059, #C5C598, #F5EECD và phối thêm màu nền, chữ, nhấn, trạng thái. Thay cho v1 "paper craft".
colors:
  primary: "#654D3E"
  secondary: "#8D9059"
  tertiary: "#C5C598"
  neutral: "#F5EECD"
  accent: "#B5532F"
  accent-hover: "#8E3B1F"
  accent-3d: "#C8643C"
  accent-tint: "#FBEDE6"
  bg: "#F7F4EA"
  sky: "#EEF0E4"
  surface: "#FFFFFF"
  surface-muted: "#F1EDE0"
  line: "#ECE6D3"
  line-strong: "#DDD5BF"
  ink: "#231B16"
  text: "#3B2F27"
  muted: "#6E5F53"
  bark-700: "#4C3A2E"
  olive-300: "#AFB18B"
  olive-700: "#5C5F33"
  sage-100: "#E9EAD5"
  ground-3d: "#D9DBBC"
  mustard: "#D9A54A"
  slate: "#5E7A8A"
  code-bg: "#2B221C"
  status-conflict-bg: "#F7DED3"
  status-conflict-text: "#8E3B1F"
  status-warning-bg: "#F6E7C1"
  status-warning-text: "#6F4E0E"
  status-info-bg: "#DCE6EA"
  status-info-text: "#34505C"
  status-success-bg: "#E6E8CF"
  status-success-text: "#4A4D27"
  light-3d: "#FFF1D6"
  focus: "#B5532F"
typography:
  display:
    fontFamily: Be Vietnam Pro
    fontSize: 40px
    fontWeight: 800
    lineHeight: 1.15
    letterSpacing: -0.02em
  display-mobile:
    fontFamily: Be Vietnam Pro
    fontSize: 30px
    fontWeight: 800
    lineHeight: 1.2
    letterSpacing: -0.02em
  stat:
    fontFamily: Be Vietnam Pro
    fontSize: 56px
    fontWeight: 800
    lineHeight: 1
    letterSpacing: -0.03em
  h2:
    fontFamily: Be Vietnam Pro
    fontSize: 24px
    fontWeight: 800
    lineHeight: 1.25
    letterSpacing: -0.01em
  h3:
    fontFamily: Be Vietnam Pro
    fontSize: 18px
    fontWeight: 700
    lineHeight: 1.35
  eyebrow:
    fontFamily: Be Vietnam Pro
    fontSize: 13px
    fontWeight: 700
    lineHeight: 1.3
    letterSpacing: 0.04em
  body-lg:
    fontFamily: Be Vietnam Pro
    fontSize: 17px
    fontWeight: 400
    lineHeight: 1.65
  body:
    fontFamily: Be Vietnam Pro
    fontSize: 16px
    fontWeight: 400
    lineHeight: 1.6
  body-sm:
    fontFamily: Be Vietnam Pro
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.55
  label:
    fontFamily: Be Vietnam Pro
    fontSize: 13px
    fontWeight: 600
    lineHeight: 1.3
  button:
    fontFamily: Be Vietnam Pro
    fontSize: 15px
    fontWeight: 600
    lineHeight: 1.2
  badge:
    fontFamily: Be Vietnam Pro
    fontSize: 12px
    fontWeight: 700
    lineHeight: 1
  code:
    fontFamily: JetBrains Mono
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.55
rounded:
  none: 0px
  xs: 6px
  sm: 10px
  md: 12px
  lg: 16px
  xl: 20px
  full: 9999px
spacing:
  base: 4px
  xs: 4px
  sm: 8px
  md: 16px
  lg: 24px
  xl: 32px
  2xl: 48px
  3xl: 64px
  gutter: 20px
  content-max: 1240px
  reading-max: 720px
  story-stage: 760px
motion:
  fast:
    duration: 120ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0.8, 0.2, 1)
  base:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0.8, 0.2, 1)
  enter:
    duration: 320ms
    delay: 0ms
    timingFunction: cubic-bezier(0.16, 1, 0.3, 1)
  camera:
    duration: 900ms
    delay: 0ms
    timingFunction: exponential-damp(3.2)
components:
  button-primary:
    backgroundColor: "{colors.accent}"
    textColor: "{colors.surface}"
    typography: "{typography.button}"
    rounded: "{rounded.sm}"
    padding: 0 20px
    height: 44px
  button-primary-hover:
    backgroundColor: "{colors.accent-hover}"
    textColor: "{colors.surface}"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.button}"
    rounded: "{rounded.sm}"
    padding: 0 18px
    height: 44px
  button-link:
    backgroundColor: transparent
    textColor: "{colors.accent}"
    typography: "{typography.button}"
    height: 44px
  pill-bar:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.full}"
    padding: 4px
  pill-active:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.surface}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    padding: 0 16px
    height: 40px
  pill-idle:
    backgroundColor: transparent
    textColor: "{colors.text}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    padding: 0 16px
    height: 40px
  card:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    rounded: "{rounded.lg}"
    padding: 24px
  card-floating:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    rounded: "{rounded.lg}"
    padding: 28px 30px
  panel-soft:
    backgroundColor: "{colors.sky}"
    textColor: "{colors.text}"
    rounded: "{rounded.xl}"
    padding: 28px 32px
  input:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    rounded: "{rounded.sm}"
    padding: 0 14px
    height: 44px
  badge-source-main:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.surface}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  badge-source-secondary:
    backgroundColor: "{colors.sage-100}"
    textColor: "{colors.status-success-text}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  tag-consistent:
    backgroundColor: "{colors.status-success-bg}"
    textColor: "{colors.status-success-text}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  tag-conflict:
    backgroundColor: "{colors.status-conflict-bg}"
    textColor: "{colors.status-conflict-text}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  tag-out-of-reading:
    backgroundColor: "{colors.status-warning-bg}"
    textColor: "{colors.status-warning-text}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  tag-not-found:
    backgroundColor: "{colors.status-info-bg}"
    textColor: "{colors.status-info-text}"
    typography: "{typography.badge}"
    rounded: "{rounded.full}"
    padding: 6px 10px
  chip-citation:
    backgroundColor: "{colors.sage-100}"
    textColor: "{colors.ink}"
    typography: "{typography.badge}"
    rounded: "{rounded.xs}"
    padding: 2px 8px
  chat-bubble-user:
    backgroundColor: "{colors.sage-100}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    rounded: "{rounded.lg}"
    padding: 12px 16px
  chat-bubble-assistant:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.body}"
    rounded: "{rounded.lg}"
    padding: 20px 24px
  progress-track:
    backgroundColor: "{colors.surface-muted}"
    rounded: "{rounded.full}"
    height: 8px
  progress-fill:
    backgroundColor: "{colors.secondary}"
    rounded: "{rounded.full}"
    height: 8px
  nav-bar:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.body-sm}"
    height: 64px
  stat-panel:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.ink}"
    typography: "{typography.stat}"
    rounded: "{rounded.lg}"
    padding: 20px 22px
  timeline-dot-active:
    backgroundColor: "{colors.accent}"
    rounded: "{rounded.full}"
    size: 14px
  code-block:
    backgroundColor: "{colors.code-bg}"
    textColor: "{colors.sage-100}"
    typography: "{typography.code}"
    rounded: "{rounded.md}"
    padding: 18px 20px
---

# Giấy Ôn Tập — DESIGN.md v2

> Bản v2 thay cho v1 "paper craft / stop motion" (lưu ở `DESIGN.v1-paper.md`). Lý do đổi: v1 dùng góc 2px,
> nhiều màu đất cùng lúc và chuyển động giật 12 khung/giây, nên trông thô và nặng. v2 lấy cảm hứng từ trang
> kể chuyện bằng 3D low-poly kiểu "Average House Size by Year" (TimBrik): nền sáng, thẻ trắng nổi, pill,
> một màu nhấn, cảnh 3D mềm có sương và bóng dịu, camera trôi mượt theo bước.

## Overview

- **Cảm giác:** sáng, gọn, ấm. Như một mô hình thu nhỏ đặt trên bàn học buổi sáng.
- **Nguyên tắc:** mỗi màn chỉ một màu nhấn (đất nung `accent`). Bốn màu gốc giữ vai trò nền tảng, không đứng cạnh nhau ở diện tích lớn.
- **Hình khối:** mọi thứ bo tròn. Thẻ 16px, panel 20px, nút 10px, pill và nhãn 9999px.
- **Chiều sâu:** một kiểu bóng lớn và mềm cho thẻ nổi, một kiểu bóng nhỏ cho nút và ô. Không viền đậm.
- **Chữ:** một họ chữ Be Vietnam Pro (đủ dấu tiếng Việt), tiêu đề đậm 800, số liệu lớn kiểu "bảng thống kê".

## Colors

### Bốn màu gốc và vai trò mới

| Token | Hex | Vai trò v2 |
|---|---|---|
| `primary` (vỏ cây) | #654D3E | Bìa sách 3D, nhãn **CHÍNH**, chữ phụ trong cảnh 3D |
| `secondary` (ô liu) | #8D9059 | Thanh tiến độ, logo, cây 3D, màu "ổn" |
| `tertiary` (xô thơm) | #C5C598 | Mặt biển slide bộ Stacks trong 3D, minh họa |
| `neutral` (giấy kem) | #F5EECD | Tấm nền chương trong 3D, mảng minh họa |

### Màu phối thêm

| Token | Hex | Dùng cho |
|---|---|---|
| `accent` | #B5532F | **Nền** nút chính, mục đang chọn, chấm timeline. Không dùng làm màu chữ (v2.1) |
| `accent-3d` | #C8643C | Viền chọn và chấm "!" trong 3D (sáng hơn để nổi dưới đèn) |
| `accent-tint` | #FBEDE6 | Nền mục đang chọn trong danh sách, cảnh báo nhẹ |
| `bg` | #F7F4EA | Nền trang |
| `sky` | #EEF0E4 | Nền cảnh 3D, sương, panel mềm |
| `surface` | #FFFFFF | Thẻ, nav, ô nhập |
| `line` / `line-strong` | #ECE6D3 / #DDD5BF | Viền thẻ / viền nút phụ, ô nhập |
| `accent-hover` | #8E3B1F | Hover nút chính; **màu chữ nhấn** (link, eyebrow, chữ "←" quay lại) từ v2.1 |
| `ink` / `text` / `muted` | #231B16 / #3B2F27 / #6E5F53 | Tiêu đề / thân / chú thích |
| `ground-3d` | #D9DBBC | Mặt đất cảnh 3D |
| `mustard` | #D9A54A | Cờ "ngoài phần đọc" và vài cây thu trong 3D |
| `slate` | #5E7A8A | Vòng nét đứt "không có trong sách" trong 3D |

### Trạng thái (nhãn viên thuốc: nền nhạt + chữ đậm cùng tông)

| Trạng thái | Nền | Chữ | Tương phản |
|---|---|---|---|
| Lệch sách | #F7DED3 | #8E3B1F | 5.85:1 |
| Ngoài phần đọc | #F6E7C1 | #6F4E0E | 6.18:1 |
| Không có trong sách | #DCE6EA | #34505C | 6.76:1 |
| Khớp | #E6E8CF | #4A4D27 | 7.06:1 |

### Tương phản đã tính (WCAG 2.x)

| Cặp | Tỉ lệ |
|---|---|
| Trắng trên `accent` #B5532F (nút chính) | 4.95:1 |
| `ink` trên trắng | 16.94:1 |
| `text` trên trắng | 12.95:1 |
| `muted` trên trắng / trên `bg` | 6.13:1 / 5.57:1 |
| Trắng trên `primary` (nhãn CHÍNH) | 7.82:1 |
| `accent` #B5532F làm chữ trên kem `#FFFDF6` | 4.86:1 trên nền đặc, chỉ 4.25:1 trên `tint` → **không dùng làm chữ** |
| `accent-hover` #8E3B1F làm chữ trên `tint` (xấu nhất) | 6.44:1 |

### Tỉ lệ dùng màu

Nền sáng (`bg`, `surface`, `sky`) khoảng 85%, chữ đậm khoảng 10%, màu nhấn và trạng thái tối đa 5%. Không đặt
hai mảng lớn màu gốc cạnh nhau (ví dụ nền ô liu cạnh nền nâu).

## Typography

- Một họ: **Be Vietnam Pro** 400/500/600/700/800. Code: **JetBrains Mono**.
- Bỏ Fraunces và Patrick Hand của v1.
- `display` 40/800, `h2` 24/800, `h3` 18/700, `stat` 56/800 cho số lớn trong bảng thống kê (ví dụ "6.1.2").
- `eyebrow` 13/700, chữ in hoa, màu `accent-hover` #8E3B1F (v2.1; trước là `accent`), đặt trên tiêu đề mỗi khối.

## Layout & Spacing

- Lưới chứa tối đa 1240px, lề 24px. Khoảng cách giữa khối 28–40px; trong thẻ 14–16px.
- Trang dữ liệu: thanh tab dạng pill bar ngay dưới tên môn học.
- Trang giới thiệu dạng **kể chuyện theo bước**: sân khấu 3D dính (sticky) cao 760px; thẻ chữ nổi bên trái
  trượt qua; bảng thống kê bên phải; timeline chấm ở đáy; pill chọn bộ slide ở góc trên trái.

## Elevation & Depth

| Mức | Giá trị | Dùng cho |
|---|---|---|
| Nổi lớn | `0 22px 48px -28px rgba(35,27,22,0.45), 0 1px 2px rgba(35,27,22,0.06)` | Thẻ, thẻ nổi trên 3D, bảng thống kê |
| Nổi nhỏ | `0 10px 24px -16px rgba(35,27,22,0.35), 0 1px 2px rgba(35,27,22,0.05)` | Nút chính, pill bar, minh họa |

Thẻ luôn có viền 1px `line`. Không dùng bóng cứng lệch 1px như v1.

## Shapes

Thẻ 16px · panel 20px · khung 3D 20px · nút và ô nhập 10px · khối code 12px · nhãn, pill, thanh tiến độ 9999px.

## Motion & Micro-interactions

- Chuyển động mượt, không bậc thang. Nút và pill: 120–200ms `cubic-bezier(0.2, 0.8, 0.2, 1)`.
- Camera 3D: giảm chấn mũ, không rung, không "boil". Landing kể chuyện theo cuộn (US-23): hệ số 6/giây sau nội suy smoothstep theo vị trí cuộn. Cảnh chọn vật (bản đồ): hệ số 3.2/giây, khoảng 0,9 giây đến đích.
- `prefers-reduced-motion`: camera nhảy thẳng tới đích, tắt cuộn mượt.

## Voice & Content Strategy

Giữ như v1: tiếng Việt, ngắn, nói thật khi không có trong sách, không bịa số liệu, luôn kèm [mục, trang].

## Components

- **Nút chính:** nền `accent`, chữ trắng, cao 44px, bo 10px, bóng nhỏ. Mỗi màn tối đa một nút chính.
- **Nút phụ:** nền trắng, viền `line-strong`.
- **Pill bar:** khay trắng bo tròn chứa các pill; pill đang chọn nền `ink` chữ trắng.
- **Thẻ:** trắng, viền `line`, bo 16px, bóng lớn.
- **Bảng thống kê:** số lớn `stat` + nhãn trạng thái + các dòng "khóa / giá trị" ngăn bằng đường `line`.
- **Timeline:** đường 2px; chấm hiện tại 14px màu `accent` có quầng; chấm đã qua đặc; nhãn là chip nhỏ.
- **Nhãn trạng thái:** viên thuốc, nền nhạt chữ đậm như bảng trên.
- **Ô biểu tượng:** 44px, bo 12px, nền `status-conflict-bg`, icon nét 1.8px màu `accent`.

## 3D — "Thị trấn giáo trình" (React Three Fiber)

Theo EnzeD/r3f-skills (Fiber 9.7, three r185, drei 10.7).

- **Ẩn dụ:** mỗi chương là một tấm nền kem bo tròn; mỗi tiểu mục là một ô đất trắng có quyển sách đóng
  (bìa theo màu chương); slide là biển nhỏ cắm sau ô đất của tiểu mục nó ứng với. Mục ngoài phần đọc nằm ở
  hàng sau, ô màu vàng nhạt, cắm cờ `mustard`. Slide không có trong sách đứng riêng trong vòng nét đứt `slate`.
- **Hình khối:** `RoundedBox` cho mọi khối; cây là icosahedron chi tiết 0, `flatShading`, dùng `Instances`.
- **Vật liệu:** `meshStandardMaterial`, roughness 0.8–1, metalness 0.
- **Ánh sáng:** `hemisphereLight` (#FFF1D6 / #CFC4A3, 1.15) + `directionalLight` #FFF1D6 cường độ 2.3 từ
  [-7, 12, 8], bóng 2048², `shadows="percentage"`, `shadow-radius` 6.
- **Không khí:** nền và `fog` cùng màu `sky` (22 → 46).
- **Camera:** FOV 30. Tổng quan nhìn chéo từ trên trái. Khi chọn, camera trôi tới ô đất và dời khung sang phải
  (`data-shift`) để chừa chỗ cho thẻ chữ bên trái.
- **Tiêu điểm + ngữ cảnh:** vật không liên quan nhạt dần về màu `sky` 55%; ô được chọn có viền `accent-3d` bo góc.
- **Hiệu năng:** `frameloop="demand"`, chỉ `invalidate()` khi camera đang trôi; `dpr [1,2]`.
- **Thuộc tính canvas:** `data-r3f-scene="hero|map"`, `data-focus`, `data-shift`, `data-preset`, `data-filter`,
  `data-selected`, `data-font`. Sự kiện `r3f-select` trả `{kind, id}`.
- **Trang dữ liệu:** bảng là cách xem mặc định; bản đồ 3D là cách xem thêm, có danh sách DOM tương đương bên cạnh.
- **Dự phòng:** không có WebGL thì hiện minh họa CSS phẳng phía sau canvas.

## Kính và nền 3D (v2.1)

> Áp dụng cho **mọi trang trừ trang giới thiệu `/`** (US-26). Bản chuẩn: `design/handoff/glass-ui/` (README,
> `src/glass.css`, `src/AmbientBackground.tsx`, `preview/`). Lý do và nguồn: `docs/research/Liquid glass và nền 3D cho UI.md`.

**Cách làm.** Kính DOM (CSS `backdrop-filter`) phủ lên **một** canvas R3F cố định phía sau (`AmbientBackground`):
7 quả cầu mờ vàng → xanh vẽ bằng billboard + shader giả khối cầu, `flat`, không đèn, không hậu kỳ. Canvas
`aria-hidden`, không nhận chuột, nhịp 30 khung/giây, `dpr [0.75, 1]`, dừng khi tab ẩn; máy yếu
(`PerformanceMonitor`) hoặc không có WebGL thì chỉ còn gradient CSS `.amb-root`. Không dùng
`MeshTransmissionMaterial`, hậu kỳ DOF hay khúc xạ SVG.

### Ba tầng bề mặt

| Tầng | Lớp CSS | Dùng cho | Không dùng cho |
|---|---|---|---|
| 1. Kính (có blur 16px, trắng 44 % → 20 %) | `glass` | Thanh điều hướng nổi, đầu trang môn học (kèm thanh tab), thanh công cụ nổi, ô nhập chat | Bảng, đoạn văn dài, thẻ trong lưới |
| 2. Kính giả (không blur, kem 85–93%) | `tint` | Thẻ môn học, panel bọc bảng, panel hỏi đáp, panel lộ trình | — |
| 3. Nội dung | `surface` (86%), `surface-solid` (96%) | `surface-solid`: bảng, khung đọc giáo trình, bản ghi hỏi đáp, biểu mẫu dài. `surface`: hộp thông tin nhỏ trong thẻ | — |

- Tối đa **3** phần tử `.glass` mỗi màn; **không lồng** `.glass` trong `.glass` (pill/tab bên trong kính dùng `glass-inner`, không blur).
- Modal, toast, dropdown render qua portal ra ngoài phần tử `.glass` (kính tạo containing block cho `position: fixed`).
- **Chữ trên tầng 1 (`glass`) chỉ dùng `ink` hoặc `text`.** Lý do (tính trên nền xấu nhất, quả cầu `#6DB58A` tối 0,92×
  dưới kính trắng 20%): `ink` 7.50:1, `text` 5.73:1, nhưng `muted` 2.72:1 và `#8E3B1F` 3.33:1 — không đạt 4,5:1.
  Kính trong hơn bàn giao (bàn giao 62 % → 34 %; v2.1 dùng 44 % → 20 % theo quyết định chủ dự án 2026-12-08, US-26 v2).
  `muted` và chữ nhấn chỉ đặt trên `tint` / `surface` / `surface-solid` hoặc nền đặc.
- Công tắc người dùng trên thanh điều hướng: **"Nền chuyển động"** (tắt → khung tĩnh, WCAG 2.2.2) và **"Mặt nền đặc"**
  (`html[data-surface="solid"]` → mọi tầng thành `#FFFDF6`, không blur), lưu `localStorage`. `prefers-reduced-motion`
  → khung tĩnh. Trang nào đã có canvas WebGL riêng thì tắt nền (`off`) để chỉ có 1 WebGL.

### Token (trong `frontend/app/styles/glass.css`, `@theme`)

| Token | Giá trị | Dùng cho |
|---|---|---|
| `--color-glass-text-accent` | #8E3B1F | Chữ màu nhấn trên nền kem (bằng `accent-hover`) |
| `--color-leaf-300` / `-400` / `-500` | #A8D08D / #7CC394 / #6DB58A | Màu phối cho quả cầu nền |
| `--color-butter-200` | #FCEBB0 | Màu phối cho quả cầu nền |
| `--radius-glass` | 24px | Bo góc `glass`, `tint` (bề mặt `surface*` giữ 16px) |
| `--blur-glass` | 16px | `backdrop-filter: blur(16px) saturate(1.4)` |
| `--shadow-glass` | viền sáng trong + `0 24px 60px -30px rgba(35,27,22,.45)` | Chỉ cho `glass` |
| `--shadow-tint` | viền sáng trong + `0 24px 60px -32px rgba(35,27,22,.4)` | Chỉ cho `tint` |

Màu quả cầu (shader, `ORBS` trong `AmbientBackground.tsx`) và gradient `.amb-root` được viết cứng trong 2 file đó —
đây là miễn trừ có chủ đích, giống màu vật liệu three.js của landing. Chuyển động trôi của quả cầu là hàm sin liên tục
trong shader, không phải CSS easing.

### Tương phản (test tự động, Vitest)

Màu nền hiệu dụng = `α·kem + (1−α)·C`, C chạy qua mọi màu quả cầu (cả bản tối 0,92×) và gradient nền. Yêu cầu ≥ 4,5:1:

| Chữ | `tint` 85% | `surface` 86% | `surface-solid` 96% | `glass` (trắng 20%) |
|---|---|---|---|---|
| `ink` #231B16 | 14.53 | 14.66 | 16.06 | 7.50 |
| `text` #3B2F27 | 11.11 | 11.21 | 12.28 | 5.73 |
| `muted` #6E5F53 | 5.26 | 5.31 | 5.81 | 2.72 ✗ (cấm) |
| chữ nhấn #8E3B1F | 6.44 | 6.50 | 7.12 | 3.33 ✗ (cấm) |

## Figma & Claude Design

Canvas Claude Design "Giấy Ôn Tập – Giao diện" là bản tham chiếu thị giác của v2. Token ở front matter là
nguồn sự thật; Figma Variables đặt tên theo token (`colors.accent`, `rounded.lg`…).

## Implementation Notes

- `tokens.css` sinh từ front matter (Tailwind v4 `@theme`), tên token dùng gạch ngang.
- Bóng: thêm `--shadow-float` và `--shadow-raise` vào `@theme`.
- Mã 3D tham chiếu: `World.tsx`, `entry.tsx`, `mapData.ts`, `paper.tsx` (chỉ dùng `Label`, `ReadySignal`, `rng`).

## Do's and Don'ts

- **Nên:** một màu nhấn mỗi màn; bo tròn mọi thứ; nền sáng; số liệu lớn khi kể chuyện; nhãn trạng thái dạng viên thuốc.
- **Không nên:** góc vuông hoặc 2px; viền đậm; hai mảng lớn màu gốc cạnh nhau; chuyển động giật; chữ viết tay;
  màu ngoài token; 3D thay cho bảng trên trang dữ liệu; kính lồng kính; quá 3 `.glass` một màn; chữ `muted`/nhấn trên `.glass`;
  chữ màu `accent` #B5532F (chỉ làm nền nút).
