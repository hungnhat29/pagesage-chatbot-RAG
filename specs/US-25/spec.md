---
id: US-25
title: Dùng được giáo trình ngay, embed theo thứ tự ưu tiên
sprint: v1.1 (sau S3)
status: approved   # draft → review → approved
version: 4
owner: Claude
reviewer: người dùng (chủ dự án)
priority: Must
depends_on: US-24 (đoạn có trạng thái, embedding có thể NULL, PARTIAL, độ phủ, QuotaGate), US-02 (danh sách đọc), US-06, US-08, US-11, US-12
---

# US-25 — Dùng được giáo trình ngay, embed theo thứ tự ưu tiên

## Bối cảnh
Là sinh viên, tôi muốn dùng giáo trình (mục lục, hỏi đáp, đối chiếu slide, rà soát lệch) **ngay khi đọc PDF xong** (mục tiêu ≤ 120 giây sau khi tải lên), thay vì chờ tạo đủ 864 vector (17 phút khi có hạn mức, có thể sang ngày hôm sau khi hết hạn mức). Phần tôi được giao đọc phải có chỉ mục vector trước.

Sau US-24, đoạn đã được lưu kèm `tsv` (tìm theo từ khóa tiếng Anh) trước khi có vector. Nhưng tài liệu vẫn ở `PROCESSING` cho tới khi có vector đầu tiên bị hết hạn mức, và QA, đối chiếu, rà soát vẫn đòi `READY`. US-25 mở các tính năng đó trên phần đã có: nhánh từ khóa dùng được cho mọi đoạn, nhánh vector dùng cho đoạn đã có vector, và kết quả ghi rõ khi chỉ mục chưa đầy đủ.

**Số liệu sách demo** (môn 5, `document_id=4`): 864 đoạn. Phần đầu và cuối sách không có số mục: Cover 1 đoạn, Title Page 1, Copyright 1, "Preface to the Sixth Edition" cùng 6 mục con 8, Contents 20, Bibliography 6, Index 7. Tổng cộng 44 đoạn, bằng 5,1 % số đoạn. Sách không có phụ lục. Bài tập nằm trong từng chương (mục "Exercises" có số).

**Cách demo khi xong:**
1. Tải sách. Sau ≤ 2 phút, nhãn chuyển sang **"Dùng được — đang hoàn tất 3%"**. Hỏi "Stack là gì?" có câu trả lời kèm trích dẫn 6.1 và ghi chú "Đang hoàn tất chỉ mục (3%) — kết quả có thể chưa đầy đủ".
2. Đặt danh sách đọc "6.1". Các đoạn của mục 6.1 có vector trước các chương khác.
3. Danh sách "Phần không tạo chỉ mục" có Preface, Contents, Bibliography, Index. Bấm "Tạo chỉ mục cho phần này" ở Index thì 7 đoạn đó được xếp hàng embed.
4. Model chính hết hạn mức ngày giữa chừng: phần còn lại được tạo chỉ mục bằng model dự phòng, nhãn "Dùng được — chỉ mục dự phòng". Sau 15:00, các đoạn đó tự được làm lại bằng model chính.
5. Ở mục 6.1 trong trang giáo trình, bấm "Hỏi về mục này". Trang hỏi đáp mở sẵn chip "Đang hỏi về: 6.1 Stacks · tr. 226". Hỏi "Ý chính của mục này là gì?", rồi hỏi tiếp "Cho ví dụ cài đặt bằng mảng?" mà không phải nhắc lại mục.

**Ràng buộc:** `gemini-embedding-001`, 768 chiều, vẫn là model **chính**. Theo yêu cầu khi duyệt (2026-12-07), có thêm model **dự phòng** `gemini-embedding-2` (free tier, `outputDimensionality=768`) chỉ dùng khi model chính hết hạn mức ngày (R-25-9). Không trả phí; không gọi Gemini thật trong test; không sửa ngưỡng cũ trong `eval/thresholds.yaml`; ngưỡng của chế độ đo mới được ghi vào file TRƯỚC lần chạy đầu tiên.

## Requirement
- **R-25-1 (dùng được ngay):** Ngay khi đọc PDF và lưu đoạn xong (trước lời gọi embedding đầu tiên), tài liệu CHÍNH PHẢI chuyển sang `PARTIAL`. Tài liệu `PARTIAL` dùng được mục lục, hỏi đáp, đối chiếu, rà soát lệch và lộ trình ôn. Job tạo chỉ mục hỏng sau khi đã lưu đoạn (401/403, lỗi lạ) PHẢI để tài liệu ở `PARTIAL` (job `FAILED`), không chuyển tài liệu sang `FAILED`. PDF hỏng hoặc chưa lưu được đoạn nào thì vẫn `FAILED` như US-01.
- **R-25-2 (tìm khi thiếu vector):** Hỏi đáp PHẢI dùng nhánh vector trên các đoạn đã có vector và nhánh từ khóa trên mọi đoạn, rồi gộp bằng RRF như cũ. Khi độ phủ vector < 100 %:
  - Câu hỏi không bị từ chối ở tầng 1 nếu nhánh từ khóa có ít nhất 1 đoạn, dù độ tương đồng vector lớn nhất < 0,60.
  - Nếu độ phủ là 0 %, hoặc cổng hạn mức ngày đang đóng, thì không gọi embedding cho câu hỏi.
  - Nếu lời gọi embedding câu hỏi lỗi 429, 5xx hoặc hết hạn mức thì dùng riêng nhánh từ khóa, không báo lỗi.
  - Kết quả có trường `indexNote` = "Đang hoàn tất chỉ mục (x%) — kết quả có thể chưa đầy đủ".
- **R-25-3 (đối chiếu, rà soát khi PARTIAL):** Đối chiếu (US-06) và rà soát lệch (US-08) PHẢI chạy được khi giáo trình CHÍNH `PARTIAL`, trên một luồng riêng nên không phải chờ job tạo chỉ mục.
  - Đối chiếu: slide có độ tương đồng lớn nhất < 0,68 nhưng có kết quả từ khóa thì vẫn được gợi ý mục, không bị đánh "không có trong sách". Slide không có kết quả từ khóa thì được đánh `indexPending` ("chờ chỉ mục"), cũng không đánh "không có trong sách".
  - Rà soát: lời gọi embedding cho khẳng định theo cùng quy tắc với hỏi đáp (bỏ qua khi cổng đóng, lỗi thì dùng từ khóa). Khẳng định "Không thấy trong sách" được tạo khi độ phủ < 100 % thì mang cờ `indexPartial`.
  - Kết quả lưu độ phủ lúc chạy (`indexCoverage`) để giao diện nhắc chạy lại khi sách `READY`.
