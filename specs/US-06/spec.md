---
id: US-06
title: Bản đồ đối chiếu slide → mục sách
sprint: S2
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Must
---

# US-06 — Bản đồ đối chiếu slide → mục sách

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-06` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là sinh viên, tôi muốn với mỗi slide thấy tiểu mục và trang sách tương ứng, kèm nhãn trong/ngoài danh sách đọc hoặc 'không có trong sách', để mở đúng chỗ cần đọc.

**Cách demo khi xong:** Trang Đối chiếu: bảng slide → 3 mục gợi ý + trang + nhãn phạm vi; lọc theo nhãn.

**Phụ thuộc:** US-02 · **Thay đổi so với backlog v2:** Giữ nguyên AC.

## Requirement (từ AC)
- **R-06-1:** Bộ 20 slide đối chiếu xong trong ≤ 2 phút, có tiến độ; kết quả được lưu.
- **R-06-2:** Mỗi slide nội dung có tối đa 3 mục gợi ý kèm trang in, hoặc 'không có trong sách'.
- **R-06-3:** Trên 2 bộ slide đã gán nhãn từ mô phỏng (Stacks, Lists): mục đúng nằm trong top-3 ở ≥ 30/35 slide.
- **R-06-4:** Slide activation record được gắn 'ngoài danh sách đọc'; slide 'đổi thập phân sang nhị phân' được gắn 'không có trong sách'.

## Scenario
### S-06-1 (R-06-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-06-2 (R-06-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-06-3 (R-06-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-06-4 (R-06-4) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-06-E (rỗng):** <điền>
- **S-06-L (đang tải):** <điền>
- **S-06-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-06-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
