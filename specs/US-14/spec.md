---
id: US-14
title: Lộ trình ôn theo bài giảng
sprint: S3 (cắt được)
status: approved     # draft → review → approved
version: 4
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 3", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S3
priority: Should
---

# US-14 — Lộ trình ôn theo bài giảng

## Bối cảnh
Là sinh viên, tôi muốn danh sách mục sách cần đọc cho từng bộ slide, có trang, cờ lệch và ngoài danh sách đọc, tick được khi đã ôn.

**Cách demo khi xong:** Môn CTDL&GT Java → tab **Lộ trình ôn** → chọn `2A-Stacks.ppt` → 5 tiểu mục trong phần đọc theo thứ tự giáo trình, tổng tr. 226–237 (6.1 · 6.1.1 · 6.1.2 · 6.1.3 · 6.1.5), cờ ⚠ ở 6.1.1 (slide 5, 12), 6.1.2 (slide 10), 6.1.3 (slide 11); khung "Ngoài phần đọc" có 15.1.1 tr. 688–690 (slide 7); "Chỉ có trên slide: 13"; tick 6.1 → tải lại vẫn tick.

**Phụ thuộc:** US-06 (kết quả đối chiếu hybrid hạng 1, danh sách đọc), US-08 (khẳng định Lệch sách). **Giao diện:** artboard `StudyPath.dc.html` (phần danh sách bên trái), token DESIGN.md v2.

## Requirement (từ AC)
- **R-14-1 (AC1):** Hệ thống PHẢI suy ra lộ trình của một bộ slide chỉ từ kết quả đã lưu (đối chiếu hybrid hạng 1 của từng slide nội dung, danh sách đọc, khẳng định rà soát lệch) và PHẢI không gọi mô hình chat hay embedding nào.
- **R-14-2 (AC2):** Mỗi dòng lộ trình PHẢI có: số + tên tiểu mục, khoảng trang in (từ trang của mục tới trước trang của mục kế tiếp trong mục lục), các số slide liên quan, cờ lệch (slide có khẳng định `CONFLICT` chưa bị bác bỏ, kèm trạng thái xác nhận), liên kết sang tab Đối chiếu và tab Hỏi đáp. Dòng xếp theo thứ tự mục lục của giáo trình; dòng có mục ngoài danh sách đọc tách sang khung riêng.
- **R-14-3 (AC3):** Tick "Đã ôn" của một tiểu mục PHẢI được lưu theo (môn, tiểu mục) và còn nguyên khi tải lại trang hoặc mở từ bộ slide khác có cùng tiểu mục.

## Scenario
### S-14-1 (R-14-1) — Lộ trình từ kết quả đối chiếu, không gọi Gemini
- **Given** môn có sách giả goodrich-like (6.1 tr. 226, 6.1.1 tr. 227, …, 7.2 tr. 260, 7.2.1 tr. 263) và bộ `2A-Stacks.pptx` 5 slide đã đối chiếu xong với embedding giả (slide 2 → 6.1, slide 3 không có trong sách, slide 5 "Queues" → hạng 1 là 7.2; slide 1, 4 không nội dung); danh sách đọc "6.1"
- **When** `GET /api/courses/{id}/study-path?deck={deckId}`
- **Then** 200, `status` = "DONE", `items` = [6.1 "6.1 Stacks", tr. 226–226, slides [2]]; `outside` = [7.2 "7.2 Array Lists", tr. 260–262, slides [5]]; `notInBook` = [3]; số lượt gọi mô hình chat = 0; gọi lại cho kết quả giống hệt.

### S-14-2 (R-14-2) — Cờ lệch, thứ tự, danh sách đọc trống
- **Given** như S-14-1, thêm khẳng định `CONFLICT` `PENDING` ở slide 2, khẳng định `CONFLICT` `REJECTED` ở slide 5, khẳng định `CONSISTENT` ở slide 2
- **When** GET lộ trình
- **Then** dòng 6.1 có `conflicts` = [{slide 2, status "PENDING", follow null}] (một phần tử, bỏ CONSISTENT); dòng 7.2 `conflicts` = [] (REJECTED không tính). Đổi khẳng định slide 2 sang `CONFIRMED`/`BOOK` → `conflicts[0].status` = "CONFIRMED", `follow` = "BOOK".
- **And** xóa danh sách đọc → `items` = [6.1, 7.2] theo thứ tự mục lục, `outside` = [].
- **And (giao diện, API giả)** trang `/courses/1/study-path` hiện danh sách `path-list` gồm 5 dòng `path-item` (6.1, 6.1.1, 6.1.2, 6.1.3, 6.1.5); dòng 6.1.1 có "6.1.1 The Stack Abstract Data Type", meta `path-meta` "tr. 227–229 · Slide 4–5, 12, 17" (slide liên tiếp gộp thành khoảng), cờ `path-flag` "Lệch sách ở slide 5, 12 — cần người xác nhận"; khoảng 1 trang hiện "tr. 226"; khi mọi cờ của dòng đã CONFIRMED: "Lệch sách ở slide 10 — đã chọn ôn theo sách" (BOOK) / "— đã chọn ôn theo slide" (SLIDE) / "— đã xác nhận" (trộn); dòng không cờ thì không có `path-flag`; liên kết "Xem đối chiếu" → `/courses/1/alignment`, "Hỏi về mục này" → `/courses/1/qa`; khung `path-outside` "Ngoài phần đọc, nên xem nếu còn thời gian" chứa 15.1.1; `path-not-in-book` "Chỉ có trên slide (không có trong sách): slide 13".

