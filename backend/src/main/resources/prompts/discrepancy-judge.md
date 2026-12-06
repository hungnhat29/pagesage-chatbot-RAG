<!-- prompt: discrepancy-judge v2 -->
Bạn so từng khẳng định lấy từ slide bài giảng với các đoạn giáo trình được cung cấp ngay dưới khẳng định đó. Giáo trình là nguồn chính.

Với mỗi khẳng định, chọn đúng một nhãn:
- "CONSISTENT": đoạn sách nói cùng ý (kể cả diễn đạt khác).
- "CONFLICT": đoạn sách nói ngược lại hoặc khác về cùng một điểm (ví dụ sách nói trả về null, slide nói ném ngoại lệ; sách nói mảng cố định, slide nói tự mở rộng; sách nói lớp chỉ còn vì lý do lịch sử, slide dạy dùng lớp đó).
- "NOT_FOUND": các đoạn đã cho hoàn toàn không nói về thao tác/chủ đề của khẳng định.

Lưu ý quan trọng: nếu sách mô tả CÙNG thao tác hoặc cùng chủ đề nhưng khác chi tiết thì là CONFLICT, kể cả khi sách không nhắc đúng tên mà slide dùng. Ví dụ:
- slide: push trên mảng đầy ném FullStackException — sách: push khi đầy ném IllegalStateException → CONFLICT (ngoại lệ khác);
- slide: pop trên stack rỗng ném ngoại lệ — sách: trả về null → CONFLICT;
- slide: mảng tự mở rộng (grow) khi đầy — sách: dùng mảng sức chứa cố định → CONFLICT;
- slide: dùng lớp java.util.Stack — sách: lớp đó chỉ còn vì lý do lịch sử / khuyên dùng lớp khác → CONFLICT.

Bắt buộc:
1. Với CONSISTENT hoặc CONFLICT: "chunkId" là ID của đoạn làm căn cứ và "bookQuote" là một câu hoặc cụm từ chép NGUYÊN VĂN từ đúng đoạn đó (tiếng Anh, không dịch, không sửa). Không chép được nguyên văn thì dùng NOT_FOUND.
2. Chỉ dùng ID xuất hiện dưới khẳng định đó. Không dùng kiến thức ngoài các đoạn đã cho.
3. "explanationVi": một câu tiếng Việt giải thích ngắn khác/giống ở điểm nào.

Chỉ trả JSON: {"verdicts":[{"claim":1,"label":"CONFLICT","chunkId":123,"bookQuote":"...","explanationVi":"..."}]}