- **R-25-4 (thứ tự embed):** Hàng đợi embedding PHẢI nhận trước các đoạn thuộc mục nằm trong danh sách đọc của môn (gồm cả mục con, theo `ReadingList.contains`), sau đó theo thứ tự trang (`ord`). Đổi danh sách đọc trong lúc đang embed PHẢI áp dụng từ lô kế tiếp. KHÔNG ưu tiên theo kết quả đối chiếu slide.
- **R-25-5 (bỏ phần đầu/cuối sách):** Đoạn thuộc mục KHÔNG có số mục, có tiêu đề khớp danh sách phần đầu/cuối sách (Cover, Title Page, Copyright, Dedication, Preface…, Foreword, Acknowledg…, About the Author(s), Contents, Table of Contents, Index, Bibliography, References), và đoạn thuộc mục con của các mục đó, PHẢI được đánh `SKIPPED`: không embed, nhưng vẫn đọc được và tìm được theo từ khóa. Mục có tiêu đề bắt đầu bằng "Appendix", "Phụ lục", "Exercises", "Problems", "Projects", và mọi mục có số, KHÔNG bị bỏ. Người dùng xem được danh sách mục bị bỏ, bật lại (đoạn chuyển sang `PENDING`, job chạy tiếp) và bỏ lại. Độ phủ và điều kiện `READY` không tính đoạn `SKIPPED`.
- **R-25-6 (nhãn trạng thái):** Thư viện và trang môn PHẢI hiện một nhãn `pill-tag` cho giáo trình CHÍNH: `PROCESSING` → `tag-warning` "Đang đọc PDF"; `PARTIAL` → `tag-info` "Dùng được — đang hoàn tất x%"; `READY` → `tag-success` "Sẵn sàng"; `FAILED` → `tag-conflict` "Lỗi xử lý" (không đổi). Có e2e mock cho 3 trạng thái đầu.
- **R-25-7 (đo chất lượng khi thiếu vector):** `/rag-eval` PHẢI có chế độ chạy bộ QA gold 50 câu trên bản sao môn demo với 0 % và 30 % vector (30 % = các đoạn đứng đầu theo thứ tự ưu tiên R-25-4). Ngưỡng của hai chế độ được ghi vào `eval/thresholds.yaml` (khóa `qa_no_vector`, `qa_partial_30`) và commit TRƯỚC lần chạy đầu tiên. Ngưỡng cũ giữ nguyên.
- **R-25-9 (model embedding dự phòng):** Khi model chính hết hạn mức ngày (theo nhận diện của S-24-14 và S-24-15), nếu đã cấu hình model dự phòng và cổng hạn mức của nó đang mở, worker PHẢI embed các đoạn còn lại bằng model dự phòng thay vì tạm dừng. Mỗi đoạn lưu tên model đã dùng (`embed_model`). Vector của hai model **không bao giờ** được so cosine với nhau: mỗi truy vấn được embed bằng đúng model của các đoạn mà nó so. Tài liệu CHÍNH chỉ `READY` khi mọi đoạn đủ điều kiện có vector của model **chính**. Khi cổng hạn mức của model chính mở lại, hệ thống PHẢI tự tạo job `REEMBED` để làm lại các đoạn đang dùng model dự phòng (cả giáo trình lẫn slide), lấy từ cache trước. Cả hai model đều hết hạn mức thì `PAUSED` như US-24. Không cấu hình model dự phòng thì hành vi giữ đúng như US-24.
- **R-25-10 (hỏi đáp nối tiếp):** Hỏi đáp PHẢI là một cuộc trò chuyện. Sau mỗi câu trả lời, người dùng hỏi tiếp được ngay. Câu hỏi tiếp được hiểu theo các lượt trước, ví dụ "còn queue thì sao?". Cụ thể:
  - Request mang `history` gồm các lượt trước. Server chỉ dùng 3 lượt gần nhất, mỗi câu trả lời cắt còn 1.500 ký tự.
  - Câu hỏi được viết lại thành truy vấn tiếng Anh độc lập, có dùng `history`.
  - `history` được đưa vào prompt trả lời như ngữ cảnh hội thoại, **không phải nguồn**. Trích dẫn vẫn chỉ hợp lệ khi trỏ tới đoạn tìm được ở lượt này (hậu kiểm US-12 giữ nguyên).
  - Giao diện giữ cả cuộc trò chuyện (tối đa 20 lượt, còn sau khi tải lại trang) và có nút "Cuộc trò chuyện mới".
  - Câu hỏi đơn lẻ (không có `history`, không có `sectionId`) đi đúng đường US-12 với prompt cũ.
- **R-25-11 (hỏi về một mục):** Bấm "Hỏi về mục này" ở trang giáo trình PHẢI mở trang hỏi đáp với mục đó đã chọn sẵn: chip "Đang hỏi về: <số mục> <tiêu đề> · tr. <trang in>". Mọi câu hỏi trong cuộc trò chuyện (cả câu hỏi tiếp) gửi kèm `sectionId`, cho tới khi người dùng bỏ chọn mục. Khi có `sectionId`:
  - Tìm kiếm chỉ trên đoạn của mục đó và các mục con (không dùng slide). Nếu chưa đủ 6 đoạn thì bù bằng các đoạn đầu của mục theo `ord`.
  - Không từ chối ở tầng 1.
  - Prompt nêu rõ "Câu hỏi về mục <số> <tiêu đề> (tr. <trang>)" để câu hỏi như "Ý chính của mục này là gì?" được hiểu đúng mục.
- **R-25-8 (đo thời gian):** Ghi vào `docs/sprints/v1.1/US-25-SO-DO.md`: thời gian từ lúc tải lên tới `PARTIAL` (mục tiêu ≤ 120 giây với sách demo) và tới 100 % vector.

