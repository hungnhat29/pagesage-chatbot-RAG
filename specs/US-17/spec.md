---
id: US-17
title: Độ chính xác đối chiếu trên bộ gold
sprint: S2
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-17 — Độ chính xác đối chiếu trên bộ gold

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-17` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là người chấm, tôi muốn xem độ chính xác đối chiếu slide → mục sách trên bộ nhãn do người gán, để biết bản đồ tin được đến đâu.

**Cách demo khi xong:** Chạy `make eval-align` → bảng Hit@1, Hit@3, MRR trên 60 slide, kèm ngày và cấu hình; hiển thị ở trang Kết quả.

**Phụ thuộc:** US-06 · **Thay đổi so với backlog v2:** Giảm gold từ 120 xuống 60 slide; κ trên 15 slide (sai số lớn hơn, ghi rõ là chỉ báo).

## Requirement (từ AC)
- **R-17-1:** Bộ gold 60 slide nội dung (35 slide đã có nhãn từ mô phỏng + 25 slide mới từ ≥ 1 bộ slide khác); 15 slide do 2 người gán độc lập, báo κ.
- **R-17-2:** Ngưỡng ghi vào eval/thresholds.yaml TRƯỚC khi chạy: sàn Hit@3 ≥ 0,85, mục tiêu ≥ 0,90.
- **R-17-3:** Một lệnh chạy lại toàn bộ phép đo qua đúng API của web, ghi kết quả kèm ngày + commit.
- **R-17-4:** Kết quả đặt cạnh baseline chỉ dùng tìm từ khóa; có ghi chú 10 slide trượt đầu tiên.

## Scenario
### S-17-1 (R-17-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-17-2 (R-17-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-17-3 (R-17-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-17-4 (R-17-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-17-E (rỗng):** <điền>
- **S-17-L (đang tải):** <điền>
- **S-17-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-17-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
