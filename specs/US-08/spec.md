---
id: US-08
title: Rà soát chỗ slide lệch so với sách
sprint: S3
status: approved     # draft → review → approved
version: 4
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 3", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S3
priority: Must
---

# US-08 — Rà soát chỗ slide lệch so với sách

## Bối cảnh
Là sinh viên, tôi muốn biết chỗ nào slide nói khác giáo trình, mỗi chỗ có câu trích nguyên văn hai bên, để tự chọn ôn theo bên nào.

**Cách demo khi xong:** Tab "Kiểm tra lệch": thấy ước lượng lượt gọi → bấm "Rà soát" → danh sách khẳng định 3 nhãn, câu slide và câu sách cạnh nhau, nút "Theo sách" / "Theo slide (giảng viên dặn)" / "Không phải lệch"; tải lại vẫn giữ lựa chọn.

**Phụ thuộc:** US-02 (slide), US-06 (`SearchRepository`, quy tắc slide nội dung), US-12 (mô hình chính + dự phòng). **Giao diện:** artboard `design/claude-design/project/Discrepancy.dc.html` (DESIGN.md v2). Ngoài phạm vi so với artboard: khối "Chạy thử code trên slide".

## Requirement (từ AC)
- **R-08-1:** Trước khi chạy PHẢI báo ước lượng số lượt gọi Gemini; chạy lại bộ đã rà KHÔNG tốn thêm lượt (cache).
- **R-08-2:** Nhãn "Lệch sách" PHẢI kèm câu trích nguyên văn từ sách + trang; câu trích không có thật trong đoạn sách đã gửi → hạ nhãn.
- **R-08-3:** "Không tìm thấy trong sách" hiển thị trung tính; mọi cảnh báo (Lệch sách, Không tìm thấy) ghi "Cần người xác nhận" cho tới khi người dùng chọn.
- **R-08-4:** Trên bộ 2A-Stacks thật: bắt được ≥ 2/3 chỗ lệch đã biết (slide 5 pop/StackEmptyException, slide 10 grow(), slide 17 java.util.Stack) — **kiểm thật**.
- **R-08-5:** Người dùng xác nhận (Theo sách / Theo slide) hoặc bác bỏ (Không phải lệch); trạng thái được lưu, còn sau khi chạy lại rà soát.

## Cách xử lý (tất định với mô hình giả)
1. Chỉ rà slide nội dung (quy tắc US-06: phần thân ≥ 4 từ).
2. **Tách khẳng định** (1 lượt chat/slide, AiService `ClaimExtractor`, prompt `discrepancy-extract` v2): JSON `{claims:[{textVi, textEn, slideQuote}]}`, tối đa 3 khẳng định kỹ thuật kiểm được mỗi slide.
3. **Tìm đoạn sách** cho mỗi khẳng định: RRF(vector `textEn`, từ khóa `textEn`) trên giáo trình CHÍNH → 3 đoạn.
4. **Chấm nhãn** (1 lượt chat/slide, AiService `ClaimJudge`, prompt `discrepancy-judge` v2): cho mỗi khẳng định `{claim, label: CONSISTENT|CONFLICT|NOT_FOUND, chunkId, bookQuote, explanationVi}`.
5. **Kiểm câu trích (R-08-2):** `bookQuote` phải nằm nguyên văn (so sau chuẩn hóa: chữ thường, gộp khoảng trắng, thống nhất nháy/gạch) trong đoạn `chunkId` thuộc 3 đoạn đã gửi cho khẳng định đó; nếu không → `CONFLICT`/`CONSISTENT` hạ thành `NOT_FOUND`, bỏ câu trích. `slideQuote` không nằm nguyên văn trong chữ slide → bỏ (giao diện hiện câu khẳng định).
6. **Cache (R-08-1):** mỗi lượt chat lưu `llm_cache` theo khóa sha256(loại + phiên bản prompt + đầu vào); trùng khóa → không gọi mô hình. Ước lượng = 2 × số slide nội dung, trừ slide đã có kết quả với đúng phiên bản prompt hiện tại.
7. **Giữ quyết định (R-08-5):** chạy lại thay khẳng định cũ nhưng chép lại `status/follow` cho khẳng định cùng slide + cùng `textEn`.
8. Lỗi mô hình: chính lỗi → dự phòng một lần (như S-11-6). Gặp 429 (cả chính và dự phòng) → chờ `app.discrepancy.rate-limit-wait-ms` (mặc định 60 s) rồi thử lại, tối đa `rate-limit-retries` (mặc định 5) lần; vẫn hết hạn mức → job `FAILED` với thông điệp hạn mức; các slide đã rà được giữ lại (cache) để lần sau chạy tiếp.

