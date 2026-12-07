---
id: US-24
title: Nạp giáo trình bền, chạy tiếp được, có cache
sprint: v1.1 (sau S3)
status: approved     # draft → review → approved
version: 4
owner: Claude
reviewer: người dùng (chủ dự án)
priority: Must
depends_on: US-01 (nạp giáo trình), US-02 (slide dùng chung Embedder)
---

# US-24 — Nạp giáo trình bền, chạy tiếp được, có cache

## Bối cảnh
Là sinh viên, tôi muốn tải giáo trình nặng (sách Goodrich 738 trang, 864 đoạn) mà **không bao giờ hỏng giữa chừng** vì hạn mức Gemini miễn phí, **không phải trả giá hai lần** cho cùng một cuốn sách, và thấy rõ hệ thống đang làm gì / đang chờ gì.

**Bằng chứng lỗi thật (log backend 2026-12-07):**
- Job 1: tải sách lúc 02:20 UTC, chạy 20 phút 24 giây rồi `FAILED` ở 40 %. Không lưu được đoạn nào.
- Job 2: chạy 5 phút 26 giây rồi `FAILED`. Gemini trả `429 RESOURCE_EXHAUSTED` với `quotaId = EmbedContentRequestsPerDayPerProjectPerModel-FreeTier`, `limit: 1000` và `RetryInfo.retryDelay = "17815s"` (≈ 4 giờ 57 phút, tức tới 00:00 giờ Pacific = 15:00 giờ Việt Nam). Đây là hạn mức **ngày**, chưa phải hạn mức phút.
- Mỗi lô bị gọi lại tới 24 lần: LangChain4j tự thử lại 3 lần, nhân với 5 lần chờ cố định 60 giây của `Embedder`. Log ghi 54 dòng "A retriable exception occurred".
- Hạn mức 1.000 đoạn/ngày trong khi sách cần 864 đoạn. Như vậy mỗi ngày chỉ nạp trọn được **một lần**, và mỗi lần nạp hỏng đều đốt hạn mức của lần sau.

Nguyên nhân và các kỹ thuật được phân tích trong `docs/research/Tăng tốc nạp giáo trình nặng.md` (nhóm A + B1 + B2). US-25 sẽ làm tiếp phần "dùng được ngay" (B3, B4, A3).

**Cách demo khi xong:**
1. Tải sách khi hạn mức ngày đã hết. Tài liệu chuyển sang **Đang hoàn tất**, mục lục mở được, và có dòng "tự chạy tiếp lúc 15:01 (giờ Việt Nam)". Không còn báo lỗi.
2. Khởi động lại backend giữa lúc đang tạo chỉ mục. Job tự chạy tiếp từ đoạn đang dở, không đọc lại PDF.
3. Tải lại đúng file đó vào một môn khác. Sách sẵn sàng sau vài giây, với 0 lời gọi Gemini.

**Ràng buộc:** chỉ dùng Gemini free tier; giữ `gemini-embedding-001`, 768 chiều; không đề xuất trả phí; không gọi Gemini thật trong test; không sửa ngưỡng trong `eval/thresholds.yaml`; migration phải chạy được trên dump demo đang có (`backups/S3.sql.gz`).