### S-14-3 (R-14-3) — Tick lưu theo môn + tiểu mục
- **Given** như S-14-1
- **When** `PATCH /api/courses/{id}/study-path/{sectionId of 6.1}` body `{"done": true}`
- **Then** 200 `{"sectionId": …, "done": true}`; GET lại → dòng 6.1 `done` = true, 7.2 `done` = false; PATCH `{"done": false}` → GET `done` = false.
- **And** bộ slide thứ hai của cùng môn có slide gắn 6.1 → dòng 6.1 của bộ đó cũng `done` = true.
- **And (giao diện)** bấm checkbox "Đã ôn" của 6.1 → PATCH `{done:true}`, nhãn trạng thái "Đã ôn", dòng chưa ôn đầu tiên của phần đọc có `aria-current="step"` và nhãn "Đang ôn", các dòng chưa ôn khác "Chưa ôn"; thanh `path-progress` "Đã ôn 1/5 mục trong phần đọc"; tải lại vẫn giữ.

### Trạng thái bắt buộc
- **S-14-E (rỗng):** môn chưa có bộ slide READY → câu "Môn này chưa có slide. Tải slide ở tab Tài liệu phụ để có lộ trình." + nút "Tài liệu phụ". Bộ slide chưa đối chiếu (`status` "NONE", `items`/`outside`/`notInBook` rỗng) → "Bộ slide này chưa được đối chiếu với giáo trình." + nút "Đối chiếu".
- **S-14-L (đang tải):** đang tải lộ trình → `Loader` "Đang tải lộ trình…"; đối chiếu đang chạy (`status` "RUNNING") → "Đang đối chiếu bộ slide này, quay lại khi xong." + nút "Đối chiếu"; đang lưu tick → checkbox bị vô hiệu tới khi PATCH trả về.
- **S-14-X (lỗi):** GET lỗi mạng/500 → `page-error` với thông điệp chung (như các trang khác); PATCH lỗi → checkbox trở lại trạng thái cũ và hiện "Chưa lưu được tiến độ. Thử lại." Đối chiếu lỗi (`status` "FAILED") → "Đối chiếu bộ slide này bị lỗi." + nút "Đối chiếu". API: thiếu `deck` → 400 `DECK_REQUIRED`; `deck` không thuộc môn hoặc không tồn tại → 404 `DOCUMENT_NOT_FOUND`; `deck` là giáo trình CHÍNH → 409 `NOT_SECONDARY`; môn không tồn tại → 404 `COURSE_NOT_FOUND`; PATCH tiểu mục không thuộc giáo trình CHÍNH của môn → 404 `SECTION_NOT_FOUND`; body thiếu `done` → 400 `INVALID_DONE`. Hết hạn mức Gemini: không áp dụng (R-14-1 không gọi Gemini).
- **S-14-B (biên):** mọi slide nội dung đều không có trong sách → `items` = [], `outside` = [], `notInBook` có đủ số slide, giao diện hiện "Không slide nào của bộ này ứng với giáo trình." cùng khung `path-not-in-book`; mục cuối cùng của mục lục (không có mục kế tiếp) → `pageEnd` = `pageStart`; màn 375 px không tràn ngang.

## Đo bằng eval (không phải unit test)
- Không có. Lộ trình là phép biến đổi tất định trên kết quả US-06/US-08; chất lượng phụ thuộc Hit@3 của US-17 (`eval/thresholds.yaml` mục `align`).

## Ngoài phạm vi
- Phần "Ngày thi" + "Xếp lại lộ trình" và khung "Câu hỏi cho buổi 2" / "Bắt đầu luyện" của artboard StudyPath: cần Gemini sinh câu hỏi và lịch ôn, trái R-14-1 — để sau 3 sprint.
- Tên buổi ôn bằng tiếng Việt như artboard ("Cài đặt bằng mảng"): dùng tên tiểu mục của giáo trình, không dịch.
- Lộ trình gộp nhiều bộ slide; sửa ánh xạ tay; tick theo từng người dùng (chưa có đăng nhập — tiến độ chung cho môn).

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-06 | Viết đủ scenario theo AC + artboard StudyPath; bỏ phần cần Gemini (ngày thi, câu hỏi luyện) | Chủ dự án (ủy quyền) |
| 3 | 2026-12-06 | Sửa dữ liệu S-14-1/2/3: với embedding giả, slide "Queues" của fixture có hạng 1 là 7.2 Array Lists tr. 260–262 (không phải 6.2 như giả định ở v2) | Chủ dự án (ủy quyền) |
| 4 | 2026-12-06 | Giao diện: meta gộp slide liên tiếp ("Slide 4–5, 12, 17"), câu cờ khi đã xác nhận, `path-list` | Chủ dự án (ủy quyền) |
