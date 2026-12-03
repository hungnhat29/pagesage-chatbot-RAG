---
version: alpha
name: Giấy Ôn Tập (Paper Study Desk)
description: >-
  Hệ thiết kế cho web trợ lý ôn tập RAG (Next.js + React Three Fiber). Phong cách paper craft,
  stop motion, layered diorama trên bảng màu nâu vỏ cây, xanh ô liu, xanh xô thơm và giấy kem.
  Dùng chung cho Figma, Claude Design và Claude Code (kèm skill EnzeD/r3f-skills).
colors:
  primary: "#654D3E"
  secondary: "#8D9059"
  tertiary: "#C5C598"
  neutral: "#F5EECD"
  paper-base: "#F5EECD"
  paper-light: "#FBF7E6"
  paper-deep: "#EBE1B8"
  paper-kraft: "#D9C9A3"
  ink-strong: "#2E231C"
  ink-default: "#3B2C23"
  ink-soft: "#654D3E"
  bark-300: "#938278"
  bark-500: "#654D3E"
  bark-700: "#4C3A2E"
  bark-900: "#2E231C"
  olive-300: "#AFB18B"
  olive-500: "#8D9059"
  olive-700: "#5C5F33"
  olive-800: "#4A4C29"
  sage-200: "#E8E8D6"
  sage-300: "#D6D6B7"
  sage-500: "#C5C598"
  sage-700: "#9E9E7A"
  status-conflict: "#9A3F28"
  status-conflict-paper: "#E07A5F"
  status-warning: "#8A6416"
  status-warning-paper: "#D9A54A"
  status-success: "#5C5F33"
  status-success-paper: "#B5B87A"
  status-info: "#3F6470"
  status-info-paper: "#7FA6B0"
  night-surface: "#2E231C"
  night-raised: "#3B2C23"
  night-text: "#F5EECD"
  night-muted: "#C5C598"
  night-accent: "#B5B87A"
  shadow: "#2E231C"
  focus: "#2E231C"
typography:
  display:
    fontFamily: Fraunces
    fontSize: 48px
    fontWeight: 600
    lineHeight: 1.15
    letterSpacing: -0.01em
    fontVariation: "'SOFT' 100, 'WONK' 0, 'opsz' 72"
  display-mobile:
    fontFamily: Fraunces
    fontSize: 34px
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: -0.005em
    fontVariation: "'SOFT' 100, 'WONK' 0, 'opsz' 48"
  h1:
    fontFamily: Fraunces
    fontSize: 36px
    fontWeight: 600
    lineHeight: 1.2
    fontVariation: "'SOFT' 100, 'WONK' 0"
  h2:
    fontFamily: Fraunces
    fontSize: 28px
    fontWeight: 600
    lineHeight: 1.25
    fontVariation: "'SOFT' 100, 'WONK' 0"
  h3:
    fontFamily: Be Vietnam Pro
    fontSize: 22px
    fontWeight: 600
    lineHeight: 1.35
  title:
    fontFamily: Be Vietnam Pro
    fontSize: 18px
    fontWeight: 600
    lineHeight: 1.4
  body-lg:
    fontFamily: Be Vietnam Pro
    fontSize: 18px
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
    fontSize: 14px
    fontWeight: 500
    lineHeight: 1.3
    letterSpacing: 0.01em
  caption:
    fontFamily: Be Vietnam Pro
    fontSize: 12px
    fontWeight: 500
    lineHeight: 1.45
    letterSpacing: 0.02em
  handnote:
    fontFamily: Patrick Hand
    fontSize: 18px
    fontWeight: 400
    lineHeight: 1.35
  code:
    fontFamily: JetBrains Mono
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.55
    fontFeature: "'calt' 0"
rounded:
  none: 0px
  paper: 2px
  sm: 4px
  md: 8px
  lg: 14px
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
  gutter: 16px
  layer: 6px
  content-max: 1200px
  reading-max: 720px