## Requirement
- **R-24-1 (trạng thái từng đoạn):** Mỗi đoạn PHẢI có `embed_status ∈ {PENDING, DONE, FAILED}`, `embed_attempts` và `embed_error`. Đoạn được lưu (kèm `tsv`, `embedding = NULL`, `PENDING`) ngay sau bước chia đoạn, **trước khi** gọi embedding. Vector được ghi sau, cùng lúc với việc chuyển sang `DONE`.
- **R-24-2 (chạy tiếp):** Khi job nạp dừng giữa chừng (lỗi, tạm dừng, hoặc backend khởi động lại), lần chạy sau PHẢI chỉ embed các đoạn chưa `DONE`, không đọc lại PDF, không embed lại đoạn `DONE`. Hàng đợi lưu trong Postgres. Hai worker không bao giờ nhận cùng một đoạn.
- **R-24-3 (thử lại đúng cách):** Lỗi 429, 5xx (500/502/503/504) và hết thời gian chờ PHẢI được thử lại với backoff mũ có jitter (2 → 4 → 8 → 16 → 32 → 60 → 60 … giây, jitter ±20 %). Thời gian chờ thực tế là `max(backoff, RetryInfo.retryDelay / Retry-After)`. Bỏ kiểu chờ cố định 60 giây. Lỗi 400 PHẢI đánh `FAILED` đúng đoạn gây lỗi. Lỗi 401/403 PHẢI đánh `FAILED` các đoạn trong lô đang gọi và dừng job. Hai loại này không được thử lại tự động.
- **R-24-4 (hết hạn mức ngày):** Hết hạn mức ngày (429 có `quotaId` chứa `PerDay`, hoặc `retryDelay` > 300 giây, hoặc 429 liên tiếp 8 lần) PHẢI KHÔNG làm hỏng tài liệu. Tài liệu chuyển sang trạng thái mới `PARTIAL`, job chuyển sang `PAUSED` kèm giờ chạy tiếp. Job tự chạy tiếp khi tới giờ đó, và người dùng có nút "Chạy tiếp ngay". Ngoài ra, nếu Gemini quá tải (5xx) liên tục 15 phút thì job cũng tạm dừng 15 phút, chứ không hỏng.
- **R-24-5 (cache theo mã băm):** Hệ thống PHẢI (a) lưu SHA-256 của nội dung PDF. Khi tải lại cùng file, kể cả ở môn khác, và chữ ký chỉ mục trùng, hệ thống sao chép mục lục, đoạn và vector sẵn có mà không gọi Gemini. Hệ thống PHẢI (b) có bảng `embedding_cache` với khóa `sha256(model | dimension | task_type | text)` dùng chung cho mọi tài liệu. Đổi model hoặc số chiều thì cả hai cache PHẢI tự trượt.
- **R-24-6 (lô + chuẩn hóa):** Lô embedding PHẢI có tối đa 100 đoạn (mặc định mới của `EMBEDDING_BATCH_SIZE`) và đồng thời không vượt ngân sách token/phút và đoạn/phút của `EmbeddingRateLimiter`. Vector 768 chiều PHẢI được chuẩn hóa L2 trước khi lưu vào `chunk` và `embedding_cache`.
- **R-24-7 (tải lên):** Giới hạn tải lên PHẢI ≥ 60 MB ở cả 3 tầng (Spring, proxy Next.js, Caddy). Lệnh tải lên PHẢI trả 202 ngay sau khi lưu tệp và tính mã băm. Tiến độ lấy qua job.
- **R-24-8 (tiến độ):** Job PHẢI trả số đoạn đã có chỉ mục, tổng số đoạn, số đoạn lỗi, lý do đang chờ (`RATE_LIMIT`, `OVERLOADED` hoặc `DAILY_QUOTA`), giờ chạy tiếp và số lời gọi Gemini. Giao diện hiện "Đã tạo chỉ mục x/864 đoạn" và lý do đang chờ.
- **R-24-10 (báo phần đã xong và phần dùng được):** Khi job nạp hỏng hoặc tạm dừng giữa chừng mà đã lưu được đoạn (tài liệu `FAILED` có đoạn, hoặc `PARTIAL`), hệ thống PHẢI cho người dùng biết những gì đã giữ lại: số đoạn đã có chỉ mục, chỉ mục liên tục từ đầu sách tới trang in nào, bao nhiêu chương đã đầy đủ, mục nào trong mục lục còn chờ. Hệ thống cũng PHẢI liệt kê tính năng nào dùng được ngay và tính năng nào chưa dùng được (kèm lý do). Danh sách tính năng do backend tính, để US-25 chỉ cần đổi luật mở tính năng mà không phải sửa giao diện.
- **R-24-9 (đo trước–sau):** Số đo trước và sau PHẢI được ghi vào `docs/sprints/v1.1/US-24-SO-DO.md`: thời gian nạp lần đầu, thời gian nạp lại cùng file, số lời gọi Gemini, và job có hỏng hay không khi giả lập 503 liên tục 3 phút. Không sửa `eval/thresholds.yaml`.

## Scenario

Quy ước chung cho test: `FakeEmbeddingModel` (và lớp giả có kịch bản lỗi `ScriptedEmbeddingModel` trong `src/test`) đếm số lần gọi `embedAll`. Đồng hồ và hàm ngủ được tiêm vào (`AppClock`), nên test không phải chờ thật. Fixture `FixturePdfFactory.noBookmarks(n)` tạo n trang, ký hiệu số đoạn sinh ra là N.

### R-24-1 — Trạng thái từng đoạn

#### S-24-1 (R-24-1) — Đoạn được lưu trước khi có vector
- **Given** fixture `uniqueBook(tag, 25)` (25 trang, 3 mục cấp 1, 5 đoạn, nội dung riêng cho mỗi test để không trúng cache). `FakeEmbeddingModel` bị chặn ở lần gọi đầu bằng latch.
- **When** tải lên làm MAIN và chờ job tới stage `"Tạo chỉ mục"`
- **Then** DB có N đoạn của tài liệu, tất cả `embed_status='PENDING'`, `embedding IS NULL`, `tsv IS NOT NULL`, `embed_attempts=0`. `GET /api/documents/{id}/toc` trả 200 với 3 mục cấp 1. Sau khi mở latch: job `DONE`, tất cả đoạn `DONE` với `embedding IS NOT NULL` và `embed_attempts=1`.

#### S-24-2 (R-24-1, R-24-6) — Migration V6 chạy được trên DB đã có dữ liệu
- **Given** DB đã migrate tới V5 (Flyway `target=5`), có 1 tài liệu MAIN `READY` với 3 đoạn có vector (độ dài vector = 3, chưa chuẩn hóa) và 1 đoạn `embedding IS NULL`
- **When** migrate tới V6
- **Then** 3 đoạn có vector có `embed_status='DONE'`, đoạn không có vector có `PENDING`. Mọi vector có ‖v‖₂ = 1 ± 1e-6, và cosine giữa từng cặp đoạn giữ nguyên (sai số ≤ 1e-6). Tài liệu vẫn `READY`, `index_signature` được đặt. `embedding_cache` có 3 dòng với khóa đúng công thức ở S-24-22. Dump demo `backups/S3.sql.gz` khôi phục rồi migrate V6 không lỗi (kiểm tay, ghi vào SO-DO).

### R-24-2 — Chạy tiếp

#### S-24-3 (R-24-2) — Job hỏng giữa chừng, lần chạy lại chỉ embed phần thiếu
- **Given** tài liệu có N đoạn với batch 4. Đoạn của 2 lô đầu đã `DONE`. Lô thứ 3 gặp 401 (`AuthenticationException`), làm job `FAILED`.
- **When** `POST /api/jobs/{id}/retry` (sau khi fake trở lại bình thường)
- **Then** job `DONE`. Fake chỉ nhận đúng các văn bản của đoạn chưa `DONE` (N − 8 văn bản, không văn bản nào trùng 8 đoạn đầu). Id của các section và đoạn không đổi, chứng tỏ không đọc lại PDF. `embed_attempts` của 8 đoạn đầu vẫn là 1.

