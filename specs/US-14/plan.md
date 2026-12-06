# Plan — US-14

## Hợp đồng API
```yaml
paths:
  /api/courses/{courseId}/study-path:
    get:
      parameters: [{ name: deck, in: query, required: true, schema: { type: integer } }]
      responses:
        "200":
          content: { application/json: { schema: { $ref: StudyPath } } }
        "400": { description: "DECK_REQUIRED — Chọn một bộ slide." }
        "404": { description: "COURSE_NOT_FOUND | DOCUMENT_NOT_FOUND" }
        "409": { description: "NOT_SECONDARY" }
  /api/courses/{courseId}/study-path/{sectionId}:
    patch:
      requestBody: { content: { application/json: { schema: { done: boolean } } } }
      responses:
        "200": { description: "{ sectionId, done }" }
        "400": { description: "INVALID_DONE — Thiếu trạng thái đã ôn." }
        "404": { description: "COURSE_NOT_FOUND | SECTION_NOT_FOUND — Không tìm thấy mục trong giáo trình của môn." }
components:
  StudyPath:
    courseId: integer
    documentId: integer
    filename: string
    status: NONE | RUNNING | FAILED | DONE     # job đối chiếu hybrid mới nhất của bộ
    readingList: string | null
    items:   [PathItem]   # trong danh sách đọc (hoặc danh sách đọc trống), theo section.ord
    outside: [PathItem]   # ngoài danh sách đọc, theo section.ord
    notInBook: [integer]  # số slide nội dung không có trong sách
  PathItem:
    sectionId: integer
    number: string        # "6.1.1"
    title: string         # "6.1.1 The Stack Abstract Data Type"
    pageStart: integer    # printed_page của mục
    pageEnd: integer      # printed_page của mục kế tiếp (theo ord, mọi cấp) − 1, tối thiểu = pageStart
    slides: [integer]     # slide nội dung có hạng 1 là mục này
    conflicts: [{ slide: integer, status: PENDING | CONFIRMED, follow: BOOK | SLIDE | null }]  # theo slide, bỏ REJECTED
    done: boolean
```

## Dữ liệu
- Migration `V5__study_progress.sql`: `study_progress(course_id → course ON DELETE CASCADE, section_id → section ON DELETE CASCADE, done BOOLEAN NOT NULL, updated_at TIMESTAMPTZ, PRIMARY KEY (course_id, section_id))`.

## Backend
- Gói `vn.ontap.studypath`: `StudyPathController` (GET/PATCH), `StudyPathService` (gom nhóm thuần, không phụ thuộc mô hình), `StudyPathRepository` (truy vấn mục lục + tiến độ + khẳng định CONFLICT của bộ).
- Dùng lại: `AlignmentRepository.load(deck, "hybrid")`, `JobRepository.latest(deck, ALIGN)`, `ReadingListRepository.find`, `ReadingList.contains/isEmpty`, `DocumentRepository.findById/findMain`.
- Thông điệp mới trong `Messages`: `DECK_REQUIRED`, `SECTION_NOT_FOUND`, `INVALID_DONE`.
- Nhiều khẳng định CONFLICT cùng slide → một phần tử `conflicts` cho slide đó; trạng thái ưu tiên PENDING (còn chỗ chưa xác nhận), nếu không thì CONFIRMED với `follow` của khẳng định đầu (theo `ord`).

## Frontend
- Trang `app/courses/[id]/study-path/page.tsx`; `CourseTabs` thêm tab `path` "Lộ trình ôn" (cuối hàng).
- `data-testid`: `deck-select` (như Đối chiếu), `path-list`, `path-progress`, `path-item` (`data-number`), `path-status`, `path-meta`, `path-flag`, `path-done` (checkbox, nhãn "Đã ôn"), `path-outside`, `path-not-in-book`, `path-empty`, `path-loading`, `path-save-error` (role alert), `page-error`.
- Bố cục theo artboard StudyPath: `card` cho mỗi dòng, số thứ tự `t-h3 text-accent`, dòng đang ôn viền `outline` accent + `aria-current="step"`; nhãn `pill-tag` (Đã ôn `tag-success`, Đang ôn `tag-warning`, Chưa ôn `tag-neutral`); khung ngoài phần đọc `panel-soft`. Không thêm màu/font.
- `lib/api.ts`: `getStudyPath(courseId, deckId)`, `setStudyDone(courseId, sectionId, done)`; `lib/types.ts`: `StudyPath`, `PathItem`.
- Gộp số slide: hàm thuần `slideRanges([4,5,12,17]) → "4–5, 12, 17"` (Vitest).

## Test
| Scenario | Loại test | File test |
|---|---|---|
| S-14-1, S-14-2, S-14-3, S-14-X, S-14-B (API) | contract (Testcontainers, mô hình giả) | `backend/src/test/java/vn/ontap/studypath/StudyPathContractTest.java` |
| Khoảng trang, gom nhóm, cờ lệch | unit | `backend/src/test/java/vn/ontap/studypath/StudyPathServiceTest.java` |
| `slideRanges` | unit (Vitest) | `frontend/lib/ranges.test.ts` |
| S-14-2/3/E/L/X/B (giao diện) | e2e mock | `frontend/e2e/US-14.spec.ts` |

## Rủi ro
- Hạng 1 sai → dòng sai mục (Hit@1 thật 0,717): ghi rõ ở trang "Lộ trình suy từ đối chiếu tự động, có thể lệch mục" + liên kết Đối chiếu để kiểm.
- Mục cấp chương (vd. "Chapter 6") cũng có thể là hạng 1 → hiện như một dòng bình thường, khoảng trang tới mục kế tiếp.
