---
id: US-12
title: Câu trả lời tin được: ưu tiên sách, biết từ chối
sprint: S2
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-12 — Câu trả lời tin được: ưu tiên sách, biết từ chối

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-12` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là sinh viên, tôi muốn câu trả lời dựa trên giáo trình trước, ghi rõ khi lấy từ tài liệu phụ và nói thẳng 'không có trong tài liệu' khi không đề cập, để không học nhầm thông tin bịa.

**Cách demo khi xong:** Hỏi về Kubernetes → 'không tìm thấy trong tài liệu môn học'; hỏi pop() trên stack rỗng → trả lời theo sách, ghi chú slide nói khác.

**Phụ thuộc:** US-11 · **Thay đổi so với backlog v2:** Giữ nguyên AC.

## Requirement (từ AC)
- **R-12-1:** Bộ thử 20 câu (15 có trong sách, 5 không): ≥ 11/15 đúng (chấm tay) và ≥ 4/5 từ chối đúng.
- **R-12-2:** Mọi trích dẫn thuộc các đoạn đã tìm; câu không có trích dẫn hợp lệ bị loại khỏi câu trả lời.
- **R-12-3:** Khi hai nguồn khác nhau, trả lời theo CHÍNH và nêu rõ PHỤ nói khác.
- **R-12-4:** Hết hạn mức hoặc lỗi mạng: thông báo dễ hiểu, không lộ lỗi kỹ thuật.

## Scenario
### S-12-1 (R-12-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-12-2 (R-12-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-12-3 (R-12-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-12-4 (R-12-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-12-E (rỗng):** <điền>
- **S-12-L (đang tải):** <điền>
- **S-12-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-12-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
