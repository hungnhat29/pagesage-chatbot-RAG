# Plan — US-02 (Slide nguồn PHỤ + danh sách đọc)

## Hợp đồng API
```yaml
POST /api/courses/{id}/documents:        # mở rộng US-01
  multipart: { file, role: MAIN|SECONDARY, replace?: bool }
  202: { documentId, jobId }
  400: INVALID_ROLE | FILE_REQUIRED | INVALID_FORMAT (MAIN) | INVALID_SLIDE_FORMAT (SECONDARY)
  404: COURSE_NOT_FOUND
  413: FILE_TOO_LARGE
GET /api/courses/{id}:                    # thêm trường
  200: { id, name, createdAt, mainDocument, secondaryDocuments: DocumentSummary[] }   # theo created_at, id
GET /api/courses:                         # mỗi môn cũng có secondaryDocuments
GET /api/documents/{id}/slides:
  200: { documentId, filename, role: "SECONDARY", status, slides: [{ number, title, text, hasImage }] }
  404: DOCUMENT_NOT_FOUND | 409 NOT_SECONDARY ("Tài liệu này không phải slide.")
PUT /api/courses/{id}/reading-list: { text: string }
  200: { text, items: [{ from, to }] }
  400: READING_LIST_INVALID
GET /api/courses/{id}/reading-list:
  200: { text, items }                    # chưa có → { text: "", items: [] }
```
Thông điệp tiếng Việt ở `common/Messages` (nguyên văn spec).

## Dữ liệu — `V2__slides_reading_list.sql` (bảng đối chiếu của US-06 để ở migration riêng)
- `slide_unit(id, document_id FK cascade, number int, title text, text text, has_image bool, unique(document_id, number))`
- `chunk.section_id` cho phép NULL; thêm `chunk.slide_id FK slide_unit cascade`; check `(section_id is not null) <> (slide_id is not null)`.
- `reading_list(course_id PK FK cascade, text varchar(500), items jsonb, updated_at)`
- `job.type`: `INGEST` (CHÍNH), `INGEST_SLIDES`, `ALIGN`, `ALIGN_KEYWORD`.

## Backend
- `document/DocumentService.upload`: `role=SECONDARY` → nhận dạng bằng magic: `%PDF-` → PDF, `D0 CF 11 E0 A1 B1 1A E1` → OLE2 (.ppt hoặc .pptx có mật khẩu), `PK\3\4` → .pptx. Lưu `doc-<id>.<ext>`, tạo job `INGEST_SLIDES`. Không đụng giáo trình CHÍNH.
- `slides/SlideExtractor` (POI `poi-scratchpad` HSLF + `poi-ooxml` XSLF, PDFBox): trả `List<SlideText(number, title, text, hasImage)>`; ném `SlideEncryptedException`, `SlideUnreadableException`.
  - Chữ: duyệt shape theo thứ tự: placeholder tiêu đề → `title`; các `TextShape` khác → từng đoạn (paragraph) một dòng; `TableShape` → mỗi hàng "ô | ô"; `GroupShape` đệ quy; `PictureShape` → `hasImage`.
  - PDF: mỗi trang một slide; dòng đầu không rỗng là `title`.
- `ingest/Embedder`: embedding có giới hạn hạn mức dùng chung cho giáo trình và slide.
- `slides/SlideIngestPipeline`: 0–40% đọc, lưu `slide_unit`; 40–100% embedding mỗi slide có chữ thành 1 chunk (`kind='SLIDE'`, `page`=`pdf_page`=số slide, `slide_id`), dùng chung `EmbeddingRateLimiter`. `document.page_count` = số slide.
- `JobService.submit`: rẽ nhánh theo `job.type`.
- `course/ReadingListService` + `ReadingList.parse(text)` (thuần, test unit) + `ReadingList.contains(sectionNumber)` so tiền tố theo từng thành phần số (S-02-7).
- `qa/ChunkRepository` đổi `join section` → `left join section` + `left join slide_unit` (để US-12 trích dẫn slide).

## Frontend
- `components/CourseTabs`: thêm tab "Tài liệu phụ" (`/courses/[id]/slides`).
- `app/courses/[id]/slides/page.tsx` (artboard Course-Slides): `slide-upload` (khay tải, `accept=".ppt,.pptx,.pdf"`), danh sách `deck-card` (nhãn `badge-secondary` "PHỤ", tên tệp, "<n> slide", trạng thái, `deck-progress`, `deck-error`), bấm "Xem slide" → `slide-list` gồm `slide-item` (`data-number`, số, tiêu đề, chữ trích); khối `reading-list` (ô `reading-list-input` nhãn "Danh sách đọc", nút "Lưu", `reading-list-saved` "Đã lưu.", `reading-list-error`); `slides-empty`, `slides-loading`, `page-error`.
- `lib/types.ts`: `Course.secondaryDocuments`, `SlideView`, `ReadingList`.

## Test
- Unit: `SlideExtractorTest` (S-02-1..3, 5 với fixture tạo bằng `FixtureSlideFactory`), `ReadingListTest` (S-02-6, 7, B).
- Contract: `SlideUploadContractTest` (S-02-1, 2, 4, 5, B), `ReadingListContractTest` (S-02-6, X, B).
- Cục bộ: `RealSlidesTest` (bỏ qua khi thiếu `docs/demo/1_CSD201.zip`).
- E2E mock `e2e/US-02.spec.ts`: S-02-1 (UI), S-02-6, S-02-E, S-02-L, S-02-X.

## Rủi ro
- `.ppt` cũ có chữ trong WordArt/hình → mất chữ; chấp nhận, ghi vào kiểm tay R-02-2.
- POI kéo theo nhiều thư viện → kiểm kích thước image Docker.