motion:
  frame:
    duration: 83ms
    delay: 0ms
    timingFunction: steps(1, end)
  press:
    duration: 83ms
    delay: 0ms
    timingFunction: steps(1, end)
  lift:
    duration: 167ms
    delay: 0ms
    timingFunction: steps(2, end)
  step-in:
    duration: 250ms
    delay: 0ms
    timingFunction: steps(3, end)
  step-out:
    duration: 167ms
    delay: 0ms
    timingFunction: steps(2, end)
  flip:
    duration: 333ms
    delay: 0ms
    timingFunction: steps(4, end)
  page-slide:
    duration: 500ms
    delay: 0ms
    timingFunction: steps(6, end)
  boil:
    duration: 500ms
    delay: 0ms
    timingFunction: steps(3, jump-none)
  smooth-scroll:
    duration: 300ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0.8, 0.2, 1)
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.neutral}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: 10px 18px
    height: 40px
  button-primary-hover:
    backgroundColor: "{colors.bark-700}"
    textColor: "{colors.neutral}"
  button-primary-disabled:
    backgroundColor: "{colors.sage-300}"
    textColor: "{colors.ink-soft}"
  button-secondary:
    backgroundColor: "{colors.secondary}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: 10px 18px
    height: 40px
  button-secondary-hover:
    backgroundColor: "{colors.olive-300}"
    textColor: "{colors.ink-strong}"
  button-ghost:
    backgroundColor: "{colors.paper-base}"
    textColor: "{colors.ink-default}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: 10px 14px
    height: 40px
  card:
    backgroundColor: "{colors.paper-light}"
    textColor: "{colors.ink-default}"
    rounded: "{rounded.paper}"
    padding: 24px
  card-kraft:
    backgroundColor: "{colors.paper-kraft}"
    textColor: "{colors.ink-strong}"
    rounded: "{rounded.paper}"
    padding: 24px
  input:
    backgroundColor: "{colors.paper-light}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.body}"
    rounded: "{rounded.sm}"
    padding: 10px 12px
    height: 44px
  chip-citation:
    backgroundColor: "{colors.sage-300}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.caption}"
    rounded: "{rounded.sm}"
    padding: 2px 8px
  badge-source-main:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.neutral}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  badge-source-secondary:
    backgroundColor: "{colors.tertiary}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  tag-consistent:
    backgroundColor: "{colors.status-success-paper}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  tag-conflict:
    backgroundColor: "{colors.status-conflict-paper}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  tag-not-found:
    backgroundColor: "{colors.paper-deep}"
    textColor: "{colors.ink-default}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  tag-out-of-reading:
    backgroundColor: "{colors.status-warning-paper}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.caption}"
    rounded: "{rounded.paper}"
    padding: 2px 8px
  chat-bubble-user:
    backgroundColor: "{colors.tertiary}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.body}"
    rounded: "{rounded.md}"
    padding: 12px 16px
  chat-bubble-assistant:
    backgroundColor: "{colors.paper-light}"
    textColor: "{colors.ink-default}"
    typography: "{typography.body}"
    rounded: "{rounded.paper}"
    padding: 16px 20px
  progress-track:
    backgroundColor: "{colors.paper-deep}"
    rounded: "{rounded.paper}"
    height: 10px
  progress-fill:
    backgroundColor: "{colors.secondary}"
    rounded: "{rounded.paper}"
    height: 10px
  table-header:
    backgroundColor: "{colors.paper-deep}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.label}"
    padding: 10px 12px
  table-row:
    backgroundColor: "{colors.paper-light}"
    textColor: "{colors.ink-default}"
    typography: "{typography.body-sm}"
    padding: 10px 12px
  nav-bar:
    backgroundColor: "{colors.paper-base}"
    textColor: "{colors.ink-default}"
    typography: "{typography.label}"
    height: 64px
  toast-error:
    backgroundColor: "{colors.paper-light}"
    textColor: "{colors.status-conflict}"
    typography: "{typography.body-sm}"
    rounded: "{rounded.paper}"
    padding: 12px 16px
  sticky-note:
    backgroundColor: "{colors.status-warning-paper}"
    textColor: "{colors.ink-strong}"
    typography: "{typography.handnote}"
    rounded: "{rounded.none}"
    padding: 12px 14px
---

# Giấy Ôn Tập — DESIGN.md

File này là **nguồn chân lý duy nhất** về thị giác cho cả nhóm: người thiết kế trên Figma hoặc Claude Design, và Claude Code khi viết Next.js + React Three Fiber (với skill `EnzeD/r3f-skills`). Phần YAML ở đầu là **giá trị bắt buộc** (token); phần chữ bên dưới giải thích **cách dùng**. Khi chữ và token mâu thuẫn, token thắng; sửa chữ cho khớp.

Bốn màu gốc do nhóm chọn: `#654D3E` (nâu vỏ cây), `#8D9059` (ô liu), `#C5C598` (xô thơm), `#F5EECD` (giấy kem). Mọi màu khác trong file đều suy ra từ bốn màu này hoặc là màu trạng thái được chọn để hòa với chúng.

## Overview

**Ý tưởng chính: "bàn học bằng giấy".** Sinh viên ngồi trước một bàn làm việc thủ công: giáo trình là những tấm giấy kem xếp chồng, slide của giảng viên là những tấm thẻ nhỏ cắt từ giấy xô thơm, đường nối giữa slide và trang sách là những sợi chỉ nâu. Mọi thứ có độ dày, có bóng đổ thật, và chuyển động giật nhẹ như phim stop motion quay từng khung.

Vì sao phong cách này hợp với dự án:
- **Bài toán của sản phẩm là "nhiều lớp tài liệu chồng lên nhau"** (nguồn CHÍNH và PHỤ, sách và slide). Layered diorama biến khái niệm đó thành hình ảnh trực tiếp: lớp nằm dưới là sách, lớp nằm trên là slide.
- **Giấy gợi cảm giác học tập, chậm và tin cậy**, đối lập với cảm giác "AI bóng bẩy" của các công cụ khác.
- **Bảng màu đất ấm, độ bão hòa thấp** giúp các trang nhiều chữ (bảng đối chiếu, chat, mục lục) đọc lâu không mỏi.

Năm nguyên tắc, xếp theo thứ tự ưu tiên khi có xung đột:
1. **Đọc được trước, đẹp sau.** Chữ luôn đạt tương phản WCAG AA (≥ 4.5:1). Không đặt hiệu ứng giấy (vân, mép xé) dưới vùng chữ dài.
2. **Lớp giấy = thứ bậc thông tin.** Càng quan trọng hoặc càng đang tương tác thì càng nằm cao (bóng đổ dài hơn). Không dùng bóng đổ để trang trí.
3. **Trang dữ liệu yên tĩnh, trang giới thiệu biểu cảm.** Thư viện môn học, bảng đối chiếu, kiểm tra lệch, hỏi đáp và benchmark dùng phong cách giấy ở mức nhẹ (màu, bóng, mép). Diorama 3D và chuyển động stop motion mạnh chỉ ở landing, trạng thái rỗng và bản đồ trực quan.
4. **Chuyển động theo khung hình.** Mọi chuyển động dùng `steps()` ở nhịp 12 khung/giây (mỗi khung 83 ms), không dùng easing mượt, trừ cuộn trang.
5. **Một thế giới vật liệu.** Giấy, bìa kraft, băng dính giấy, ghim, chỉ. Không kính mờ (glassmorphism), không neon, không gradient bóng, không glow.

