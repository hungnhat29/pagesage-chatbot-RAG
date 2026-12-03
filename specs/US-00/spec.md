---
id: US-00
title: Nền tảng dự án theo SDD/TDD (enabler)
sprint: S1
status: approved     # draft → review → approved
version: 2
owner: TV3
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 1", 2026-12-01) — cần người duyệt thứ hai xác nhận lại ở buổi review S1
priority: Must
---

# US-00 — Nền tảng dự án theo SDD/TDD (enabler)

## Bối cảnh
Là thành viên nhóm, tôi muốn repo có sẵn Docker Compose, khung backend/frontend, cấu hình LangChain4j + Gemini, bộ skill dự án và quy trình SDD/TDD, để ba người làm song song đúng quy trình ngay từ giờ đầu.

**Cách demo khi xong:** Chạy `docker compose up` thấy web Next.js và /health của backend; mở Claude Code gõ /sdd-spec US-01 sinh được spec nháp.

**Phụ thuộc:** — · **Nguồn:** `docs/backlog/Backlog-3-sprint.xlsx` (sheet 2), `docs/sprints/sprint-1/IMPL_PLAN.md` mục 3, 5 (T-02, T-03, T-05, T-07, T-09).

## Requirement (từ AC)
- **R-00-1:** Người mới clone repo, làm theo README, chạy `docker compose up` và mở được web trong ≤ 30 phút.
- **R-00-2:** Compose PHẢI khởi động PostgreSQL có pgvector, backend Spring Boot, frontend Next.js; schema tạo bằng Flyway.
- **R-00-3:** Repo PHẢI có CLAUDE.md, DESIGN.md, thư mục specs/ với template, 7 skill dự án trong .claude/skills và hook kiểm spec/test; mỗi thành viên đã chạy thử /sdd-spec và /tdd-cycle một lần.
- **R-00-4:** CI PHẢI chạy test backend (JUnit + Testcontainers) và frontend (lint, unit, build) trên mỗi PR.
- **R-00-5:** README PHẢI ghi mô hình Gemini được chọn và hạn mức đọc trong AI Studio, kèm ngày kiểm.

## Scenario
### S-00-1 (R-00-1, R-00-2) — Compose lên đủ 3 dịch vụ
- **Given** máy có Docker, đã chép `.env.example` thành `.env`
- **When** chạy `docker compose up -d --build`
- **Then** `GET http://localhost:8080/health` trả 200 `{"status":"UP","db":"UP"}` và `GET http://localhost:3000/` trả 200 có tiêu đề "Thư viện môn học".

### S-00-2 (R-00-2) — Flyway tạo schema có pgvector
- **Given** PostgreSQL image `pgvector/pgvector:pg16` rỗng (Testcontainers)
- **When** backend khởi động
- **Then** có bảng `course, document, job, section, chunk`; cột `chunk.embedding` kiểu `vector(768)`; index HNSW trên `embedding` và GIN trên `tsv`; extension `vector` đã bật.

### S-00-3 (R-00-1) — /health báo trạng thái DB
- **Given** backend chạy với DB sống
- **When** gọi `GET /health`
- **Then** 200, body `{"status":"UP","db":"UP"}`.

### S-00-4 (R-00-3) — Bộ công cụ quy trình có mặt
- **Given** repo sau khi clone
- **When** liệt kê `.claude/skills/*/SKILL.md`, `specs/_templates/`, `.claude/hooks/check-spec-sync.sh`
- **Then** có đủ 7 skill (sdd-spec, tdd-cycle, e2e-from-spec, langchain4j-gemini, rag-eval, design-guard, sprint-acceptance), 3 template, hook Stop khai báo trong `.claude/settings.json`. Phần "mỗi thành viên đã chạy thử" kiểm tay.

### S-00-5 (R-00-4) — CI trên PR
- **Given** file `.github/workflows/ci.yml`
- **When** mở PR
- **Then** job `backend` chạy `mvn -B verify` (gồm Testcontainers) và job `frontend` chạy `npm ci`, `npm run lint`, `npm test -- --run`, `npm run build`.

### S-00-6 (R-00-5) — Mô hình Gemini cấu hình qua biến môi trường
- **Given** biến `GEMINI_CHAT_MODEL`, `GEMINI_EMBEDDING_MODEL`, `GEMINI_API_KEY`
- **When** backend khởi động với `app.ai.provider=gemini`
- **Then** tên mô hình lấy từ biến môi trường (không viết cứng trong code); README mục "Gemini" ghi mô hình, hạn mức và ngày kiểm.

### Trạng thái bắt buộc
- **S-00-E (rỗng):** DB mới tinh → Flyway tạo schema, `/health` vẫn 200; trang chủ hiện trạng thái thư viện trống (thuộc S-01-E).
- **S-00-L (đang tải):** Không áp dụng cho enabler (không có màn hình riêng); trạng thái đang xử lý thuộc US-01.
- **S-00-X (lỗi):** DB không kết nối được → `GET /health` trả 503 `{"status":"DOWN","db":"DOWN"}`. Thiếu `GEMINI_API_KEY` → backend vẫn khởi động, lời gọi AI trả lỗi `AI_NOT_CONFIGURED` (503) với thông điệp tiếng Việt.
- **S-00-B (biên):** Multipart tối đa 100 MB cấu hình sẵn ở backend (giá trị dùng cho R-01-1).

## Đo bằng eval (không phải unit test)
- Không có.

## Ngoài phạm vi
- So sánh mô hình kỹ (chỉ thử 10 câu — cần khóa thật, làm tay). Nhiều người dùng/đăng nhập. 3D.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-01 | Điền scenario đầy đủ, trạng thái E/L/X/B | Chủ dự án (ủy quyền) |
