---
name: design-guard
description: Soát giao diện frontend so với DESIGN.md (token màu, font, bo góc, bóng, chuyển động steps, tương phản, trạng thái rỗng/tải/lỗi) và với frame Figma nếu có. Dùng trước khi mở PR có thay đổi giao diện, hoặc khi được gọi /design-guard.
---

# Soát giao diện theo DESIGN.md

## Nguồn chân lý
- `DESIGN.md` ở gốc repo: token YAML là bắt buộc, phần chữ là cách dùng. Token thắng Figma khi lệch; ghi lại chỗ lệch để sửa Figma.
- Nếu `specs/US-xx/plan.md` có link frame Figma: dùng skill chính chủ `figma-implement-design` (Figma remote MCP) để lấy design context và ảnh chụp, rồi so theo checklist bên dưới.

## Kiểm tự động
1. `npx @google/design.md lint DESIGN.md` phải 0 lỗi.
2. Token sinh ra (`frontend/app/styles/tokens.css`) khớp DESIGN.md: chạy lại `npx @google/design.md export --format css-tailwind DESIGN.md` và so `git diff`.
3. Tìm vi phạm trong các file đã đổi (`git diff --name-only origin/main...`):
   - mã hex hoặc `rgb(` viết cứng ngoài `tokens.css` / `ui.css` / `glass.css` (miễn trừ: màu vật liệu/đèn three.js trong `frontend/components/landing3d/*.ts(x)`, theo DESIGN.md mục 3D, US-23 v2; màu quả cầu trong `frontend/components/ambient/AmbientBackground.tsx`, DESIGN.md mục "Kính và nền 3D (v2.1)"; CSS của landing vẫn chỉ dùng token);
   - giá trị Tailwind tùy ý như `[#...]`, `[13px]`, `shadow-[...]`;
   - `transition`/`animation` dùng `ease`, `ease-in-out`, `cubic-bezier`, `steps()` viết tay thay vì biến `--ease-*` / `--duration-*` (DESIGN.md v2: chuyển động mượt, không bậc thang);
   - bóng ngoài `--shadow-float` / `--shadow-raise` / `--shadow-glass` (chỉ `.glass`) / `--shadow-tint` (chỉ `.tint`);
   - kính (v2.1): quá 3 phần tử `.glass` một màn, `.glass` lồng trong `.glass`, bảng/khung đọc/bản ghi hỏi đáp không nằm trên `surface-solid`, chữ `muted` hoặc chữ nhấn trên `.glass`, chữ màu `accent` #B5532F;
   - font ngoài Be Vietnam Pro, JetBrains Mono (v2 đã bỏ Fraunces, Patrick Hand);
   - `outline: none` mà không có focus ring thay thế.
4. Tương phản: theo bảng "Tương phản đã tính" trong DESIGN.md (chữ trắng chỉ trên `accent`, `primary`, `ink`; nhãn trạng thái dùng cặp `status-*-bg` + `status-*-text`).

## Kiểm bằng mắt (ghi vào mô tả merge)
- [ ] Mỗi màn hình chỉ một màu nhấn `accent` và tối đa một nút chính.
- [ ] Mọi khối bo tròn theo mục Shapes (thẻ 16, panel 20, nút/ô 10, nhãn 9999); thẻ có viền 1px `line`.
- [ ] Không có hai mảng lớn màu gốc cạnh nhau.
- [ ] Có trạng thái rỗng, đang tải, lỗi theo mục Voice & Content.
- [ ] Trang dữ liệu không dùng canvas 3D làm cách xem mặc định; chỉ có 1 canvas nền trang trí (`.amb-root`, `aria-hidden`), trang `/` không có nền này.
- [ ] 375px, 768px, 1440px không vỡ bố cục.

## Kết quả
Liệt kê vi phạm theo `file:dòng` và mức (chặn / nên sửa). Không tự sửa hàng loạt khi chưa được yêu cầu.
