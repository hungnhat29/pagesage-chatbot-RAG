# Kết quả thực hiện Sprint 2 (Phần việc của Gemini)

**Ngày thực hiện:** 2026-12-03  
**Tham chiếu kế hoạch:** `docs/sprints/sprint-2/IMPL_PLAN.md` (Mục 5)  
**Quy trình & luật kiểm tra:** `CLAUDE.md`, `.dev-memory/STATE.md`, `.dev-memory/PROJECT_MAP.md`, `docs/process/AGENT_HANDOFF.md`

---

## 1. Tổng hợp 6 task có cột `Thực hiện` chứa `Gemini`

| ID | Pha | US | Thực hiện (theo IMPL_PLAN) | Trạng thái | Tệp kết quả / Lý do chặn |
|---|---|---|---|---|---|
| **T-20** | 3 | US-19 | Gemini → Claude review | **HOÀN THÀNH (chờ Claude review)** | `eval/gold/qa.csv` (25 dòng: 20 có trong sách + 5 không trả lời được) |
| **T-29** | 3 | US-17 | Gemini → Claude review | **HOÀN THÀNH PHẦN NHÁP GEMINI (chờ T-21b + Claude gán độc lập & tính κ)** | `eval/gold/align_draft_25_gemini.csv` (25 slide Queue/Tree; 15 slide đánh dấu `in_kappa_subset=true`) |
| **T-28** | 2 | US-02, 06, 11 | Gemini → Claude review | **BỊ CHẶN (BLOCKED)** | Phụ thuộc `T-21`, `T-21b`, `T-23` (`specs/US-02`, `US-06`, `US-12` đều đang `status: draft`, chưa có Scenario ID, hợp đồng API, `data-testid` và chưa có `handoff/T-28.md`) |
| **T-32** | 3 | US-02 | Gemini → Claude review | **BỊ CHẶN (BLOCKED)** | Phụ thuộc `T-28` (E2E đỏ) và spec/plan US-02 đã duyệt (`T-21`); `CLAUDE.md` cấm code sản phẩm khi spec chưa `approved` |
| **T-33** | 3 | US-06, 11 | Gemini → Claude review | **BỊ CHẶN (BLOCKED)** | Phụ thuộc `T-28` (E2E đỏ) và spec/plan US-06 đã duyệt (`T-21b`); `CLAUDE.md` cấm code sản phẩm khi spec chưa `approved` |
| **T-36** | 3 | US-19 | Claude (Gemini rà chéo) | **BỊ CHẶN (BLOCKED)** | Chờ Claude viết 25 câu hỏi mới (nâng `eval/gold/qa.csv` lên 50 câu) để Gemini rà chéo |

---

## 2. Chi tiết các task đã hoàn thành

### T-20 — 25 câu hỏi gold đầu tiên (`eval/gold/qa.csv`)
- **Nguồn đối chiếu trực tiếp:** Giáo trình `docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf` (trích xuất mục lục 329 mục bằng `vn.ontap.ingest.PdfOutlineParser` và kiểm tra trực tiếp 20 trang nội dung bằng Apache PDFBox 3.0.8).
- **Cấu trúc tệp:** `id,question,answerable,gold_section,gold_printed_page,short_answer` (UTF-8, chuẩn CSV có trích dẫn chuỗi chứa dấu phẩy).
- **Phân bố:**
  - **20 câu trả lời được (`answerable=true`):** trải đều các chương trọng tâm (3.2, 3.4, 4.3.1, 5.1.3, 5.6, 6.1.1, 6.1.2, 6.2.1, 6.2.2, 6.3.1, 7.2.3, 8.1.1, 8.2.2, 8.4.3, 9.3.1, 10.2.2, 11.1.1, 11.3, 14.3.1, 14.6.2), mỗi câu đều gắn đúng số mục và số trang in từ sách.
  - **5 câu không trả lời được (`answerable=false`):** các chủ đề ngoài giáo trình (Kubernetes HPA, HTTP/3 QUIC 0-RTT, PostgreSQL MVCC, Transformer Self-Attention, thuật toán đồng thuận Raft).
- **Kiểm tra máy:** Đã chạy kiểm tra bằng Python `csv.reader` / `csv.DictReader` — 25/25 dòng hợp lệ (6 cột/dòng), 20 `true` + 5 `false`.

### T-29 — Nháp 25 slide Queue/Tree mới (`eval/gold/align_draft_25_gemini.csv`)
- **Nguồn đối chiếu trực tiếp:**
  - Slide thật trích từ `docs/demo/1_CSD201.zip`: `2B-Queues.ppt` (8 slide), `4A-Trees1.ppt` (9 slide), `4B-Trees2.ppt` (8 slide) — chỉ chọn slide nội dung, loại bỏ slide tiêu đề/mục tiêu/tóm tắt/đọc thêm ở nhà.
  - Mục lục & trang in đối chiếu từ `docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf` (`3.3.1`, `6.2`–`6.3.1`, `8.1.1`–`8.4.3`, `9.3.1`–`9.3.2`, `11.1`–`11.3.1`, và 1 slide `NOT_IN_BOOK` cho Polish Notation để Claude đối chiếu/phân xử).
- **Tập con tính κ (`in_kappa_subset=true`):** Đã đánh dấu đúng **15 slide** (6 slide từ `2B-Queues.ppt`, 6 slide từ `4A-Trees1.ppt`, 3 slide từ `4B-Trees2.ppt`) để Claude gán nhãn độc lập trước khi gộp vào `eval/gold/align.csv` (60 slide) và tính hệ số κ.
- **Kiểm tra máy:** Đã chạy kiểm tra bằng Python `csv.reader` / `csv.DictReader` — 25/25 dòng hợp lệ (9 cột/dòng), `in_kappa_subset=true` đúng 15 dòng.

---

## 3. Ghi chú về các điều kiện tiên quyết đang thiếu (để mở khóa T-28, T-32, T-33, T-36)

1. **T-19 (Mở sprint S2):** Thư mục hiện chưa khởi tạo Git repo (`fatal: not a git repository`), chưa có nhánh `main`/worktree `../mockprj-agent` và chưa có thư mục `docs/sprints/sprint-2/handoff/`.
2. **T-21, T-21b, T-23 (Spec + Plan):** Các tệp `specs/US-02/{spec,plan}.md`, `specs/US-06/{spec,plan}.md`, `specs/US-12/{spec,plan}.md`, `specs/US-17/{spec,plan}.md` vẫn đang ở trạng thái `status: draft` với các placeholder mẫu (`<tên ngắn>`, `/api/...`). Theo luật cứng trong `CLAUDE.md`, không được tự ý viết code sản phẩm hay bịa hợp đồng API/`data-testid` khi spec chưa `approved`.
3. **Bước tiếp theo đề xuất:**
   - Claude/Người dùng hoàn thành `T-19` (`git init`, commit baseline S1, tạo `handoff/`), `T-21`, `T-21b`, `T-23` (`/sdd-spec` chốt API + `data-testid` + Scenario IDs), và tạo brief `docs/sprints/sprint-2/handoff/T-28.md`, `T-32.md`, `T-33.md`.
   - Claude review `eval/gold/qa.csv` (T-20), viết thêm 25 câu mới để Gemini rà chéo (T-36), và gán độc lập 15 slide `in_kappa_subset=true` trong `eval/gold/align_draft_25_gemini.csv` để tính κ (T-29).
