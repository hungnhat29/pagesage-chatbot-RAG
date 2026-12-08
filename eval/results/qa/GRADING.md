# Hỏi đáp 50 câu (US-19) — lượt chạy lại 2026-12-08, commit `202805b`

Code giống `aba1d25` (`202805b` chỉ thêm tệp kết quả đối chiếu). DB vừa reset. Môn riêng `eval-2026-12-08` (môn 2) gồm giáo trình Goodrich và 5 bộ slide CSD201 do `eval-align` tải lên. Môn này không có deck `eval-*`. Gemini thật.
Cách chạy: QA-01..02 chạy lúc 14:38. Sau đó `gemini-3.8-flash` hết 20 lượt/ngày của free tier. Từ QA-03 chạy tiếp bằng `partial.json` sau khi hạn mức reset lúc 15:00 (giờ VN). Phần lớn câu trả lời do mô hình dự phòng `gemini-3.5-flash-lite` sinh ra.

## Tự động (`2026-12-08_202805b.json`)
- Từ chối đúng: **10/10** (ngưỡng ≥ 7/10, chỉ báo). Từ chối nhầm: 1/40 (QA-02, giống lượt 06/12).
- Độ chính xác trích dẫn CHÍNH: **50/57 = 0,877** (ngưỡng ≥ 0,80). Lượt 06/12 là 0,817.

## Chấm A — Claude, SƠ BỘ (chưa chính thức)
**36/40 Đúng** (ngưỡng ≥ 30/40). Không phải "Đúng":

| ID | A | Lý do |
|---|---|---|
| QA-02 | Sai | Từ chối, dù 3.2 có nội dung |
| QA-17 | Một phần | Nêu O(h) phụ thuộc chiều cao, nhưng không nói trường hợp xấu nhất là O(n) khi cây suy biến |
| QA-28 | Một phần | Tả mảng encoder/decoder và `toCharArray`, nhưng không nêu ý chính là dịch r vị trí có quay vòng |
| QA-33 | Một phần | Không liệt kê get/put/remove; nêu keySet/values/entrySet và lạc sang sorted map |

Ghi nhận (vẫn chấm Đúng): QA-03 lại có ký tự vỡ "c r ' g(n)", nhưng lần này có kèm dạng đúng "c · g(n)". QA-04 trích 5.2 thay vì 5.1.3. QA-16 trích 10.2.4 thay vì 10.2.2.
So với lượt 06/12 (37/40): chênh 1 câu, nằm trong sai số mẫu, **chưa đủ để kết luận** có thay đổi.

## Còn chờ
Người chấm B (Gemini) chấm trên `2026-12-08_202805b_blind.csv` (bảng không có cột của A), rồi người dùng phân xử cột `final`.

---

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

---

# US-25 S-25-19 — Hỏi đáp khi thiếu vector, lượt chạy lại 2026-12-08, commit `e403993`

Lệnh: `eval_qa.py --course 2 --vector-mode none|30`. Hai môn bản sao của môn 2, chỉ có giáo trình, không slide: `eval-novec-0` (môn 4) và `eval-novec-30` (môn 5).
- 30 % = 246/820 đoạn đủ điều kiện. Lượt 07/12 giữ 260 đoạn vì môn gốc khác, nên hai lượt có số đoạn đủ điều kiện khác nhau.
- Ngưỡng không đổi (`6bfe565`).
- Mọi lượt chat do mô hình dự phòng `gemini-3.5-flash-lite` trả lời.

| Chỉ số | `none` | Ngưỡng | `30` | Ngưỡng |
|---|---|---|---|---|
| Trích dẫn CHÍNH | **0,875** (35/40) | ≥ 0,70 ✅ | **0,838** (31/37) | ≥ 0,75 ✅ |
| Từ chối nhầm | **9/40** (07/12: 5/40) | ≤ 10/40 ✅ | **11/40** (07/12: 13/40) | ≤ 6/40 ❌ **FAIL** |
| Từ chối đúng (chỉ báo) | 10/10 | ≥ 6/10 ✅ | 10/10 | ≥ 7/10 ✅ |
| Đúng — A SƠ BỘ | **27/40** (07/12: 31/40) | ≥ 24/40 ✅ | **24/40** (07/12: 24/40) | ≥ 27/40 ❌ **FAIL** (sơ bộ) |

- A `none`:
  - Sai, đều do từ chối: QA-02, 04, 07, 11, 12, 17, 19, 26, 34.
  - Một phần: QA-28 (không nêu dịch r vị trí), QA-31 (không có ví dụ), QA-33 (thiếu get/put/remove), QA-41 (thiếu O(n³)).