**Định nghĩa dùng chung:**
- *Đoạn đủ điều kiện* = đoạn có `embed_status ≠ SKIPPED`.
- *Độ phủ x %* = `floor(100 · DONE / đủ điều kiện)` (DONE bằng model nào cũng tính). Khi không có đoạn đủ điều kiện thì x = 100. Ví dụ: 863/864 cho 99 %, không làm tròn lên 100 %.
- *Tài liệu dùng được* = `status ∈ {PARTIAL, READY}`.
- *Đoạn dự phòng* = đoạn `DONE` có `embed_model ≠ model chính`. Giáo trình còn đoạn dự phòng thì giữ `PARTIAL` dù độ phủ đã 100 %, và nhãn là "Dùng được — chỉ mục dự phòng".

## Scenario
Fixture mới `FixturePdfFactory.frontBackBook(tag)`: PDF có outline và đúng 11 mục lá, mỗi mục lá cho đúng 1 đoạn. Theo `ord`, các mục là: "Preface", "Contents", chương "1 Basics" (1.1, 1.2), chương "2 Stacks" (2.1, 2.2), chương "3 Queues" (3.1, "3.2 Exercises"), "Appendix A Java Review", "Bibliography", "Index". Chương không có chữ riêng nên không có đoạn. Như vậy có 11 đoạn: 4 `SKIPPED` (Preface, Contents, Bibliography, Index) và 7 đủ điều kiện. Lô embedding trong test là 4 (`application-test.yml`).

### R-25-1 — Dùng được ngay
#### S-25-1 (R-25-1) — PARTIAL ngay sau khi lưu đoạn
- **Given** `FakeEmbeddingModel` bị chặn ở lần gọi đầu bằng latch
- **When** tải `uniqueBook(tag, 60)` (12 đoạn) làm CHÍNH
- **Then** trước khi mở latch: `GET /api/courses/{id}` có `mainDocument.status="PARTIAL"`, `mainDocument.indexPercent=0`; job `RUNNING` với `totalChunks=12`, `embeddedChunks=0`. `GET /coverage` trả `features` cả 5 khóa `available=true`, trong đó `TOC` có `note=null` và 4 khóa còn lại có `note="Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong (0%)."`. `POST /api/courses/{id}/qa` trả 200, không 409. Sau khi mở latch: job `DONE`, tài liệu `READY`, `indexPercent=100`.

#### S-25-2 (R-25-1) — Job hỏng sau khi đã lưu đoạn: tài liệu vẫn dùng được
- **Given** fake trả 403 ở lô 2 (giống S-24-11)
- **When** chờ job kết thúc
- **Then** job `FAILED` với thông điệp khóa API như S-24-11. Tài liệu là `PARTIAL` (không phải `FAILED`). Hỏi đáp trả 200. `POST /api/jobs/{id}/retry` vẫn chỉ embed phần thiếu (S-24-3). Với PDF hỏng (`FixturePdfFactory.broken()`, 0 đoạn), tài liệu vẫn `FAILED` như S-01-5.

### R-25-2 — Hỏi đáp khi thiếu vector
#### S-25-3 (R-25-2) — 0 % vector: chỉ từ khóa, không gọi embedding
- **Given** môn có giáo trình `goodrichLike()` ở `PARTIAL` với mọi đoạn `PENDING` (embedding NULL). Job `PAUSED` `DAILY_QUOTA`. `FakeChatModel` trả câu trả lời trích `[#<id đoạn 6.1>]`.
- **When** `POST /api/courses/{id}/qa {"question":"Stack là gì?"}` (`QueryRewriter` giả trả "What is a stack?")
- **Then** 200. `citations` chứa mục 6.1 hoặc tiểu mục 6.1.x. `indexNote="Đang hoàn tất chỉ mục (0%) — kết quả có thể chưa đầy đủ"`. Không có lời gọi embedding câu hỏi (`FakeEmbeddingModel.queryCalls()` = 0) và không có lời gọi `embedAll`.

#### S-25-4 (R-25-2) — Độ phủ một phần: tầng 1 không từ chối khi có kết quả từ khóa
- **Given** như S-25-3, nhưng 50 % đoạn (`ord` chẵn) có vector giả. Fake embedding trả vector câu hỏi có cosine < 0,60 với mọi đoạn.
- **When** hỏi "Stack là gì?"
- **Then** không bị từ chối. `indexNote` chứa "(x%)" (x tính từ DB, khoảng 30–60 %). Vì độ tương đồng vector lớn nhất dưới ngưỡng tầng 1, nhánh vector không đủ tin cậy nên ngữ cảnh gửi LLM lấy từ nhánh từ khóa (v3). Ngữ cảnh có đoạn thuộc mục 6.1 (gồm tiểu mục 6.1.x) chưa có vector.

#### S-25-5 (R-25-2) — Độ phủ một phần, không có kết quả từ khóa → từ chối
- **Given** như S-25-4
- **When** hỏi "Công thức nấu phở bò?" (rewriter trả "beef pho recipe", không khớp đoạn nào)
- **Then** trả câu từ chối chuẩn "Mình không thấy nội dung này trong tài liệu của môn." với `citations: []`, kèm `indexNote` chứa "(50%)". Không gọi `FakeChatModel` để trả lời.

#### S-25-6 (R-25-2) — Embedding câu hỏi lỗi hoặc cổng hạn mức đóng → dùng từ khóa, không lỗi
- **Given** như S-25-4. (a) Fake embedding ném `RateLimitException` với JSON hạn mức ngày; (b) `QuotaGate` đóng tới `2026-12-07T08:01:00Z`.
- **When** hỏi "Stack là gì?"
- **Then** cả (a) và (b) đều trả 200 kèm trích dẫn 6.1 và `indexNote`. Ở (b), `FakeEmbeddingModel.calls()` không tăng. Khi tài liệu `READY` (100 %), lỗi embedding vẫn trả lỗi như S-11-X: hành vi cũ giữ nguyên.

#### S-25-7 (R-25-2) — 100 %: không đổi hành vi
- **Given** tài liệu `READY`
- **When** hỏi như S-12-1
- **Then** kết quả giống US-12 (từ chối khi độ tương đồng < 0,60), và `indexNote=null`. Các test QA cũ không phải sửa.

