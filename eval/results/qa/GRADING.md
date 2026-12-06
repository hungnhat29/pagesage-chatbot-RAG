# Hỏi đáp 50 câu (US-19) — lượt 2026-12-06, commit `42b0681`

Môn 5 (Goodrich DSA Java 6th + các bộ slide trong `docs/demo`), Gemini thật, `eval/gold/qa.csv` (40 câu trả lời được + 10 câu ngoài sách). Hết hạn mức embedding sau QA-01 (07:26 UTC). Từ QA-02 chạy tiếp sau lần reset lúc 08:00 UTC, dùng partial.

## Tự động (`2026-12-06_42b0681.json`)
- Từ chối đúng: **10/10** (ngưỡng ≥ 7/10, chỉ báo). Từ chối nhầm: 1/40 (QA-02).
- Độ chính xác trích dẫn CHÍNH: **49/60 = 0,817** (ngưỡng ≥ 0,80).

## Chấm A — Claude, SƠ BỘ (chưa chính thức)
**37/40 Đúng** (ngưỡng ≥ 30/40). Không phải "Đúng":

| ID | A | Lý do |
|---|---|---|
| QA-02 | Sai | Từ chối ("Mình không thấy…") dù 3.2 có nội dung — retrieval không lấy được đoạn so sánh mảng ↔ danh sách liên kết |
| QA-03 | Một phần | Định nghĩa Big-Oh đúng ý (c > 0, n0 ≥ 1, f(n) ≤ c·g(n)), nhưng công thức bị vỡ ký tự ("c s c d a t") — có lẽ do đoạn PDF trích ra chứa ký hiệu toán |
| QA-07 | Một phần | Có nói "ném ngoại lệ" nhưng trích 7.2.1 (array list), không phải 6.1.2, và thiếu `IllegalStateException` |

Ghi nhận khác (vẫn chấm Đúng): QA-45 có một chữ Thái lẫn vào ("độยาว") do mô hình sinh ra; QA-04 trích 5.2 thay vì 5.1.3.

## Lưu ý về kho dữ liệu lúc đo
Lúc đo, môn 5 còn deck tổng hợp `eval-dev-claims-8c9f88f7.pdf` do `eval-discrepancy` tạo. Vì vậy QA-06/09/11 có thêm câu "Slide nói khác" trích từ deck này. Câu này không ảnh hưởng điểm, vì điểm tính theo phần trả lời từ sách. Sau lượt đo, deck đã được gỡ khỏi môn demo, xem `docs/DEMO.md` mục 4.

## Còn chờ
Gemini chấm B trên `2026-12-06_42b0681_blind.csv`, người dùng phân xử cột `final` (`docs/sprints/sprint-3/handoff/T-44.md`). Trang `/results` ghi "Chờ người chấm" cho tới khi đủ `final`.