## Colors

### Vai trò màu

| Token | Hex | Tên gọi | Dùng cho |
|---|---|---|---|
| `primary` / `bark-500` | `#654D3E` | Nâu vỏ cây | Nút chính, badge NGUỒN CHÍNH, chỉ nối trong bản đồ, chữ phụ (6.7:1 trên giấy kem) |
| `secondary` / `olive-500` | `#8D9059` | Ô liu | Nút phụ, thanh tiến độ, điểm nhấn diện tích vừa. **Không dùng làm màu chữ trên nền sáng** |
| `tertiary` / `sage-500` | `#C5C598` | Xô thơm | Nền thẻ slide, bong bóng chat của người dùng, badge NGUỒN PHỤ, chip trích dẫn (bản nhạt `sage-300`) |
| `neutral` / `paper-base` | `#F5EECD` | Giấy kem | Nền trang |
| `paper-light` | `#FBF7E6` | Giấy trắng ngà | Bề mặt thẻ, ô nhập, bảng (một lớp giấy "cao" hơn nền) |
| `paper-deep` | `#EBE1B8` | Giấy kem đậm | Tiêu đề bảng, rãnh thanh tiến độ, nền "không tìm thấy" |
| `paper-kraft` | `#D9C9A3` | Bìa kraft | Khay, ngăn kéo, khối nền trong diorama |
| `ink-strong` | `#2E231C` | Mực nâu đen | Tiêu đề, chữ trên mọi nền màu (ô liu, xô thơm, cam đất) |
| `ink-default` | `#3B2C23` | Mực nâu | Chữ thân bài |
| `ink-soft` | `#654D3E` | Mực nhạt | Chữ phụ, chú thích, số trang |

### Màu trạng thái (dùng cho nhãn đối chiếu và kiểm tra lệch)

Mỗi trạng thái có hai sắc độ: bản **đậm** để làm chữ/viền trên giấy, bản **paper** để làm nền nhãn (luôn đi với chữ `ink-strong`).

| Trạng thái | Đậm (chữ) | Paper (nền nhãn) | Dùng trong dự án |
|---|---|---|---|
| Mâu thuẫn | `#9A3F28` | `#E07A5F` | Cảnh báo "slide mâu thuẫn với sách", lỗi |
| Cảnh báo | `#8A6416` | `#D9A54A` | "Ngoài danh sách đọc", sắp hết hạn mức, giấy nhớ |
| Nhất quán / thành công | `#5C5F33` | `#B5B87A` | "Nhất quán", tải xong, test đạt |
| Thông tin | `#3F6470` | `#7FA6B0` | Gợi ý, mẹo, trạng thái đang xử lý |
| Không tìm thấy | `ink-default` | `paper-deep` | "Không có trong sách" (trung tính, **không** dùng màu lỗi) |

Màu trạng thái không bao giờ là tín hiệu duy nhất: luôn kèm chữ nhãn và biểu tượng (ví dụ ⚠ cho mâu thuẫn), vì người mù màu đỏ-xanh khó phân biệt cam đất với ô liu.

### Tương phản đã tính (WCAG 2.x)

| Cặp | Tỉ lệ | Kết luận |
|---|---|---|
| `ink-strong` trên `paper-base` | 13.1 | Mọi cỡ chữ |
| `ink-default` trên `paper-base` | 11.5 | Thân bài |
| `bark-500` trên `paper-base` | 6.7 | Chữ phụ, link |
| `paper-base` trên `bark-500` (nút chính) | 6.7 | Đạt AA |
| `ink-strong` trên `olive-500` (nút phụ) | 4.56 | Vừa đạt AA, không giảm cỡ dưới 14px |
| `paper-base` trên `olive-500` | 2.87 | **Cấm** dùng cho chữ |
| `olive-700` trên `paper-base` | 5.73 | Được dùng nếu cần chữ màu ô liu |
| `ink-strong` trên `sage-500` | 8.6 | Bong bóng chat, badge PHỤ |
| `bark-500` trên `sage-500` | 4.4 | **Không** dùng cho chữ thường |
| `status-conflict` trên `paper-base` | 5.78 | Chữ lỗi |
| `status-warning` trên `paper-base` | 4.6 | Chữ cảnh báo, ≥ 14px |
| `status-info` trên `paper-base` | 5.51 | Chữ thông tin |
| `ink-strong` trên `status-conflict-paper` | 5.18 | Nhãn mâu thuẫn |
| `night-text` trên `night-surface` | 13.1 | Chế độ tối |

### Tỉ lệ dùng màu

Theo quy tắc 60-30-10: **60% giấy** (`paper-*`), **30% xô thơm và ô liu** (thẻ slide, nút phụ, thanh tiến độ), **10% nâu vỏ cây** (nút chính, chỉ nối, badge CHÍNH). Mỗi màn hình chỉ có **một** nút nâu đậm nổi bật nhất.

### Chế độ tối "bàn học ban đêm" (tùy chọn)

Nền `night-surface` `#2E231C`, lớp nổi `night-raised` `#3B2C23`, chữ `night-text` `#F5EECD`, chữ phụ `night-muted` `#C5C598` (8.6:1), điểm nhấn `night-accent` `#B5B87A` (7.4:1). Bóng đổ trong chế độ tối thay bằng viền sáng 1px `rgba(245,238,205,0.08)` ở mép trên của tấm giấy. Chỉ làm chế độ này nếu backlog còn giờ.

