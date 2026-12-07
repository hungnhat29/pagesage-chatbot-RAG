# US-25 — Số đo (S-25-19, S-25-20, kiểm tay câu hỏi tiếp)

Ngày đo: 2026-12-07 (sau 15:00 giờ Việt Nam, hạn mức ngày đã reset) · nhánh `feat/US-25-dung-duoc-ngay` · Docker dev (Postgres 16 + pgvector, Flyway V7). Giáo trình *Data Structures and Algorithms in Java, 6th Edition* (738 trang, 864 đoạn, trong đó 44 đoạn phần đầu/cuối sách bị bỏ, còn 820 đoạn đủ điều kiện). DB dev đã sao lưu trước V7 ở `backups/2026-12-07-before-v7.sql.gz` (không commit).

## S-25-20 — Thời gian dùng được

| Chỉ số | Trước US-25 | Sau US-25 | Mục tiêu |
|---|---|---|---|
| Tải lên → giáo trình dùng được (`PARTIAL`) | phải chờ `READY` = 100 % vector (1.032 giây khi nạp lần đầu, seed 2026-12-03) | **5,07 giây** (HTTP 202 sau 0,12 giây) | ≤ 120 giây |
| Tải lên → 100 % vector, trúng cache theo đoạn | — (US-24 chỉ có cache cấp file) | **6,23 giây**, 0 lời gọi Gemini | ghi lại |
| Tải lên → dùng được (`PARTIAL`), cache trống | — | **3,20 giây** (0 % vector, hỏi theo từ khóa) | ≤ 120 giây |
| Tải lên → 100 % vector, cache trống | 1.032 giây | **1.008,15 giây** (`DONE` 1.008,42 giây), 52 lời gọi, 0 giây tạm dừng, 820 đoạn, không dùng model dự phòng | ghi lại, kể cả lúc tạm dừng |

Cách đo: tạo môn mới, tải bản PDF thêm 1 byte cuối tệp (không trúng cache cấp file), poll `GET /api/jobs/{id}` và `GET /api/courses/{id}` mỗi 0,2 giây, ghi lúc tài liệu chuyển `PARTIAL`, lúc `indexPercent=100` và lúc job `DONE`. Lượt "trúng cache theo đoạn": `embedding_cache` giữ nguyên, job ghi `apiCalls=0`, tài liệu từ `PARTIAL` 19 % → 100 % trong khoảng 1,2 giây. Lượt "cache trống": sao lưu `embedding_cache` sang bảng tạm, xóa cache, tải bản PDF khác byte (môn 25, tài liệu 32), đo xong khôi phục cache và xóa bảng tạm. Trong suốt 1.008 giây đó môn đã dùng được để hỏi đáp và xem mục lục.

## S-25-19 — Hỏi đáp khi thiếu vector (`eval_qa.py --vector-mode`)

Kết quả: `eval/results/qa/2026-12-07_0b5dd75_novec-{0,30}.json`, chi tiết chấm và phân tích trong `eval/results/qa/GRADING.md`. Ngưỡng commit ở `6bfe565`, trước lượt chạy đầu, và không đổi sau khi thấy kết quả.

| Chế độ | Trích dẫn CHÍNH | Từ chối nhầm | Từ chối đúng | Đúng (A sơ bộ) | Kết luận |
|---|---|---|---|---|---|
| `none` (0 % vector, chỉ từ khóa) | 0,826 ≥ 0,70 | 5/40 ≤ 10/40 | 10/10 | 31/40 ≥ 24/40 | **ĐẠT** |
| `30` (30 % vector, chương 1 → 5.1.2) | 0,939 ≥ 0,75 | **13/40 > 6/40** | 10/10 | **24/40 < 27/40** | **KHÔNG ĐẠT** |

**Chế độ 30 % không đạt.** Có 30 % vector lại từ chối nhiều hơn không có vector: 9/13 câu bị từ chối ở `30` thì `none` trả lời được.
- Nguyên nhân: đoạn chương 1–5 có vector vẫn đạt độ tương đồng ≥ 0,60 với câu hỏi chương 6–11, nên khi trộn RRF chúng chen vào top 5 và đẩy đoạn trúng từ khóa ra ngoài. Đoạn "Contents" (bị bỏ khỏi vector nhưng vẫn ở nhánh từ khóa) cũng chiếm chỗ.
- Hướng sửa (spec v5, **chờ người dùng duyệt**, chưa làm):
  - khi chỉ mục chưa đủ, ưu tiên đoạn trúng từ khóa và để vector chỉ bổ sung;
  - loại đoạn phần đầu/cuối sách khỏi ngữ cảnh hỏi đáp.
- Trường hợp này chỉ xảy ra trong vài phút đầu sau tải lên. Ở 100 % vector, đường hỏi đáp một câu giữ nguyên như US-12.

## Kiểm tay 5 cặp câu hỏi tiếp (R-25-10, R-25-11 — chỉ báo, không có ngưỡng)

Môn 5 (giáo trình đủ 100 % vector), Gemini thật, mỗi lượt hỏi tiếp gửi kèm `history` = lượt trước. Lượt 5 gửi kèm `sectionId` = 804 (mục 6.1 Stacks), như khi bấm "Hỏi về mục này".

| # | Câu 1 → câu tiếp | Câu tiếp hiểu đúng đối tượng? | Trích dẫn câu tiếp | Thời gian câu tiếp |
|---|---|---|---|---|
| 1 | Stack là gì? → Còn queue thì sao? | Có: trả lời về queue (FIFO, enqueue/dequeue) | 6.2.1 tr. 239 | 2,6 giây |
| 2 | push của ArrayStack tốn bao lâu? → Còn khi cài bằng danh sách liên kết đơn thì sao? | Có: stack bằng DSLK đơn, O(1) | 6.1.3 tr. 233 | 4,3 giây |
| 3 | DSLK đơn là gì? → Làm sao thêm một phần tử vào đầu nó? | Có: tạo nút, next → head, head → nút mới | 3.2 tr. 122 | 16,0 giây |
| 4 | Deque là gì? → Nó khác queue ở điểm nào? | Có: chèn/xóa hai đầu so với FIFO | 6.2.1 tr. 239; 6.3 tr. 248 | 4,8 giây |
| 5 | (mục 6.1) Ý chính của mục này là gì? → Cho một ví dụ ứng dụng của nó? | Có: hiểu "mục này" = 6.1 Stacks, ví dụ trình duyệt "back" và "undo" | 6.1 tr. 226 | 13,2 giây |

Kết quả 5/5 cặp hiểu đúng ngữ cảnh, 10/10 lượt HTTP 200, không lượt nào từ chối, trích dẫn đều đúng mục. Đây là kiểm tay chỉ báo, không có ngưỡng.