#### S-24-4 (R-24-2) — Backend khởi động lại khi đang tạo chỉ mục
- **Given** job `INGEST` ở trạng thái `RUNNING`, tài liệu có 10 đoạn `DONE` và N − 10 đoạn `PENDING` (dựng thẳng trong DB). Cùng lúc có một job `ALIGN` và một job `INGEST_SLIDES` cũng đang `RUNNING`.
- **When** phát `ApplicationReadyEvent` (khởi động lại)
- **Then** job `INGEST` được đưa lại hàng đợi rồi `DONE`, chỉ N − 10 văn bản được gửi tới embedding, tài liệu `READY`. Job `ALIGN` và `INGEST_SLIDES` vẫn `FAILED` với thông điệp cũ "Máy chủ khởi động lại khi đang xử lý. Hãy bấm Chạy lại." (không đổi so với US-01/US-02). Job `INGEST` bị dừng trước khi lưu xong đoạn (chưa có đoạn nào) được chạy lại từ đầu: đọc PDF lại, không có section trùng lặp.

#### S-24-5 (R-24-2) — Hai worker không nhận cùng một đoạn
- **Given** tài liệu có 200 đoạn `PENDING`
- **When** hai luồng cùng gọi `EmbeddingQueue.claim(documentId, 100)` một lúc (`FOR UPDATE SKIP LOCKED`)
- **Then** mỗi luồng nhận 100 đoạn, giao của hai tập rỗng, hợp của hai tập là đủ 200. Mỗi đoạn được nhận có `embed_lease_until` = now + 10 phút.

#### S-24-6 (R-24-2) — Đoạn bị "giữ" bởi worker đã chết được nhận lại khi hết hạn giữ
- **Given** 5 đoạn `PENDING` có `embed_lease_until` = now − 1 giây, và 5 đoạn khác có `embed_lease_until` = now + 5 phút
- **When** gọi `claim(documentId, 100)`
- **Then** chỉ nhận 5 đoạn đã hết hạn giữ.

#### S-24-7 (R-24-2) — Chạy lại job FAILED khi chưa có đoạn nào thì chạy lại từ đầu như cũ
- **Given** `broken.pdf` (S-01-5): job `FAILED`, tài liệu chưa có đoạn nào
- **When** `POST /api/jobs/{id}/retry`
- **Then** hành vi giữ đúng như S-01-5: đọc PDF lại, rồi `FAILED` với thông điệp PDF hỏng.

### R-24-3 — Thử lại đúng cách

#### S-24-8 (R-24-3) — Backoff mũ có jitter, trần 60 giây
- **Given** `BackoffPolicy(initial=2 s, max=60 s, jitter=0.2)` với `Random` cố định hạt giống
- **When** lần lượt lấy thời gian chờ cho lần thử thứ 1..8
- **Then** giá trị danh nghĩa là 2, 4, 8, 16, 32, 60, 60, 60 giây. Mỗi giá trị thực tế nằm trong [0,8 × danh nghĩa; 1,2 × danh nghĩa] nhưng không vượt 60 giây. Bộ đếm về 0 sau một lần gọi thành công.

#### S-24-9 (R-24-3) — Đọc RetryInfo / Retry-After
- **Given** `RateLimitException` có nội dung là JSON lỗi thật của Gemini (rút gọn từ log 2026-12-07), trong đó `"retryDelay": "34s"` và `quotaId` là loại theo phút
- **When** `Embedder` xử lý lỗi ở lần thử thứ 1
- **Then** thời gian chờ là `max(2 s ± 20 %, 34 s)` = 34 giây (đọc qua đồng hồ giả), sau đó thử lại. Lỗi có dòng "Please retry in 1m5.5s" mà không có `retryDelay` thì cho 65,5 giây. Header `Retry-After: 12` trong `HttpException` thì cho `max(backoff, 12 s)`.

#### S-24-10 (R-24-3) — 400 làm FAILED đúng đoạn gây lỗi
- **Given** lô 4 đoạn, trong đó fake ném `InvalidRequestException` (400) cho mọi lô có chứa văn bản `"POISON"`, và đoạn thứ 3 chứa văn bản đó
- **When** worker xử lý lô
- **Then** lô được chia thành các lời gọi 1 đoạn. Đoạn 3 có `FAILED`, `embed_error` bắt đầu bằng `"400"`, `embed_attempts=2`. 3 đoạn còn lại `DONE` với `embed_attempts=2`. Không lời gọi nào lặp lại đoạn 3 sau đó. Khi job kết thúc: job `DONE`, tài liệu `PARTIAL`, `failedChunks=1`, stage `"Xong — 1 đoạn chưa tạo được chỉ mục"`.

#### S-24-11 (R-24-3) — 401/403 hoặc chưa cấu hình khóa thì dừng job, không thử lại
- **Given** lô thứ 2 gặp `AuthenticationException` (403)
- **When** worker xử lý
- **Then** (giao diện xem S-24-32) các đoạn của lô 2 có `FAILED` và `embed_error` bắt đầu bằng `"403"`. Các lô sau vẫn `PENDING`, chưa gọi. Job `FAILED` với `error = "Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại."`, tài liệu `PARTIAL` (từ v4 theo US-25 R-25-1: đã lưu đoạn thì tài liệu vẫn dùng được; trước v4 là `FAILED`). Không có lời gọi thứ hai cho lô 2. Với `AiNotConfiguredException`, thông điệp giữ như cũ (`AiErrors.ingestMessage`). Bấm Chạy lại sẽ embed cả các đoạn `FAILED` lẫn `PENDING`.