## Scenario
### S-08-1 (R-08-1) — Ước lượng trước khi chạy
- **Given** môn có giáo trình CHÍNH READY, bộ slide `alignmentDeck` READY (3 slide nội dung: 2, 3, 5)
- **When** `GET /api/documents/{id}/discrepancies/estimate`
- **Then** 200 `{contentSlides:3, calls:6, cachedCalls:0, callsNeeded:6}`; sau khi rà xong lần 1 → `{cachedCalls:6, callsNeeded:0}`.

### S-08-2 (R-08-1) — Chạy lại không tốn lượt gọi
- **Given** đã rà xong một lần (mô hình giả được gọi 6 lần)
- **When** `POST /api/documents/{id}/discrepancies` lần 2
- **Then** job `DONE`, số lượt gọi mô hình chat (chính + dự phòng) tăng 0; kết quả giống lần 1.

### S-08-3 (R-08-2) — Lệch sách có câu trích nguyên văn + trang
- **Given** mô hình giả: slide 2 có khẳng định "A stack is first in first out", chấm `CONFLICT` với `bookQuote` = một câu có thật trong đoạn 6.1 đã gửi
- **When** đọc `GET …/discrepancies`
- **Then** phần tử `{label:"CONFLICT", bookQuote:<câu đó>, section:"6.1", page:226, slideNumber:2, status:"PENDING"}`.

### S-08-4 (R-08-2) — Câu trích bịa → hạ nhãn
- **Given** mô hình giả chấm `CONFLICT` với `bookQuote` không có trong đoạn đã gửi (hoặc `chunkId` ngoài 3 đoạn)
- **When** đọc kết quả
- **Then** `label:"NOT_FOUND"`, `bookQuote:null`, `page:null`.

### S-08-5 (R-08-3) — Không tìm thấy hiển thị trung tính, cần xác nhận
- **Given** kết quả có `NOT_FOUND` và `CONFLICT`
- **When** mở tab "Kiểm tra lệch"
- **Then** thẻ `NOT_FOUND` có nhãn `tag-info` "Không tìm thấy trong sách", không có cột câu sách mà ghi "Không tìm thấy đoạn tương ứng trong sách."; thẻ `CONFLICT` và `NOT_FOUND` đều có `review-state` "Cần người xác nhận" khi `status=PENDING`.

### S-08-6 (R-08-5) — Xác nhận / bác bỏ lưu được, còn sau khi rà lại
- **When** `PATCH /api/discrepancies/{id} {"status":"CONFIRMED","follow":"BOOK"}` rồi `{"status":"REJECTED"}` cho một khẳng định khác; rà lại bộ slide
- **Then** 200 trả phần tử đã cập nhật; `GET` sau khi rà lại vẫn giữ `CONFIRMED/BOOK` và `REJECTED`. Giao diện: nút "Theo sách" → `CONFIRMED/BOOK`, "Theo slide (giảng viên dặn)" → `CONFIRMED/SLIDE`, "Không phải lệch" → `REJECTED`; nút đang chọn `aria-pressed="true"`; tải lại trang vẫn vậy. `status` lạ → 400 `INVALID_STATUS` "Trạng thái không hợp lệ."; id không có → 404 `CLAIM_NOT_FOUND` "Không tìm thấy khẳng định.".

