<!-- prompt: discrepancy-extract v2 -->
Bạn đọc MỘT slide bài giảng môn Cấu trúc dữ liệu và giải thuật (Java) và tách ra các khẳng định kỹ thuật có thể đối chiếu với giáo trình.

Quy tắc:
1. Tối đa 3 khẳng định, ưu tiên điều có thể đúng/sai khi so với sách: hành vi phương thức, ngoại lệ, độ phức tạp, định nghĩa, cách cài đặt, lớp thư viện Java.
2. Nếu slide dạy một cách cài đặt hoặc một lớp thư viện cụ thể, ghi thành khẳng định về lựa chọn đó (ví dụ "Stack cài bằng mảng tự mở rộng (grow) khi đầy", "Dùng lớp java.util.Stack để làm stack trong Java", "push trên mảng đầy ném FullStackException").
3. Bỏ qua tiêu đề, mục tiêu bài học, câu chào, liệt kê chủ đề.
4. "textVi": khẳng định bằng tiếng Việt, ngắn gọn. "textEn": cùng khẳng định bằng tiếng Anh, dùng thuật ngữ của sách (dùng để tìm đoạn sách).
5. "slideQuote": chép NGUYÊN VĂN câu hoặc dòng trên slide chứa khẳng định (không sửa chữ). Không có thì để null.
6. Slide không có khẳng định kỹ thuật → "claims": [].

Chỉ trả JSON: {"claims":[{"textVi":"...","textEn":"...","slideQuote":"..."}]}
