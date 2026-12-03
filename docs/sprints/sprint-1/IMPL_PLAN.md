# Sprint S1 — Bộ khung chạy được từ đầu đến cuối

**Thời gian:** Thứ 3 08/12/2026 (D1) → Thứ 4 09/12/2026 (D2) · **Mục tiêu tăng trưởng (increment):** Tạo môn học → tải giáo trình PDF → xem mục lục có trang in → hỏi 1 câu tiếng Việt và nhận trả lời có [mục, trang].

> Ngày mặc định tính từ Thứ 3 08/12/2026. Nếu nhóm bắt đầu tuần khác, chỉ đổi ngày; nội dung giữ nguyên.

## 1. Phạm vi
| US | Tên | Ưu tiên | Cách demo khi xong |
|---|---|---|---|
| US-00 | Nền tảng dự án theo SDD/TDD (enabler) | Must | Chạy `docker compose up` thấy web Next.js và /health của backend; mở Claude Code gõ /sdd-spec US-01 sinh được spec nháp. |
| US-01 | Tạo môn học, tải giáo trình chính và xem mục lục | Must | Tạo môn 'CTDL&GT Java' → tải PDF 738 trang → thấy tiến độ xử lý → mục lục 3 cấp có trang in, nhãn NGUỒN CHÍNH. |
| US-11 | Hỏi bằng tiếng Việt, nhận trả lời có số trang | Must | Hỏi 'Stack khác queue thế nào?' → trả lời tiếng Việt có [6.1, tr.226]; bấm vào thấy đoạn sách gốc. |

**Không làm trong sprint này:** mọi US ngoài bảng trên; danh sách US đã bỏ ở `docs/backlog/Backlog-3-sprint.xlsx` (sheet "1. Define Scope").

## 2. Nhịp 2 ngày theo SDD + TDD
| Khung giờ | Việc | Cổng |
|---|---|---|
| D1 08:30–09:30 | Planning, đọc file này, kiểm điều kiện vào | — |
| D1 09:30–10:30 | `/sdd-spec` các US trên, duyệt chéo | **Cổng 1:** spec `approved` |
| D1 10:30–11:30 | Test đỏ (`/tdd-cycle`, `/e2e-from-spec`) | Test đỏ đúng lý do |
| D1 13:30–16:30 | Code xanh từng scenario; dữ liệu gold song song | PR nhỏ, CI xanh |
| D2 08:30–11:30 | Xanh nốt, refactor, tích hợp BE↔FE, e2e `live` ở máy dev | **Cổng 2:** toàn bộ test xanh trên `main` |
| D2 11:30 | **Điểm cắt** (mục 7) | Ghi quyết định vào file này |
| D2 13:30–14:30 | Eval, `/design-guard`, sửa lỗi chặn | Số liệu có ngày + commit |
| D2 14:30–15:30 | `/sprint-acceptance S1` | **Cổng 3:** bản deploy + ACCEPTANCE.md |
| D2 15:30–16:30 | Review với người nghiệm thu, retro 15 phút | Chỉnh giờ sprint sau |

## 3. Kiến trúc thay đổi trong sprint
### API
| Phương thức | Đường dẫn | Mô tả | US |
|---|---|---|---|
| GET | `/health` | Kiểm tra sống | US-00 |
| POST / GET | `/api/courses`, `/api/courses/{id}` | Tạo, xem môn học | US-01 |
| POST | `/api/courses/{id}/documents` (multipart, `role=MAIN`) | Tải giáo trình; 409 nếu đã có MAIN (kèm `replace=true` để thay) | US-01 |
| GET | `/api/jobs/{id}` | Trạng thái + % tiến độ + lỗi | US-01 |
| POST | `/api/jobs/{id}/retry` | Chạy lại job lỗi | US-01 |
| GET | `/api/documents/{id}/toc` | Mục lục 3 cấp + trang in | US-01 |
| POST | `/api/courses/{id}/qa` | Hỏi đáp tối giản: `{question}` → `{answer, citations[{chunkId, section, page, role}]}` | US-11 |