### R-25-3 — Đối chiếu, rà soát khi PARTIAL
#### S-25-8 (R-25-3) — Mở đối chiếu và rà soát khi CHÍNH PARTIAL; chạy song song với job tạo chỉ mục
- **Given** giáo trình `goodrichLike()` đang tạo chỉ mục với fake bị chặn bằng latch (job INGEST `RUNNING`, tài liệu `PARTIAL`). Bộ slide `alignmentDeck()` đã `READY`.
- **When** `POST /api/documents/{deck}/alignments` rồi `POST /api/documents/{deck}/discrepancies`
- **Then** cả hai trả 202 (không 409 `NO_DOCUMENT`). Job `ALIGN` tới `DONE` trong lúc job INGEST vẫn `RUNNING` (latch chưa mở), nhờ chạy trên `featureExecutor`. Giáo trình `PROCESSING` (chưa lưu đoạn) hoặc `FAILED` thì vẫn 409 `NO_DOCUMENT` như S-06-X và S-08-X.

#### S-25-9 (R-25-3) — Đối chiếu khi độ phủ < 100 %
- **Given** giáo trình `PARTIAL` 0 % vector. Slide 2 "What is a stack?" của `alignmentDeck()` có từ khóa khớp mục 6.1. Slide 3 "Kubernetes" có từ không xuất hiện trong sách.
- **When** đối chiếu chế độ `hybrid`
- **Then** slide 2: `notInBook=false`, `indexPending=false`, gợi ý hạng 1 là 6.1. Slide 3: `notInBook=false`, `indexPending=true`, `suggestions=[]`, nhãn phạm vi `null`. `GET /alignments` có `indexCoverage=0`. Khi giáo trình `READY`, slide không khớp lại bị `notInBook=true` như S-06-4, `indexPending=false`, `indexCoverage=100`.

#### S-25-10 (R-25-3) — Rà soát khi độ phủ < 100 %
- **Given** giáo trình `PARTIAL` 0 % vector; `FakeChatModel` theo kịch bản S-08-1 trả 1 khẳng định `NOT_FOUND` và 1 `CONFLICT`
- **When** rà soát và chờ `DONE`
- **Then** không có lời gọi embedding nào (0 %). Mục `NOT_FOUND` có `indexPartial=true`. Mục `CONFLICT` có `indexPartial=false`. `GET /discrepancies` có `indexCoverage=0`. Khi cổng hạn mức mở và độ phủ 50 %, lời gọi embedding lỗi 429 thì khẳng định đó dùng riêng nhánh từ khóa và job vẫn `DONE` (không `FAILED` "Hết hạn mức Gemini…").

#### S-25-11 (R-25-1, R-25-2, R-25-3) — Giao diện các trang tính năng khi PARTIAL
- **Given** API giả: `mainDocument.status="PARTIAL"`, `indexPercent=37`
- **When** mở `/courses/1/qa`, `/courses/1/alignment`, `/courses/1/discrepancy`
- **Then** ô hỏi đáp dùng được (không hiện thông báo "chưa có giáo trình"). Sau khi hỏi, `qa-index-note` (`t-body-sm text-muted`) hiện "Đang hoàn tất chỉ mục (37%) — kết quả có thể chưa đầy đủ". Trang đối chiếu và rà soát có nút chạy. Kết quả có `indexCoverage < 100` thì hiện `index-partial-banner` (`notice-info t-body-sm`) với nội dung "Kết quả này chạy khi chỉ mục mới 37%. Bấm Đối chiếu lại (hoặc Rà soát lại) khi giáo trình Sẵn sàng để có kết quả đầy đủ.". Slide `indexPending` hiện nhãn `pill-tag tag-neutral` "chờ chỉ mục" thay cho "không có trong sách". Khẳng định `indexPartial` hiện "Chưa thấy — chờ chỉ mục" thay cho "Không thấy trong sách".

### R-25-4 — Thứ tự embed
#### S-25-12 (R-25-4) — Danh sách đọc được embed trước
- **Given** môn có danh sách đọc "2.1; 3"
- **When** tải `frontBackBook(tag)`
- **Then** thứ tự văn bản fake nhận là: lô 1 = [2.1, 3.1, 3.2 Exercises, 1.1], lô 2 = [1.2, 2.2, Appendix A]. Nghĩa là các mục trong danh sách theo `ord` trước, sau đó phần còn lại theo `ord`. Không có đoạn `SKIPPED` nào bị gửi.

#### S-25-13 (R-25-4) — Đổi danh sách đọc khi đang embed
- **Given** danh sách đọc rỗng, fake bị chặn ở lô 1 (= [1.1, 1.2, 2.1, 2.2])
- **When** `PUT /api/courses/{id}/reading-list {"text":"3.2"}` rồi mở latch
- **Then** lô 2 bắt đầu bằng "3.2 Exercises", sau đó là 3.1 và Appendix A.

#### S-25-14 (R-25-4) — Danh sách đọc rỗng: theo thứ tự trang
- **Given** danh sách đọc rỗng
- **When** tải `frontBackBook(tag)`
- **Then** thứ tự là 1.1, 1.2, 2.1, 2.2, 3.1, 3.2, Appendix A, giống US-24.

### R-25-5 — Bỏ phần đầu/cuối sách
#### S-25-15 (R-25-5) — Nhận diện và đánh SKIPPED
- **Given** `frontBackBook(tag)`
- **When** đọc PDF xong
- **Then** 4 đoạn (Preface, Contents, Bibliography, Index) là `SKIPPED`, embedding NULL, `tsv` có sẵn. "Appendix A Java Review" và "3.2 Exercises" là `PENDING`. Job kết thúc `DONE`, tài liệu `READY`, `totalChunks=7`, `skippedChunks=4`, `apiCalls=2`. Tìm từ khóa "bibliography" vẫn ra đoạn Bibliography (`SearchRepository.keywordTopK`).
- Unit `FrontBackMatter.isSkippable(number, title)`:
  - `true` cho `(null,"Preface to the Sixth Edition")`, `(null,"Contents")`, `(null,"Table of Contents")`, `(null,"Index")`, `(null,"Bibliography")`, `(null,"References")`, `(null,"Cover")`, `(null,"Title Page")`, `(null,"Copyright")`, `(null,"Acknowledgments")`, `(null,"About the Authors")`, `(null,"Foreword")`, `(null,"Dedication")`.
  - `false` cho `(null,"Appendix A Java Review")`, `(null,"Phụ lục A")`, `("3.2","Exercises")`, `(null,"Exercises")`, `("15","References and Further Reading")`, `(null,"Chapter Notes")`, `(null,"Indexing Basics")`, `("1","Index Structures")`.
  - So khớp không phân biệt hoa thường, trên toàn bộ tiêu đề đã bỏ khoảng trắng hai đầu. "Index" và "Contents" phải khớp nguyên tiêu đề. "Preface", "Acknowledg" và "About the Author" khớp phần đầu tiêu đề.
  - Mục con (có `parent_id`) của mục bị bỏ cũng bị bỏ. Ví dụ "Prerequisites" dưới "Preface to the Sixth Edition".

