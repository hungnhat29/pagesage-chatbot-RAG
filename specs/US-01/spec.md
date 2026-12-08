---
id: US-01
title: Tạo môn học, tải giáo trình chính và xem mục lục
sprint: S1
status: approved     # draft → review → approved
version: 6
owner: TV1 (backend), TV3 (giao diện)
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 1", 2026-12-01) — cần người duyệt thứ hai xác nhận lại ở buổi review S1
priority: Must
---

# US-01 — Tạo môn học, tải giáo trình chính và xem mục lục

## Bối cảnh
Là sinh viên, tôi muốn tạo môn học, tự tải giáo trình PDF làm nguồn CHÍNH và xem mục lục có số trang in, để hệ thống làm việc trên đúng cuốn sách tôi học.

**Cách demo khi xong:** Tạo môn 'CTDL&GT Java' → tải PDF 738 trang → thấy tiến độ xử lý → mục lục 3 cấp có trang in, nhãn NGUỒN CHÍNH.

**Phụ thuộc:** US-00 · **Nguồn:** backlog v3 sheet 2; `docs/sprints/sprint-1/IMPL_PLAN.md` mục 3, 4, 6, 7, 8 · **Thay đổi so với backlog v2:** Bỏ nhập tay độ lệch trang; bỏ tiếp tục job sau khi backend khởi động lại (thay bằng nút Chạy lại). Bỏ ngưỡng ≤ 20 phút, chỉ đo.

## Requirement (từ AC)
- **R-01-1:** Hệ thống PHẢI nhận PDF ≤ 100 MB; tệp không phải PDF hoặc > 100 MB bị từ chối với thông báo tiếng Việt nêu lý do và cách sửa.
- **R-01-2:** Hệ thống PHẢI xử lý tài liệu bằng job nền có trạng thái + % tiến độ lưu trong DB (tải lại trang vẫn thấy đúng tiến độ); job lỗi hiện lý do và có nút "Chạy lại".
- **R-01-3:** Mỗi môn PHẢI có tối đa một giáo trình CHÍNH; tải cái thứ hai thì hỏi có thay thế không, chỉ thay khi người dùng đồng ý.
- **R-01-4:** Với mục lục kiểu Goodrich: trên 20 mục kỳ vọng, ít nhất 19/20 khớp tiêu đề và trang in (test tự động dùng danh sách mục kỳ vọng).
- **R-01-5:** Sách không có bookmark vẫn dùng được (chia theo trang, mỗi phần 10 trang) và hiện cảnh báo.
- **R-01-6:** Thời gian xử lý sách 738 trang trên máy demo được đo và ghi vào README.
- **R-01-7 (từ "Cách demo"):** Mục lục hiển thị tối đa 3 cấp, mỗi mục có số trang in; tài liệu có nhãn `CHÍNH`.

## Scenario
### S-01-1 (R-01-1) — Tải PDF hợp lệ
- **Given** môn "CTDL&GT Java" vừa tạo (`POST /api/courses {"name":"CTDL&GT Java"}` → 201)
- **When** `POST /api/courses/{id}/documents` multipart `file=sample-goodrich-like.pdf` (bắt đầu bằng `%PDF-`), `role=MAIN`
- **Then** 202 `{documentId, jobId}`; `GET /api/courses/{id}` có `mainDocument.id = documentId`, `mainDocument.jobId = jobId`, `mainDocument.role = "MAIN"`, `mainDocument.filename = "sample-goodrich-like.pdf"`, `mainDocument.status = "PROCESSING"` (hoặc `"READY"` nếu job nền đã xong trước khi gọi — tệp nhỏ).

### S-01-2 (R-01-1) — Sai định dạng
- **Given** tệp `notes.docx` (nội dung không bắt đầu bằng `%PDF-`)
- **When** tải lên làm MAIN
- **Then** 400 `{"code":"INVALID_FORMAT","message":"Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf."}`; giao diện hiện đúng thông điệp ở `upload-error`.