### Dữ liệu
`V1__init.sql`: course, document (role MAIN/SECONDARY, status), job (type, status, progress, error), section (document, number, title, level, pdf_page, printed_page), chunk (section, text, kind, embedding vector, tsv tsvector, page). Index HNSW trên embedding, GIN trên tsv.

## 4. Kế hoạch test (TDD)
| Scenario (dự kiến) | Loại | Gọi Gemini? |
|---|---|---|
| Tải PDF hợp lệ / sai định dạng / > 100 MB | contract | Không |
| Ràng buộc 1 MAIN mỗi môn, thay thế | contract | Không |
| 20 mục Goodrich khớp tiêu đề + trang in (fixture mục lục) | unit | Không |
| Sách không bookmark → chia theo trang + cảnh báo | unit | Không |
| Job lỗi → trạng thái lỗi + chạy lại | contract | Không |
| Lưu vector + tsvector (FakeEmbeddingModel) | contract (Testcontainers) | Không |
| /qa trả trích dẫn từ metadata (FakeChatModel) | contract | Không |
| Giao diện: rỗng, đang xử lý, lỗi, mục lục, hỏi 1 câu | e2e mock | Không |
| Luồng chính trên bản deploy | e2e live `@live` | Có (1–2 câu) |

## 5. Task (thứ tự thực hiện)
| ID | Ngày | Pha | US | Người | Task | Giờ | Phụ thuộc | Xong khi |
|---|---|---|---|---|---|---|---|---|
| T-01 | D1 sáng | Nghi thức | — | Cả nhóm | **Sprint planning S1** — Chốt mục tiêu, phân công, xác nhận vạch cắt; mỗi người đọc IMPL_PLAN sprint-1. | 1 | — | Mọi người biết việc của mình trong 2 ngày. |
| T-02 | D1 sáng | Setup | US-00 | TV3 | **Tạo repo từ bộ khung mockprj** — Monorepo backend/ frontend/ eval/ specs/ docs/; chép CLAUDE.md, DESIGN.md, .claude/skills, .mcp.json; nhánh main bảo vệ; mẫu PR có ô 'Spec ID / Scenario ID'. | 1 | — | Cả 3 người clone, mở Claude Code thấy 7 skill dự án. |
| T-03 | D1 sáng | Setup | US-00 | TV2 | **Docker Compose + script deploy** — postgres (pgvector), backend, frontend; `make up`, `make deploy` (build + up trên máy demo), `make seed`; .env.example. | 2 | T-02 | `docker compose up` lên đủ 3 dịch vụ trên 3 máy. |
| T-04 | D1 sáng | Spec (SDD) | US-01 | TV3 | **Spec giao diện US-01 + US-11** — Dùng /sdd-spec: thêm scenario UI (rỗng, đang tải, lỗi, thành công) vào specs/US-01 và specs/US-11; liệt kê data-testid. | 0.5 | T-01 | Spec được TV1 duyệt (status: approved). |
| T-05 | D1 sáng | Setup | US-00 | TV1 | **Khung Spring Boot + Flyway + CI** — Java 21, Spring Boot 3.4+; package theo tính năng; Flyway V1 (course, document, section, chunk, job); springdoc; GitHub Actions chạy JUnit + Testcontainers. | 2 | T-02 | CI xanh trên PR mẫu; /health OK. |
| T-06 | D1 sáng | Spec (SDD) | US-01 | TV1 | **Spec + plan US-01** — /sdd-spec US-01: requirement, scenario Given/When/Then, hợp đồng API (OpenAPI), mô hình dữ liệu, danh sách test; TV3 duyệt. | 1 | T-01 | specs/US-01/spec.md, plan.md, tasks.md status: approved. |
| T-07 | D1 sáng | Setup | US-00 | TV2 | **Gemini + LangChain4j dùng chung** — Khóa API qua biến môi trường; đọc hạn mức AI Studio; cấu hình chat + embedding model, timeout, retry, log token; thử 2 mô hình trên 10 câu tiếng Việt, chọn 1. | 1.5 | T-05 | README có mô hình + hạn mức + ngày; AiService mẫu trả record đúng kiểu. |
| T-08 | D1 sáng | Spec (SDD) | US-11 | TV2 | **Spec + plan US-11 (bản tối giản)** — /sdd-spec US-11: scenario hỏi đáp có trích dẫn; hợp đồng API /qa; cách giả lập mô hình trong test. | 0.5 | T-01 | specs/US-11 status: approved. |
| T-09 | D1 chiều | Setup | US-00 | TV3 | **Khung Next.js + token DESIGN.md** — App Router; tokens.css sinh từ DESIGN.md (`npx @google/design.md export`); paper.css; font tự host có subset tiếng Việt; layout + nav; Vitest + Playwright cài sẵn. | 1.5 | T-02 | Trang chủ hiện đúng màu/font; `npm test` và `npx playwright test` chạy được. |
| T-10 | D1 chiều | Test (Red) | US-01 | TV3 | **Viết test e2e đỏ cho US-01 và US-11** — /e2e-from-spec: mỗi scenario một test Playwright, API giả lập bằng route mock; chạy thấy đỏ. | 1.5 | T-04, T-09 | Có ≥ 8 test đỏ, mỗi test ghi Scenario ID. |
| T-11 | D1 chiều | Test (Red) | US-01 | TV1 | **Test đỏ: API tải tài liệu + parser PDF** — /tdd-cycle: contract test REST (MockMvc), test parser trên fixture mục lục Goodrich (20 mục kỳ vọng + trang in), test sách không bookmark, test ràng buộc 1 CHÍNH/môn. | 1.5 | T-06, T-05 | Test đỏ đúng lý do (chưa có code), không đỏ vì lỗi cấu hình. |
| T-12 | D1 chiều | Test (Red) | US-11 | TV2 | **Test đỏ: embedding + hỏi đáp** — Test lưu vector + tsvector (embedding model giả, vector cố định); test /qa trả trích dẫn đúng metadata với ChatModel giả trả lời cố định. | 1 | T-08, T-07 | Test đỏ đúng lý do. |
| T-13 | D2 sáng | Impl (Green) | US-01 | TV3 | **Trang Môn học, Tải giáo trình, Mục lục, Hỏi đáp tối giản** — Làm cho test e2e xanh theo DESIGN.md; nối API thật khi backend sẵn. | 3 | T-10 | Test e2e US-01/US-11 xanh với API giả lập. |
| T-14 | D2 sáng | Impl (Green) | US-01 | TV1 | **API môn học, tải PDF, job nền, PDFBox, chia đoạn** — Viết code tối thiểu cho test xanh: course CRUD, upload ≤100MB, job (@Async + bảng job + nút chạy lại), bookmark → mục, trang in, tiểu mục, chunk 200–400 token. | 3.5 | T-11 | Toàn bộ test US-01 xanh; không sửa test để cho qua. |
| T-15 | D2 sáng | Impl (Green) | US-11 | TV2 | **Embedding pgvector + hỏi đáp tối giản** — Embedding theo lô có giãn tốc độ; lưu pgvector (HNSW) + tsvector tách camelCase; endpoint /qa: top-5 vector → AiService tiếng Việt có [mục, trang]. | 2.5 | T-12, T-14 | Test xanh; hỏi thật 3 câu trên sách Goodrich có trích dẫn đúng trang. |
| T-16 | D2 chiều | Deploy & nghiệm thu | US-00 | TV3 | **Deploy S1 và chạy nghiệm thu** — /sprint-acceptance S1: deploy máy demo, seed sách Goodrich, chạy e2e trên bản deploy (API thật), ghi ACCEPTANCE.md có ảnh; tag v0.1. | 1 | T-13, T-14, T-15 | ACCEPTANCE.md S1: mọi AC Must của sprint có bằng chứng. |
| T-17 | D2 chiều | Refactor & review | US-01 | TV1 | **Refactor, đo thời gian xử lý sách** — Dọn code, review chéo với TV2; chạy sách 738 trang thật, ghi thời gian vào README. | 1 | T-14 | PR được duyệt; README có số đo. |
| T-18 | D2 chiều | Nghi thức | — | Cả nhóm | **Review + retro S1** — Demo bản deploy theo ACCEPTANCE.md; ghi tốc độ thực tế để chỉnh giờ S2. | 1 | T-16 | Biên bản retro; giờ S2 được hiệu chỉnh. |