### S-08-7 (lọc) — Lọc theo nhãn
- **When** `GET …/discrepancies?label=CONFLICT`
- **Then** chỉ phần tử `CONFLICT`; `counts` luôn là số của cả bộ `{CONFLICT, NOT_FOUND, CONSISTENT, pending}` (`pending` = cảnh báo chưa quyết định). Nhãn lạ → 400 `INVALID_LABEL`. Giao diện mặc định lọc "Lệch sách".

### S-08-8 (cách xử lý) — Ngữ cảnh chấm dùng đúng 3 đoạn sách của mỗi khẳng định
- **Given** mô hình giả ghi lại yêu cầu chấm
- **Then** mỗi khẳng định trong yêu cầu kèm tối đa 3 đoạn dạng `[#id] (mục, tr. trang) …` của giáo trình CHÍNH; prompt có dòng phiên bản `discrepancy-judge v2`; slide không nội dung không được gửi.

### Trạng thái bắt buộc
- **S-08-E (rỗng):** chưa rà → `status:"NONE"`, `items:[]`; giao diện hiện thẻ ước lượng `discrepancy-estimate` "Rà soát <n> slide nội dung cần khoảng <m> lượt gọi Gemini." (khi đã có cache: "… đã có sẵn <c> — lần này cần <k> lượt.") và nút "Rà soát". Môn chưa có slide → `discrepancy-no-slides` "Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước." Rà xong không có lệch → "Chưa thấy chỗ nào slide khác sách trong bộ này."
- **S-08-L (đang tải):** job chạy → `status:"RUNNING"`, `discrepancy-progress` + "Đang rà soát… <n>%"; nút "Rà soát" bị vô hiệu.
- **S-08-X (lỗi):** giáo trình CHÍNH chưa READY → 409 `NO_DOCUMENT` "Môn chưa có giáo trình CHÍNH đã xử lý xong để rà soát."; không phải slide → 409 `NOT_SECONDARY`; slide chưa READY → 409 `SLIDES_NOT_READY`; đang chạy → 409 `DISCREPANCY_RUNNING` "Đang rà soát bộ slide này, bạn chờ chút nhé."; hết hạn mức → job `FAILED` "Hết hạn mức Gemini. Phần đã rà được giữ lại — bạn bấm Rà soát lại sau để làm tiếp."; lỗi khác → "Có lỗi khi rà soát. Bạn bấm Rà soát lại."; giao diện `discrepancy-error` + nút "Rà soát lại".
- **S-08-X (hạn mức tạm thời):** mô hình trả 429 hai lần rồi trả lời bình thường → job vẫn `DONE`, đủ khẳng định (kiểm thật 2026-12-06: free tier dừng job sau ~10 slide nếu không chờ).
- **S-08-B (biên):** mô hình trả > 3 khẳng định → giữ 3 đầu; JSON hỏng của một slide → slide đó không có khẳng định, các slide khác vẫn rà (job `DONE`); khẳng định rỗng bị bỏ.

## Đo bằng eval / kiểm thật
- R-08-4: chạy thật trên 2A-Stacks.ppt + sách Goodrich (`docs/demo`), ghi `eval/results/discrepancy/known-stacks-<ngày>.md`.
- Precision/recall: US-18 (`eval/thresholds.yaml#discrepancy`).

## Ngoài phạm vi
- Chạy thử code trên slide; sửa tay câu trích; rà nhiều bộ cùng lúc trong một job.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 4 | 2026-12-06 | Prompt v2: chấm CONFLICT khi sách mô tả cùng thao tác khác chi tiết (ngoại lệ khác, cố định vs tự mở rộng, sách khuyên tránh thứ slide dạy); tách cả lựa chọn cài đặt/lớp thư viện. Kiểm thật v1 trên 2A-Stacks chỉ bắt 1/3 lệch đã biết | Chủ dự án (ủy quyền) |
| 3 | 2026-12-06 | Chờ-thử-lại khi 429 (kiểm thật: job dừng ở slide ~10 vì hạn mức/phút) | Chủ dự án (ủy quyền) |
| 2 | 2026-12-06 | Scenario đầy đủ theo artboard Discrepancy; cache; giữ quyết định khi rà lại | Chủ dự án (ủy quyền) |
