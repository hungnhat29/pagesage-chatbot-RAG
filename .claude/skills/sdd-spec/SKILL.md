---
name: sdd-spec
description: Viết hoặc cập nhật spec cho một user story (US-xx) theo Spec-Driven Development trước khi code. Dùng khi bắt đầu một US, khi AC thay đổi, hoặc khi được gọi /sdd-spec US-xx. Sinh specs/US-xx/spec.md, plan.md, tasks.md từ backlog và chờ người duyệt.
---

# SDD: viết spec trước khi code

Mục tiêu: mọi dòng code của dự án đều truy được về một **Scenario ID** trong `specs/`. Không có spec `status: approved` thì không viết code sản phẩm.

## Đầu vào
- Mã US (ví dụ `US-06`). Nguồn sự thật về US và AC: `docs/backlog/Backlog-3-sprint.xlsx` (sheet "2. User Stories") và bản text `specs/US-xx/spec.md` nếu đã có bản nháp.
- `DESIGN.md` (cho scenario giao diện), `CLAUDE.md` (kiến trúc, quy ước).
- Template: `specs/_templates/spec.md`, `plan.md`, `tasks.md`.

## Quy trình
1. **Đọc** US, toàn bộ AC, phụ thuộc, ghi chú thay đổi. Đọc spec của các US phụ thuộc để không mâu thuẫn hợp đồng API.
2. **Viết `spec.md`:**
   - Mỗi AC → một hoặc nhiều requirement dạng `R-<US>-<n>: Hệ thống PHẢI …` (một câu, kiểm được).
   - Mỗi requirement → ít nhất một scenario `S-<US>-<n>` dạng **Given / When / Then**, có dữ liệu cụ thể (tên file, số trang, số slide), không viết chung chung.
   - **Bắt buộc** có scenario cho 4 trạng thái: rỗng, đang tải, lỗi, biên (giới hạn kích thước, hết hạn mức Gemini, dữ liệu thiếu). Nếu một trạng thái không áp dụng, ghi rõ lý do.
   - Với tính năng dùng LLM: tách **hành vi tất định** (định dạng, trích dẫn phải nằm trong đoạn đã tìm, từ chối khi ngữ cảnh rỗng) thành scenario test được bằng mô hình giả; còn **chất lượng** (đúng/sai nội dung) đưa sang phần "Đo bằng eval" và trỏ tới lệnh `/rag-eval`.
   - Phần "Ngoài phạm vi" liệt kê điều US này KHÔNG làm (lấy từ danh sách US đã bỏ trong backlog).
3. **Viết `plan.md`:** hợp đồng API (đường dẫn, request, response, mã lỗi, dạng OpenAPI YAML ngắn), thay đổi DB (migration Flyway tên `V<n>__<mô tả>.sql`), component frontend + `data-testid`, AiService/record nếu có, rủi ro.
4. **Viết `tasks.md`:** danh sách việc theo thứ tự TDD. Mỗi dòng: `[ ] <Scenario ID> – test <loại> (unit|contract|e2e) → impl → refactor`. Việc lớn hơn 2 giờ thì tách.
5. **Tự soát** bằng checklist bên dưới, rồi đặt `status: review` ở front matter và **dừng lại** để người duyệt. Không tự đổi sang `approved`.

## Checklist trước khi gửi duyệt
- [ ] Mọi AC của US có ít nhất 1 requirement; mọi requirement có ít nhất 1 scenario.
- [ ] Có scenario rỗng / đang tải / lỗi / biên.
- [ ] Không có từ mơ hồ: "nhanh", "đẹp", "hợp lý", "khoảng" (thay bằng số).
- [ ] Hợp đồng API khớp với spec các US đã approved.
- [ ] Giao diện tham chiếu token trong DESIGN.md, không đặt màu/font mới.
- [ ] Phần đo bằng eval có ngưỡng trỏ tới `eval/thresholds.yaml`, không tự đặt ngưỡng mới.

## Khi spec thay đổi giữa sprint
Sửa spec trước, tăng `version` ở front matter, ghi dòng vào mục "Lịch sử thay đổi", rồi mới sửa test và code. Hook `check-spec-sync` sẽ chặn kết thúc lượt nếu code thay đổi mà spec/test không đổi.