#### S-24-12 (R-24-3, R-24-9) — 503 liên tục 3 phút không làm hỏng job
- **Given** fake ném `InternalServerException("503 UNAVAILABLE")` liên tục trong 180 giây theo đồng hồ giả, kể từ lô thứ 2
- **When** job chạy
- **Then** job không bao giờ `FAILED`. Trong lúc chờ, `GET /api/jobs/{id}` trả `waitReason="OVERLOADED"` và `stage` có dạng `"Gemini đang quá tải (503) — thử lại sau 16 giây"`. Khi hết 180 giây job `DONE`, tài liệu `READY`. `apiCalls` = số lô + số lần lỗi, trong đó số lần lỗi ≤ 10 (dãy chờ danh nghĩa 2+4+8+16+32+60+60 = 182 giây phủ được 180 giây). Test ghi số này ra để chép vào SO-DO.

#### S-24-13 (R-24-4) — 5xx liên tục 15 phút thì tạm dừng 15 phút, không hỏng
- **Given** fake ném 503 vô hạn, đồng hồ giả
- **When** tổng thời gian lỗi liên tiếp vượt 15 phút
- **Then** job `PAUSED`, `waitReason="OVERLOADED"`, `resumeAt` = now + 15 phút, tài liệu `PARTIAL`, `error = null`.

### R-24-4 — Hết hạn mức ngày

#### S-24-14 (R-24-4) — 429 hạn mức ngày (quotaId PerDay) thì tạm dừng, không hỏng
- **Given** đồng hồ giả lúc `2026-12-07T03:03:03Z`, batch 4. Lô 1 và 2 `DONE`. Lô 3 nhận đúng JSON 429 thật: `quotaId = "EmbedContentRequestsPerDayPerProjectPerModel-FreeTier"`, `retryDelay = "17815s"`.
- **When** worker xử lý lô 3
- **Then** chỉ có **1** lời gọi cho lô 3, không backoff. Job `PAUSED`, `waitReason="DAILY_QUOTA"`, `resumeAt = 2026-12-07T08:00:58Z` (now + 17815 s + 60 s dự phòng), `error=null`. Tài liệu `PARTIAL`. 8 đoạn `DONE` giữ nguyên, các đoạn còn lại `PENDING` với `embed_attempts` không vượt 1. `stage = "Hết hạn mức ngày của Gemini — tự chạy tiếp lúc 15:01 07/12 (giờ Việt Nam)"` (giờ làm tròn lên phút, múi `Asia/Ho_Chi_Minh`).

#### S-24-15 (R-24-4) — 429 lặp 8 lần không rõ loại thì coi là hết hạn mức ngày
- **Given** fake ném `RateLimitException("429 RESOURCE_EXHAUSTED")` (không có quotaId, không có retryDelay) liên tục. Đồng hồ giả lúc `2026-12-07T03:03:03Z`.
- **When** worker thử lại tới lần 429 thứ 8 liên tiếp (đã chờ 2+4+8+16+32+60+60 giây)
- **Then** job `PAUSED`, `waitReason="DAILY_QUOTA"`, `resumeAt` = 00:00 kế tiếp theo giờ `America/Los_Angeles` + 60 giây = `2026-12-07T08:01:00Z` (15:01 giờ Việt Nam). Trong 7 lần chờ trước đó, `waitReason="RATE_LIMIT"` và `stage` có dạng `"Chờ hạn mức Gemini (429) — thử lại sau 8 giây"`.

#### S-24-16 (R-24-4) — Cổng hạn mức ngày dùng chung: job khác không đốt thêm lời gọi
- **Given** tài liệu A vừa `PAUSED` vì `DAILY_QUOTA` với `resumeAt = T`
- **When** tải tài liệu B (khác nội dung) trước thời điểm T
- **Then** B đọc PDF và lưu đoạn bình thường, rồi `PAUSED` với `DAILY_QUOTA` và cùng `resumeAt = T`, không gọi embedding lần nào (`apiCalls = 0`). Mục lục của B mở được.

#### S-24-17 (R-24-4) — Tới giờ thì tự chạy tiếp
- **Given** job `PAUSED` với `resumeAt = T` và fake đã bình thường
- **When** đồng hồ giả qua T và `ResumeScheduler.tick()` chạy (lịch thật: mỗi 60 giây)
- **Then** job chuyển `PENDING` → `RUNNING` → `DONE`, tài liệu `READY`. Chỉ các đoạn chưa `DONE` được embed. Gọi `tick()` khi chưa tới T thì không làm gì.

#### S-24-18 (R-24-4) — API "Chạy tiếp ngay"
- **Given** lần lượt: (a) job `PAUSED`, (b) job `DONE` với tài liệu `PARTIAL` có 1 đoạn `FAILED`, (c) job `DONE` với tài liệu `READY`, (d) job `RUNNING`
- **When** `POST /api/jobs/{id}/resume`
- **Then** (a) 202: job `PENDING`/`RUNNING`, cổng hạn mức ngày được mở để thử một lần. Nếu vẫn hết hạn mức thì lại `PAUSED` sau đúng 1 lời gọi. (b) 202: embed lại đoạn `FAILED`. (c) và (d) 409 `{"code":"JOB_NOT_RESUMABLE","message":"Không có phần nào cần chạy tiếp."}`. Job không tồn tại thì 404 `JOB_NOT_FOUND`.