### S-01-3 (R-01-1) — Quá 100 MB
- **Given** tệp PDF kích thước 104 857 601 byte (100 MB + 1)
- **When** tải lên
- **Then** 413 `{"code":"FILE_TOO_LARGE","message":"Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại."}`. Tệp đúng 104 857 600 byte được nhận.

### S-01-4 (R-01-2) — Tiến độ lưu trong DB
- **Given** job đang chạy của tài liệu vừa tải
- **When** gọi `GET /api/jobs/{jobId}` nhiều lần cho tới khi xong
- **Then** mỗi lần trả `{id, documentId, status ∈ PENDING|RUNNING|DONE|FAILED, progress 0..100, stage, error}`, `progress` không giảm; kết thúc `status=DONE, progress=100`, tài liệu `READY`. Giao diện: tải lại trang khi job ở 40% vẫn hiện thanh tiến độ 40% (`job-progress` `aria-valuenow=40`).

### S-01-5 (R-01-2) — Job lỗi và chạy lại
- **Given** tệp bắt đầu bằng `%PDF-` nhưng hỏng (`broken.pdf`)
- **When** job xử lý
- **Then** job `FAILED`, `error = "Không đọc được tệp PDF (tệp hỏng hoặc có mật khẩu). Hãy kiểm tra tệp rồi bấm Chạy lại."`, tài liệu `FAILED`. `POST /api/jobs/{id}/retry` với job FAILED → 202 và job về `PENDING/RUNNING`; với job không FAILED → 409 `JOB_NOT_FAILED`. Giao diện hiện lý do ở `job-error` và nút "Chạy lại".

### S-01-6 (R-01-3) — Một CHÍNH mỗi môn, hỏi thay thế
- **Given** môn đã có giáo trình MAIN
- **When** tải tệp MAIN thứ hai không kèm `replace=true`
- **Then** 409 `{"code":"MAIN_EXISTS","message":"Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?"}`, tài liệu cũ giữ nguyên. Kèm `replace=true` → 202, tài liệu cũ cùng mục lục/đoạn bị xóa, chỉ còn tài liệu mới. Giao diện mở hộp thoại `replace-dialog` với nút "Thay thế" và "Giữ giáo trình cũ".

### S-01-7 (R-01-4) — 20 mục kiểu Goodrich khớp tiêu đề + trang in
- **Given** fixture `sample-goodrich-like.pdf` (sinh bởi `FixturePdfFactory`): bookmark 3 cấp chương 6–7, trang in = trang PDF − 18 (khai báo bằng page labels), ví dụ "6.1 Stacks" ở trang in 226
- **When** parser đọc mục lục
- **Then** với danh sách 20 mục kỳ vọng (số mục, tiêu đề, trang in), ≥ 19/20 khớp chính xác; `GET /api/documents/{id}/toc` trả mục 6.1 với `printedPage=226`, `pdfPage=244`, `level=2`.

### S-01-8 (R-01-4) — Suy trang in khi PDF không có page labels
- **Given** PDF có bookmark nhưng không có page labels, chân trang mỗi trang in số trang in (= trang PDF − 18)
- **When** parser đọc
- **Then** độ lệch 18 được suy ra từ số ở dòng đầu/cuối trang (giá trị xuất hiện nhiều nhất); 6.1 có `printedPage=226`. Không suy được → `printedPage = pdfPage`.

### S-01-9 (R-01-5) — Sách không bookmark
- **Given** PDF 25 trang không có bookmark
- **When** xử lý xong
- **Then** mục lục có 3 mục cấp 1 "Trang 1–10", "Trang 11–20", "Trang 21–25"; tài liệu có `warning = "Giáo trình không có mục lục (bookmark). Hệ thống chia theo trang, mỗi phần 10 trang."`; giao diện hiện cảnh báo ở `toc-warning`; vẫn có chunk để hỏi đáp.