- A `30`:
  - Sai: QA-05, 07, 09, 11, 12, 13, 16, 17, 19, 34, 35 do từ chối. QA-36 chỉ liệt kê phương thức của sorted set.
  - Một phần: QA-31, QA-33, QA-39 (trích 12.4, thiếu hai pha), QA-41.
- Kết luận: lỗi `30` (vector một phần đẩy đoạn trúng từ khóa ra khỏi top 5) **vẫn còn**. Hướng sửa vẫn là đề xuất spec v5 đang chờ duyệt (xem phần 07/12 bên dưới).
- `none` từ chối nhầm 9/40, sát ngưỡng 10/40. Chênh so với 5/40 hôm 07/12 nằm trong sai số mẫu, nhưng nên theo dõi.

---

# US-25 S-25-19 — Hỏi đáp khi thiếu vector, lượt 2026-12-07, commit `0b5dd75`

Chạy bằng `python -I eval/scripts/eval_qa.py --course 5 --vector-mode none|30`. Mỗi chế độ dùng một môn bản sao của môn 5 (giáo trình, không slide): `eval-novec-0` (môn 23, tài liệu 30) và `eval-novec-30` (môn 24, tài liệu 31). Ngưỡng `qa_no_vector` / `qa_partial_30` đã commit ở `6bfe565`, trước lượt chạy đầu. Gemini thật.

| Chỉ số | `none` (0 % vector) | Ngưỡng | `30` (30 % vector) | Ngưỡng |
|---|---|---|---|---|
| Độ chính xác trích dẫn CHÍNH | **0,826** (38/46) | ≥ 0,70 ✅ | **0,939** (31/33) | ≥ 0,75 ✅ |
| Từ chối nhầm | **5/40** | ≤ 10/40 ✅ | **13/40** | ≤ 6/40 ❌ **FAIL** |
| Từ chối đúng (chỉ báo) | 10/10 | ≥ 6/10 ✅ | 10/10 | ≥ 7/10 ✅ |
| Đúng — chấm A SƠ BỘ | **31/40** | ≥ 24/40 ✅ | **24/40** | ≥ 27/40 ❌ **FAIL** (sơ bộ) |

## Chấm A — `none`
Sai: QA-02, QA-04, QA-12, QA-19, QA-34, tất cả đều do hệ thống từ chối. Một phần: QA-26 (thiếu `==`), QA-31 (thiếu ví dụ), QA-33 (thiếu get/put/remove), QA-39 (thiếu hai pha, trích 12.4).
Ghi nhận: QA-36 có dấu trích dẫn hỏng `[#, 6928]` lọt vào câu trả lời, vẫn chấm Đúng.

## Chấm A — `30`
Sai, đều do từ chối: QA-04, 05, 07, 09, 11, 12, 16, 17, 31, 33, 34, 37, 38. Một phần: QA-30 (không nêu cấu trúc đệ quy L−1, L, L−1), QA-35 (thiếu độ phức tạp kỳ vọng; có dấu hỏng `[#, 7781]`), QA-45 (không mô tả bảng L[j][k]).

## Phân tích lỗi `30` (chưa sửa — cần đổi spec, chờ duyệt)
- 30 % giữ lại là 260 đoạn đầu theo thứ tự ưu tiên: chương 1 → 5.1.2, vì môn bản sao không có danh sách đọc.
- 9 trong 13 câu bị từ chối ở chế độ `30` lại được trả lời ở `none`: 8 câu Đúng (QA-05, 07, 09, 11, 16, 17, 37, 38) và 1 câu Một phần (QA-31). Có thêm vector một phần lại **tệ hơn** không có vector nào.
- Nguyên nhân, đọc từ log backend: nhánh vector vẫn trả các đoạn chương 1–5 với độ tương đồng ≥ 0,60 cho câu hỏi chương 6–11. Khi trộn RRF, các đoạn sai chủ đề này đẩy đoạn trúng từ khóa ra khỏi top 5. Đoạn "Contents" (phần đầu sách, SKIPPED khỏi vector nhưng vẫn ở nhánh từ khóa) cũng chiếm chỗ. Kết quả là mô hình từ chối.
- Hướng sửa đề xuất (spec v5, chưa làm):
  - (1) Khi chỉ mục chưa đủ, ưu tiên đoạn trúng từ khóa và chỉ dùng vector bổ sung. Hoặc chỉ giữ vector của những đoạn có mục nằm trong phạm vi đã có vector.
  - (2) Loại đoạn phần đầu/cuối sách (SKIPPED) khỏi ngữ cảnh hỏi đáp.
  - Ngưỡng **không đổi**.

Chấm B và `final` do người: chưa có, nên kết quả `correct` ở trên chưa chính thức.
