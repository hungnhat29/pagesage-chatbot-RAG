---
id: US-02
title: Tải slide làm nguồn phụ và nhập danh sách đọc
sprint: S2
status: approved     # draft → review → approved
version: 3
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 2", 2026-12-03) — cần chủ dự án đọc lại ở buổi review S2
priority: Must
---

# US-02 — Tải slide làm nguồn phụ và nhập danh sách đọc

## Bối cảnh
Là sinh viên, tôi muốn tải slide của giảng viên (.ppt, .pptx, .pdf) làm nguồn PHỤ và ghi danh sách mục giảng viên giao đọc, để hệ thống biết phạm vi môn học.

**Cách demo khi xong:** Tải 2A-Stacks.ppt → thấy danh sách slide đã trích chữ, nhãn PHỤ; nhập danh sách đọc '6.1; 3.1–3.4', tải lại trang vẫn còn.

**Phụ thuộc:** US-01 (môn học, job nền, lưu tệp). **Nguồn:** backlog v3 sheet 2; `docs/sprints/sprint-2/IMPL_PLAN.md` mục 3; artboard `design/claude-design/project/Course-Slides.dc.html`.

## Requirement (từ AC)
- **R-02-1:** Hệ thống PHẢI nhận slide .ppt, .pptx, .pdf làm tài liệu PHỤ (nhiều bộ mỗi môn) và hiện đúng số slide của từng bộ.
- **R-02-2:** Chữ trích từ mỗi slide PHẢI giữ đủ các dòng (tiêu đề, gạch đầu dòng, ô bảng) theo thứ tự trên slide.
- **R-02-3:** Tệp sai định dạng, hỏng hoặc có mật khẩu PHẢI có thông báo dễ hiểu và không ảnh hưởng tài liệu khác của môn.
- **R-02-4:** Danh sách đọc PHẢI lưu được và còn sau khi tải lại trang.

## Scenario
### S-02-1 (R-02-1) — Tải .pptx làm PHỤ, đếm đúng slide
- **Given** môn "CTDL&GT Java" (có hoặc chưa có giáo trình CHÍNH); tệp `sample-stacks.pptx` 5 slide (fixture tạo bằng POI)
- **When** `POST /api/courses/{id}/documents` multipart `file`, `role=SECONDARY`
- **Then** 202 `{documentId, jobId}`; job chạy tới `DONE`; `GET /api/courses/{id}` có `secondaryDocuments[0] = {filename:"sample-stacks.pptx", role:"SECONDARY", status:"READY", pageCount:5}`; `GET /api/documents/{docId}/slides` trả 5 slide đánh số 1..5. Giáo trình CHÍNH (nếu có) không đổi.

### S-02-2 (R-02-1) — .ppt và .pdf
- **Given** `sample-stacks.ppt` 4 slide (HSLF) và `sample-slides.pdf` 3 trang
- **When** tải lần lượt với `role=SECONDARY`
- **Then** mỗi bộ `READY` với `pageCount` 4 và 3; môn có 2 tài liệu PHỤ (thứ tự theo thời gian tải). Mỗi trang PDF là một slide.

### S-02-3 (R-02-2) — Chữ trích đủ dòng, đúng thứ tự
- **Given** slide 2 của `sample-stacks.pptx` có tiêu đề "Stack ADT" và 3 dòng "push(e): insert e", "pop(): remove top", "top(): read top"; slide 3 có bảng 2×2 "Method | Time", "push | O(1)"; slide 4 chỉ có hình
- **When** `GET /api/documents/{id}/slides`
- **Then** slide 2 `{number:2, title:"Stack ADT", text}` với `text` chứa đủ 3 dòng theo đúng thứ tự, mỗi dòng một dòng; slide 3 `text` chứa "Method", "Time", "push", "O(1)"; slide 4 `{hasImage:true, text:""}`.
- **And** (slide thật của giảng viên) chữ chân trang, số trang, ngày lặp trên mọi slide và dòng chỉ có ký hiệu (vd "*") bị bỏ; slide không có ô tiêu đề lấy dòng chữ đầu làm `title` (fixture `pptxWithFooter`: "Tree Terminology" / "Root, parent, child").

### S-02-4 (R-02-3) — Sai định dạng bị chặn ngay khi tải
- **Given** tệp `notes.docx`
- **When** tải với `role=SECONDARY`
- **Then** 400 `INVALID_SLIDE_FORMAT` "Tệp không phải slide hỗ trợ. Hãy chọn tệp .ppt, .pptx hoặc .pdf."; không tạo tài liệu.