### Tải theo người (giờ)
| Người | Must | Should | Năng lực kế hoạch |
|---|---|---|---|
| TV1 | 11 | 0 | 10.2 |
| TV2 | 9.5 | 0 | 10.2 |
| TV3 | 10.5 | 0 | 10.2 |

Năng lực kế hoạch = 2 ngày × 6 giờ × hệ số tập trung 0,85. "Cả nhóm" tính cho cả 3 người.

## 6. Bản deploy để nghiệm thu
Chạy `/sprint-acceptance S1` trên máy demo. Kịch bản nghiệm thu (người kiểm khác người làm):

1. Mở web trên máy demo, tạo môn 'CTDL&GT Java'.
2. Tải giáo trình Goodrich, thấy tiến độ; tải lại trang giữa chừng vẫn đúng tiến độ.
3. Mục lục 3 cấp hiện trang in; mở mục 6.1 thấy trang 226.
4. Tải file .docx → thông báo sai định dạng; tải giáo trình thứ hai → hỏi thay thế.
5. Hỏi 'Stack là gì?' → câu trả lời tiếng Việt có [6.1, tr.226]; bấm mở đoạn gốc.
6. E2E live của S1 xanh; thời gian xử lý sách được ghi trong README.

Biên bản: `docs/sprints/sprint-1/ACCEPTANCE.md` (từ `docs/sprints/ACCEPTANCE_TEMPLATE.md`), ảnh bằng chứng trong `docs/sprints/sprint-1/evidence/`. Tag: `v0.1`.

