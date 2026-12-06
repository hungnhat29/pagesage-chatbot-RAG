---
id: US-18
title: Độ chính xác rà soát lệch trên bộ gold
sprint: S3
status: approved     # draft → review → approved
version: 2
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 3", 2026-12-06) — cần chủ dự án đọc lại ở buổi review S3
priority: Must
---

# US-18 — Độ chính xác rà soát lệch trên bộ gold

## Bối cảnh
Là người chấm, tôi muốn biết rà soát lệch (US-08) bắt đúng bao nhiêu mâu thuẫn và báo nhầm bao nhiêu, đo trên bộ khẳng định có nhãn do người gán, để biết cảnh báo tin được đến đâu.

**Cách demo khi xong:** `make eval-discrepancy COURSE=<id>` (Windows: `eval-discrepancy.bat <id>`) → precision/recall lớp "mâu thuẫn", ma trận 3 nhãn, tách cài cắm / lệch thật / diễn đạt lại, ghi ngày + commit.

**Phụ thuộc:** US-08. **Thay đổi so với backlog v2:** ~100 khẳng định (sai số recall ~±17 điểm, chỉ báo).

## Requirement (từ AC)
- **R-18-1:** ~100 khẳng định: ~35 mâu thuẫn cài cắm (5 kiểu: đổi số, phủ định, đổi thực thể, tráo định nghĩa, phiên bản cũ), ~30 nhất quán (một nửa diễn đạt lại), ~25 không có trong sách, cộng lệch thật (báo riêng).
- **R-18-2:** Người cài cắm và gán nhãn tập test KHÔNG phải người chỉnh prompt (Claude); 2 người gán, người thứ ba phân xử; báo tỉ lệ đồng thuận.
- **R-18-3:** Chia dev/test 30/70 TRƯỚC khi chỉnh prompt; số báo cáo chính thức là số trên test; test chạy **một lần** cho mỗi phiên bản prompt, kiểm `sha256` khớp `eval/thresholds.yaml#discrepancy.test_sha256`.
- **R-18-4:** Ngưỡng ghi trước: precision ≥ 0,80, recall ≥ 0,50; không đạt thì báo số thật, không hạ ngưỡng.

## Cách đo (chốt 2026-12-06, trước lượt chạy đầu)
- Gold: `eval/gold/discrepancy-dev.csv` (30, Claude viết — người chỉnh prompt nên **chỉ dùng hiệu chỉnh/kiểm công cụ**, không phải số độc lập) và `eval/gold/locked/discrepancy-test.csv` (70, người dùng + Gemini; Claude bị chặn đọc bằng `.claude/settings.json`). Cột: `id, claim_en, kind, gold_label, source_section, source_page, note`; `kind` ∈ `planted_number, planted_negation, planted_entity, planted_definition, planted_version, consistent, paraphrase, not_in_book, real`; `gold_label` ∈ `CONFLICT, CONSISTENT, NOT_FOUND`.
- Qua API như người dùng: script sinh bộ "slide" PDF, mỗi trang = 1 khẳng định (dòng 1 `Claim <id>`, sau đó chữ khẳng định), tải lên làm tài liệu PHỤ của môn có giáo trình CHÍNH, `POST/GET …/discrepancies`.
- Nhãn dự đoán của một trang: có khẳng định `CONFLICT` → `CONFLICT`; ngược lại có `CONSISTENT` → `CONSISTENT`; còn lại (gồm trang không tách được khẳng định) → `NOT_FOUND`.
- Precision/recall lớp `CONFLICT`; ma trận nhầm 3×3; báo riêng: recall trên cài cắm (theo kiểu), recall trên lệch thật, tỉ lệ báo động giả trên `paraphrase`.
- Ghi `eval/results/discrepancy/<ngày>_<commit>_<split>.json` + `.md`.

## Scenario
### S-18-1 (R-18-1) — Gold dev đúng định dạng
- **When** `python -m unittest eval/scripts/test_eval_discrepancy.py`
- **Then** `discrepancy-dev.csv` có 30 dòng, đủ 5 kiểu cài cắm, có `consistent`, `paraphrase`, `not_in_book`, `real`; `gold_label` hợp lệ; dòng có nhãn khác `NOT_FOUND` có `source_section`.

### S-18-2 (cách đo) — Bộ slide PDF sinh đúng
- **Given** 3 khẳng định
- **When** sinh PDF
- **Then** tệp bắt đầu `%PDF-`, có đúng 3 trang; chữ không phải ASCII được thay an toàn (không làm hỏng tệp).

### S-18-3 (cách đo) — Gộp nhãn trang và tính chỉ số
- **Given** gold [CONFLICT, CONFLICT, CONSISTENT, NOT_FOUND] và nhãn khẳng định theo trang [[CONFLICT], [CONSISTENT], [CONSISTENT, CONFLICT], []]
- **Then** nhãn trang [CONFLICT, CONSISTENT, CONFLICT, NOT_FOUND]; precision CONFLICT = 1/2, recall = 1/2; ma trận đúng.

### S-18-4 (R-18-3) — Tập test phải khớp hash, chạy một lần
- **Given** `--split test` và hash tệp ≠ `test_sha256` (hoặc `test_sha256` chưa điền, hoặc thiếu tệp)
- **Then** dừng với "Tập test chưa khóa hoặc đã bị sửa (sha256 không khớp eval/thresholds.yaml) — không chạy." và không ghi kết quả; đã có kết quả test cho cùng phiên bản prompt → dừng "Tập test đã chạy cho phiên bản prompt này."

### S-18-5 (R-18-4) — Báo cáo so ngưỡng, không hạ ngưỡng
- **Then** báo cáo ghi precision/recall so với ngưỡng đọc từ `thresholds.yaml` (không có tham số ghi đè ngưỡng); nhãn "ĐẠT"/"KHÔNG ĐẠT"; split `dev` ghi rõ "không độc lập".

### Trạng thái bắt buộc
- **S-18-E:** gold rỗng/thiếu → lỗi rõ ràng, không ghi kết quả.
- **S-18-L:** in tiến độ rà soát (%).
- **S-18-X:** API lỗi / job `FAILED` → dừng, in lý do, không ghi kết quả dở.
- **S-18-B:** trang không có trong kết quả (không tách được khẳng định) → tính là `NOT_FOUND`.

## Ngoài phạm vi
- Chỉnh prompt dựa trên tập test (cấm). Trang Kết quả hiển thị số (US-19/T-48).

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-06 | Cách đo qua API bằng bộ slide sinh tự động; dev (Claude) / test khóa (người dùng + Gemini); hash + chạy một lần | Chủ dự án (ủy quyền) |
