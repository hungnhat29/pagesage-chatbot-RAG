---
name: langchain4j-gemini
description: Quy ước viết tính năng AI ở backend bằng LangChain4j + Google Gemini trong Spring Boot (AiService trả Java record, embedding vào pgvector, retry/hạn mức, cache, prompt, mô hình giả cho test). Dùng khi viết hoặc sửa bất kỳ lời gọi LLM hay embedding nào.
---

# LangChain4j + Gemini trong dự án

## Trước khi viết code
- API của LangChain4j thay đổi nhanh. Kiểm tra phiên bản trong `backend/pom.xml` và tra tài liệu đúng phiên bản (Context7 MCP nếu đã bật, hoặc docs.langchain4j.dev). Không đoán tên lớp hay builder.
- Mô hình và hạn mức đang dùng ghi trong README (mục "Gemini"). Không viết cứng tên mô hình trong code; đổi qua biến môi trường.

## Quy ước
- **Mọi lời gọi LLM đi qua AiService**: khai báo interface, kết quả là Java `record` (structured output), ví dụ `AnswerWithCitations`, `ExtractedClaims`, `ClaimVerdict`. Không parse chuỗi tự do bằng regex.
- **Prompt** đặt trong `backend/src/main/resources/prompts/<tên>.md` (system + user template), không viết cứng trong code. Mỗi prompt có dòng phiên bản ở đầu để ghi vào kết quả eval.
- **Trích dẫn:** mô hình chỉ được trả **ID đoạn** đã cung cấp. Số trang và mục luôn lấy từ metadata trong DB, không lấy từ chữ mô hình viết.
- **Ưu tiên nguồn:** đoạn từ tài liệu CHÍNH đặt trước, gắn nhãn `[CHÍNH]`/`[PHỤ]` trong ngữ cảnh; prompt yêu cầu theo CHÍNH khi hai nguồn khác nhau.
- **Từ chối:** nếu không có đoạn nào vượt ngưỡng điểm thì không gọi mô hình, trả "không tìm thấy trong tài liệu môn học".
- **Hạn mức:** một bean dùng chung bọc retry có backoff cho 429/5xx, giới hạn tốc độ theo README, log token mỗi lời gọi.
- **Cache:** khóa = hash(phiên bản prompt + mô hình + input). Đối chiếu và rà soát lệch phải chạy lại được mà không tốn lượt.
- **Embedding:** theo lô, lưu bảng `chunk` (cột `embedding vector(<dim>)`, index HNSW). Đổi mô hình embedding thì đánh chỉ mục lại toàn bộ; không trộn vector của hai mô hình.
- **Việt → Anh:** viết lại câu hỏi/khẳng định sang tiếng Anh trước khi tìm, giữ câu gốc để trả lời bằng tiếng Việt, giữ thuật ngữ tiếng Anh.

## Test
- Unit/contract test dùng `FakeChatModel` / `FakeEmbeddingModel` (xem skill `tdd-cycle`). Không test nào trong CI gọi Gemini thật.
- Chất lượng thật đo bằng `/rag-eval`.

## Dữ liệu
- Tài liệu người dùng được gửi tới Gemini. Free tier có thể dùng dữ liệu để cải thiện sản phẩm: dùng khóa trả phí cho ngày demo và ghi chú trên giao diện.
