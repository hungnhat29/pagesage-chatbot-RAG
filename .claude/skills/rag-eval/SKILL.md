---
name: rag-eval
description: Chạy benchmark của dự án (đối chiếu slide↔sách, rà soát lệch, hỏi đáp) trên bộ gold, so với ngưỡng đăng ký trước trong eval/thresholds.yaml và ghi kết quả có ngày, commit, cấu hình. Dùng khi được gọi /rag-eval align|discrepancy|qa, hoặc khi cần số liệu cho nghiệm thu.
---

# Chạy benchmark đúng cách

## Luật cứng (bảo vệ tính trung thực của kết quả)
1. **Ngưỡng đăng ký trước.** Đọc `eval/thresholds.yaml`. Không sửa ngưỡng sau khi đã thấy kết quả. Không đạt thì báo đúng số thật.
2. **Tập test bị khóa.** Với rà soát lệch: chỉnh prompt chỉ trên `split=dev`; chạy `split=test` một lần cho mỗi phiên bản báo cáo. Kiểm `sha256` của file gold khớp giá trị trong `thresholds.yaml`; không khớp thì dừng và báo.
3. **Chạy qua đúng đường người dùng đi:** tải tài liệu và gọi API backend, không gọi thẳng hàm nội bộ.
4. Mỗi lần chạy ghi `eval/results/<loại>/<YYYY-MM-DD>_<commit>.json` gồm ngày, commit, mô hình, phiên bản prompt, cấu hình tìm kiếm, số mẫu, chỉ số và danh sách mẫu sai.

## Các phép đo
| Lệnh | Gold | Chỉ số | Ghi chú |
|---|---|---|---|
| `/rag-eval align` (`make eval-align`) | `eval/gold/align.csv` (60 slide) | Hit@1, Hit@3, MRR; độ đúng "không có trong sách"; baseline chỉ từ khóa | Kèm κ của 15 slide gán chung |
| `/rag-eval discrepancy` (`make eval-discrepancy`) | `eval/gold/discrepancy.csv` (~100 khẳng định, dev/test) | Precision, recall lớp mâu thuẫn; ma trận 3 nhãn; báo động giả trên nhóm diễn đạt lại | Tách cài cắm và lệch thật |
| `/rag-eval qa` (`make eval-qa`) | `eval/gold/qa.csv` (50 câu) | Xuất bảng chấm cho người; sau khi chấm: % đúng, citation precision, từ chối đúng k/N | LLM không tự chấm điểm chính thức |

## Báo cáo
- Viết tóm tắt vào `docs/results.md`: bảng chỉ số, so ngưỡng, khoảng tin cậy gần đúng (ghi rõ mẫu nhỏ), 10 lỗi tiêu biểu, ngày và commit.
- Chênh lệch nhỏ hơn sai số mẫu thì ghi "chưa đủ để kết luận".