## Typography

| Token | Font | Dùng cho |
|---|---|---|
| `display`, `display-mobile` | Fraunces (variable, SOFT 100) | Tiêu đề landing, tên môn học trên bìa |
| `h1`, `h2` | Fraunces | Tiêu đề trang, tiêu đề phần |
| `h3`, `title` | Be Vietnam Pro 600 | Tiêu đề thẻ, tiêu đề bảng, tên slide |
| `body-lg`, `body`, `body-sm` | Be Vietnam Pro 400 | Thân bài, câu trả lời chat, bảng |
| `label`, `caption` | Be Vietnam Pro 500 | Nút, nhãn, badge, số trang, trích dẫn |
| `handnote` | Patrick Hand | Giấy nhớ, chú thích viết tay trong diorama, lời nhắc trạng thái rỗng (tối đa 1–2 câu) |
| `code` | JetBrains Mono | Code Java trong câu trả lời và Code Fragment |

Ba font chữ chính đều có bộ ký tự tiếng Việt: Fraunces và Patrick Hand có subset `latin`, `latin-ext`, `vietnamese` theo Fontsource; Be Vietnam Pro được thiết kế cho tiếng Việt.

**Quy tắc cho tiếng Việt**
- Line-height thân bài tối thiểu 1.5 (token dùng 1.6) để dấu thanh chồng (ví dụ "ỗ", "ậ") không đụng dòng trên.
- Không dùng `letter-spacing` âm cho chữ thường; chỉ tiêu đề Fraunces được −0.01em.
- Không viết hoa toàn bộ câu dài; chữ hoa chỉ cho nhãn ngắn như `CHÍNH`, `PHỤ`.
- Patrick Hand không có chữ đậm và nghiêng: không giả lập bằng `font-weight: bold`.
- Giữ thuật ngữ tiếng Anh nguyên dạng, có thể in nghiêng nhẹ hoặc đặt trong `code` nếu là tên class/method: *amortized analysis* (phân tích khấu hao), `ArrayStack`.

**Nạp font**
- Web: tự host bằng Fontsource (`@fontsource-variable/fraunces`, `@fontsource/be-vietnam-pro`, `@fontsource/patrick-hand`, `@fontsource-variable/jetbrains-mono`) hoặc `next/font/google` với `subsets: ['latin', 'vietnamese']`. Không phụ thuộc CDN lúc chạy.
- 3D (drei `<Text>` dùng troika): truyền **file font tự host** dạng `.woff` hoặc `.ttf` có glyph tiếng Việt qua prop `font`. Nếu không, troika tự tải font dự phòng từ CDN lúc chạy và có thể thiếu dấu.

## Layout & Spacing

- **Lưới:** 12 cột, gutter `spacing.gutter` (16px), lề trang 24px trên desktop, 16px trên di động. Chiều rộng nội dung tối đa `spacing.content-max` (1200px); khối đọc dài (câu trả lời chat, nội dung mục sách) tối đa `spacing.reading-max` (720px).
- **Thang khoảng cách:** bội số của 4px (`xs` 4, `sm` 8, `md` 16, `lg` 24, `xl` 32, `2xl` 48, `3xl` 64). Không dùng số lẻ ngoài thang.
- **Mật độ:** trang dữ liệu dùng `md` giữa các khối và `sm` trong bảng; landing dùng `2xl`–`3xl`.
- **Điểm ngắt:** 640px (di động → máy tính bảng), 1024px (máy tính bảng → desktop), 1440px (desktop rộng). Kiểm giao diện ở 375, 768 và 1440px.

Bố cục từng trang của dự án:

| Trang | Bố cục | Mức "giấy" |
|---|---|---|
| Landing | Hero diorama 3D toàn chiều ngang, bên dưới 3 thẻ giới thiệu | Mạnh |
| Thư viện môn học | Lưới thẻ môn học dạng bìa sách kraft | Vừa |
| Tải tài liệu | Vùng kéo-thả hình "khay giấy" + danh sách tài liệu có badge CHÍNH/PHỤ + thanh tiến độ | Vừa |
| Mục lục | Cây 3 cấp bên trái (280px), nội dung mục bên phải | Nhẹ |
| Đối chiếu | Bảng full-width; nút chuyển "Bảng / Bản đồ" ở góc phải; bản đồ mở dạng 2.5D/3D | Nhẹ (bảng), mạnh (bản đồ) |
| Kiểm tra lệch | Tóm tắt đầu trang + danh sách cặp "slide ↔ sách" hai cột | Nhẹ |
| Hỏi đáp | Cột chat 720px, ngăn trích dẫn trượt từ phải | Nhẹ |
| Lộ trình ôn | Danh sách checklist như tờ giấy ghim trên bảng bần | Vừa |
| Benchmark | Bảng số liệu và biểu đồ 2D | Nhẹ |

## Elevation & Depth

Chiều sâu được tạo bằng **các lớp giấy xếp chồng**, mỗi lớp có bóng đổ "cứng ở gần, mềm ở xa" như giấy thật dưới đèn bàn chiếu từ trên-trái. Bóng luôn lệch xuống dưới và sang phải.

