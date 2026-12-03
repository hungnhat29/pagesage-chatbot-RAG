---
id: US-19
title: Chất lượng hỏi đáp và so với NotebookLM
sprint: S1–S3
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-19 — Chất lượng hỏi đáp và so với NotebookLM

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-19` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là người chấm, tôi muốn xem tỉ lệ trả lời đúng, trích dẫn đúng và từ chối đúng trên 50 câu hỏi tiếng Việt, đặt cạnh NotebookLM trên cùng câu hỏi.

**Cách demo khi xong:** Trang Kết quả có bảng hỏi đáp: hệ thống vs NotebookLM (có/không custom instruction), kèm ngày chạy.

**Phụ thuộc:** US-12 · **Thay đổi so với backlog v2:** Giảm 100 → 50 câu, NotebookLM 50 → 25 câu.

## Requirement (từ AC)
- **R-19-1:** 50 câu hỏi tiếng Việt kèm đáp án và mục/trang gold; 10 câu không trả lời được từ sách.
- **R-19-2:** 2 người chấm tay theo cùng bảng tiêu chí, người thứ ba phân xử.
- **R-19-3:** Ngưỡng ghi trước: đúng ≥ 30/40; trích dẫn đúng ≥ 0,80; từ chối đúng ≥ 7/10 (chỉ báo).
- **R-19-4:** NotebookLM chạy tay trên 25 câu ở 2 chế độ, có ngày chạy và ảnh chụp.
- **R-19-5:** Chênh lệch với NotebookLM trong ±15 điểm thì ghi 'tương đương'.

## Scenario
### S-19-1 (R-19-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-19-2 (R-19-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-19-3 (R-19-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-19-4 (R-19-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-19-5 (R-19-5) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-19-E (rỗng):** <điền>
- **S-19-L (đang tải):** <điền>
- **S-19-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-19-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