#### S-24-19 (R-24-4, R-24-8) — Giao diện khi tài liệu PARTIAL
- **Given** API giả trả `mainDocument.status="PARTIAL"` và job `{status:"PAUSED", waitReason:"DAILY_QUOTA", resumeAt:"2026-12-07T08:01:00Z", embeddedChunks:432, totalChunks:864}`
- **When** mở `/courses/{id}`
- **Then** `document-partial` (lớp `notice-info`) hiện "Đang hoàn tất: đã tạo chỉ mục 432/864 đoạn. Phần còn lại tự chạy sau khi hạn mức Gemini reset lúc 15:01 07/12 (giờ Việt Nam)." Nút `resume-button` "Chạy tiếp ngay" có mặt. `toc-tree` hiện mục lục. Không có `job-error`. Bấm nút thì gọi `POST /api/jobs/{id}/resume` và hiện `job-progress`. Thẻ môn ở `/courses` có nhãn `pill-tag tag-info` "Dùng được — đang hoàn tất x%" (v4, theo US-25 S-25-18). Với `waitReason="OVERLOADED"`, câu thứ hai là "Gemini đang quá tải, tự chạy tiếp lúc HH:mm dd/MM (giờ Việt Nam).". Với job `DONE` và `failedChunks=1`, câu là "Đang hoàn tất: 1 đoạn chưa tạo được chỉ mục." và nút "Chạy tiếp ngay" vẫn có.

### R-24-5 — Cache theo mã băm

#### S-24-20 (R-24-5) — Tải lại cùng file ở môn khác thì dùng lại chỉ mục, 0 lời gọi Gemini
- **Given** môn A có tài liệu `READY` tạo từ `noBookmarks(5)` (bytes B). Đã ghi lại bộ đếm `embedAll` của fake.
- **When** tải đúng bytes B (tên tệp khác) vào môn B
- **Then** job `DONE` với `stage="Dùng lại chỉ mục có sẵn"` và `apiCalls=0`. Bộ đếm `embedAll` không tăng. Tài liệu B `READY`, có `content_sha256` = SHA-256(B), cùng số section, cùng `(number, title, printedPage)`, cùng số đoạn, và vector của từng đoạn bằng vector của đoạn tương ứng bên A. Id section và đoạn là id mới. Xóa môn A sau đó thì tài liệu B không đổi. Trong test, thời gian từ lúc tải tới `DONE` ≤ 5 giây.

#### S-24-21 (R-24-5) — Bản nguồn đang PARTIAL vẫn dùng lại được
- **Given** tài liệu A `PARTIAL` (8/N đoạn `DONE`, phần còn lại `PENDING`, job `PAUSED`)
- **When** tải đúng bytes đó vào môn B khi fake đã bình thường
- **Then** B sao chép 8 vector có sẵn, rồi chỉ embed N − 8 văn bản còn lại, và các văn bản đó được ghi vào cache. B `READY`. Tài liệu nguồn đang `PROCESSING` (job `RUNNING`) thì **không** được dùng làm nguồn. Khi đó B tự đọc PDF và dựa vào cache theo đoạn.

#### S-24-22 (R-24-5) — Cache theo đoạn dùng chung mọi tài liệu
- **Given** PDF X và PDF Y khác nhau, có 3 đoạn văn bản giống hệt nhau. X đã `READY`.
- **When** nạp Y
- **Then** fake chỉ nhận các văn bản của Y chưa có trong cache (ít hơn 3 văn bản so với tổng số đoạn của Y). Mỗi văn bản mới có đúng 1 dòng trong `embedding_cache`, với `key = hex(sha256(utf8("gemini-embedding-001|768|NONE|" + text)))`, `model`, `dim` và `task_type = 'NONE'` (hiện chưa đặt task type). Văn bản dùng để băm và để gửi đi là `chunk.text` đã làm sạch NUL.

#### S-24-23 (R-24-5) — Đổi model hoặc số chiều thì cache tự trượt
- **Given** cache có văn bản "stack push pop" với model `gemini-embedding-001`, chiều 768
- **When** tính khóa với (a) model `gemini-embedding-002`, chiều 768, và (b) model `gemini-embedding-001`, chiều 1536 (test đơn vị `EmbeddingCacheKey`). Chạy thêm một test contract với `app.ai.embedding-model=test-model-b` để nạp lại cùng PDF đã `READY`.
- **Then** (a) và (b) cho khóa khác nhau và khác khóa gốc. Trong test contract: không dùng lại chỉ mục cấp file vì `index_signature` khác, không trúng cache cấp đoạn, và fake được gọi cho mọi đoạn.

### R-24-6 — Lô + chuẩn hóa

#### S-24-24 (R-24-6) — Lô cắt theo ngân sách token/phút, tối đa 100 đoạn
- **Given** `EMBEDDING_BATCH_SIZE=100`, `EMBEDDING_TPM=27000`, `EMBEDDING_RPM=90`
- **When** `EmbeddingBatcher` chia: (a) 864 đoạn × 400 từ (ước lượng 560 token mỗi đoạn), (b) 200 đoạn × 50 từ (70 token), (c) 250 đoạn × 50 từ khi TPM = RPM = 10⁸
- **Then** (a) mỗi lô 48 đoạn (48 × 560 = 26 880 ≤ 27 000), tổng 18 lô. (b) mỗi lô 90 đoạn (bị RPM chặn). (c) các lô 100, 100, 50. Một đoạn đơn lẻ vượt TPM vẫn thành một lô riêng, không treo.

