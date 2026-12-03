---
name: tdd-cycle
description: Thực hiện một vòng TDD đỏ → xanh → refactor cho một Scenario ID đã approved, ở backend Spring Boot (JUnit 5, MockMvc, Testcontainers) hoặc frontend Next.js (Vitest + Testing Library). Dùng mỗi khi viết code sản phẩm, hoặc khi được gọi /tdd-cycle S-xx-n.
---

# TDD: test trước, code sau

## Điều kiện bắt đầu
- `specs/US-xx/spec.md` có `status: approved` và chứa Scenario ID được yêu cầu. Nếu không: dừng, gọi `/sdd-spec`.
- Đọc `plan.md` của US để dùng đúng hợp đồng API và tên bảng.

## Vòng lặp (từng scenario một, không gộp nhiều scenario vào một lần viết code)
1. **ĐỎ – viết test trước.**
   - Tên test chứa Scenario ID: `@DisplayName("S-01-3: tải PDF > 100 MB bị từ chối")` hoặc `it('S-06-2: …')`.
   - Test mô tả hành vi qua giao diện công khai (REST, service public, component), không qua chi tiết nội bộ.
   - Chạy test và **dán kết quả đỏ** vào phản hồi. Test phải đỏ vì thiếu hành vi, không vì lỗi cấu hình hay import sai.
2. **XANH – code tối thiểu** cho test đó xanh. Không thêm tính năng chưa có scenario.
3. Chạy **toàn bộ** test của module, không chỉ test mới. Dán tóm tắt.
4. **REFACTOR** khi đã xanh: đặt tên, tách hàm, bỏ trùng lặp. Chạy lại toàn bộ test.
5. Đánh dấu dòng tương ứng trong `specs/US-xx/tasks.md` là `[x]`.
6. Commit theo quy ước: `test(US-xx): S-xx-n …` cho bước đỏ, `feat(US-xx): S-xx-n …` cho bước xanh, `refactor(US-xx): …`.

## Luật cứng
- **Không sửa, xóa, `@Disabled`, `.skip` một test để cho qua.** Nếu test sai so với spec: sửa spec trước (qua `/sdd-spec`), được duyệt, rồi mới sửa test.
- Không gọi Gemini thật trong unit/contract test. Dùng mô hình giả:
  - Backend: lớp giả implement `ChatModel` / `EmbeddingModel` của LangChain4j trả kết quả cố định (`FakeChatModel`, `FakeEmbeddingModel` trong `src/test/.../support`), hoặc bản ghi JSON trong `src/test/resources/llm-fixtures/`.
  - Chất lượng thật của LLM đo bằng `/rag-eval`, không đo bằng unit test.
- Test DB dùng Testcontainers với image PostgreSQL có pgvector giống Docker Compose.
- Fixture tài liệu: file nhỏ trong `backend/src/test/resources/fixtures/` (mục lục trích từ sách Goodrich, 2 bộ slide FPT). Không commit giáo trình đầy đủ vào repo.
- Frontend: test component bằng Testing Library; gọi API qua lớp client giả lập được; e2e thuộc skill `/e2e-from-spec`.

## Lệnh
- Backend: `cd backend && ./mvnw -q test` (`-Dtest=<Lớp>` khi lặp nhanh, nhưng bước 3 luôn chạy toàn bộ).
- Frontend: `cd frontend && npm test -- --run`.
