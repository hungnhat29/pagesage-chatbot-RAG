# Prompt cho Claude Code: US-24 (nạp bền, có cache) và US-25 (dùng được ngay, ưu tiên thứ tự)

Dán nguyên khối dưới đây vào Claude Code. Claude Code sẽ dừng 2 lần để chờ duyệt spec.

```
Mục tiêu: nạp giáo trình nặng (docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf,
738 trang, 864 đoạn) KHÔNG còn hỏng vì 429/503 của Gemini free tier, và người dùng dùng được sách
sau 1–2 phút thay vì chờ ~17 phút. Chỉ dùng Gemini miễn phí; KHÔNG đổi mô hình embedding
(giữ gemini-embedding-001, 768 chiều), KHÔNG đề xuất trả phí.

Đọc trước:
- docs/research/Tăng tốc nạp giáo trình nặng.md (nguyên nhân, số liệu, các kỹ thuật)
- backend: ingest/IngestPipeline.java, Embedder.java, EmbeddingRateLimiter.java, IndexRepository.java,
  Chunker.java, job/*, align/SearchRepository.java, align/HybridRanker.java, qa/QaService.java,
  qa/QueryRewriter.java, course/ReadingList*.java, db/migration/V1..V5
- docs/process/SDD-TDD.md, specs/_templates, specs/US-01 (nạp giáo trình gốc)

Làm lần lượt 2 US, mỗi US đi đủ quy trình: /sdd-spec → DỪNG chờ tôi duyệt → nhánh feat/US-xx-…
→ test đỏ (/tdd-cycle, /e2e-from-spec cho phần giao diện) → code xanh → refactor → make test, make e2e
xanh → merge theo quy ước Git trong CLAUDE.md. Test chỉ dùng FakeEmbeddingModel/FakeChatModel;
giả lập 429, 503 và hết hạn mức ngày bằng fake, không gọi Gemini thật.

────────────────────────────────────────
US-24 — Nạp giáo trình bền, chạy tiếp được, có cache
────────────────────────────────────────
Yêu cầu (đưa vào spec thành Scenario có ID):
1. Trạng thái từng đoạn: thêm migration V6 — cột embed_status (PENDING/DONE/FAILED), embed_attempts,
   embed_error cho bảng chunk (hoặc bảng phụ). Đoạn được INSERT trước (embedding NULL, tsv có sẵn),
   embedding cập nhật sau.
2. Chạy tiếp: job nạp lỗi giữa chừng hoặc backend khởi động lại thì lần chạy sau chỉ embed các đoạn
   PENDING/FAILED, không parse lại, không embed lại đoạn DONE. Dùng hàng đợi lưu trong Postgres
   (db-scheduler có starter Spring Boot 3; hoặc bảng job hiện có + heartbeat nếu đơn giản hơn —
   ghi lựa chọn và lý do trong plan.md). Hai worker không được nhận cùng một đoạn (SELECT … FOR UPDATE SKIP LOCKED).
3. Thử lại đúng cách: 429 và 503 đều thử lại với backoff mũ có jitter (ví dụ 2s, 4s, 8s … tối đa 60s),
   đọc Retry-After/RetryInfo nếu Gemini trả về; bỏ kiểu chờ cố định 60s. Lỗi 4xx khác (400, 403) thì
   đánh FAILED đoạn đó, không thử lại vô hạn.
4. Hết hạn mức ngày (429 lặp lại sau N lần): KHÔNG đánh hỏng tài liệu. Tài liệu chuyển sang trạng thái
   mới PARTIAL ("Đang hoàn tất, phần còn lại tự chạy sau khi hạn mức reset ~15h giờ Việt Nam"),
   lịch chạy tiếp tự động; có nút "Chạy tiếp ngay" trên giao diện.
5. Cache theo mã băm:
   - file: SHA-256 nội dung PDF; tải lại cùng file (kể cả ở môn khác) thì sao chép sections + chunks
     + vectors có sẵn, không gọi Gemini, xong trong vài giây.
   - đoạn: bảng embedding_cache(key = sha256(model | dimension | task_type | text), vector) dùng
     chung mọi tài liệu; đoạn trùng thì lấy từ cache.
   - Đổi model/dimension phải tự trượt cache (test riêng cho điều này).
6. Batch: tăng EMBEDDING_BATCH_SIZE mặc định lên 100 (giới hạn tối đa của LangChain4j embedAll),
   giữ bộ giới hạn token/phút. Kiểm tra vector 768 chiều của gemini-embedding-001 đã được chuẩn hóa
   (L2) trước khi lưu; nếu chưa thì thêm và ghi Scenario.
7. Upload: nâng spring.servlet.multipart.max-file-size / max-request-size (≥ 60MB) và giới hạn body
   của proxy/frontend nếu có; upload trả 202 ngay, tiến độ lấy qua job.
8. Tiến độ: thanh tiến độ hiển thị "Đã tạo chỉ mục x/864 đoạn", lý do đang chờ (429/503/hết hạn mức ngày).
Đo trước–sau ghi vào docs (không sửa eval/thresholds.yaml): thời gian nạp lần đầu, nạp lại cùng file,
số lần gọi Gemini, có hỏng job hay không khi giả lập 503 liên tục 3 phút.

────────────────────────────────────────
US-25 — Dùng được giáo trình ngay, embed theo thứ tự ưu tiên
────────────────────────────────────────
Phụ thuộc US-24 (đoạn có trạng thái, embedding có thể NULL).
Yêu cầu:
1. Ngay khi parse + chia đoạn xong (chưa embed), tài liệu chuyển trạng thái dùng được (USABLE/PARTIAL):
   mở được mục lục, đọc tiểu mục, tìm kiếm.
2. Tìm kiếm khi thiếu vector: SearchRepository/HybridRanker/QaService bỏ qua đoạn embedding IS NULL ở
   nhánh vector, vẫn dùng nhánh từ khóa (tsvector tiếng Anh) và gộp RRF như hiện tại. Câu hỏi tiếng
   Việt đi qua QueryRewriter (đã có) để tìm từ khóa tiếng Anh. Khi tỉ lệ đoạn có vector < 100%,
   câu trả lời ghi chú nhỏ "Đang hoàn tất chỉ mục (x%) — kết quả có thể chưa đầy đủ".
3. Đối chiếu (US-06) và rà soát lệch (US-18): chạy được khi tài liệu PARTIAL; tiểu mục nào chưa có
   vector thì dùng từ khóa hoặc ghi rõ "chờ chỉ mục", không báo lỗi. Ghi rõ trong spec cách xử lý.
4. Thứ tự embed: ưu tiên (a) các tiểu mục nằm trong phần đọc của reading_list (ví dụ "6.1, tr. 226"),
   (b) theo thứ tự trang. KHÔNG ưu tiên theo kết quả đối chiếu slide (đối chiếu cần vector → vòng lặp).
5. Bỏ khỏi bước embed (vẫn giữ để đọc và tìm từ khóa): lời nói đầu, mục lục dạng chữ, chỉ mục (Index),
   tài liệu tham khảo (Bibliography/References). Nhận diện theo tiêu đề mục lục; KHÔNG bỏ phụ lục và
   bài tập. Danh sách mục bị bỏ hiển thị cho người dùng xem lại và bật lại được.
6. Giao diện: nhãn trạng thái tài liệu (Đang đọc PDF / Dùng được — đang hoàn tất x% / Sẵn sàng),
   theo DESIGN.md (badge viên thuốc, token màu), có e2e mock cho 3 trạng thái.
7. Đo chất lượng: thêm chế độ đo "chưa có vector" vào /rag-eval (chạy QA gold với 0% và ~30% vector).
   Ngưỡng cho chế độ này phải ghi vào eval/thresholds.yaml TRƯỚC khi chạy lần đầu; ngưỡng cũ không đổi.
Đo và ghi: thời gian từ upload tới USABLE (mục tiêu ≤ 2 phút với sách demo), tới 100% vector.

Ràng buộc chung:
- Không gọi Gemini thật trong test; không sửa/xóa/skip test cũ để cho qua; không sửa ngưỡng cũ.
- Không đổi model embedding hay số chiều vector.
- Giữ được bản dump demo hiện tại: migration phải chạy được trên DB đã có dữ liệu (đoạn cũ → DONE).
- Báo cáo cuối mỗi US: bảng Scenario ID → test, số liệu đo trước/sau, rủi ro còn lại.
```
