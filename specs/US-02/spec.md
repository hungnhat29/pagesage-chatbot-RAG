---
id: US-02
title: Tải slide làm nguồn phụ và nhập danh sách đọc
sprint: S2
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-02 — Tải slide làm nguồn phụ và nhập danh sách đọc

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-02` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là sinh viên, tôi muốn tải slide của giảng viên (.ppt, .pptx, .pdf) làm nguồn PHỤ và ghi danh sách mục giảng viên giao đọc, để hệ thống biết phạm vi môn học.

**Cách demo khi xong:** Tải 2A-Stacks.ppt → thấy danh sách slide đã trích chữ, nhãn NGUỒN PHỤ; nhập danh sách đọc '6.1; 3.1–3.4'.

**Phụ thuộc:** US-01 · **Thay đổi so với backlog v2:** Giảm số file thử từ 6 xuống 4.

## Requirement (từ AC)
- **R-02-1:** Tải thành công 2 .ppt, 1 .pptx, 1 .pdf; mỗi bộ hiện đúng số slide.
- **R-02-2:** Kiểm tay 10 slide: nội dung chữ không mất dòng.
- **R-02-3:** File hỏng hoặc có mật khẩu có thông báo dễ hiểu, không ảnh hưởng tài liệu khác.
- **R-02-4:** Danh sách đọc lưu lại được sau khi tải lại trang.

## Scenario
### S-02-1 (R-02-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-02-2 (R-02-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-02-3 (R-02-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-02-4 (R-02-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-02-E (rỗng):** <điền>
- **S-02-L (đang tải):** <điền>
- **S-02-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-02-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
