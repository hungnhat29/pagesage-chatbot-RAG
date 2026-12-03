---
id: US-14
title: Lộ trình ôn theo bài giảng (nếu còn thời gian)
sprint: S3 (cắt được)
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
priority: Should
---

# US-14 — Lộ trình ôn theo bài giảng (nếu còn thời gian)

> Bản nháp sinh từ backlog. Chạy `/sdd-spec US-14` để hoàn thiện scenario, plan và tasks, rồi gửi duyệt.

## Bối cảnh
Là sinh viên, tôi muốn danh sách mục sách cần đọc cho từng bộ slide, có trang, cờ lệch và ngoài danh sách đọc, tick được khi đã ôn.

**Cách demo khi xong:** Trang Lộ trình: chọn bài Stacks, thấy checklist mục cần đọc (tr.226–237), cờ ⚠, tick và lưu tiến độ.

**Phụ thuộc:** US-06, US-08 · **Thay đổi so với backlog v2:** Should duy nhất được giữ vì là phần 'kế hoạch ôn tập' của giải pháp; nằm dưới vạch cắt.

## Requirement (từ AC)
- **R-14-1:** Lộ trình suy ra từ kết quả đối chiếu và rà soát lệch, không gọi Gemini.
- **R-14-2:** Mỗi dòng có tiểu mục, khoảng trang, số slide liên quan, cờ lệch, liên kết sang Đối chiếu và Hỏi đáp.
- **R-14-3:** Tick tiến độ lưu và còn nguyên khi mở lại.

## Scenario
### S-14-1 (R-14-1) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-14-2 (R-14-2) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### S-14-3 (R-14-3) — <tên ngắn>
- **Given** <dữ liệu cụ thể>
- **When** <hành động>
- **Then** <kết quả kiểm được>

### Trạng thái bắt buộc
- **S-14-E (rỗng):** <điền>
- **S-14-L (đang tải):** <điền>
- **S-14-X (lỗi, gồm hết hạn mức Gemini nếu có):** <điền>
- **S-14-B (biên):** <điền>

## Đo bằng eval (không phải unit test)
- <nếu US có phần chất lượng LLM: trỏ tới eval/thresholds.yaml>

## Ngoài phạm vi
- <lấy từ danh sách US đã bỏ trong docs/backlog>

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
