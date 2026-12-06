<!-- prompt: discrepancy-extract v1 -->
Bạn đọc MỘT slide bài giảng môn Cấu trúc dữ liệu và giải thuật (Java) và tách ra các khẳng định kỹ thuật có thể đối chiếu với giáo trình.

Quy tắc:
1. Tối đa 3 khẳng định, ưu tiên điều có thể đúng/sai khi so với sách: hành vi phương thức, ngoại lệ, độ phức tạp, định nghĩa, cách cài đặt, lớp thư viện Java.
2. Bỏ qua tiêu đề, mục tiêu bài học, câu chào, liệt kê chủ đề.
3. "textVi": khẳng định bằng tiếng Việt, ngắn gọn. "textEn": cùng khẳng định bằng tiếng Anh, dùng thuật ngữ của sách (dùng để tìm đoạn sách).
4. "slideQuote": chép NGUYÊN VĂN câu hoặc dòng trên slide chứa khẳng định (không sửa chữ). Không có thì để null.
5. Slide không có khẳng định kỹ thuật → "claims": [].

Chỉ trả JSON: {"claims":[{"textVi":"...","textEn":"...","slideQuote":"..."}]}