### S-02-5 (R-02-3) — Tệp hỏng hoặc có mật khẩu
- **Given** `broken.pptx` (đầu tệp ZIP nhưng nội dung cắt cụt) và `locked.pdf` (PDF đặt mật khẩu mở)
- **When** tải từng tệp
- **Then** job `FAILED`, tài liệu `FAILED` với lỗi lần lượt "Không đọc được tệp slide (tệp có thể bị hỏng). Hãy xuất lại tệp rồi tải lên." và "Tệp slide có mật khẩu. Hãy gỡ mật khẩu rồi tải lại."; các tài liệu khác của môn giữ nguyên trạng thái và dữ liệu.

### S-02-6 (R-02-4) — Lưu danh sách đọc
- **Given** môn có giáo trình CHÍNH
- **When** `PUT /api/courses/{id}/reading-list {"text":"6.1; 3.1–3.4"}` rồi `GET` lại
- **Then** 200 `{text:"6.1; 3.1–3.4", items:[{from:"6.1",to:"6.1"},{from:"3.1",to:"3.4"}]}`; chấp nhận cả gạch nối `-` và gạch ngang `–`, khoảng trắng thừa, dấu `,` hoặc `;` để ngăn. Giao diện: nhập vào ô "Danh sách đọc", bấm "Lưu", tải lại trang thấy đúng chuỗi.

### S-02-7 (R-02-4) — Mục thuộc danh sách đọc
- **Given** danh sách `6.1; 3.1–3.4`
- **When** hỏi mục nào thuộc danh sách (hàm dùng chung cho US-06)
- **Then** "6.1", "6.1.2", "3.1", "3.3.1", "3.4" thuộc; "6.2", "3.5", "15.1.1", "36" không thuộc.

### Trạng thái bắt buộc
- **S-02-E (rỗng):** Môn chưa có slide → `slides-empty` hiện "Chưa có slide nào. Tải slide .ppt, .pptx hoặc .pdf của giảng viên làm nguồn PHỤ."; danh sách đọc rỗng → ô trống, gợi ý "Ví dụ: 6.1; 3.1–3.4". `PUT` với `text` rỗng → xóa danh sách, 200 `{text:"", items:[]}`.
- **S-02-L (đang tải):** Trong lúc tải tệp nút hiện "Đang xử lý…"; bộ slide đang xử lý hiện thanh tiến độ `deck-progress` và "Đang đọc slide… <n>%". Đang tải trang → khung xám `slides-loading`.
- **S-02-X (lỗi):** Xem S-02-4, S-02-5. Danh sách đọc sai định dạng (ví dụ "chương sáu") → 400 `READING_LIST_INVALID` "Danh sách đọc chưa đúng định dạng. Ví dụ: 6.1; 3.1–3.4"; giao diện hiện `reading-list-error`, giữ nguyên chữ đã nhập. Tải trang lỗi 5xx → "Không tải được dữ liệu. Bạn thử tải lại trang." (L-005).
- **S-02-B (biên):** Tệp > 100 MB → 413 `FILE_TOO_LARGE` (như US-01). Bộ slide 0 slide → `FAILED` "Tệp slide không có trang nào.". Danh sách đọc > 500 ký tự → 400 `READING_LIST_INVALID`. Khoảng ngược `3.4–3.1` → 400 `READING_LIST_INVALID`.

## Đo bằng eval / kiểm tay (không phải unit test)
- Bộ thật `2A-Stacks.ppt`, `1-ListDataStructures.ppt` (trong `docs/demo/1_CSD201.zip`, không commit): test cục bộ `RealSlidesTest` (tự bỏ qua khi thiếu tệp) kiểm số slide và slide nào cũng đọc được; kiểm tay 10 slide chữ không mất dòng ghi vào ACCEPTANCE.md.

## Ngoài phạm vi
- Xóa/đổi tên bộ slide; đọc ghi chú (notes) của slide; OCR chữ trong hình; trích slide từ Google Slides.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-03 | Scenario đầy đủ, hợp đồng API, thông điệp lỗi | Chủ dự án (ủy quyền) |
| 3 | 2026-12-03 | S-02-3: bỏ chân trang/số trang, lấy dòng đầu làm tiêu đề khi thiếu ô tiêu đề (phát hiện trên 4 bộ slide thật) | Chủ dự án (ủy quyền) |
