---
id: US-22
title: Demo trọn luồng trên bản deploy
sprint: S3
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-22 — Demo trọn luồng trên bản deploy

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-22` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là hội đồng, tôi muốn mở web và đi hết luồng chính trong 10 phút, để đánh giá sản phẩm mà không cần cài đặt.

**Cách demo khi xong:** Mở web → tạo môn → tải giáo trình + slide → đối chiếu → kiểm tra lệch → hỏi 2 câu → xem trang Kết quả.

**Phụ thuộc:** US-08, US-12, US-17–19 · **Thay đổi so với backlog v2:** Giữ nguyên AC, thêm điều kiện e2e xanh.

## Requirement (từ AC)
- **R-22-1:** Bản deploy Docker Compose trên máy demo chạy kịch bản 10 phút 3 lần liên tiếp không lỗi chặn.
- **R-22-2:** Có môn demo dựng sẵn (không chờ xử lý sách lúc demo).
- **R-22-3:** Bộ test e2e Playwright của 3 sprint chạy xanh trên bản deploy.
- **R-22-4:** Có dump DB khôi phục nhanh và video 5–7 phút dự phòng.
- **R-22-5:** README đủ để dựng lại và chạy lại benchmark; có mục Giới hạn.

## Scenario
### S-22-1 (R-22-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-22-2 (R-22-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-22-3 (R-22-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-22-4 (R-22-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-22-5 (R-22-5) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-22-E (rỗng):** <điền>
- **S-22-L (đang tải):** <điền>
- **S-22-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-22-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