| Mức | Dùng cho | CSS `box-shadow` | Lệch Z trong 3D |
|---|---|---|---|
| 0 – Mặt bàn | Nền trang | không | 0 |
| 1 – Tờ giấy | Thẻ, bảng, ô nhập | `1px 1px 0 rgba(46,35,28,0.18), 0 2px 4px rgba(46,35,28,0.10)` | 0.02 |
| 2 – Thẻ nổi | Thẻ đang hover, menu thả xuống | `2px 2px 0 rgba(46,35,28,0.20), 0 6px 12px rgba(46,35,28,0.14)` | 0.06 |
| 3 – Tấm phủ | Ngăn trích dẫn, popover, toast | `3px 3px 0 rgba(46,35,28,0.22), 0 12px 24px rgba(46,35,28,0.16)` | 0.12 |
| 4 – Cửa sổ | Hộp thoại | `4px 4px 0 rgba(46,35,28,0.24), 0 20px 40px rgba(46,35,28,0.20)` | 0.20 |

Quy tắc:
- Khi hover, phần tử **nhảy** lên một mức trong 2 khung (`motion.lift`) và dịch `-1px, -1px`; khi nhấn thì về mức 0 trong 1 khung (`motion.press`).
- Không quá 3 mức khác nhau trên cùng một màn hình.
- **Vân giấy:** lớp phủ toàn trang bằng SVG `feTurbulence` (baseFrequency ~0.8, 1 octave), độ mờ 4–6%, `pointer-events: none`. Không đặt vân lên ô nhập, bảng và khối code.
- **Mép giấy:** thẻ ở landing, lộ trình ôn và trạng thái rỗng có thể dùng mép răng cưa nhẹ (deckled) bằng `mask-image` SVG; thẻ trong trang dữ liệu giữ mép thẳng, bo `rounded.paper` (2px).

## Shapes

- **Hình cơ bản:** chữ nhật bo 2px như giấy cắt bằng dao rọc giấy. Nút bo `rounded.sm` (4px), bong bóng chat người dùng bo `rounded.md` (8px). Không dùng hình viên thuốc (`full`) trừ avatar và chấm trạng thái.
- **Chi tiết thủ công (dùng tiết chế, tối đa 1 loại mỗi khối):** băng dính giấy (dải `paper-deep` hơi nghiêng 3–6°, mờ 85%) để "dán" ảnh hoặc giấy nhớ; ghim tròn màu `bark-500` cho thẻ trên bảng lộ trình; góc gấp (tam giác `paper-deep` ở góc phải trên) cho mục "ngoài danh sách đọc"; chỉ khâu nét đứt `bark-500` làm đường phân cách ở landing.
- **Biểu tượng:** bộ Lucide nét 1.75px màu `ink-default`. Biểu tượng minh họa lớn (trạng thái rỗng) vẽ theo kiểu giấy cắt phẳng, 2–3 lớp, chỉ dùng màu trong bảng.
- **Minh họa:** cảnh giấy cắt nhiều lớp (núi sách, cây bút chì, lọ mực). Không dùng ảnh chụp, không dùng ảnh AI có chữ.

## Motion & Micro-interactions

Chuyển động mô phỏng **stop motion quay "on twos"**: 12 khung/giây, mỗi khung 83ms. Mọi transition giao diện dùng `steps(n, end)` theo token `motion.*`; số bước = thời lượng ÷ 83ms.

| Token | Thời lượng | Dùng cho |
|---|---|---|
| `press` | 1 khung | Nhấn nút, tick checkbox |
| `lift` | 2 khung | Hover thẻ, nút |
| `step-in` / `step-out` | 3 / 2 khung | Popover, toast, ngăn trích dẫn xuất hiện/biến mất |
| `flip` | 4 khung | Lật thẻ câu hỏi tự kiểm tra (mặt trước → đáp án) |
| `page-slide` | 6 khung | Chuyển trang: tờ giấy mới trượt vào từ phải |
| `boil` | 3 khung lặp | "Rung" nhẹ của nét vẽ tay ở trạng thái rỗng và hero |
| `smooth-scroll` | 300ms mượt | Cuộn tới mục, cuộn tới trích dẫn (ngoại lệ duy nhất không dùng steps) |

**Hiệu ứng "boil" (rung khung)**: mỗi 3 khung, xoay phần tử ngẫu nhiên trong ±0.6° và dịch ±0.5px, lặp vòng 3 trạng thái cố định (không ngẫu nhiên mỗi lần) để ảnh chụp test ổn định. Chỉ áp cho minh họa và hero, không áp cho chữ dài, nút hay bảng.

**Trạng thái tải**: không dùng spinner tròn. Dùng thanh tiến độ hình dải giấy được "cắt" dần (ô liu trên rãnh `paper-deep`), cập nhật theo bước; khi không biết tiến độ thì dùng 3 tấm giấy nhỏ lật lần lượt (`flip`).

**Giảm chuyển động**: khi `prefers-reduced-motion: reduce`, tắt `boil`, `page-slide` và parallax diorama; mọi transition khác còn 1 khung; diorama 3D đứng yên ở khung đẹp nhất.

## Voice & Content Strategy