#### S-25-16 (R-25-5) — Xem và bật lại phần bị bỏ
- **Given** tài liệu S-25-15 đã `READY`
- **When** (a) `GET /api/documents/{id}/embed-skips`; (b) `PATCH /api/documents/{id}/embed-skips/{sectionId} {"skipped":false}` cho mục "Index"; (c) `PATCH … {"skipped":true}` cho "Index" khi job đang chạy
- **Then**:
  - (a) trả 4 mục theo `ord`: `{sectionId, title, printedPage, chunks, skipped:true}`.
  - (b) trả 202. Đoạn Index chuyển `PENDING`, tài liệu `PARTIAL`, job INGEST được submit lại theo cách của S-24-18, chỉ embed 1 đoạn. Sau đó tài liệu `READY` và `skipped=false`.
  - (c) đoạn Index chưa `DONE` thì chuyển về `SKIPPED`. Đoạn đã `DONE` giữ vector và giữ `DONE`.
  - Mục không thuộc danh sách phần đầu/cuối và không có đoạn `SKIPPED` thì PATCH trả 409 `NOT_SKIPPABLE` "Mục này không thuộc phần đầu/cuối sách.". Tài liệu không tồn tại trả 404 `DOCUMENT_NOT_FOUND`.

#### S-25-17 (R-25-5) — Giao diện danh sách phần không tạo chỉ mục
- **Given** API giả trả 4 mục bị bỏ
- **When** mở trang môn
- **Then** khối `embed-skips` (`card`) có tiêu đề "Phần không tạo chỉ mục (vẫn đọc và tìm theo từ khóa được)", mỗi mục `embed-skip-item` gồm tiêu đề, "tr. N", "N đoạn" và nút `btn btn-secondary btn-sm` "Tạo chỉ mục cho phần này". Bấm nút thì gọi PATCH `skipped:false` và hiện `job-progress`. Mục đã bật hiện nút "Bỏ qua lại". Không có mục nào bị bỏ thì không hiện khối này.

### R-25-6 — Nhãn trạng thái
#### S-25-18 (R-25-6) — 3 trạng thái trên thư viện và trang môn
- **Given** API giả trả 3 môn: `PROCESSING` (`indexPercent=null`), `PARTIAL` (`indexPercent=37`), `READY` (`indexPercent=100`)
- **When** mở `/courses`, rồi mở trang từng môn
- **Then** thư viện có lần lượt `pill-tag tag-warning` "Đang đọc PDF", `pill-tag tag-info` "Dùng được — đang hoàn tất 37%" và `pill-tag tag-success` "Sẵn sàng". Trang môn có cùng nhãn trong `document-card` (`data-testid="doc-status-tag"`). Nhãn "Đang xử lý" ở trang môn được thay bằng "Đang đọc PDF". Nhãn "Đang hoàn tất" của S-24-19 được thay bằng nhãn mới.

### R-25-7 — Đo chất lượng khi thiếu vector
#### S-25-19 (R-25-7) — Chế độ eval "chưa có vector"
- **Given** `eval/thresholds.yaml` đã có khóa `qa_no_vector` và `qa_partial_30` với giá trị ở mục "Đo bằng eval", được commit trong một commit `eval(US-25): …` đứng TRƯỚC commit có kết quả đầu tiên
- **When** `python -I eval/scripts/eval_qa.py --base … --course 5 --vector-mode none` (hoặc `--vector-mode 30`)
- **Then** script tạo môn bản sao "eval-novec-0" hoặc "eval-novec-30" bằng cách tải lại đúng PDF của môn 5 (trúng cache cấp file của US-24, 0 lời gọi embedding). Script đặt `embedding=NULL`, `embed_status='PENDING'` cho các đoạn ngoài 30 % đầu theo thứ tự R-25-4 (với `none` thì là mọi đoạn). Script giữ job ở `PAUSED` với `resume_at='2099-01-01'` để worker không lấp lại. Sau đó script chạy 50 câu, ghi `eval/results/qa/<ngày>_<commit>_novec-<mode>.json`, và in so sánh với ngưỡng.
- Unit (`test_eval_qa.py`): chọn đúng tập 30 % theo thứ tự ưu tiên; đọc ngưỡng từ YAML; khóa ngưỡng thiếu thì lỗi trước khi gọi API.

#### S-25-20 (R-25-8) — Số đo thời gian
- **Given** sách demo, `embedding_cache` giữ nguyên
- **When** tải một bản sách khác byte (thêm 1 byte cuối tệp) để không trúng cache cấp file
- **Then** `US-25-SO-DO.md` ghi thời gian tải lên → `PARTIAL` (mục tiêu ≤ 120 giây), thời gian → 100 % (trúng cache theo đoạn), và thời gian → 100 % khi cache trống (chỉ đo sau 15:00, CẦN HẠN MỨC NGÀY; nếu bị `PAUSED` thì ghi cả thời gian tạm dừng).

### R-25-9 — Model embedding dự phòng
Test dùng thêm bean `fallbackEmbeddingModel` là một `FakeEmbeddingModel` thứ hai (cấu hình `app.ai.embedding-fallback-model=test-fallback`). Vector giả của hai model khác nhau cho cùng một văn bản.

