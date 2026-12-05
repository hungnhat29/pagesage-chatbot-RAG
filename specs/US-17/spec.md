---
id: US-17
title: Độ chính xác đối chiếu trên bộ gold
sprint: S2
status: approved     # draft → review → approved
version: 2
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 2", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S2
priority: Must
---

# US-17 — Độ chính xác đối chiếu trên bộ gold

## Bối cảnh
Là người chấm, tôi muốn xem độ chính xác đối chiếu slide → mục sách trên bộ nhãn do người gán, để biết bản đồ tin được đến đâu.

**Cách demo khi xong:** Chạy `make eval-align` (Windows: `eval-align.bat`) → bảng Hit@1, Hit@3, MRR trên 60 slide (tách dev/test), cạnh baseline từ khóa, kèm ngày, commit, cấu hình; 10 slide trượt đầu tiên. Trang Kết quả trên web: S3 (US-19/T-48) đọc các tệp này.

**Phụ thuộc:** US-06 (API đối chiếu, chế độ `keyword`). **Thay đổi so với backlog v2:** gold 60 slide; κ trên 15 slide là chỉ báo.

## Requirement (từ AC)
- **R-17-1:** Bộ gold `eval/gold/align.csv` PHẢI có 60 slide nội dung: 35 slide Stacks/List (`split=dev`) + 25 slide Queue/Tree (`split=test`); 15 slide `in_kappa_subset=true` do 2 người gán độc lập → báo κ (chỉ báo).
- **R-17-2:** Ngưỡng trong `eval/thresholds.yaml#align` PHẢI được khóa (`locked_on`, `locked_by`) TRƯỚC lượt chạy đầu: sàn Hit@3 ≥ 0,85, mục tiêu ≥ 0,90. Không sửa sau khi thấy kết quả.
- **R-17-3:** Một lệnh PHẢI chạy lại toàn bộ phép đo qua đúng API của web và ghi `eval/results/align/<ngày>_<commit>.json` + `.md` (ngày, commit, mô hình embedding, cấu hình đối chiếu, số mẫu, chỉ số, danh sách trượt).
- **R-17-4:** Kết quả PHẢI đặt cạnh baseline chỉ tìm từ khóa (`mode=keyword`) và liệt kê 10 slide trượt đầu tiên.

## Định nghĩa chỉ số (chốt 2026-12-06, TRƯỚC khi chạy split=test)
- Mỗi dòng gold: `gold_section` G (hoặc `NOT_IN_BOOK`), `alt_sections` A (có thể rỗng). Tập đúng T = {G} ∪ A.
- Dự đoán của slide = top-3 số mục `suggestions` và `label` từ `GET /api/documents/{id}/alignments?mode=`.
- G = `NOT_IN_BOOK`: Hit@1 = Hit@3 = RR = 1 nếu `label = NOT_IN_BOOK`, ngược lại 0.
- G là mục: hạng r = vị trí đầu tiên (1..3) có số mục ∈ T; Hit@1 = [r = 1], Hit@3 = [r ≤ 3], RR = 1/r (0 nếu không có). Slide bị gắn `NOT_IN_BOOK` hoặc `content:false` → 0.
- **Khớp nghiêm ngặt:** đúng số mục trong T; mục cha/con KHÔNG tính (vd gold 7.1 mà dự đoán 7 là trượt). Báo thêm cột "khớp nới (mục con của T)" chỉ để tham khảo, không so ngưỡng.
- Báo riêng: tất cả 60, `dev` 35 (đã dùng hiệu chỉnh US-06 — không độc lập), `test` 25 (độc lập). So ngưỡng trên **tất cả 60** như `thresholds.yaml` đăng ký (`n_slides: 60`) và ghi rõ số của `test`.
- Độ đúng "không có trong sách": precision/recall của nhãn `NOT_IN_BOOK` trên các slide gold.
- κ: Cohen's kappa trên 15 slide `in_kappa_subset=true` giữa người gán gold và `eval/gold/align_kappa_second.csv` (người gán thứ hai); thiếu tệp → ghi "chưa có".

## Scenario
### S-17-1 (R-17-1) — Gold đúng định dạng
- **Given** `eval/gold/align.csv`
- **When** chạy kiểm định dạng (`python -m unittest eval/scripts/test_eval_align.py`)
- **Then** 60 dòng, cột `slide_id, deck, slide_number, slide_title, gold_section, gold_section_title, gold_printed_page, in_kappa_subset, alt_sections, split, notes`; 35 `dev` + 25 `test`; đúng 15 dòng `in_kappa_subset=true`; mục khác `NOT_IN_BOOK` có `gold_printed_page`.

### S-17-2 (R-17-1, R-17-3) — Tính chỉ số đúng định nghĩa
- **Given** 4 dòng gold giả: G=6.1 (dự đoán [6.1.1, 6.1, 6.2]), G=3.2 alt 3.2.1 (dự đoán [3.2.1, …]), G=NOT_IN_BOOK (nhãn NOT_IN_BOOK), G=7.1 (dự đoán [7, 7.3]).
- **When** tính chỉ số
- **Then** Hit@1 = 2/4, Hit@3 = 3/4, MRR = (1/2 + 1 + 1 + 0)/4 = 0,625; khớp nới tính dòng 4 là trượt (7 là mục cha, không phải mục con).

### S-17-3 (R-17-1) — κ
- **Given** 15 nhãn người 1 và 15 nhãn người 2, trùng 12
- **When** tính κ (Cohen, nhãn = số mục hoặc NOT_IN_BOOK)
- **Then** κ đúng công thức (p_o − p_e)/(1 − p_e); thiếu tệp người 2 → `"kappa": null` và ghi "chưa có".

### S-17-4 (R-17-2) — Ngưỡng phải khóa trước
- **Given** `thresholds.yaml` có `locked_on: "<YYYY-MM-DD>"` (chưa khóa)
- **When** chạy `eval_align.py`
- **Then** dừng với lỗi "Ngưỡng chưa khóa trong eval/thresholds.yaml — khóa trước khi chạy." và không ghi kết quả.

### S-17-5 (R-17-3, R-17-4) — Chạy qua API, có baseline và 10 slide trượt
- **Given** backend chạy, môn có giáo trình CHÍNH READY và các bộ slide trong gold (thiếu thì script tải lên từ `docs/demo/1_CSD201.zip`)
- **When** `make eval-align` (`--course <id>`)
- **Then** với mỗi bộ: `POST …/alignments` (hybrid và keyword), chờ `DONE`, `GET` kết quả; ghi JSON + MD có ngày, commit, cấu hình (`app.align.*` hiện hành, mô hình embedding), bảng hybrid vs keyword cho all/dev/test, so ngưỡng, 10 slide trượt đầu (theo thứ tự gold).

### Trạng thái bắt buộc
- **S-17-E:** gold rỗng hoặc không đọc được → lỗi rõ ràng, không ghi kết quả.
- **S-17-L:** in tiến độ từng bộ slide ("Đang đối chiếu 2B-Queues.ppt… 40%").
- **S-17-X:** API lỗi / job `FAILED` → dừng, in lý do, không ghi kết quả dở.
- **S-17-B:** slide gold không có trong kết quả API (số slide sai) → tính là trượt và liệt kê "không tìm thấy slide".

## Ngoài phạm vi
- Trang Kết quả trên web (S3, T-48). Điều chỉnh tham số dựa trên `split=test` (cấm).

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-06 | Định nghĩa chỉ số chốt trước khi chạy test; dev/test; κ; kịch bản lệnh | Chủ dự án (ủy quyền) |