#### S-24-25 (R-24-6) — Vector được chuẩn hóa L2 trước khi lưu
- **Given** fake trả vector có ‖v‖₂ = 3 (lớp `ScaledEmbeddingModel` trong test)
- **When** nạp `noBookmarks(2)`
- **Then** mọi `chunk.embedding` và `embedding_cache.embedding` có ‖v‖₂ = 1 ± 1e-5. Fake trả vector toàn 0 cho một đoạn thì đoạn đó `FAILED` với `embed_error = "vector rỗng"`, không ghi vào cache.

### R-24-7 — Tải lên

#### S-24-26 (R-24-7) — 202 ngay, có mã băm, giới hạn ≥ 60 MB
- **Given** fake embedding bị chặn bằng latch
- **When** tải `noBookmarks(5)` làm MAIN
- **Then** phản hồi 202 trả về trước khi latch mở, trong vòng 2 giây; trạng thái tài liệu lúc đó là `PROCESSING` hoặc `PARTIAL` (từ v4: US-25 chuyển `PARTIAL` ngay khi lưu đoạn xong, PDF nhỏ có thể xong trước khi test đọc). `document.content_sha256` = SHA-256 của bytes (tính trong lúc ghi tệp, chỉ đọc một lượt). Cấu hình giữ nguyên: Spring `max-file-size: 100MB` / `max-request-size: 101MB`, Next `proxyClientMaxBodySize: "101mb"`, Caddy `max_size 101MB`. Cả ba đều ≥ 60 MB và S-01-3 đã kiểm biên 100 MB. Sách demo (10 420 464 byte) đi qua cả 3 tầng (kiểm tay trên Docker, ghi vào SO-DO).

### R-24-8 — Tiến độ

#### S-24-27 (R-24-8) — Hợp đồng job mở rộng
- **Given** job nạp N đoạn với batch 4
- **When** poll `GET /api/jobs/{id}` cho tới khi xong
- **Then** mỗi phản hồi có thêm `embeddedChunks`, `totalChunks`, `failedChunks`, `waitReason` (null, `RATE_LIMIT`, `OVERLOADED` hoặc `DAILY_QUOTA`), `resumeAt` (ISO-8601 UTC hoặc null) và `apiCalls`. `embeddedChunks` không giảm. Ở bước tạo chỉ mục, `progress = 40 + floor(60 × embedded / total)` và `stage = "Đã tạo chỉ mục x/N đoạn"`. Các trường cũ (`id, documentId, status, progress, stage, error`) giữ nguyên ý nghĩa. `DocumentSummary.status` có thêm giá trị `PARTIAL`.

#### S-24-28 (R-24-8) — Giao diện tiến độ và lý do chờ
- **Given** API giả trả job `RUNNING` `{progress:70, embeddedChunks:432, totalChunks:864, waitReason:null}`, sau đó `{waitReason:"RATE_LIMIT"}`, rồi `{waitReason:"OVERLOADED"}`
- **When** mở trang môn
- **Then** `job-status` vẫn là "Đang xử lý giáo trình… 70%" (không đổi S-01-L), `job-detail` hiện "Đã tạo chỉ mục 432/864 đoạn". `job-wait` (lớp `notice-warning`, `aria-live="polite"`) lần lượt hiện "Đang chờ hạn mức Gemini (429), hệ thống tự thử lại." và "Gemini đang quá tải (503), hệ thống tự thử lại.". Khi `waitReason=null` thì không có `job-wait`. Khi `totalChunks=0` (đang đọc PDF) thì không có `job-detail`.

### R-24-10 — Báo phần đã xong và phần dùng được

#### S-24-30 (R-24-10) — API độ phủ chỉ mục
- **Given** sách có 22 chương (cấp 1) và 864 đoạn, xếp theo `ord`. Các đoạn có `ord` 0–431 đều `DONE`, trong đó đoạn cuối (`ord` 431) có trang in 226 và là đoạn cuối của chương 5. Đoạn `ord` 432 là `PENDING`. Riêng đoạn `ord` 500 `DONE` lẻ, nằm ở chương 7. Trang in lớn nhất của sách là 720.
- **When** `GET /api/documents/{id}/coverage`
- **Then** 200 trả về `{documentId, status, embeddedChunks:433, totalChunks:864, failedChunks:0, indexedThroughPrintedPage:226, lastPrintedPage:720, chaptersComplete:5, chaptersTotal:22, features:[…]}`. `indexedThroughPrintedPage` là trang in của đoạn cuối trong dãy `DONE` liên tục tính từ `ord` nhỏ nhất. Nếu đoạn đầu tiên chưa `DONE` thì giá trị này là `null`. Mỗi phần tử của `features` có dạng `{key, label, available, reason}`, gồm đúng 5 khóa theo thứ tự:
  - `TOC` "Mục lục và trang của từng tiểu mục": `available=true`
  - `QA` "Hỏi đáp có trích dẫn", `ALIGN` "Đối chiếu slide ↔ sách", `DISCREPANCY` "Rà soát chỗ slide lệch sách", `STUDY_PATH` "Lộ trình ôn": `available=false`, `reason="Cần chỉ mục đầy đủ — tự mở khi tạo chỉ mục xong."` (luật của US-24; US-25 sẽ đổi).

  Khi tài liệu `READY` thì cả 5 khóa `available=true`, `reason=null`. Khi tài liệu chưa có đoạn nào (`totalChunks=0`, ví dụ PDF hỏng) thì `TOC` cũng `available=false`. Tài liệu không tồn tại thì 404 `DOCUMENT_NOT_FOUND`.