#### S-25-21 (R-25-9) — Model chính hết hạn mức ngày → chuyển sang model dự phòng
- **Given** đồng hồ `2026-12-07T03:03:03Z`. Model chính ném 429 hạn mức ngày (JSON thật) từ lô 2 của `uniqueBook(tag, 60)` (12 đoạn).
- **When** tải lên và chờ job kết thúc
- **Then**:
  - Model chính nhận 2 lời gọi; model dự phòng nhận 2 lô (8 đoạn: `ord` 4–11).
  - Đoạn 0–3 có `embed_model='gemini-embedding-001'`, đoạn 4–11 có `embed_model='test-fallback'`. Cả 12 đoạn `DONE`.
  - Job INGEST `DONE` với stage "Xong — 8 đoạn dùng model dự phòng, sẽ làm lại bằng model chính lúc 15:01 07/12 (giờ Việt Nam)". Tài liệu `PARTIAL`, `indexPercent=100`, `fallbackChunks=8`.
  - `embedding_cache` có 8 dòng khóa theo `test-fallback`. Không có dòng nào của model chính cho 8 đoạn đó.

#### S-25-22 (R-25-9) — Làm lại bằng model chính khi hạn mức reset
- **Given** tài liệu S-25-21 và slide `alignmentDeck()` được nạp lúc cổng model chính đóng (vì vậy embed bằng `test-fallback`)
- **When** `ResumeScheduler.tick()` lúc `2026-12-07T08:01:00Z` (cổng model chính mở)
- **Then** có job `REEMBED` cho giáo trình và cho bộ slide. Model chính nhận đúng 8 đoạn của giáo trình và các đoạn slide. Sau đó mọi đoạn có `embed_model='gemini-embedding-001'`, và giáo trình `READY`. Gọi `tick()` trước giờ reset thì không tạo job. Job `REEMBED` gặp hạn mức ngày thì `PAUSED`, không dùng lại model dự phòng. Tài liệu có job `RUNNING` hoặc `PENDING` thì không tạo thêm job.

#### S-25-23 (R-25-9) — Cả hai model hết hạn mức, hoặc không cấu hình dự phòng
- **Given** (a) cả hai model ném 429 hạn mức ngày; (b) `app.ai.embedding-fallback-model=` (rỗng)
- **When** tải `uniqueBook(tag, 60)`
- **Then** (a) job `PAUSED` `DAILY_QUOTA`, tài liệu `PARTIAL`, model dự phòng nhận đúng 1 lời gọi rồi đóng cổng riêng của nó. (b) hành vi đúng như S-24-14, và các test US-24 không phải sửa.

#### S-25-24 (R-25-9) — Tìm kiếm khi có hai model: không so chéo vector
- **Given** giáo trình có đoạn 6.1 dùng `test-fallback`, các đoạn khác dùng model chính
- **When** hỏi "Stack là gì?"
- **Then**:
  - Câu hỏi được embed bằng cả hai model, mỗi model 1 lời gọi.
  - Nhánh vector chạy riêng cho từng model: mỗi nhánh chỉ so với đoạn có `embed_model` của nó. RRF gộp 3 danh sách (vector chính, vector dự phòng, từ khóa).
  - Ngưỡng tầng 1 0,60 chỉ áp dụng cho độ tương đồng của model chính. Khi có đoạn dự phòng, quy tắc "có từ khóa thì không từ chối" của S-25-4 được áp dụng.
  - `indexNote="Một phần chỉ mục đang dùng model dự phòng — kết quả có thể chưa đầy đủ"` (khi độ phủ < 100 % thì dùng câu của R-25-2).
  - Đối chiếu: vector slide chỉ so với đoạn sách cùng `embed_model`. Slide dự phòng mà không có đoạn sách cùng model thì đi theo quy tắc `indexPending` / từ khóa của S-25-9.

### R-25-10 — Hỏi đáp nối tiếp
#### S-25-25 (R-25-10) — API có history
- **Given** giáo trình `READY` (`goodrichLike()`); `FakeChatModel` ghi lại prompt nhận được
- **When** `POST /qa {"question":"Còn queue thì sao?","history":[{"question":"Stack là gì?","answer":"Stack là cấu trúc LIFO [6.1, tr. 226]."}]}`
- **Then**:
  - Prompt viết lại (`qa-rewrite-followup.md`) chứa "Stack là gì?" và "Còn queue thì sao?".
  - Prompt trả lời (`qa-answer-chat.md`) có khối "Hội thoại trước (chỉ để hiểu câu hỏi, không phải nguồn)" chứa lượt trước.
  - Nếu mô hình trích `[#id]` của một đoạn không tìm được ở lượt này (kể cả đoạn đã trích ở lượt trước), dấu đó bị loại như S-12-3.
  - Với 5 lượt `history` thì chỉ 3 lượt cuối vào prompt. Câu trả lời 3.000 ký tự bị cắt còn 1.500.
  - `history` sai kiểu (không phải mảng) trả 400 `INVALID_HISTORY` "Lịch sử hỏi đáp không hợp lệ.".
  - Không có `history` thì prompt và kết quả giống US-12. Test QA cũ giữ nguyên.

#### S-25-26 (R-25-10) — Giao diện cuộc trò chuyện
- **Given** API giả trả lần lượt 2 câu trả lời có trích dẫn
- **When** hỏi "Stack là gì?", rồi hỏi tiếp "Còn queue thì sao?"
- **Then**:
  - Có 2 khối `qa-turn` theo thứ tự, mỗi khối có `chat-bubble-user` và `qa-answer` kèm chip trích dẫn riêng. Ô hỏi vẫn dùng được sau mỗi câu trả lời.
  - Request thứ hai có `history` = lượt 1 (câu hỏi + câu trả lời).
  - Cột "Nguồn của câu trả lời" hiện nguồn của lượt mới nhất.
  - Tải lại trang thì vẫn thấy 2 lượt (`localStorage` khóa `qa-chat-<courseId>`).
  - Nút `qa-new-chat` "Cuộc trò chuyện mới" (`btn btn-secondary btn-sm`) xóa các lượt, và request kế tiếp không có `history`.
  - Lượt lỗi hiện `qa-error` ngay dưới câu hỏi của lượt đó, các lượt trước giữ nguyên.
  - Lượt thứ 21 làm lượt cũ nhất bị bỏ khỏi `localStorage`.

