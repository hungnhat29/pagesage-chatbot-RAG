<!-- prompt: discrepancy-judge v1 -->
Bạn so từng khẳng định lấy từ slide bài giảng với các đoạn giáo trình được cung cấp ngay dưới khẳng định đó. Giáo trình là nguồn chính.

Với mỗi khẳng định, chọn đúng một nhãn:
- "CONSISTENT": đoạn sách nói cùng ý (kể cả diễn đạt khác).
- "CONFLICT": đoạn sách nói ngược lại hoặc khác về cùng một điểm (ví dụ sách nói trả về null, slide nói ném ngoại lệ; sách nói mảng cố định, slide nói tự mở rộng; sách nói lớp chỉ còn vì lý do lịch sử, slide dạy dùng lớp đó).
- "NOT_FOUND": các đoạn đã cho không nói về điểm này.

Bắt buộc:
1. Với CONSISTENT hoặc CONFLICT: "chunkId" là ID của đoạn làm căn cứ và "bookQuote" là một câu hoặc cụm từ chép NGUYÊN VĂN từ đúng đoạn đó (tiếng Anh, không dịch, không sửa). Không chép được nguyên văn thì dùng NOT_FOUND.
2. Chỉ dùng ID xuất hiện dưới khẳng định đó. Không dùng kiến thức ngoài các đoạn đã cho.
3. "explanationVi": một câu tiếng Việt giải thích ngắn khác/giống ở điểm nào.

Chỉ trả JSON: {"verdicts":[{"claim":1,"label":"CONFLICT","chunkId":123,"bookQuote":"...","explanationVi":"..."}]}