### S-01-10 (R-01-2, R-11-1) — Chia đoạn và lưu chỉ mục
- **Given** tài liệu đã đọc mục lục
- **When** job chạy xong
- **Then** mỗi chunk thuộc đúng 1 section, có `page` (trang in nơi đoạn bắt đầu), ≤ 750 từ; đoạn < 200 từ chỉ khi là phần cuối của section; `embedding` có 768 chiều; `tsv` chứa cả từ tách camelCase (ví dụ `ArrayStack` → có `array`, `stack`). Chunker không cắt qua ranh giới section; khi PDF có code block được nhận diện, ranh giới chunk phải nằm ngoài block.

### S-01-11 (R-01-7) — Mục lục 3 cấp + nhãn CHÍNH trên giao diện
- **Given** API mục lục trả cây chương 6 → 6.1 → 6.1.1
- **When** mở trang môn học
- **Then** `toc-tree` hiện 3 cấp, mỗi `toc-item` có số trang dạng "tr. 226"; `document-card` có `badge-main` chữ "CHÍNH"; bấm mục 6.1 → `section-detail` hiện "6.1 Stacks" và "tr. 226".

### S-01-13 (R-01-4, R-01-7) — Bookmark thiếu cấp 3 → bổ sung từ trang "Contents" in
- **Given** PDF có bookmark chỉ 2 cấp (như sách Goodrich thật: 22 chương + 103 mục, 0 tiểu mục) và các trang mục lục in dạng `6.1.1 The Stack Abstract Data Type . . . . . 227`
- **When** parser đọc
- **Then** mỗi dòng mục lục in có số 3 cấp (`x.y.z`) mà mục cha `x.y` có trong bookmark được thêm làm mục cấp 3 dưới đúng cha, theo thứ tự trong mục lục in; `printedPage` lấy từ mục lục in, `pdfPage` = trang PDF đầu tiên (không trước trang của mục cha) có trang in đó. Bookmark đã có cấp 3 thì không bổ sung.
- **Kiểm trên sách thật** (test cục bộ, tự bỏ qua khi không có tệp sách): ≥ 19/20 mục cấp 1–2 lấy mẫu từ mục lục in khớp số mục + trang in; ≥ 95% mục cấp 3 bổ sung có tiêu đề xuất hiện trên trang PDF tính ra.

### S-01-14 (R-01-2, R-01-6) — Tôn trọng hạn mức embedding free tier, 429 thì chờ rồi thử lại
> **v6 (2026-12-07, duyệt cùng US-24):** Giới hạn TPM/RPM bên dưới vẫn giữ. Phần "chờ cố định `EMBEDDING_RATE_LIMIT_WAIT_MS`, tối đa `EMBEDDING_RATE_LIMIT_RETRIES` lần rồi `FAILED`" được **thay** bằng backoff mũ có jitter, đọc RetryInfo, và `PAUSED`/`PARTIAL` khi hết hạn mức (xem `specs/US-24/spec.md` S-24-8, 9, 14, 15).
- **Given** hạn mức embedding của project là 100 đoạn/phút và 30.000 token/phút (đọc từ lỗi 429 thật ngày 2026-12-03); cấu hình `EMBEDDING_TPM=27000`, `EMBEDDING_RPM=90`
- **When** job tạo chỉ mục cho sách 738 trang (~864 đoạn)
- **Then** trong mọi cửa sổ 60 giây, tổng token ước lượng (từ × 1,4) không vượt TPM và số đoạn không vượt RPM; nếu vẫn gặp 429, job chờ (`EMBEDDING_RATE_LIMIT_WAIT_MS`, mặc định 60 000) rồi thử lại lô đó, `stage = "Chờ hạn mức Gemini…"`, tối đa `EMBEDDING_RATE_LIMIT_RETRIES` (mặc định 5) lần liên tiếp; quá số lần thì `FAILED` với thông điệp hết hạn mức như cũ. Tiến độ không lùi.

### S-01-12 (R-01-6) — Đo thời gian xử lý
- **Given** sách 738 trang thật trên máy demo
- **When** `make seed`
- **Then** thời gian (giây) từ lúc tải tới `DONE` ghi vào README mục "Số đo". Kiểm tay (CẦN NGƯỜI KIỂM — sách thật không có trong repo).