#### S-24-31 (R-24-10) — Mục lục đánh dấu mục còn chờ chỉ mục
- **Given** tài liệu như S-24-30
- **When** `GET /api/documents/{id}/toc`
- **Then** mỗi `TocSection` có thêm `indexState`: `DONE` (mọi đoạn của mục và các mục con đều `DONE`), `PARTIAL` (có cả `DONE` lẫn chưa `DONE`), `PENDING` (chưa đoạn nào `DONE`), hoặc `NONE` (mục không có đoạn nào). Chương 1–5 là `DONE`, chương 7 là `PARTIAL`, chương 6 là `PENDING`. Giao diện: khi tài liệu chưa `READY`, mỗi `toc-item` có `data-index-state`. Mục `PENDING`/`PARTIAL` có thêm chữ nhỏ `toc-index-pending` (`text-xs text-muted`) "chờ chỉ mục". Khi tài liệu `READY` thì không hiện chữ này.

#### S-24-32 (R-24-10) — Thông báo khi job hỏng giữa chừng hoặc tạm dừng
- **Given** API giả trả (a) tài liệu `FAILED`, job `FAILED` với `error` 401/403 (S-24-11), độ phủ như S-24-30; (b) tài liệu `PARTIAL`, job `PAUSED` `DAILY_QUOTA` (S-24-19); (c) tài liệu `FAILED` do PDF hỏng, `totalChunks=0`
- **When** mở `/courses/{id}`
- **Then** ở (a) và (b), dưới `job-error` hoặc `document-partial` có khối `index-coverage` (`notice-info t-body-sm`) với nội dung "Phần đã xử lý được giữ lại: đã tạo chỉ mục 433/864 đoạn, liên tục từ đầu sách tới trang 226 (5/22 chương đầy đủ). Bấm Chạy lại/Chạy tiếp ngay sẽ chỉ làm tiếp phần còn thiếu." (khi `indexedThroughPrintedPage=null` thì bỏ vế "liên tục…"). Kèm theo là danh sách `coverage-features`: mỗi mục `coverage-feature` có `data-key` và `data-available`, chia hai nhóm "Dùng được ngay:" (`TOC`) và "Chưa dùng được:" (4 tính năng còn lại, kèm `reason`). `toc-tree` hiện mục lục với dấu "chờ chỉ mục" (S-24-31). Nút "Chạy lại" ở (a) và "Chạy tiếp ngay" ở (b) vẫn có. Ở (c) **không** có `index-coverage` và không có mục lục; hành vi giữ như S-01-5.

### R-24-9 — Đo trước–sau

#### S-24-29 (R-24-9) — Bảng số đo
- **Given** số đo trước: seed ngày 2026-12-03 mất 1.032 giây; ngày 2026-12-07 có 2 lần `FAILED` (20 phút 24 giây và 5 phút 26 giây, 0 đoạn được lưu) với tối đa 24 lời gọi mỗi lô hỏng
- **When** đo sau khi xong US-24: (1) S-24-12 ghi `apiCalls` và kết quả "không hỏng"; (2) nạp lần đầu sách thật trên Docker dev khi cache trống, chạy sau 15:00 giờ Việt Nam (CẦN HẠN MỨC NGÀY; nếu bị `PAUSED` thì ghi tổng thời gian kể cả lúc tạm dừng); (3) tải lại cùng file vào môn khác
- **Then** `docs/sprints/v1.1/US-24-SO-DO.md` có bảng gồm các cột: thời gian lần đầu, thời gian nạp lại (mục tiêu ≤ 10 giây), số lời gọi Gemini mỗi lần (mục tiêu nạp lại = 0), hỏng hay không khi 503 kéo dài 3 phút. Bảng ghi ngày đo và commit. Không sửa `eval/thresholds.yaml`.

### Trạng thái bắt buộc
- **S-24-E (rỗng):** PDF có trang nhưng không có chữ (`FixturePdfFactory.blankPages(3)`) cho 0 đoạn. Khi đó job `DONE`, tài liệu `READY`, `totalChunks=0`, `apiCalls=0`, giao diện không hiện `job-detail`. Lần nạp đầu tiên khi `embedding_cache` rỗng thì mọi đoạn đều trượt cache, không lỗi.
- **S-24-L (đang tải):** S-24-27 và S-24-28. Trong lúc chờ backoff, job vẫn `RUNNING` (không `FAILED`) và thanh tiến độ không lùi.
- **S-24-X (lỗi):** S-24-10 (400), S-24-11 (401/403, chưa cấu hình khóa), S-24-7 (PDF hỏng). Job hỏng mà đã lưu được đoạn thì báo phần đã giữ lại và tính năng nào dùng được (S-24-32). Hết hạn mức Gemini KHÔNG còn là lỗi, mà là `PARTIAL` (S-24-14, S-24-15). `POST /resume` sai trạng thái trả 409 (S-24-18).
- **S-24-B (biên):** Tài liệu bị thay thế (`replace=true`) hoặc bị xóa khi worker đang giữ lô: lần ghi vector không ảnh hưởng dòng nào, worker dừng không lỗi, không có job mồ côi `RUNNING` (contract test). Lô cuối có ít hơn batch (N mod 4 ≠ 0) thì vẫn đủ N đoạn `DONE`. Khi `resumeAt` rơi vào ngày đổi giờ mùa hè ở Pacific, phép tính dùng `ZoneId America/Los_Angeles` (test đơn vị với ngày 2026-03-08). Đoạn có `embed_attempts` ≥ 5 vì lỗi tạm thời qua nhiều lần chạy thì vẫn `PENDING`: tạm dừng không bao giờ biến đoạn thành `FAILED`, chỉ lỗi 400/401/403/vector rỗng mới làm vậy.

