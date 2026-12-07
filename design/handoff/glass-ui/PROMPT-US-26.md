# Prompt cho Claude Code: US-26 — Giao diện kính + nền 3D cầu mờ (mọi trang trừ trang giới thiệu)

Trước khi dán: sửa `CLAUDE.md` theo mục 0 của `design/handoff/glass-ui/README.md` (hoặc dán luôn, prompt có bước 1 làm việc đó).

```
Làm US-26: đổi giao diện mọi trang TRỪ trang giới thiệu (US-23) sang kiểu kính (liquid glass) trên nền 3D
quả cầu mờ vàng–xanh, giữ chữ dễ đọc trên trang dữ liệu.

Đọc trước:
- design/handoff/glass-ui/README.md (cách làm, 3 tầng bề mặt, bảng áp dụng từng trang, cấu trúc Next.js, test)
- design/handoff/glass-ui/src/ (AmbientBackground.tsx, glass.css, preview.tsx) — bản chuẩn
- Mở design/handoff/glass-ui/preview/index.html (và ?p=table) để thấy hình và hành vi chuẩn
- docs/research/Liquid glass và nền 3D cho UI.md (lý do, nguồn)
- design/claude-design/project/*.dc.html — thiết kế từng màn (trừ Landing)

Thứ tự:
1. chore: sửa CLAUDE.md (câu "Trang dữ liệu không dùng canvas 3D" → câu mới ở README mục 0) và thêm mục
   "Kính và nền 3D (v2.1)" vào design/DESIGN.md (bảng 3 tầng + token trong glass.css; chữ màu nhấn #8E3B1F).
   Commit + merge chore này trước.
2. /sdd-spec US-26. Tiêu chí chấp nhận lấy từ README mục 2–4:
   - Mọi route trong nhóm (app) có đúng 1 nền (.amb-root); trang / (marketing) không có.
   - Bảng, khung đọc, bản ghi hỏi đáp nằm trên surface-solid; tối đa 3 phần tử .glass mỗi màn; không lồng .glass.
   - 2 công tắc trên thanh điều hướng: "Nền chuyển động" (dừng → khung tĩnh) và "Mặt nền đặc" (html[data-surface=solid]),
     lưu localStorage; reduced-motion → khung tĩnh; trang Bản đồ 3D tắt canvas nền (chỉ 1 WebGL).
   - Máy yếu: PerformanceMonitor fallback → nền CSS tĩnh. Không WebGL → nền CSS.
   - Tương phản: unit test ≥ 4,5:1 cho ink/text/muted/#8E3B1F trên trường hợp xấu nhất.
   DỪNG chờ tôi duyệt spec.
3. Nhánh feat/US-26-glass-ui. Test đỏ trước: /tdd-cycle cho test tương phản; /e2e-from-spec US-26 cho các
   scenario giao diện (Chromium --use-angle=swiftshader --enable-unsafe-swiftshader). Ảnh chuẩn chụp từ preview/.
4. Code:
   - app/(marketing)/page.tsx cho trang giới thiệu, app/(app)/layout.tsx bọc mọi route còn lại bằng AmbientShell.
     Một root layout duy nhất; URL không đổi.
   - components/ambient/AmbientBackground.tsx: chép nguyên từ handoff (giữ shader, ORBS, flat, dpr, low-power,
     nhịp 30 fps, PerformanceMonitor). KHÔNG đổi sang MeshTransmissionMaterial, hậu kỳ DOF hay SVG refraction.
   - app/styles/glass.css: chép từ handoff, @import trong globals.css; dùng utility glass / tint / surface /
     surface-solid / glass-inner theo bảng README mục 2 cho từng trang.
   - Thêm 2 công tắc vào MainNav.
5. /design-guard, make test, make e2e xanh, merge theo quy ước Git trong CLAUDE.md.

So sánh với preview/ ở 1440×900 và 390×844 trước khi báo xong. Báo cáo: bảng Scenario → test, ảnh trước/sau,
số phần tử .glass mỗi trang.
```
