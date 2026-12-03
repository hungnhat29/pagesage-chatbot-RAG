# Plan — US-01

## Hợp đồng API
```yaml
components:
  schemas:
    Error: { code: string, message: string }      # message tiếng Việt
    Course: { id: integer, name: string, createdAt: string, mainDocument: DocumentSummary|null }
    DocumentSummary: { id: integer, filename: string, role: MAIN, status: PROCESSING|READY|FAILED,
                       pageCount: integer|null, warning: string|null, jobId: integer }
    Job: { id: integer, documentId: integer, status: PENDING|RUNNING|DONE|FAILED,
           progress: integer(0..100), stage: string, error: string|null }
    TocSection: { id: integer, number: string|null, title: string, level: 1..3,
                  pdfPage: integer, printedPage: integer, children: [TocSection] }
paths:
  /api/courses:
    get:  { responses: { "200": [Course] } }
    post: { requestBody: { name: string }, responses: { "201": Course, "400": Error(COURSE_NAME_REQUIRED|COURSE_NAME_TOO_LONG) } }
  /api/courses/{id}:
    get:  { responses: { "200": Course, "404": Error(COURSE_NOT_FOUND) } }
  /api/courses/{id}/documents:
    post:
      requestBody: multipart { file: binary, role: MAIN, replace: boolean=false }
      responses:
        "202": { documentId: integer, jobId: integer }
        "400": Error(INVALID_FORMAT|INVALID_ROLE|FILE_REQUIRED)
        "404": Error(COURSE_NOT_FOUND)
        "409": Error(MAIN_EXISTS)
        "413": Error(FILE_TOO_LARGE)
  /api/jobs/{id}:
    get:  { responses: { "200": Job, "404": Error(JOB_NOT_FOUND) } }
  /api/jobs/{id}/retry:
    post: { responses: { "202": Job, "409": Error(JOB_NOT_FAILED), "404": Error(JOB_NOT_FOUND) } }
  /api/documents/{id}/toc:
    get:  { responses: { "200": { documentId, role, warning, sections: [TocSection] }, "404": Error(DOCUMENT_NOT_FOUND) } }
```

## Dữ liệu
- `V1__init.sql` (chung với US-00): `document` có unique index một phần `(course_id) WHERE role='MAIN'`; xóa tài liệu cascade `section`, `chunk`, `job`.

## Backend
- `course/CourseController`, `CourseService`, `CourseRepository` (JdbcTemplate).
- `document/DocumentController` (upload, toc), `DocumentService` (kiểm định dạng bằng magic bytes `%PDF-`, giới hạn `app.upload.max-bytes=104857600`, ràng buộc MAIN, lưu tệp vào `app.storage.dir`).
- `job/JobService` (bảng job, `@Async` executor `ingestExecutor`, cập nhật progress), `JobController` (get, retry), `JobStartupRecovery` (RUNNING/PENDING lúc khởi động → FAILED "Máy chủ khởi động lại khi đang xử lý. Hãy bấm Chạy lại.").
- `ingest/PdfOutlineParser` (PDFBox 3: outline → `ParsedSection` 3 cấp; số mục bằng regex `^(\d+(?:\.\d+)*)\s+`), `PrintedPageResolver` (page labels → suy offset từ số ở dòng đầu/cuối trang → fallback trang PDF), `PageSplitter` (không bookmark: mỗi 10 trang), `Chunker` (≤ 400 từ, cắt theo vị trí tiêu đề trên trang bắt đầu), `CamelCaseSplitter`, `IngestPipeline` (đọc → chia → embedding theo lô `app.embedding.batch-size=32`, nghỉ `app.embedding.batch-delay-ms` giữa lô → lưu `vector` + `to_tsvector('english', text + camel)`).
- Tiến độ: đọc PDF 0–30%, chia đoạn 30–40%, embedding 40–100%.

## Frontend
- `app/page.tsx` — Thư viện môn học: `course-create-form` (ô "Tên môn học", nút "Tạo môn học"), lưới `course-card` (thẻ trắng `card` + minh họa bìa, nhãn trạng thái viên thuốc — DESIGN.md v2), `library-empty`, `page-error`.
- `app/courses/[id]/page.tsx` — `upload-tray` (input "Chọn tệp PDF"), `upload-error`, `replace-dialog`, `document-card` + `badge-main` + `job-progress` + `job-status` + `job-error` + nút "Chạy lại", `toc-tree`/`toc-item`/`toc-page`, `toc-warning`, `section-detail`.
- Token (DESIGN.md v2, 03/12/2026): `bg`, `surface`, `line`, `ink`/`text`/`muted`, `accent` (nút chính), `primary` (nhãn CHÍNH), `secondary` (thanh tiến độ), `status-*-bg/-text` (lỗi, cảnh báo, thông tin), `--shadow-float`/`--shadow-raise`, `--ease-fast/base/enter`. Lớp thành phần ở `frontend/app/styles/ui.css`.
- Poll `GET /api/jobs/{id}` mỗi 1,5 s khi job chưa DONE/FAILED.

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-01-1,2,3,6, E, B | contract | `backend/src/test/java/vn/ontap/document/DocumentUploadContractTest.java`, `course/CourseContractTest.java` |
| S-01-4,5,10 | contract (Testcontainers + Fake models) | `backend/src/test/java/vn/ontap/job/IngestJobContractTest.java` |
| S-01-7,8,9 | unit | `backend/src/test/java/vn/ontap/ingest/PdfOutlineParserTest.java`, `PrintedPageResolverTest.java` |
| S-01-10 | unit | `ingest/ChunkerTest.java`, `CamelCaseSplitterTest.java` |
| S-01-2,3,4,5,6,9,11, E, L, X | e2e mock | `frontend/e2e/US-01.spec.ts` |
| luồng chính | e2e live `@live` | `frontend/e2e/US-01.spec.ts` |
| component | unit (Vitest) | `frontend/components/*.test.tsx` |

## Rủi ro
- PDF thật có page labels La Mã ở phần đầu: resolver chỉ nhận nhãn số thuần.
- Upload 100 MB qua rewrite của Next.js: cấu hình `proxyClientMaxBodySize` nếu Next giới hạn; kiểm trên bản deploy.
