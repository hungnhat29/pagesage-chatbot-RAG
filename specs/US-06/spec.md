---
id: US-06
title: Bản đồ đối chiếu slide → mục sách
sprint: S2
status: approved     # draft → review → approved
version: 5
owner: Claude
reviewer: Chủ dự án (ủy quyền trong lệnh "chạy full sprint 2", 2026-12-03) — cần chủ dự án đọc lại ở buổi review S2
priority: Must
---

# US-06 — Bản đồ đối chiếu slide → mục sách

## Bối cảnh
Là sinh viên, tôi muốn thấy mỗi slide ứng với tiểu mục nào, trang nào trong giáo trình, và slide nào nằm ngoài phần được giao đọc hoặc không có trong sách, để biết phải đọc gì.

**Cách demo khi xong:** Trang Đối chiếu: bảng slide → 3 mục gợi ý + trang + nhãn phạm vi; lọc theo nhãn.

**Phụ thuộc:** US-02 (slide, danh sách đọc), US-01 (mục, đoạn sách). **Nguồn:** backlog v3; IMPL_PLAN S2 mục 3–4; artboard `Alignment.dc.html` (bảng là cách xem mặc định; bản đồ 3D `Alignment-Map` ngoài phạm vi S2).

## Requirement (từ AC)
- **R-06-1:** Đối chiếu một bộ 20 slide PHẢI xong trong ≤ 2 phút, có tiến độ, kết quả được lưu (tải lại trang không phải chạy lại).
- **R-06-2:** Mỗi slide nội dung PHẢI có tối đa 3 mục gợi ý kèm trang in, hoặc nhãn "không có trong sách".
- **R-06-3:** Trên 2 bộ slide đã gán nhãn (Stacks, Lists): mục đúng nằm trong top-3 ở ≥ 30/35 slide — **đo bằng eval** (US-17), vì cần embedding thật.
- **R-06-4:** Slide activation record PHẢI được gắn "ngoài danh sách đọc"; slide "đổi thập phân sang nhị phân" PHẢI được gắn "không có trong sách" — kiểm trên dữ liệu thật ở nghiệm thu.

## Cách tính (tất định, test được bằng mô hình giả)
1. Truy vấn của slide = `title + text` của slide; vector truy vấn = embedding đã lưu của chunk slide (US-02), không gọi thêm Gemini.
2. Hai danh sách ứng viên trên các đoạn của giáo trình CHÍNH: **vector** (top-20 theo cosine) và **từ khóa** (top-20 theo `ts_rank_cd` **chia cho độ dài đoạn** (cờ chuẩn hóa 2), truy vấn OR các từ gốc tiếng Anh của slide).
3. **RRF:** điểm đoạn = Σ 1/(60 + hạng) trên hai danh sách. Điểm mục = điểm lớn nhất trong các đoạn của mục đó. Mục thuộc danh sách đọc được cộng `app.align.reading-list-boost` (mặc định 0,002).
4. Top-3 mục khác nhau theo điểm giảm dần (bằng điểm → số mục nhỏ hơn đứng trước).
5. **Không có trong sách:** cosine lớn nhất giữa slide và mọi đoạn CHÍNH < `app.align.not-in-book-similarity` (mặc định 0,68; hiệu chỉnh chỉ trên 35 slide Stacks/List `split=dev` của `eval/gold/align.csv`, embedding gemini-embedding-001 768 chiều).
6. **Nhãn phạm vi** tính lúc đọc (đổi danh sách đọc không cần chạy lại): `NOT_IN_BOOK` theo bước 5; nếu môn chưa có danh sách đọc → `IN_BOOK`; mục top-1 thuộc danh sách → `IN_LIST`; ngược lại `OUT_OF_LIST`.
7. Slide nội dung = slide có **phần thân (không tính tiêu đề)** ≥ 4 từ; slide khác (slide bìa, chỉ tiêu đề, chỉ có hình) có `content:false`, không gợi ý, không nhãn.

## Scenario
### S-06-1 (R-06-1) — Chạy đối chiếu thành job, lưu kết quả
- **Given** môn có giáo trình CHÍNH `READY` (fixture Goodrich-like) và bộ slide PHỤ `READY` 5 slide
- **When** `POST /api/documents/{slideDocId}/alignments`
- **Then** 202 `{jobId}`; job `DONE` với tiến độ tăng dần tới 100; `GET /api/documents/{slideDocId}/alignments` trả `status:"DONE"` và 5 slide; gọi `GET` lần nữa (không `POST`) vẫn ra đúng kết quả; số lần gọi mô hình chat = 0.

### S-06-2 (R-06-2) — Tối đa 3 gợi ý kèm trang in
- **Given** như S-06-1; slide 2 có chữ trùng đoạn của mục 6.1 (FakeEmbedding: cùng câu → cosine 1)
- **When** đọc kết quả
- **Then** slide 2 có `suggestions` 1..3 phần tử khác mục nhau, phần tử đầu `{rank:1, number:"6.1", printedPage:226}`; slide chỉ có hình (`content:false`) có `suggestions:[]`, `label:null`.

### S-06-3 (R-06-2) — Không có trong sách
- **Given** slide có chữ không trùng đoạn nào (cosine lớn nhất < 0,60)
- **When** đọc kết quả
- **Then** `label:"NOT_IN_BOOK"`, `suggestions:[]`.

