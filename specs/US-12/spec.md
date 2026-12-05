---
id: US-12
title: Câu trả lời tin được: ưu tiên sách, biết từ chối (gồm R-11-2)
sprint: S2
status: approved     # draft → review → approved
version: 4
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 2", 2026-12-03/06) — cần chủ dự án đọc lại ở buổi review S2
priority: Must
---

# US-12 — Câu trả lời tin được: ưu tiên sách, biết từ chối

## Bối cảnh
Là sinh viên, tôi muốn câu trả lời dựa trên giáo trình trước, ghi rõ khi lấy từ tài liệu phụ và nói thẳng "không có trong tài liệu" khi không đề cập, để không học nhầm thông tin bịa.

**Cách demo khi xong:** Hỏi về Kubernetes → "không thấy trong tài liệu"; hỏi pop() trên stack rỗng → trả lời theo sách, ghi chú slide nói khác (có chip `[2A-Stacks, slide 5]` nhãn PHỤ).

**Phụ thuộc:** US-11 (hỏi đáp S1), US-02 (đoạn slide), US-06 (`SearchRepository`). Spec này gộp **R-11-2** của US-11 (viết lại câu hỏi, tìm kết hợp).

## Requirement (từ AC)
- **R-11-2:** Câu hỏi tiếng Việt PHẢI được viết lại sang tiếng Anh rồi tìm kết hợp vector + từ khóa trên giáo trình; 10 câu thử, ≥ 8 câu có đoạn đúng trong ngữ cảnh — **kiểm thật** (T-35).
- **R-12-1:** Bộ 20 câu thật (15 có, 5 không): ≥ 11/15 đúng (chấm tay) và ≥ 4/5 từ chối đúng — **kiểm thật** (T-35), không phải unit test.
- **R-12-2:** Mọi trích dẫn PHẢI thuộc các đoạn đã tìm; câu có dấu trích dẫn nhưng không dấu nào hợp lệ PHẢI bị loại khỏi câu trả lời.
- **R-12-3:** Khi hai nguồn khác nhau, câu trả lời PHẢI theo CHÍNH và nêu rõ PHỤ nói khác, kèm trích dẫn slide.
- **R-12-4:** Hết hạn mức, lỗi mô hình hoặc lỗi mạng PHẢI có thông báo dễ hiểu, không lộ lỗi kỹ thuật.

## Cách xử lý (tất định, test được bằng mô hình giả)
1. Kiểm đầu vào như US-11 (rỗng, > 1000 ký tự, môn, giáo trình READY, 0 đoạn).
2. **Viết lại:** AiService `QueryRewriter` (prompt `prompts/qa-rewrite.md` v2 — không thêm từ ngoài câu hỏi, không nhắc tên sách) trả một câu truy vấn tiếng Anh ≤ 40 từ. Dùng bean `rewriteChatModel` (= mô hình dự phòng nếu có, ngược lại mô hình chính). Lỗi bất kỳ hoặc chuỗi rỗng → dùng nguyên câu hỏi gốc (không làm hỏng câu hỏi).
3. **Tìm kết hợp trên CHÍNH:** vector (embedding câu truy vấn, top-20) + từ khóa (OR từ gốc tiếng Anh, top-20, chuẩn hóa độ dài) → RRF k=60 theo đoạn → **5 đoạn CHÍNH**.
4. **PHỤ:** cùng cách trên các bộ slide READY của môn → tối đa **2 đoạn PHỤ**, đặt sau 5 đoạn CHÍNH.
5. **Từ chối tầng 1 (không gọi mô hình trả lời):** độ tương đồng lớn nhất giữa câu truy vấn và đoạn CHÍNH < `app.qa.min-similarity` (0,60 với gemini-embedding-001) → `answer` = `NOT_FOUND_IN_DOCS`, `citations: []`.
   > Hiệu chỉnh 2026-12-06 trên 10 câu thử riêng (`eval/manual/qa-calib-10.csv`): câu có trong sách 0,726–0,774; câu ngoài môn kỹ thuật 0,504–0,519. Điều kiện cũ "và không khớp từ khóa" bỏ vì truy vấn OR gần như luôn khớp từ chung (tầng 1 không bao giờ chạy).