- **Giọng:** người anh/chị khóa trên tận tình, rõ ràng, không màu mè. Xưng "bạn".
- **Ngôn ngữ:** giao diện tiếng Việt; thuật ngữ kỹ thuật giữ tiếng Anh, lần đầu kèm chú giải tiếng Việt trong ngoặc.
- **Nhãn cố định:** `CHÍNH` (giáo trình), `PHỤ` (slide, tài liệu tham khảo), `Nhất quán`, `Mâu thuẫn — cần xác nhận`, `Không có trong sách`, `Ngoài danh sách đọc`.
- **Không phán xét giảng viên:** viết "Slide khác sách ở điểm này — bạn nên hỏi lại giảng viên", không viết "Slide sai".
- **Trích dẫn:** luôn dạng `[6.1.2, tr. 230]` hoặc `[Slide 10]`, đặt cuối câu.
- **Trạng thái rỗng / lỗi (ví dụ):**
  - Thư viện trống: "Bàn học còn trống. Tải giáo trình đầu tiên để bắt đầu." (kèm giấy nhớ `handnote`).
  - Không tìm thấy trong tài liệu: "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình."
  - Hết hạn mức: "Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé."
  - Lỗi tải tệp: nói rõ lý do và cách sửa ("Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại.").

## Components

Mỗi component có token tương ứng trong YAML. Phần dưới mô tả hình dáng, trạng thái và hành vi mà token không diễn đạt được.

**Nút (`button-primary`, `button-secondary`, `button-ghost`)**
- Chính: nền nâu vỏ cây, chữ giấy kem, bóng mức 1. Hover: nền `bark-700`, nhảy lên mức 2. Nhấn: bóng về 0, dịch `1px, 1px`.
- Phụ: nền ô liu, chữ `ink-strong`. Ghost: không nền khi đứng yên, chỉ có gạch chân nét đứt khi hover.
- Đang xử lý: thay chữ bằng "Đang xử lý…" và 3 chấm lật theo khung; không đổi chiều rộng nút.
- Focus bàn phím (mọi phần tử tương tác): viền 2px `focus` cách mép 2px trên nền giấy; không bao giờ tắt outline.

**Thẻ (`card`, `card-kraft`)**: tờ giấy `paper-light`, bóng mức 1. Thẻ môn học dùng `card-kraft` như bìa sách, có dải gáy `bark-500` rộng 8px bên trái.

**Ô nhập (`input`)**: nền `paper-light`, viền dưới 2px `ink-soft` như dòng kẻ vở; focus đổi viền dưới sang `ink-strong` và thêm focus ring. Lỗi: viền dưới `status-conflict` + dòng thông báo dưới ô.

**Vùng tải tài liệu**: khay giấy viền nét đứt `bark-300`, biểu tượng tờ giấy; khi kéo tệp vào, khay nhảy lên mức 2 và đổi nền sang `sage-200`. Mỗi tài liệu đã tải là một thẻ có badge vai trò và thanh tiến độ.

**Badge nguồn (`badge-source-main`, `badge-source-secondary`)**: hình nhãn giấy dán, chữ hoa ngắn `CHÍNH` / `PHỤ`. Xuất hiện ở mọi nơi tài liệu hiện ra (danh sách, trích dẫn, bản đồ).

**Nhãn trạng thái (`tag-*`)**: nhãn giấy nhỏ; mâu thuẫn có biểu tượng ⚠, ngoài danh sách đọc có góc gấp, không tìm thấy dùng viền nét đứt và nền trung tính.

**Bảng đối chiếu & kiểm tra lệch (`table-header`, `table-row`)**: bảng giấy phẳng, không vân, không mép răng cưa, kẻ dòng 1px `paper-deep`. Hàng đang chọn có vạch trái 4px `secondary`. Cặp "slide ↔ sách" hiển thị hai cột: trái là thẻ xô thơm (slide), phải là tờ giấy ngà (sách), câu trích nguyên văn được tô nền `status-warning-paper` mờ 35%.

**Hỏi đáp (`chat-bubble-user`, `chat-bubble-assistant`, `chip-citation`)**: tin nhắn người dùng là thẻ xô thơm bo 8px ở bên phải; câu trả lời là tờ giấy ngà rộng tối đa 720px có bóng mức 1. Chip trích dẫn bấm được, mở ngăn trích dẫn (mức 3) trượt từ phải với `step-in`. Câu trả lời hiện dần theo từng đoạn, không theo từng ký tự.

**Thanh tiến độ (`progress-track`, `progress-fill`)**: dải giấy cao 10px; phần đã xong có mép phải răng cưa như vừa được xé.

**Thông báo (`toast-error` và các biến thể)**: tờ giấy nhỏ mức 3 ở góc dưới phải, có vạch trái 4px màu trạng thái; tự ẩn sau 6 giây trừ lỗi.

**Giấy nhớ (`sticky-note`)**: chỉ dùng trong trạng thái rỗng, landing và lộ trình ôn; nghiêng 1–2°, có băng dính giấy ở mép trên.

**Trạng thái bắt buộc cho mọi màn hình dữ liệu**: rỗng (minh họa giấy + giấy nhớ + nút hành động), đang tải (thanh giấy hoặc thẻ khung xám `paper-deep` không nhấp nháy), lỗi (toast + thông báo tại chỗ), một phần (ví dụ slide ảnh chưa đọc được). Đây cũng là các trạng thái mà test Playwright phải phủ.

## 3D Diorama (React Three Fiber)

Phần này dành cho Claude Code khi dùng `EnzeD/r3f-skills`. Skill lo **kỹ thuật** dựng hình; file này quyết định **thẩm mỹ**. Khi skill gợi ý vật liệu, ánh sáng hay hậu kỳ khác với phần này, làm theo phần này.

**Phiên bản (ghim chính xác):** React Three Fiber 9.x với WebGL (không dùng v10 alpha / WebGPU), `@react-three/drei` 10.x, React 19.3.x. Canvas luôn nằm trong client component, nạp bằng `next/dynamic` với `ssr: false`, chỉ ở trang landing và chế độ "Bản đồ".