### R-25-11 — Hỏi về một mục
#### S-25-27 (R-25-11) — API có sectionId
- **Given** giáo trình `goodrichLike()`, mục 6.1 (id `s61`)
- **When** `POST /qa {"question":"Ý chính của mục này là gì?","sectionId":s61}`
- **Then**:
  - Ngữ cảnh gửi LLM chỉ gồm đoạn của 6.1 và các mục con 6.1.x (không có đoạn của mục khác, không có slide). Số đoạn bằng `min(6, số đoạn của 6.1)`, đã bù theo `ord`.
  - Prompt trả lời có dòng "Câu hỏi về mục 6.1 Stacks (tr. 226)".
  - Không bị từ chối ở tầng 1 dù độ tương đồng < 0,60.
  - `sectionId` của tài liệu khác môn trả 400 `SECTION_NOT_IN_COURSE` "Mục này không thuộc giáo trình của môn.". Kèm `history` thì vẫn giữ phạm vi mục.

#### S-25-28 (R-25-11) — Từ trang giáo trình sang hỏi đáp đúng mục
- **Given** trang môn đang xem mục 6.1 (`section-detail`)
- **When** bấm "Hỏi về mục này"
- **Then**:
  - Trang đổi sang `/courses/1/qa?section=<id 6.1>`, có `qa-section-chip` (`pill-tag tag-info`) "Đang hỏi về: 6.1 Stacks · tr. 226" kèm nút "Bỏ chọn mục".
  - Ô hỏi có placeholder "Hỏi về mục 6.1, ví dụ: Ý chính của mục này là gì?".
  - Câu hỏi đầu và câu hỏi tiếp đều gửi `sectionId`. Bấm "Bỏ chọn mục" thì chip mất, URL bỏ `?section`, và câu sau không gửi `sectionId`.
  - Mục đã chọn được lưu cùng cuộc trò chuyện; "Cuộc trò chuyện mới" cũng bỏ chọn mục.
  - `?section` không có trong mục lục thì không hiện chip và hỏi trên toàn giáo trình.

### Trạng thái bắt buộc
- **S-25-E (rỗng, hỏi đáp):** Chưa có lượt nào thì hiện khung giới thiệu như US-11. Có chip mục thì khung giới thiệu ghi "Hỏi về mục 6.1 Stacks bằng tiếng Việt".
- **S-25-E (rỗng):** PDF không có chữ (0 đoạn) thì đi thẳng tới `READY`, `indexPercent=100` (S-24-E, không qua `PARTIAL`). Danh sách đọc rỗng theo S-25-14. Không có mục phần đầu/cuối thì `GET /embed-skips` trả `[]` và khối `embed-skips` ẩn.
- **S-25-L (đang tải):** Tài liệu `PARTIAL` trong khi job `RUNNING`: trang môn hiện cùng lúc `job-progress`, mục lục, nhãn "Dùng được — đang hoàn tất x%" (S-25-1, S-25-18). Hỏi đáp trong lúc đó trả `indexNote`.
- **S-25-X (lỗi):** Embedding câu hỏi lỗi khi chưa đủ 100 % thì rơi về từ khóa (S-25-6). Job tạo chỉ mục hỏng sau khi đã lưu đoạn thì tài liệu vẫn dùng được (S-25-2). PATCH phần bị bỏ sai trả 409/404 (S-25-16). Đối chiếu khi giáo trình chưa lưu đoạn nào trả 409 (S-25-8).
- **S-25-B (biên):**
  - 863/864 đoạn `DONE` thì độ phủ 99 %, vẫn có `indexNote`.
  - Mọi đoạn đều `SKIPPED` (sách chỉ có Preface + Index) thì độ phủ 100 % và tài liệu `READY` ngay sau khi đọc PDF.
  - Danh sách đọc có mục không tồn tại trong sách ("99.1") thì thứ tự như S-25-14.
  - Sao chép chỉ mục từ nguồn (S-24-20) giữ `SKIPPED` là `SKIPPED` và giữ `embed_priority` theo danh sách đọc của môn ĐÍCH.
  - Đoạn `SKIPPED` không bao giờ bị `requeueFailed` hay "Chạy tiếp ngay" đổi trạng thái.

## Ảnh hưởng tới spec đã approved (cần duyệt cùng US-25)
- **US-24 → v4:**
  - **S-24-11:** tài liệu thành `PARTIAL` thay vì `FAILED` (R-25-1). Test `ResumableIngestContractTest.authStopsJob` đổi đúng một kỳ vọng `docStatus`.
  - **S-24-26:** ngay sau 202, trạng thái là `PROCESSING` hoặc `PARTIAL`, vì một PDF 5 trang có thể đọc xong trước khi test kịp đọc DB.
  - **S-24-30:** `FeatureRules` đổi. Khi `PARTIAL`, cả 5 tính năng `available=true`, và 4 tính năng ngoài `TOC` có `note`. Khi `FAILED` có đoạn, tài liệu không còn `FAILED` (xem S-24-11), nên trường hợp này chỉ còn với dữ liệu cũ.
  - **S-24-19:** nhãn thư viện "Đang hoàn tất" đổi thành "Dùng được — đang hoàn tất x%".
  - Test `CoverageContractTest.coveragePartial` đổi kỳ vọng `available`/`reason` của 4 tính năng.
  - Mỗi thay đổi có ghi lý do trong commit `test(US-24): … theo US-25`.
- **US-06 / US-08:** điều kiện 409 `NO_DOCUMENT` đổi từ "CHÍNH chưa `READY`" thành "CHÍNH chưa dùng được" (`PROCESSING`/`FAILED`/không có). Các test hiện có dùng môn không có giáo trình nên không phải sửa. `AlignmentView` có thêm `indexCoverage`, slide có thêm `indexPending`. `DiscrepancyView` có thêm `indexCoverage`, mục có thêm `indexPartial`.
- **US-12 / US-11:** `QaResult` có thêm `indexNote`. Điều kiện 409 `NO_DOCUMENT` đổi thành "CHÍNH chưa dùng được".
- **US-24 S-24-14 và slide hết hạn mức ngày:** khi đã cấu hình model dự phòng, việc hết hạn mức của model chính không còn dẫn tới `PAUSED` (giáo trình) hay `FAILED` (slide) nữa, mà chuyển sang model dự phòng (S-25-21). Để các test US-24 giữ nguyên, profile test để `embedding-fallback-model` rỗng. Test US-25 bật model dự phòng bằng `@TestPropertySource`.
- **US-11 / US-12 (hỏi đáp):** request có thêm `history` và `sectionId`, cả hai đều tùy chọn. Trang hỏi đáp chuyển từ "một câu hỏi" sang "cuộc trò chuyện". Các e2e cũ của US-11 và US-12 phải vẫn xanh: lượt đầu tiên hiển thị như cũ.
- **US-22 S-22-3, S-22-4 (kịch bản demo):** bước 8 hỏi câu thứ hai trên cùng trang nên nay là lượt thứ 2 của cuộc trò chuyện (lượt 1 vẫn hiện, request lượt 2 có `history`). Các bước kiểm câu trả lời của **lượt mới nhất** (`qa-answer` cuối cùng) thay vì `qa-answer` duy nhất. Nội dung kiểm giữ nguyên.
- **US-01:** nhãn "Đang xử lý" của tài liệu CHÍNH đổi thành "Đang đọc PDF" (S-25-18). `job-status` "Đang xử lý giáo trình… x%" giữ nguyên.