6. **Ngữ cảnh:** `[#id] [CHÍNH] (6.1, tr. 226) …` và `[#id] [PHỤ] (2A-Stacks, slide 5) …`. Prompt `qa-system` v2: theo CHÍNH khi lệch; nếu PHỤ nói khác thì thêm câu "Slide nói khác: …" có trích dẫn PHỤ; không thấy thì trả `chunkIds` rỗng và câu "Mình không thấy…".
7. **Hậu kiểm (R-12-2):** bỏ ID ngoài các đoạn đã gửi; tách câu theo dấu `.` `!` `?` hoặc xuống dòng — câu có dấu `[#…]` mà không dấu nào hợp lệ bị bỏ cả câu; câu không có dấu nào giữ nguyên (câu dẫn, kết luận). Dấu hợp lệ thay bằng nhãn từ DB.
8. **Từ chối tầng 2:** mô hình trả `chunkIds` rỗng và câu trả lời bắt đầu "Mình không thấy" → chuẩn hóa thành `NOT_FOUND_IN_DOCS`, `citations: []`.
9. **Nhãn trích dẫn:** CHÍNH `[6.1, tr. 226]`; PHỤ `[<tên bộ slide không đuôi>, slide <n>]`, `role:"SECONDARY"`.

## Scenario
### S-12-1 (R-11-2) — Viết lại sang tiếng Anh rồi tìm bằng câu đã viết lại
- **Given** môn A (Goodrich-like); `rewriteChatModel` giả trả `STACK_INTRO` cho câu "Ngăn xếp hoạt động thế nào?"
- **When** hỏi "Ngăn xếp hoạt động thế nào?"
- **Then** prompt viết lại chứa câu hỏi gốc và dòng phiên bản `qa-rewrite`; ngữ cảnh gửi mô hình trả lời có đoạn mục 6.1 đứng đầu; câu hỏi gửi mô hình trả lời vẫn là câu tiếng Việt gốc.

### S-12-2 (R-11-2) — Viết lại lỗi thì dùng câu gốc
- **Given** `rewriteChatModel` ném lỗi (hoặc trả chuỗi rỗng)
- **When** hỏi "Stack là gì?"
- **Then** 200 như US-11; mô hình trả lời được gọi đúng một lần.

### S-12-3 (R-12-2) — Bỏ câu có trích dẫn không hợp lệ
- **Given** mô hình trả `"Stack là LIFO [#c1]. Queue là FIFO [#999999]. Tóm lại nên ôn kỹ."`, `chunkIds:[c1, 999999]`
- **When** hỏi
- **Then** `answer` = `"Stack là LIFO [6.1, tr. 226]. Tóm lại nên ôn kỹ."`; `citations` chỉ có `c1`.
- **And** dấu gộp nhiều ID `[#c1, #42]` (mô hình thật hay viết dù prompt cấm) được xử lý như từng dấu riêng: ID hợp lệ thay bằng nhãn cách nhau một khoảng trắng, ID lạ bỏ; không bao giờ còn chuỗi `[#` trong câu trả lời.

### S-12-4 (R-12-3) — Ngữ cảnh có PHỤ sau CHÍNH; trích dẫn slide có nhãn PHỤ
- **Given** môn A có thêm bộ slide `2A-Stacks.pptx` READY (fixture `alignmentDeck`); mô hình trả câu trích một đoạn CHÍNH và một đoạn PHỤ
- **When** hỏi "What is a stack?"
- **Then** ngữ cảnh có 5 đoạn `[CHÍNH]` rồi 1–2 đoạn `[PHỤ] (2A-Stacks, slide <n>)`; prompt hệ thống `qa-system v2` có quy tắc "Slide nói khác"; `citations` có phần tử `{role:"SECONDARY", section:"2A-Stacks", page:<n>, label:"[2A-Stacks, slide <n>]"}`; `GET /api/chunks/{id}` của đoạn slide trả `{section:"2A-Stacks", sectionTitle:<tiêu đề slide>, page:<n>, role:"SECONDARY"}`.