## 7. Vạch cắt
Nếu 11h30 D2 chưa xanh: (1) cắt cảnh báo 'sách không bookmark' sang S2; (2) chip trích dẫn chưa bấm được (chỉ hiện text) — làm ở S2. Không cắt: tải giáo trình, mục lục, hỏi 1 câu có trích dẫn, deploy.

## 8. Rủi ro
- Xử lý 738 trang + embedding chạm hạn mức free tier → dùng khóa trả phí cho lượt seed; embedding theo lô.
- Mục lục PDF lệch trang in → đã có offset 18 từ mô phỏng; test fixture khóa giá trị.
- Ba người cùng dựng khung song song → TV3 tạo repo trước 9h D1, các task setup khác bắt đầu sau.

## 9. Ghi chép trong sprint
- Quyết định điểm cắt 11h30 D2: **không cắt** — cảnh báo "sách không bookmark" và chip trích dẫn bấm được đều xong (2026-12-01, Claude Code chạy cả sprint theo lệnh chủ dự án, bỏ chia giờ/thành viên).
- Tốc độ thực tế (giờ thật / giờ ước lượng): toàn bộ code + test S1 xong trong một phiên Claude Code (~vài giờ đồng hồ) so với 31 giờ-người kế hoạch; chưa tính phần người duyệt/nghiệm thu.
- Việc chuyển sang sprint sau: seed sách Goodrich + e2e `@live` + đo R-01-6/R-11-4 (cần khóa Gemini); hạn mức AI Studio vào README; thay fixture 20 mục tổng hợp bằng mục sách thật; tạo git repo + CI + tag v0.1. Chi tiết: `docs/sprints/sprint-1/ACCEPTANCE.md`.
