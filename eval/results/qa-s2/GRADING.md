# T-35 — 20 câu thật (US-12 R-12-1, US-11 R-11-2)

Ngày 2026-12-06 · commit `2ba663e` · môn 5 (Goodrich DSA Java 6th + 2A-Stacks.ppt + 1-ListDataStructures.ppt từ `docs/demo`) · Gemini thật (gemini-3.8-flash, dự phòng gemini-3.5-flash-lite) · bộ câu `eval/manual/qa-s2-20.csv`.

Chấm: **Claude chấm sơ bộ** (đọc từng câu trả lời so với mục kỳ vọng). Cột "Người dùng" để chủ dự án xác nhận — R-12-1 chỉ tính là đạt sau khi xác nhận.

| ID | Câu hỏi | Trả lời / từ chối | Trích dẫn | Mục đúng trong ngữ cảnh | Thời gian | Claude | Người dùng |
|---|---|---|---|---|---|---|---|
| S2Q-01 | Khi gọi pop() trên stack rỗng thì sao? Slide và sách có nói khác nhau không? | trả lời | [6.1.1, tr. 227], [2A-Stacks, slide 5] PHỤ | có | 3.3 s | Đúng | ☐ |
| S2Q-02 | Stack khác queue thế nào? | trả lời | [6.1, tr. 226], [6.1.1, tr. 227], [6.2.1, tr. 239] | có | 3.1 s | Đúng | ☐ |
| S2Q-03 | Cài đặt deque bằng danh sách liên kết đôi như thế nào? | trả lời | [6.3.2, tr. 250] | có | 3.3 s | Đúng | ☐ |
| S2Q-04 | Danh sách liên kết vòng được dùng vào việc gì? | trả lời | [3.3.2, tr. 129], [6.2.4, tr. 246] | có | 4.4 s | Đúng | ☐ |
| S2Q-05 | Làm sao đảo ngược một mảng bằng stack? | trả lời | [6.1.4, tr. 234] | có | 5.6 s | Đúng | ☐ |
| S2Q-06 | Vì sao chèn một phần tử vào giữa mảng lại tốn thời gian? | trả lời | [7.2, tr. 262], [3.1.2, tr. 110] | có | 13.4 s | Đúng | ☐ |
| S2Q-07 | Giải thích hàm đệ quy tính giai thừa. | trả lời | [5, tr. 190], [5.1.1, tr. 191], [5.1.1, tr. 191] | có | 4.9 s | Đúng | ☐ |
| S2Q-08 | Positional list là gì? | trả lời | [7.3.1, tr. 272], [7.3.2, tr. 272] | có | 3.7 s | Đúng | ☐ |
| S2Q-09 | Iterator trong Java dùng để làm gì? | trả lời | [7.4.1, tr. 283] | có | 3.6 s | Đúng | ☐ |
| S2Q-10 | Merge sort chia để trị như thế nào? | trả lời | [12.1.1, tr. 532] | có | 2.8 s | Đúng | ☐ |
| S2Q-11 | Hàng đợi ưu tiên (priority queue) là gì? | trả lời | [9.1.1, tr. 360] | có | 2.9 s | Đúng | ☐ |
| S2Q-12 | Chèn một khóa mới vào cây nhị phân tìm kiếm như thế nào? | trả lời | [11.1.2, tr. 463] | có | 2.9 s | Đúng | ☐ |
| S2Q-13 | Duyệt cây theo chiều rộng dùng cấu trúc dữ liệu gì? | trả lời | [8.4.2, tr. 336] | có | 2.3 s | Đúng | ☐ |
| S2Q-14 | Thuật toán Kruskal tìm cây khung nhỏ nhất như thế nào? | trả lời | [14.7.2, tr. 667] | có | 2.5 s | Đúng | ☐ |
| S2Q-15 | Quick sort chọn pivot và phân hoạch mảng như thế nào? | trả lời | [12.2, tr. 544], [12.2.2, tr. 553] | có | 2.7 s | Đúng | ☐ |
| S2Q-16 | Kubernetes là gì và dùng để làm gì? | từ chối | — | — | 0.9 s | Đúng (từ chối đúng) | ☐ |
| S2Q-17 | Cách cấu hình Spring Security với JWT? | từ chối | — | — | 1.1 s | Đúng (từ chối đúng) | ☐ |
| S2Q-18 | Định lý Pythagoras phát biểu thế nào? | từ chối | — | — | 0.9 s | Đúng (từ chối đúng) | ☐ |
| S2Q-19 | Mạng nơ-ron tích chập (CNN) hoạt động thế nào? | từ chối | — | — | 0.9 s | Đúng (từ chối đúng) | ☐ |
| S2Q-20 | SQL JOIN khác UNION thế nào? | từ chối | — | — | 1.0 s | Đúng (từ chối đúng) | ☐ |

## Tổng (Claude, chờ xác nhận)
- R-12-1: **15/15** câu có trong sách đúng (ngưỡng ≥ 11/15); **5/5** câu ngoài môn từ chối đúng (ngưỡng ≥ 4/5) — cả 5 từ chối ở tầng 1 (không gọi mô hình).
- R-11-2: **10/10** câu đầu có mục kỳ vọng (hoặc mục con) trong ngữ cảnh (ngưỡng ≥ 8/10).
- R-11-4: chậm nhất 13,4 s (≤ 20 s). Mô hình chính hay quá tải (503/quá hạn 12 s) → dự phòng trả lời (S-11-6).
- Demo US-12: S2Q-01 có "Slide nói khác … [2A-Stacks, slide 5]" (PHỤ); S2Q-16 Kubernetes từ chối.
- Lần chạy trước (commit 80f4fa4) lộ dấu gộp `[#360, #977]` ở 4 câu → sửa S-12-3 (spec v4), chạy lại lần này: 0 câu lộ.

Toàn văn câu trả lời: `2026-12-06_2ba663e.json`.