### S-12-5 (R-12-1) — Từ chối tầng 1: không gọi mô hình trả lời
- **Given** môn A; câu "Kubernetes horizontal pod autoscaler" (FakeEmbedding: cosine ~0 < ngưỡng test 0,05)
- **When** hỏi
- **Then** 200 `answer` = "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.", `citations: []`; mô hình trả lời không được gọi.

### S-12-6 (R-12-1) — Từ chối tầng 2: mô hình báo không thấy → chuẩn hóa
- **Given** mô hình trả `{"answer":"Mình không thấy nội dung này trong tài liệu.","chunkIds":[]}`
- **When** hỏi "Stack là gì?"
- **Then** `answer` = `NOT_FOUND_IN_DOCS` (nguyên văn trên), `citations: []`; giao diện hiện nhãn "Không tìm thấy trong giáo trình", không hiện cảnh báo thiếu trích dẫn.

### S-12-7 (R-12-4) — Lỗi mạng ở trình duyệt
- **Given** yêu cầu hỏi không tới được máy chủ (mất mạng)
- **When** bấm "Hỏi"
- **Then** `qa-error` hiện "Không kết nối được máy chủ. Bạn kiểm tra mạng rồi thử lại."; nút "Hỏi" dùng lại được. Lỗi mô hình/hạn mức giữ thông điệp S-11-X; thông điệp không chứa tên lớp ngoại lệ hay mã HTTP.

### Trạng thái bắt buộc
- **S-12-E (rỗng):** như S-11-E. Môn không có slide → không có đoạn PHỤ, ngữ cảnh chỉ 5 đoạn CHÍNH (S-11-3 giữ nguyên).
- **S-12-L (đang tải):** như S-11-L.
- **S-12-X (lỗi):** như S-11-X và S-12-7; lỗi khi viết lại không bao giờ làm câu hỏi thất bại (S-12-2).
- **S-12-B (biên):** câu trả lời chỉ gồm câu có trích dẫn không hợp lệ → sau hậu kiểm rỗng → trả `NOT_FOUND_IN_DOCS`, `citations: []`. Ngữ cảnh không có đoạn PHỤ nào khi mọi bộ slide chưa READY.

## Đo bằng kiểm thật / eval (không phải unit test)
- T-35: 20 câu thật (`eval/manual/qa-s2-20.csv`, không trùng `eval/gold/qa.csv`) chạy trên Gemini thật + sách và slide ở `docs/demo`; chấm tay (Claude chấm sơ bộ, người dùng xác nhận). Đạt: ≥ 11/15 đúng, ≥ 4/5 từ chối đúng; R-11-2: ≥ 8/10 câu đầu có đoạn đúng trong ngữ cảnh.
- `app.qa.min-similarity` hiệu chỉnh trên câu thử riêng (không dùng câu của bộ 20 hay gold).
- Chất lượng tổng: `/rag-eval qa` (US-19, S3).

## Ngoài phạm vi
- Hỏi tiếp theo ngữ cảnh hội thoại, streaming, "Tạo câu hỏi ôn từ đây" (artboard QA) — không làm. Rà soát lệch có hệ thống là US-08 (S3).

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 4 | 2026-12-06 | S-12-3: xử lý dấu gộp nhiều ID — T-35 thật cho thấy "[#360, #977]" lọt ra câu trả lời | Chủ dự án (ủy quyền) |
| 3 | 2026-12-06 | Hiệu chỉnh thật: tầng 1 chỉ theo ngưỡng 0,60; prompt viết lại v2 (bản v1 tự chèn tên sách vào câu ngoài môn → độ tương đồng giả 0,66–0,72) | Chủ dự án (ủy quyền) |
| 2 | 2026-12-06 | Scenario đầy đủ, gộp R-11-2, từ chối 2 tầng, hậu kiểm theo câu, trích dẫn PHỤ | Chủ dự án (ủy quyền) |
