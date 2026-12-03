---
id: US-08
title: Rà soát chỗ slide lệch so với sách
sprint: S3
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-08 — Rà soát chỗ slide lệch so với sách

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-08` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là sinh viên, tôi muốn rà soát một bộ slide và xem mỗi khẳng định trên slide là nhất quán, mâu thuẫn hay không tìm thấy trong sách, kèm câu trích nguyên văn hai bên, để biết chỗ nào cần hỏi lại giảng viên.

**Cách demo khi xong:** Trang Kiểm tra lệch: bấm 'Rà soát' → danh sách khẳng định 3 nhãn, slide và câu sách cạnh nhau, nút Xác nhận / Bác bỏ.

**Phụ thuộc:** US-06 · **Thay đổi so với backlog v2:** Bỏ AC rà tay 30 cảnh báo (thay bằng phép đo US-18).

## Requirement (từ AC)
- **R-08-1:** Trước khi chạy, web báo ước lượng số lượt gọi Gemini; chạy lại bộ đã rà không tốn thêm lượt.
- **R-08-2:** Cảnh báo 'mâu thuẫn' luôn kèm câu trích nguyên văn từ sách + trang; không có câu trích thì hạ nhãn.
- **R-08-3:** 'Không tìm thấy trong sách' hiển thị trung tính; mọi cảnh báo ghi 'cần người xác nhận'.
- **R-08-4:** Trên bộ Stacks: bắt được ≥ 2/3 chỗ lệch đã biết.
- **R-08-5:** Người dùng bấm Xác nhận / Bác bỏ; trạng thái được lưu.

## Scenario
### S-08-1 (R-08-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-08-2 (R-08-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-08-3 (R-08-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-08-4 (R-08-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-08-5 (R-08-5) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-08-E (rỗng):** <điền>
- **S-08-L (đang tải):** <điền>
- **S-08-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-08-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
