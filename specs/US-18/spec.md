---
id: US-18
title: Độ chính xác rà soát lệch trên bộ gold
sprint: S3
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-18 — Độ chính xác rà soát lệch trên bộ gold

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-18` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là người chấm, tôi muốn xem precision và recall phát hiện mâu thuẫn trên khoảng 100 khẳng định có nhãn, để biết cảnh báo lệch đáng tin đến đâu.

**Cách demo khi xong:** Chạy `make eval-discrepancy` → precision/recall lớp 'mâu thuẫn', tách cài cắm và lệch thật.

**Phụ thuộc:** US-08 · **Thay đổi so với backlog v2:** Giảm từ 200 xuống ~100 khẳng định; sai số recall khoảng ±17 điểm, ghi rõ là chỉ báo.

## Requirement (từ AC)
- **R-18-1:** ~100 khẳng định: ~35 mâu thuẫn cài cắm (5 kiểu), ~30 nhất quán (một nửa diễn đạt lại), ~25 không có trong sách, cộng lệch thật tìm được (báo riêng).
- **R-18-2:** Người cài cắm không phải người chỉnh prompt; 2 người gán, người thứ ba phân xử; báo tỉ lệ đồng thuận.
- **R-18-3:** Chia dev/test 30/70 trước khi chỉnh prompt; số báo cáo là số trên test.
- **R-18-4:** Ngưỡng ghi trước: precision ≥ 0,80, recall ≥ 0,50; không đạt thì báo số thật, không hạ ngưỡng.

## Scenario
### S-18-1 (R-18-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-18-2 (R-18-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-18-3 (R-18-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-18-4 (R-18-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-18-E (rỗng):** <điền>
- **S-18-L (đang tải):** <điền>
- **S-18-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-18-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
