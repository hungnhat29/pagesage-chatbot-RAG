# Bản xuất từ Claude Design: "Giấy Ôn Tập – Giao diện"

Canvas gốc: https://claude.ai/artifact/Rch9J5H3fWmLpPgC96QFiU (phiên bản 1796283560-24b0, xuất ngày 03/12/2026).
Đây là bản tham chiếu thị giác cho DESIGN.md v2 (`../DESIGN.md`). Code sản phẩm vẫn viết theo spec + TDD.

## Cấu trúc
- `project/canvas.json`: sơ đồ canvas (vị trí, kích thước, tiêu đề từng artboard, ghi chú sprint).
- `project/*.dc.html`: 10 artboard (định dạng Design Component của Claude Design).
- `assets/giay-3d.js`: bundle React Three Fiber cho cảnh 3D (build từ `../r3f-reference/`).
- `assets/BeVietnamPro-600.ttf`: font có dấu tiếng Việt cho chữ trong cảnh 3D.

## Danh sách màn hình
| Artboard | Sprint | Nội dung |
|---|---|---|
| Landing.dc.html | Giới thiệu | Kể chuyện theo bước, sân khấu 3D "thị trấn giáo trình" |
| Main.dc.html | S1 | Thư viện môn học |
| Course-Textbook.dc.html | S1 | Giáo trình: mục lục + nội dung tiểu mục |
| QA.dc.html | S1 | Hỏi đáp có trích dẫn [mục, trang] |
| Course-Slides.dc.html | S2 | Tài liệu phụ (bộ slide) |
| Alignment.dc.html | S2 | Đối chiếu dạng bảng (mặc định) |
| Alignment-Map.dc.html | S2 | Đối chiếu dạng bản đồ 3D (cách xem thêm) |
| Discrepancy.dc.html | S2 | Kiểm tra lệch slide ↔ sách |
| StudyPath.dc.html | S3 | Lộ trình ôn |
| Results.dc.html | S3 | Kết quả benchmark (ngưỡng đã khóa, chưa chạy) |

## Lưu ý khi mở
- File `.dc.html` cần runtime `support.js` của Claude Design nên không mở trực tiếp bằng trình duyệt được; mở canvas gốc để xem và chơi thử.
- Trong file, đường dẫn `/_blob/1160cf11a91f210e55183529e1f04010` là `assets/giay-3d.js`, `/_blob/defb6cfdd978dd854934bd4a0bdff56e` là `assets/BeVietnamPro-600.ttf`.
- Dữ liệu mẫu lấy từ mô phỏng trên sách Goodrich DSA Java 6th và slide FPT; ô kết quả benchmark để trống có chủ đích.
