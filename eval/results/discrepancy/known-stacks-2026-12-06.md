# R-08-4 — rà soát lệch thật trên 2A-Stacks.ppt (2026-12-06, commit `e23c738`)

Dữ liệu: sách Goodrich DSA Java 6th + `2A-Stacks.ppt` (docs/demo). Prompt `discrepancy-extract v2`, `discrepancy-judge v2`; Gemini thật (chính gemini-3.8-flash, dự phòng gemini-3.5-flash-lite).

Tổng: {'CONFLICT': 5, 'NOT_FOUND': 9, 'CONSISTENT': 18, 'pending': 14} (18 slide nội dung, 36 lượt gọi; lần chạy lại sau đó: 0 lượt — cache).

## 3 chỗ lệch đã biết
| Slide | Lệch đã biết | Kết quả | Căn cứ sách |
|---|---|---|---|
| 5 | pop/top trên stack rỗng ném StackEmptyException (sách: trả null) | **BẮT ĐƯỢC** | 6.1.1 tr. 227: “pop(): Removes and returns the top element from the stack (or null if ” |
| 10 | ArrayStack tự mở rộng bằng grow() (sách: mảng cố định, push đầy ném IllegalStateException) | **BẮT ĐƯỢC** | 7.2.2 tr. 264: “resize(2 ∗ data.length); // so double the current capacity”; 6.1.1 tr. 227: “pop(): Removes and returns the top element from the stack (or null if ” |
| 17 | Dạy java.util.Stack (sách: lớp chỉ còn vì lý do lịch sử, nên dùng Deque) | trượt | — |

**R-08-4: 2/3** (ngưỡng ≥ 2/3) → ĐẠT.

Ghi chú trung thực:
- Prompt v1 chỉ bắt 1/3 (slide 5); prompt v2 được chỉnh trên chính bộ Stacks này — số trên là số sau khi chỉnh, không phải số độc lập (số độc lập: US-18).
- Slide 10 được bắt qua khẳng định grow() 1,5 lần so với 7.2.2 (sách nhân đôi) và ngoại lệ khi rỗng so với 6.1.1, chưa phải đúng căn cứ 6.1.2 'mảng cố định'.
- Slide 17 trượt: mô hình chỉ tách ý 'kế thừa Vector', không tách ý 'dạy dùng java.util.Stack'.

## Mọi cảnh báo Lệch sách
| Slide | Khẳng định | Mục · trang | Câu sách |
|---|---|---|---|
| 5 | Thực hiện phép toán pop hoặc top trên stack rỗng sẽ ném ra ngoại lệ StackEmptyException | 6.1.1 · tr. 227 | pop(): Removes and returns the top element from the stack (or null if the stack is empty). |
| 10 | Phương thức grow() tăng kích thước mảng lên 1.5 lần (max + max/2). | 7.2.2 · tr. 264 | resize(2 ∗ data.length); // so double the current capacity |
| 10 | Phương thức top() và pop() ném ra EmptyStackException khi ngăn xếp rỗng. | 6.1.1 · tr. 227 | pop(): Removes and returns the top element from the stack (or null if the stack is empty). |
| 11 | Phương thức top và pop ném ra EmptyStackException khi ngăn xếp trống. | 6.1.1 · tr. 227 | top(): Returns the top element of the stack, without removing it (or null if the stack is empty). |
| 12 | Cài đặt Stack bằng LinkedList sử dụng phương thức add để push và removeLast làm pop | 6.1.3 · tr. 233 | pop() list.removeFirst() |