### Trạng thái bắt buộc
- **S-01-E (rỗng):** Chưa có môn → `library-empty` hiện "Bàn học còn trống. Tải giáo trình đầu tiên để bắt đầu."; môn chưa có giáo trình → `upload-tray` hiện "Môn này chưa có giáo trình. Kéo thả hoặc chọn tệp PDF (tối đa 100 MB)." Tên môn rỗng → 400 `COURSE_NAME_REQUIRED` "Tên môn học không được để trống."; nút "Tạo môn học" bị vô hiệu khi ô trống.
- **S-01-L (đang tải):** Trong lúc tải tệp, nút hiện "Đang xử lý…"; khi job chạy, `job-progress` (role `progressbar`) hiện % và `job-status` hiện "Đang xử lý giáo trình… 40%". Không dùng spinner tròn.
- **S-01-X (lỗi):** Job FAILED → `job-error` + nút "Chạy lại" (S-01-5). API trả 5xx khi tải danh sách môn → `page-error` "Không tải được dữ liệu. Bạn thử tải lại trang."; môn không tồn tại → 404 `COURSE_NOT_FOUND` "Không tìm thấy môn học.".
- **S-01-B (biên):** Đúng 100 MB được nhận, 100 MB + 1 byte bị từ chối (S-01-3); tên môn > 200 ký tự → 400 `COURSE_NAME_TOO_LONG` "Tên môn học tối đa 200 ký tự."; bookmark sâu hơn 3 cấp được gộp vào mục cấp 3 chứa nó.

## Đo bằng eval (không phải unit test)
- Không có trong S1 (độ chính xác đối chiếu thuộc US-17).

## Ngoài phạm vi
- Nhập tay độ lệch trang. (Từ v6: job `INGEST` đang dở lúc khởi động được chạy tiếp theo US-24 S-24-4; các loại job khác vẫn bị đánh FAILED để bấm Chạy lại.)
- US-03 (đổi vai trò, xóa tài liệu), US-05 (Docling), tải slide PHỤ (US-02, S2), đăng nhập/nhiều người dùng.

## Ghi chú nguồn fixture
- Danh sách 20 mục kỳ vọng là **tổng hợp** theo cấu trúc chương 6–7 sách Goodrich; chỉ giá trị "6.1 → tr. 226" và offset 18 lấy từ IMPL_PLAN. Cần thay bằng 20 mục trích từ sách thật (xem `.dev-memory/QUESTIONS.md` Q-1).

## Lịch sử thay đổi
- 2026-12-06 (US-22): Thư viện môn học chuyển từ `/` sang `/courses` (trang `/` là landing). Hành vi, thông điệp, data-testid không đổi.
- 2026-12-03: Đổi giao diện sang DESIGN.md v2 (thẻ trắng, pill bar, màu nhấn đất nung). Không đổi hành vi, thông điệp hay data-testid; mọi scenario giữ nguyên.
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-01 | Điền scenario đầy đủ, hợp đồng lỗi, E/L/X/B, data-testid | Chủ dự án (ủy quyền) |
| 5 | 2026-12-03 | Thêm S-01-14: giới hạn token/phút + chờ-thử-lại khi 429 (seed sách thật dừng ở 44% vì free tier 30k token/phút) | Chủ dự án (ủy quyền) |
| 4 | 2026-12-01 | Thêm S-01-13: sách thật chỉ có bookmark 2 cấp → bổ sung cấp 3 từ mục lục in (phát hiện khi chạy nghiệm thu trên sách Goodrich ở docs/demo) | Chủ dự án (ủy quyền) |
| 6 | 2026-12-07 | S-01-14 phần chờ-thử-lại được thay bởi US-24 (backoff + PAUSED/PARTIAL); job INGEST chạy tiếp sau khởi động lại; `DocumentSummary.status` thêm `PARTIAL` | người dùng (2026-12-07, cùng US-24) |
| 3 | 2026-12-01 | S-01-1: chấp nhận `READY` khi job nền xong trước lúc gọi (tránh test phụ thuộc thời gian); nêu rõ id/jobId/role | Chủ dự án (ủy quyền) |
