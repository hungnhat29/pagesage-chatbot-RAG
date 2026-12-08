---
id: US-19
title: Chất lượng hỏi đáp và so với NotebookLM (+ trang Kết quả benchmark)
sprint: S2–S3
status: approved     # draft → review → approved
version: 5
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 3", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S3
priority: Must
---

# US-19 — Chất lượng hỏi đáp và so với NotebookLM

## Bối cảnh
Là người chấm, tôi muốn số đo chất lượng hỏi đáp trên 50 câu có đáp án, đặt cạnh NotebookLM, và một trang Kết quả gom mọi phép đo đã khóa ngưỡng, để biết hệ thống đáng tin đến đâu.

**Cách demo khi xong:** `make eval-qa COURSE=<id>` → bảng chấm + chỉ số tự động; trang **Kết quả benchmark** (`/results`, artboard `Results.dc.html`) có bảng đối chiếu (US-17), rà soát lệch (US-18), hỏi đáp (US-19) kèm ngưỡng đã khóa, ngày, commit.

**Phụ thuộc:** US-12 (hỏi đáp), US-17, US-18 (kết quả đo).

## Requirement (từ AC)
- **R-19-1:** 50 câu hỏi tiếng Việt kèm đáp án + mục/trang gold; 10 câu không trả lời được (`eval/gold/qa.csv` — xong S2).
- **R-19-2:** 2 người chấm theo cùng bảng tiêu chí, người thứ ba phân xử. Trong dự án: Claude chấm A (sơ bộ), Gemini chấm B độc lập, người dùng phân xử; số chính thức chỉ khi có cột phân xử.
- **R-19-3:** Ngưỡng ghi trước (`eval/thresholds.yaml#qa`): đúng ≥ 30/40; trích dẫn đúng ≥ 0,80; từ chối đúng ≥ 7/10 (chỉ báo).
- **R-19-4:** NotebookLM chạy tay trên 25 câu ở 2 chế độ (có/không custom instruction), có ngày + ảnh — **người dùng**.
- **R-19-5:** Chênh với NotebookLM trong ±15 điểm → ghi "tương đương".
- **R-19-6 (trang Kết quả):** web PHẢI có trang Kết quả hiển thị số mới nhất của 3 phép đo cạnh ngưỡng đã khóa, ngày khóa ngưỡng, ngày + commit của từng lượt chạy, và ghi rõ chỗ chưa có số ("Chưa chạy" / "Chờ người chấm").

## Định nghĩa chỉ số tự động (chốt trước lượt chạy 50 câu)
- **Từ chối đúng:** câu `answerable=false` mà câu trả lời bắt đầu "Mình không thấy nội dung này trong tài liệu của môn." → đếm k/10.
- **Từ chối nhầm:** câu `answerable=true` bị từ chối (báo riêng).
- **Trích dẫn đúng (citation precision):** trên các câu `answerable=true` được trả lời, mỗi trích dẫn CHÍNH đúng nếu số mục bằng `gold_section`, là mục con, hoặc là mục cha trực tiếp (chung chương và tiền tố); trích dẫn PHỤ không tính. Precision = đúng / tổng trích dẫn CHÍNH.
- **Đúng nội dung:** chỉ chấm tay (A, B, phân xử) theo tiêu chí: Đúng (đủ ý chính so với `short_answer`), Một phần, Sai. Đếm "Đúng" / 40.

## Scenario
### S-19-1 (R-19-3) — Chỉ số tự động tính đúng
- **Given** 4 câu: có (trả lời, trích [6.1.1] với gold 6.1), có (bị từ chối), không (từ chối), không (trả lời)
- **When** tính
- **Then** từ chối đúng 1/2, từ chối nhầm 1/2, citation precision 1/1.

### S-19-2 (R-19-2) — Bảng chấm và số chính thức
- **Given** bảng chấm có cột `grader_a`, `grader_b`, `final` (Đúng/Một phần/Sai)
- **When** `--score`
- **Then** đúng = số `final=Đúng`; đồng thuận A–B = tỉ lệ trùng; thiếu `final` ở câu nào → kết quả ghi "sơ bộ (theo A)" và không so ngưỡng chính thức.