**Máy quay**
- Perspective FOV 28–32° (gần như phẳng, giống máy quay stop motion nhìn vào hộp diorama), nhìn chếch xuống 15–25°.
- Bản đồ dữ liệu có 3 preset: "Nhìn thẳng" (2.5D, mặc định), "Nghiêng" (3D), "Từ trên xuống". Chuyển preset bằng bước 6 khung, không bay mượt.
- Giới hạn xoay ±25° quanh trục dọc; không cho lật ngược cảnh.

**Ánh sáng**: một đèn hướng chính màu ấm `#FFF1D6` cường độ ~2.2 từ trên-trái (khớp hướng bóng CSS), một hemisphere light (trời `#F5EECD`, đất `#654D3E`, cường độ ~0.6). Bật bóng đổ: `shadow-mapSize` 1024, bias nhỏ để giấy không bị sọc; hoặc dùng `<ContactShadows>` của drei cho mặt bàn. Không dùng HDR environment màu lạnh.

**Vật liệu giấy**
- `MeshStandardMaterial`, `roughness` 0.92–1.0, `metalness` 0, `side: DoubleSide` cho tấm mỏng.
- Màu lấy từ token; texture màu phải đặt `colorSpace = SRGBColorSpace` (R3F v9 không còn tự chuyển).
- Vân giấy bằng một normal map hoặc bump map dùng chung (tile 512px), cường độ thấp (normalScale ~0.25).
- Hình cắt (cây, núi sách, chữ cắt) dùng texture có alpha + `alphaTest` 0.5, không dùng `transparent` để tránh lỗi sắp xếp lớp.
- Độ dày giấy: tấm phẳng thêm một cạnh `paper-kraft` dày 0.01–0.02 đơn vị (hoặc `ExtrudeGeometry` depth nhỏ) để thấy mép khi nghiêng.

**Lớp diorama**: các lớp cách nhau `0.06` đơn vị theo trục Z (tương ứng `spacing.layer`). Lớp sau tối hơn một bậc (sage → olive → bark), lớp trước sáng hơn (cream). Parallax theo con trỏ tối đa 2° và cũng chạy theo bước khung.

**Stop motion trong 3D**: `frameloop="demand"`; một bộ đếm thời gian gọi `invalidate()` 12 lần/giây chỉ khi có chuyển động. Vị trí và góc xoay đổi theo khung (lượng tử hóa), không nội suy mượt. Hiệu ứng `boil` dùng 3 bộ lệch cố định ±0.004 rad.

**Hậu kỳ**: không bloom, không chromatic aberration, không glow. Được phép: vignette rất nhẹ và lớp noise/grain mờ 3–5% để khớp vân giấy CSS.

**Ánh xạ dữ liệu cho bản đồ "sách ↔ slide"**

| Dữ liệu | Hình thể giấy | Màu / chi tiết |
|---|---|---|
| Chương | Dải giấy dài (kệ), xếp theo số trang từ trái sang phải | `paper-kraft`, tên chương `h3` |
| Mục / tiểu mục | Thẻ giấy dựng trên dải chương, cao tỉ lệ số trang | `paper-light`; mục trong danh sách đọc có ghim `bark-500` |
| Slide | Thẻ nhỏ xô thơm ở lớp phía trước | `sage-500`, số slide `caption` |
| Liên kết đối chiếu | Sợi chỉ nối slide với mục | `bark-500`, độ dày theo điểm khớp; chỉ hiện của phần tử đang chọn và lân cận |
| Ngoài danh sách đọc | Góc gấp trên thẻ mục | `status-warning-paper` |
| Không có trong sách | Thẻ slide không có chỉ, viền nét đứt, hơi nghiêng | `paper-deep` |
| Mâu thuẫn | Nhãn giấy dán ⚠ | `status-conflict-paper` |
| Đang chọn | Nhảy lên 1 lớp (+0.06 Z), bóng dài hơn, các phần tử khác mờ còn 35% | — |

Chi tiết tương tác: hover hiện nhãn tên (drei `<Text>` với font tự host); click mở bảng chi tiết là DOM thật (không vẽ trong canvas) để đọc dễ và test được. Nhãn chỉ hiện cho phần tử đang hover, đang chọn và cấp chương; không hiện toàn bộ ~300 nhãn cùng lúc.

**Hero landing**: diorama "núi sách" 4–5 lớp giấy cắt (mặt bàn kraft → núi ô liu → đồi xô thơm → tờ sách kem mở ra → slide bay như cánh chim), có `boil` và parallax theo con trỏ. Ảnh tĩnh (poster) của cảnh đẹp nhất hiển thị trước khi canvas sẵn sàng và khi không có WebGL.

**Ngân sách hiệu năng**: ≤ 150 draw call (dùng `<Instances>` cho thẻ mục và thẻ slide), `dpr={[1, 2]}`, texture ≤ 1024px, toàn cảnh hero ≤ 2 MB tài nguyên. Gọi `.dispose()` cho tài nguyên tự tạo khi rời trang.

**Dự phòng và test**
- Trang Đối chiếu mặc định là **Bảng**; "Bản đồ" là chế độ bật thêm. Khi không có WebGL hoặc khi bật giảm chuyển động, bản đồ hiện bản 2D tĩnh dùng cùng token màu.
- Canvas đặt `data-ready="true"` sau khung hình đầu tiên; layout bản đồ phải tất định (cùng dữ liệu → cùng vị trí) để ảnh chụp test ổn định.
- Mọi điều khiển (lọc, preset máy quay, tìm kiếm) là DOM có `data-testid`, không nằm trong canvas.

## Figma & Claude Design

