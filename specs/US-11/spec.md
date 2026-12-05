---
id: US-11
title: Hỏi bằng tiếng Việt, nhận trả lời có số trang
sprint: S1–S2
status: approved     # draft → review → approved (phạm vi S1: bản tối giản)
version: 3
owner: TV2
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 1", 2026-12-01) — cần người duyệt thứ hai xác nhận lại ở buổi review S1
priority: Must
---

# US-11 — Hỏi bằng tiếng Việt, nhận trả lời có số trang

## Bối cảnh
Là sinh viên, tôi muốn hỏi bằng tiếng Việt và nhận câu trả lời tiếng Việt có ghi mục và trang sách, bấm vào xem được đoạn gốc, để hiểu bài mà vẫn kiểm chứng được.

**Cách demo khi xong (S1):** Hỏi 'Stack khác queue thế nào?' → trả lời tiếng Việt có [6.1, tr. 226]; bấm vào thấy đoạn sách gốc.

**Phụ thuộc:** US-01 · **Nguồn:** backlog v3 sheet 2; `docs/sprints/sprint-1/IMPL_PLAN.md` mục 3 (`POST /api/courses/{id}/qa`), 4, 5 (T-08, T-12, T-15), 7 (vạch cắt); skill `langchain4j-gemini`.

## Requirement (từ AC)
- **R-11-1 (S1):** Trên bản deploy, hỏi một câu PHẢI nhận trả lời tiếng Việt có ít nhất một trích dẫn mục + trang.
- **R-11-2 (S2 — làm trong spec US-12 v4, kiểm thật T-35 đạt 10/10):** Viết lại câu hỏi sang tiếng Anh, tìm kết hợp vector + từ khóa; 10 câu thử, ≥ 8 câu có đoạn đúng.
- **R-11-3 (S1, vạch cắt: được hạ thành chip chỉ hiện chữ):** Mỗi trích dẫn bấm được, mở đúng đoạn có số trang đó, kèm nhãn CHÍNH/PHỤ.
- **R-11-4 (S1 đo, S2 giữ):** Thời gian trả lời một câu ≤ 20 giây trong điều kiện bình thường.

## Scenario
### S-11-1 (R-11-1) — Trả lời có trích dẫn lấy từ metadata
- **Given** môn có giáo trình MAIN `READY`, chunk `c1` thuộc mục "6.1" trang in 226; `FakeChatModel` trả `{"answer":"Stack là cấu trúc LIFO [#c1].","chunkIds":[c1]}`
- **When** `POST /api/courses/{id}/qa {"question":"Stack là gì?"}`
- **Then** 200 `{answer, citations}`; `answer` chứa "[6.1, tr. 226]" (dấu `[#c1]` được thay bằng metadata DB), `citations[0] = {chunkId:c1, section:"6.1", page:226, role:"MAIN", label:"[6.1, tr. 226]"}`.

### S-11-2 (R-11-1) — Trích dẫn chỉ được nằm trong các đoạn đã tìm
- **Given** `FakeChatModel` trả `chunkIds` gồm `c1` và `999999` (không nằm trong các đoạn đã gửi), answer có `[#999999]`
- **When** hỏi
- **Then** `citations` chỉ chứa `c1`; chữ `[#999999]` bị bỏ khỏi `answer`.

### S-11-3 (R-11-1) — Tìm top-5 theo vector trong đúng môn
- **Given** hai môn A, B đều có tài liệu READY; A có ≥ 6 chunk
- **When** hỏi trên môn A
- **Then** ngữ cảnh gửi cho mô hình có đúng 5 đoạn, tất cả thuộc tài liệu MAIN của môn A, mỗi đoạn dạng `[#<id>] [CHÍNH] (<mục>, tr. <trang>) <text>`; prompt nạp từ `prompts/qa-answer.md` có dòng phiên bản.

### S-11-4 (R-11-3) — Mở đoạn gốc
- **Given** chunk `c1`
- **When** `GET /api/chunks/{c1}`
- **Then** 200 `{id, text, section:"6.1", sectionTitle:"Stacks", page:226, role:"MAIN"}`; 404 `CHUNK_NOT_FOUND` nếu không có. Giao diện: bấm `citation-chip` "[6.1, tr. 226]" → `citation-drawer` hiện nhãn "CHÍNH", "6.1 Stacks", "tr. 226" và đoạn gốc; nút "Đóng" đóng ngăn.