## Ảnh hưởng tới spec đã approved (cần duyệt cùng US-24)
- **US-01 → v6:** **S-01-14** được thay bằng S-24-8, S-24-9, S-24-14 và S-24-15. Phần giới hạn token/phút giữ nguyên. Phần "chờ cố định 60 giây, tối đa 5 lần rồi `FAILED`" bị bỏ. Test `IngestJobContractTest.rateLimitGivesUp` đổi kỳ vọng từ `FAILED` sang `PAUSED`/`PARTIAL` theo S-24-15. Đây là thay đổi hành vi có spec, không phải sửa test để cho qua. Mục "Ngoài phạm vi: tiếp tục job sau khởi động lại" của US-01 được gỡ cho job `INGEST` (S-24-4). `DocumentSummary.status` thêm `PARTIAL`.
- **US-02:** Slide dùng chung `Embedder`, nên được hưởng backoff, RetryInfo, cache theo đoạn và chuẩn hóa. Khi hết hạn mức ngày, slide vẫn `FAILED` (không có `PAUSED`) với thông điệp mới `"Hết hạn mức ngày của Gemini. Bạn bấm Chạy lại sau HH:mm dd/MM (giờ Việt Nam)."`. Spec US-02 ghi chú nhưng không đổi scenario.
- **US-06, US-08, US-12:** Không đổi trong US-24. Tài liệu `PARTIAL` vẫn bị coi là "chưa READY" ở đối chiếu, rà soát lệch và hỏi đáp. US-25 sẽ mở các tính năng này. Chuẩn hóa L2 không làm đổi cosine (`<=>` của pgvector là cosine), nên các ngưỡng 0,60 và 0,68 cùng kết quả eval cũ vẫn giữ giá trị.

## Đo bằng eval (không phải unit test)
- Không thêm chỉ số chất lượng. US-24 không đổi thứ hạng truy hồi: cosine bất biến với chuẩn hóa, và vector lấy từ cache giống hệt vector gốc. Không chạy lại `/rag-eval` và không sửa `eval/thresholds.yaml`. Số đo hiệu năng nằm ở S-24-29.

## Ngoài phạm vi
- Mọi việc của **US-25**: MỞ hỏi đáp, đối chiếu và rà soát lệch khi `PARTIAL`/đang embed (US-24 chỉ dựng API `coverage.features` và giao diện liệt kê tính năng; US-25 đổi luật `available` cho `QA`, `ALIGN`, `DISCREPANCY`, `STUDY_PATH`), thứ tự ưu tiên theo danh sách đọc, bỏ lời nói đầu/mục lục/chỉ mục/tài liệu tham khảo khỏi bước embed, nhãn 3 trạng thái trên thư viện, chế độ eval "chưa có vector". Trong US-24, hàng đợi lấy đoạn theo `ord` (thứ tự trang).
- Đổi model embedding hoặc số chiều; Gemini trả phí; Batch API; Vertex; model local.
- Cache embedding của **truy vấn** (QA, rà soát lệch), vì đó là đường khác với nạp tài liệu.
- Tạm dừng và chạy tiếp cho **slide** (bộ slide nhỏ, vẫn `FAILED` rồi bấm Chạy lại), và dùng lại chỉ mục cấp file cho slide.
- Thư viện db-scheduler (lý do ghi ở plan.md). Nhiều bản backend chạy cùng lúc (lease theo đoạn vẫn đúng, nhưng chỉ kiểm với 2 luồng).
- Nút "Thử lại phần lỗi" riêng: "Chạy tiếp ngay" đã bao gồm việc này.

## Lịch sử thay đổi
| Version | Ngày | Thay đổi | Người duyệt |
|---|---|---|---|
| 1 | 2026-12-07 | Tạo mới từ `docs/research/PROMPT-US-24-25.md` + log lỗi thật 2026-12-07 | người dùng (2026-12-07) |
| 2 | 2026-12-07 | Theo yêu cầu khi duyệt: thêm R-24-10, S-24-30..32 — job hỏng hoặc tạm dừng giữa chừng thì báo phần đã giữ lại (số đoạn, tới trang in nào, số chương đầy đủ, mục còn chờ) và tính năng nào dùng được hay chưa | người dùng (2026-12-07, duyệt kèm yêu cầu sửa) |
| 3 | 2026-12-07 | Sửa chỗ không khớp, hành vi giữ nguyên: fixture của S-24-1 là `uniqueBook(tag, 25)` (3 mục, 5 đoạn) thay cho `noBookmarks(5)`. Test S-24-17 và S-24-B được cô lập khỏi dữ liệu của test khác trong DB dùng chung (job PAUSED/RUNNING giả); assertion giữ nguyên | Claude (ghi lại khi làm xanh; không đổi hành vi) |
| 4 | 2026-12-07 | Theo US-25 v2 (đã duyệt): S-24-11 tài liệu `PARTIAL` thay vì `FAILED`; S-24-26 chấp nhận `PROCESSING` hoặc `PARTIAL`; S-24-30 luật `features` khi `PARTIAL` do US-25 thay (5 tính năng dùng được, có `note`); S-24-19 nhãn thư viện thành "Dùng được — đang hoàn tất x%" | người dùng (duyệt US-25 v2, 2026-12-07) |