### S-06-4 (R-06-4) — Nhãn theo danh sách đọc, đổi danh sách không cần chạy lại
- **Given** kết quả S-06-2; danh sách đọc `3.1–3.4`
- **When** đọc kết quả; rồi `PUT` danh sách `6.1` và đọc lại
- **Then** lần 1 slide 2 `OUT_OF_LIST`; lần 2 slide 2 `IN_LIST`, không có job mới. Chưa có danh sách đọc → `IN_BOOK`.

> **Hiệu chỉnh (2026-12-06, 35 slide thật `split=dev`):** boost 0,005 / ngưỡng 0,60 → Hit@3 30/35 nhưng trượt cả hai ý R-06-4 (slide 7 → 6.1 vì boost; slide 13 cosine 0,662 > 0,60). Boost 0,002 / ngưỡng 0,68 → Hit@1 30/35, Hit@3 31/35, slide 7 `OUT_OF_LIST` (15.1.1), slide 13 `NOT_IN_BOOK`. Số độc lập đo trên `split=test` (US-17).

### S-06-5 (thuật toán) — RRF và cộng điểm danh sách đọc
- **Given** danh sách vector `[a(6.2), b(6.1), c(3.3)]`, danh sách từ khóa `[b(6.1), a(6.2)]`
- **When** tính điểm (k=60)
- **Then** điểm 6.1 = 1/62 + 1/61 và 6.2 = 1/61 + 1/62 bằng nhau → 6.1 hạng 1 (số mục nhỏ hơn), 6.2 hạng 2; 3.3 = 1/63 hạng 3. Với danh sách đọc `6.2` và boost 0,005 → 6.2 lên hạng 1, 6.1 hạng 2.

### S-06-6 (R-06-1) — Lọc theo nhãn
- **When** `GET …/alignments?label=OUT_OF_LIST`
- **Then** chỉ các slide có nhãn đó; `label` không hợp lệ → 400 `INVALID_LABEL` "Nhãn lọc không hợp lệ.".

### S-06-7 (eval US-17) — Chế độ chỉ từ khóa
- **When** `POST …/alignments?mode=keyword` rồi `GET …/alignments?mode=keyword`
- **Then** kết quả chỉ dùng danh sách từ khóa (bỏ bước vector và bước 5), lưu riêng, không ghi đè kết quả mặc định (`mode=hybrid`).

### Trạng thái bắt buộc
- **S-06-E (rỗng):** Chưa chạy đối chiếu → `GET` trả `status:"NONE"`, `slides:[]`; giao diện `alignment-empty` "Chưa đối chiếu bộ slide này. Bấm Chạy đối chiếu để xem mỗi slide ứng với mục nào trong sách." Môn chưa có slide → `alignment-no-slides` "Môn chưa có slide. Tải slide ở tab Tài liệu phụ trước." với link sang tab đó.
- **S-06-L (đang tải):** Job đang chạy → `status:"RUNNING"`, giao diện `alignment-progress` (thanh tiến độ) + "Đang đối chiếu… <n>%"; nút "Chạy đối chiếu" bị vô hiệu.
- **S-06-X (lỗi):** Giáo trình CHÍNH chưa `READY` → 409 `NO_DOCUMENT` "Môn chưa có giáo trình CHÍNH đã xử lý xong để đối chiếu."; tài liệu không phải slide → 409 `NOT_SECONDARY`; slide chưa `READY` → 409 `SLIDES_NOT_READY` "Bộ slide chưa xử lý xong."; job lỗi → `status:"FAILED"` + `error`, giao diện `alignment-error` + nút "Chạy lại".
- **S-06-X (chế độ):** `mode` khác `hybrid`/`keyword` → 400 `INVALID_MODE` "Chế độ đối chiếu không hợp lệ.". Ở chế độ `keyword`, slide nội dung không khớp từ khóa nào → `NOT_IN_BOOK`.
- **S-06-B (biên):** Đang có job đối chiếu chạy cho cùng bộ và chế độ → 409 `ALIGN_RUNNING` "Đang đối chiếu bộ slide này, bạn chờ chút nhé."; chạy lại sau khi xong → thay kết quả cũ. Bộ toàn slide không nội dung → `DONE`, mọi slide `content:false`.

## Đo bằng eval (không phải unit test)
- R-06-3 và Hit@1/Hit@3/MRR trên 60 slide: `/rag-eval align` (US-17), ngưỡng `eval/thresholds.yaml#align`.
- R-06-4 và R-06-1 (≤ 2 phút với 20 slide, embedding thật) kiểm ở nghiệm thu S2.

## Ngoài phạm vi
- Bản đồ 3D (`Alignment-Map`), sửa tay gợi ý, đối chiếu ngược sách → slide, gọi LLM để chấm lại gợi ý.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | | Sinh từ backlog v3 | |
| 2 | 2026-12-03 | Cách tính tất định (RRF, ngưỡng, nhãn lúc đọc), scenario đầy đủ; R-06-3 chuyển sang eval | Chủ dự án (ủy quyền) |
| 5 | 2026-12-06 | Hiệu chỉnh trên 35 slide thật (dev): boost 0,002, ngưỡng 0,68; slide nội dung tính theo phần thân — để đạt R-06-4 | Chủ dự án (ủy quyền) |
| 4 | 2026-12-03 | Điểm từ khóa chia theo độ dài đoạn: không chuẩn hóa thì đoạn nối dài lặp "stack/keeps" (6.1.5) lấn đoạn 6.1 khớp gần trọn câu (S-06-2 đỏ) | Chủ dự án (ủy quyền) |
| 3 | 2026-12-03 | Thêm INVALID_MODE; keyword không khớp → NOT_IN_BOOK; job đối chiếu không đổi trạng thái tài liệu slide | Chủ dự án (ủy quyền) |
