---
id: US-xx
title: <tên US>
sprint: S<n>
status: draft        # draft → review → approved
version: 1
owner: Claude
reviewer: người dùng (ủy quyền)
---

# US-xx — <tên>

## Bối cảnh
<User story nguyên văn từ backlog>

## Requirement
- **R-xx-1:** Hệ thống PHẢI … (từ AC1)
- **R-xx-2:** …

## Scenario
### S-xx-1 (R-xx-1) — <tên ngắn>
- **Given** …
- **When** …
- **Then** …

### Trạng thái bắt buộc
- **S-xx-E (rỗng):** …
- **S-xx-L (đang tải):** …
- **S-xx-X (lỗi):** … (gồm hết hạn mức Gemini nếu có gọi LLM)
- **S-xx-B (biên):** …

## Đo bằng eval (không phải unit test)
- Chỉ số, gold, ngưỡng: trỏ tới `eval/thresholds.yaml#<khóa>`.

## Ngoài phạm vi
- …

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Tạo mới | |