### S-11-5 (R-11-4) — Thời gian trả lời
- **Given** bản deploy với khóa Gemini thật, sách đã xử lý
- **When** test `@live` hỏi "Stack là gì?"
- **Then** câu trả lời hiện trong ≤ 20 000 ms (timeout của test).

### S-11-6 (R-11-1, R-11-4) — Mô hình dự phòng khi mô hình chính quá tải
- **Given** mô hình chính `GEMINI_CHAT_MODEL=gemini-3.8-flash`, dự phòng `GEMINI_CHAT_FALLBACK_MODEL=gemini-3.5-flash-lite` (cả hai thuộc free tier); ngày 2026-12-03 mô hình chính trả 503 "high demand" liên tục
- **When** lời gọi mô hình chính lỗi (5xx, timeout, hết hạn mức 429)
- **Then** hệ thống hỏi lại đúng một lần bằng mô hình dự phòng với cùng prompt và cùng các đoạn đã tìm; trích dẫn vẫn lọc theo các đoạn đã tìm (S-11-2). Dự phòng cũng lỗi → trả mã lỗi theo S-11-X dựa trên lỗi của mô hình dự phòng. Không cấu hình dự phòng → hành vi như S-11-X. Mô hình chính dùng timeout `GEMINI_CHAT_TIMEOUT_SECONDS=12` và không tự thử lại; mô hình dự phòng dùng timeout chung 60 s — để tổng thời gian ≤ 20 s ngay cả khi mô hình chính treo (đo 2026-12-03: chính treo tới timeout, dự phòng trả lời ~2 s).

### Trạng thái bắt buộc
- **S-11-E (rỗng):** Câu hỏi rỗng/chỉ khoảng trắng → 400 `EMPTY_QUESTION` "Bạn hãy nhập câu hỏi."; nút "Hỏi" bị vô hiệu khi ô trống. Môn chưa có giáo trình READY → 409 `NO_DOCUMENT` "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi."; giao diện `qa-empty` hiện thông điệp này. Giáo trình READY nhưng không tìm được đoạn nào → **không gọi mô hình**, 200 với `answer` = "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình." và `citations: []`.
- **S-11-L (đang tải):** Trong lúc chờ, nút hiện "Đang xử lý…", `qa-loading` hiện chỉ báo ba chấm và "Mình đang đọc giáo trình…" (DESIGN.md v2).
- **S-11-X (lỗi):** Mô hình báo hết hạn mức (RateLimitException/429) → 429 `QUOTA_EXCEEDED` "Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé."; thiếu khóa → 503 `AI_NOT_CONFIGURED` "Chưa cấu hình khóa Gemini trên máy chủ."; lỗi khác → 502 `AI_ERROR` "Có lỗi khi tạo câu trả lời. Bạn thử lại sau ít phút.". Giao diện hiện `qa-error` với đúng thông điệp.
- **S-11-B (biên):** Câu hỏi > 1000 ký tự → 400 `QUESTION_TOO_LONG` "Câu hỏi dài quá 1000 ký tự. Bạn rút gọn giúp mình nhé."; đúng 1000 ký tự được nhận. Mô hình trả không có trích dẫn hợp lệ nào → 200, `citations: []`, giao diện hiện "Câu trả lời này chưa có trích dẫn hợp lệ — bạn nên kiểm tra lại trong giáo trình."

## Đo bằng eval (không phải unit test)
- Chất lượng nội dung, citation precision, từ chối: `eval/thresholds.yaml#qa` (US-19, S3). Không chạy trong S1.

## Ngoài phạm vi (S1)
- R-11-2 (viết lại sang tiếng Anh, tìm kết hợp) — S2. Ngưỡng điểm từ chối, ưu tiên CHÍNH/PHỤ — US-12 (S2). Hỏi tiếp, streaming, thuật ngữ (US-13 đã bỏ). Cache câu trả lời.

## Lịch sử thay đổi
- 2026-12-03: Đổi giao diện sang DESIGN.md v2 (thẻ trắng, pill bar, màu nhấn đất nung). Không đổi hành vi, thông điệp hay data-testid; mọi scenario giữ nguyên.
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 3 | 2026-12-03 | Thêm S-11-6: mô hình dự phòng gemini-3.5-flash-lite khi gemini-3.8-flash quá tải (503 khi nghiệm thu thật) | Chủ dự án (ủy quyền) |
| 2 | 2026-12-01 | Scenario bản tối giản S1, hợp đồng lỗi, E/L/X/B | Chủ dự án (ủy quyền) |