- **Biến (Variables)** trong Figma đặt tên giống đường dẫn token: bộ `color` (ví dụ `paper/base`, `ink/strong`, `status/conflict-paper`), bộ `spacing`, bộ `rounded`. Chế độ (mode) `light` và `night` cho bộ màu.
- **Kiểu chữ (Text styles)** đặt tên theo token typography: `display`, `h1`, … `handnote`, `code`.
- **Hiệu ứng (Effect styles)**: `elevation/1` … `elevation/4` đúng giá trị bóng ở phần Elevation & Depth.
- **Component** Figma đặt tên trùng token component (`button-primary`, `tag-conflict`, …) và có đủ biến thể trạng thái (default, hover, focus, disabled, loading).
- **Vân giấy** là một image fill dùng chung ở 5% opacity trên frame nền; mép răng cưa làm bằng vector mask dùng lại.
- Với Claude Design hoặc công cụ AI thiết kế khác: đính kèm file này và yêu cầu "dùng đúng token trong DESIGN.md, không thêm màu mới".
- Khi Claude Code dựng giao diện từ Figma (skill `figma-implement-design`), token trong file này thắng nếu Figma lệch; ghi lại chỗ lệch để sửa Figma.

## Implementation Notes

- **Kiểm tra file:** `npx @google/design.md lint DESIGN.md` (CLI chính thức của định dạng DESIGN.md, bản 0.4.0). Bản hiện tại của file: 0 lỗi; các cảnh báo còn lại là token bảng màu chưa được component nào tham chiếu (cố ý giữ cho 3D và trạng thái) và nhóm `motion` chưa được CLI xuất ra.
- **Sinh token cho code:** `npx @google/design.md export --format css-tailwind DESIGN.md > app/styles/tokens.css` (Tailwind v4 `@theme`), hoặc `--format dtcg` để nạp vào Figma Tokens Studio. Không sửa tay file sinh ra; sửa DESIGN.md rồi sinh lại. Tên màu dùng gạch nối (`paper-base`, `ink-strong`) vì bản export Tailwind v4 không nhận tên có dấu chấm.
- **Phần CLI chưa xuất** (chuyển động và bóng đổ) đặt trong `app/styles/paper.css`, viết tay theo đúng token:

```css
:root {
  --frame: 83ms;
  --ease-press: steps(1, end);
  --ease-lift: steps(2, end);
  --ease-step-in: steps(3, end);
  --ease-flip: steps(4, end);
  --ease-page: steps(6, end);
  --elevation-1: 1px 1px 0 rgb(46 35 28 / 0.18), 0 2px 4px rgb(46 35 28 / 0.10);
  --elevation-2: 2px 2px 0 rgb(46 35 28 / 0.20), 0 6px 12px rgb(46 35 28 / 0.14);
  --elevation-3: 3px 3px 0 rgb(46 35 28 / 0.22), 0 12px 24px rgb(46 35 28 / 0.16);
  --elevation-4: 4px 4px 0 rgb(46 35 28 / 0.24), 0 20px 40px rgb(46 35 28 / 0.20);
}
@media (prefers-reduced-motion: reduce) {
  :root { --ease-lift: steps(1, end); --ease-step-in: steps(1, end); --ease-flip: steps(1, end); --ease-page: steps(1, end); }
}
```

- **3D đọc màu từ cùng nguồn:** sinh `design-tokens.ts` từ `--format dtcg`, dùng cho cả CSS-in-JS lẫn vật liệu R3F; không gõ lại mã hex trong component 3D. Màu đèn `#FFF1D6` là ngoại lệ duy nhất (màu ánh sáng, không phải màu bề mặt).
- **Trong `CLAUDE.md` của repo**, thêm: "Mọi quyết định thị giác theo `DESIGN.md`. Không thêm màu, font, bóng, easing ngoài token. Trang dữ liệu không dùng canvas 3D. Khi skill r3f-skills gợi ý khác phần 3D Diorama của DESIGN.md, làm theo DESIGN.md."

## Do's and Don'ts

**Nên**
- Dùng giấy kem làm nền, mực nâu làm chữ; chỉ một nút nâu nổi bật mỗi màn hình.
- Đặt chữ `ink-strong` trên mọi nền màu (ô liu, xô thơm, cam đất, vàng nghệ).
- Tạo chiều sâu bằng lớp giấy và bóng đổ lệch xuống-phải.
- Dùng `steps()` cho mọi chuyển động giao diện, theo nhịp 83ms.
- Giữ trang dữ liệu phẳng, gọn; dồn sự biểu cảm vào landing, trạng thái rỗng và bản đồ.
- Kèm chữ và biểu tượng cho mọi màu trạng thái.
- Tự host font có subset tiếng Việt cho cả web lẫn 3D.

**Không nên**
- Đặt chữ giấy kem trên nền ô liu (2.87:1) hoặc chữ nâu trên nền xô thơm (4.4:1).
- Dùng gradient bóng, glassmorphism, neon, glow, bloom hay bo tròn lớn kiểu viên thuốc.
- Phủ vân giấy hoặc mép răng cưa lên bảng, ô nhập, khối code, câu trả lời dài.
- Dùng màu đỏ lỗi cho "Không có trong sách" — đó là trạng thái trung tính.
- Đưa canvas 3D vào trang thư viện, tải tài liệu, kiểm tra lệch hay hỏi đáp.
- Để nhãn 3D phụ thuộc font tải từ CDN, hoặc hiện toàn bộ nhãn cùng lúc.
- Thêm màu ngoài bảng mà không cập nhật file này trước.