### S-19-3 (R-19-6) — Trang Kết quả hiển thị đủ 3 phép đo
- **Given** `/eval/results.json` (sinh bởi `eval/scripts/build_results.py` từ `eval/results/**` + `thresholds.yaml`)
- **When** mở `/results`
- **Then** tiêu đề "Kết quả benchmark"; khối `results-meta` chỉ có "Khóa ngày" (không có dòng "Người khóa" và "Commit" — commit của từng lượt chạy vẫn ghi ở đầu mỗi bảng: "Chạy <ngày> · commit <mã>"); 3 bảng `results-align`, `results-discrepancy`, `results-qa` mỗi hàng Chỉ số · Ngưỡng đã khóa · Kết quả · Ghi chú; hàng không đạt có nhãn `tag-conflict` "Không đạt", đạt có `tag-success` "Đạt", chưa có số chính thức → "Chưa chạy", "Chờ người chấm" (số sơ bộ của Claude kèm ghi chú) hoặc "Chờ tập test" (chỉ có số dev không độc lập) (`tag-neutral`).

### S-19-4 (R-19-6) — Điều hướng tới trang Kết quả
- **When** bấm "Kết quả benchmark" trên thanh điều hướng
- **Then** tới `/results`, liên kết có `aria-current="page"`.

### Trạng thái bắt buộc
- **S-19-E:** chưa có `results.json` hoặc rỗng → `results-empty` "Chưa có kết quả benchmark nào. Chạy make eval-align / eval-discrepancy / eval-qa rồi dựng lại trang."
- **S-19-L:** đang tải → khung xám `results-loading`.
- **S-19-X:** tải lỗi → `page-error` câu chung.
- **S-19-B:** số mẫu nhỏ → mỗi bảng ghi chú "Mẫu nhỏ — chỉ báo" theo `thresholds.yaml`.
- **S-19-R (responsive, R-19-6):** ở khổ 375 px, mỗi hàng của 3 bảng xếp dọc. Cả 4 ô (Chỉ số, Ngưỡng đã khóa, Kết quả + nhãn, Ghi chú) đều nằm trọn trong thẻ, không bị cắt, khung bảng không cuộn ngang. Mỗi ô có nhãn cột hiện bằng chữ, header bảng vẫn còn cho trình đọc màn hình. Từ 640 px trở lên hiện dạng bảng 4 cột, có hàng tiêu đề.

## Ngoài phạm vi
- Tự động hóa NotebookLM; LLM tự chấm điểm chính thức.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-06 | Chỉ số tự động, bảng chấm A/B/phân xử, trang Kết quả (artboard Results) | Chủ dự án (ủy quyền) |
| 3 | 2026-12-06 | Thêm S-19-R. Ảnh chụp trang trên Docker ở 375 px cho thấy cột Kết quả và Ghi chú bị cắt: bảng `min-w-160` nằm trong khung cuộn ngang. Demo giả lập chỉ kiểm tràn cả trang nên không bắt được | Chủ dự án (ủy quyền) |
| 4 | 2026-12-08 | S-19-3: khối meta chỉ giữ "Khóa ngày"; bỏ dòng "Người khóa" và "Commit" (theo yêu cầu chủ dự án). Commit từng lượt chạy vẫn hiện ở đầu mỗi bảng | Chủ dự án (yêu cầu trực tiếp 2026-12-08) |
| 5 | 2026-12-08 | Làm rõ S-19-3 / R-19-6: bảng "Hỏi đáp" chỉ lấy lượt 50 câu thường (`eval/results/qa/<ngày>_<commit>.json`). Lượt thiếu vector của US-25 (`…_novec-0/30.json`) là phép đo riêng, không chen vào bảng này. Lỗi tìm ra khi chạy lại benchmark: tên `novec-30` kết thúc bằng chữ số nên khớp mẫu `*_*[0-9a-f].json`, trang hiện 24/40 của chế độ 30 % thay cho 36/40 | Chủ dự án (ủy quyền "ủy quyền cho claude hết", 2026-12-08) — chờ chủ dự án xác nhận |