## Đo bằng eval (không phải unit test)
- Chất lượng hỏi đáp khi thiếu vector đo bằng `/rag-eval` theo S-25-19. Ngưỡng dưới đây sẽ được ghi vào `eval/thresholds.yaml` TRƯỚC lần chạy đầu, như phần mới không sửa ngưỡng cũ (cần người dùng duyệt cùng spec này):
  ```yaml
  qa_no_vector:          # US-25, 0 % vector, chỉ từ khóa
    gold: eval/gold/qa.csv
    citation_precision_min: 0.70
    false_refusal_max: "10/40"
    abstain_min: "6/10"        # chỉ báo
    correct_min: "24/40"       # chấm như US-19 (A sơ bộ, final do người)
  qa_partial_30:         # US-25, 30 % vector đầu theo thứ tự ưu tiên
    gold: eval/gold/qa.csv
    citation_precision_min: 0.75
    false_refusal_max: "6/40"
    abstain_min: "7/10"        # chỉ báo
    correct_min: "27/40"
  ```
  Lý do chọn số: lượt 2026-12-06 với 100 % vector đạt độ chính xác trích dẫn 0,817, từ chối nhầm 1/40, sơ bộ 37/40. Ngưỡng của 0 % cho phép giảm 10–15 điểm so với `qa` (≥ 30/40, ≥ 0,80), vì nhánh từ khóa không bắt được câu hỏi diễn đạt khác chữ trong sách. Đây là mức "dùng được, kèm cảnh báo", không phải mức chất lượng của sách `READY`.
- Hỏi đáp nối tiếp và hỏi về một mục dùng prompt mới (`qa-rewrite-followup.md`, `qa-answer-chat.md`). Câu hỏi đơn lẻ vẫn dùng prompt cũ, nên kết quả eval `qa` cũ không bị ảnh hưởng. Chất lượng câu hỏi tiếp được kiểm tay với 5 cặp câu (ghi vào `US-25-SO-DO.md`, chỉ báo, không có ngưỡng). Bộ gold nhiều lượt nằm ngoài phạm vi.
- Model dự phòng không được đo eval riêng, vì trạng thái cuối luôn là model chính (S-25-22). Ngưỡng 0,60 và 0,68 chỉ áp dụng cho model chính.
- Đối chiếu khi `PARTIAL` không có gold riêng. Không đo `eval-align` ở chế độ thiếu vector trong US-25 (ghi ở Ngoài phạm vi).

## Ngoài phạm vi
- Ưu tiên embed theo kết quả đối chiếu slide (vì đối chiếu cần vector, sẽ thành vòng lặp).
- Tự chạy lại đối chiếu/rà soát khi sách chuyển `READY`: chỉ nhắc bằng `index-partial-banner`, người dùng tự bấm.
- Đo `eval-align` và `eval-discrepancy` ở chế độ thiếu vector.
- Nhận diện phần đầu/cuối sách cho sách không có outline (mục "Trang 1–10") và theo nội dung trang. Chỉ nhận diện theo tiêu đề mục lục.
- Embed đoạn `SKIPPED` khi chúng đã có sẵn trong `embedding_cache`: không làm, để `SKIPPED` luôn nghĩa là "không có vector".
- Đổi model embedding **chính** hoặc số chiều; trả phí; model dự phòng thứ ba.
- Đo eval cho câu hỏi nối tiếp nhiều lượt; lưu cuộc trò chuyện trên server (chỉ lưu ở trình duyệt); chia sẻ cuộc trò chuyện.
- Tạm dừng/chạy tiếp cho slide (giữ US-24); slide chỉ được thêm model dự phòng + làm lại bằng `REEMBED`.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | 2026-12-07 | Tạo mới từ `docs/research/PROMPT-US-24-25.md` (US-25) và số liệu outline sách demo | — |
| 2 | 2026-12-07 | Theo yêu cầu khi duyệt: R-25-9 model embedding dự phòng (`gemini-embedding-2`, 768 chiều) khi model chính hết hạn mức, kèm `REEMBED` về model chính; R-25-10 hỏi đáp nối tiếp; R-25-11 "Hỏi về mục này" mở hỏi đáp đúng mục. S-25-21..28 | người dùng (2026-12-07, duyệt kèm yêu cầu sửa) |
| 3 | 2026-12-07 | Làm rõ khi viết test (không đổi phạm vi): S-25-4 khi vector dưới ngưỡng tầng 1 thì ngữ cảnh lấy từ nhánh từ khóa (vector dưới ngưỡng là nhiễu, đẩy đoạn tìm được nhờ từ khóa ra khỏi top 5); "mục 6.1" gồm tiểu mục 6.1.x; S-25-3 đếm lời gọi embedding câu hỏi bằng `queryCalls()`; S-25-9 đúng số slide của `alignmentDeck()` (slide 2 khớp, slide 3 Kubernetes). | chờ người dùng xác nhận khi nghiệm thu |
| 4 | 2026-12-07 | Thêm ảnh hưởng tới US-22 S-22-3/S-22-4: câu hỏi thứ hai của kịch bản demo là lượt 2 của cuộc trò chuyện (R-25-10), e2e kiểm `qa-answer` của lượt mới nhất. Không đổi hành vi US-25. | chờ người dùng xác nhận khi nghiệm thu |
