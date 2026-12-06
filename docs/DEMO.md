# Kịch bản demo 10 phút — Giấy Ôn Tập (US-22)

Người đọc: người trình bày demo ở buổi nghiệm thu S3. Spec: `specs/US-22/spec.md`. Kịch bản này được tự động hóa thành hai test:

| Test | Chạy ở | Lệnh |
|---|---|---|
| S-22-3: demo giả lập (API giả) ở 375 / 768 / 1440 px | máy dev, không cần Gemini | `cd frontend && npx playwright test --project=mock e2e/US-22.spec.ts` |
| S-22-4: demo thật, 3 lần liên tiếp | bản deploy có môn demo | `cd frontend && BASE_URL=http://localhost:3000 DEMO_COURSE=5 npx playwright test --project=live -g "@demo" --repeat-each=3` |

Đặt thêm `DEMO_SHOTS=<thư mục>` để lưu ảnh từng bước. Ảnh lượt giả lập nằm trong `docs/sprints/sprint-3/evidence/demo-<khổ>-<bước>.png`.

## 1. Chuẩn bị (30 phút trước)
1. Bật Docker Desktop, chạy `run-local.bat` (hoặc `make up`). Kiểm tra `http://localhost:8080/health` trả `{"db":"UP","status":"UP"}`.
2. Mở `http://localhost:3000/courses` và kiểm tra có môn **CTDL&GT Java** với giáo trình "Sẵn sàng" 738 trang và bộ `2A-Stacks.ppt` 19 slide. Nếu chưa có, xem mục 4.
3. Mở tab **Đối chiếu** và **Lộ trình ôn** của `2A-Stacks.ppt`: phải thấy bảng/lộ trình, không phải câu báo lỗi. Nếu job đối chiếu bị đánh lỗi "Máy chủ khởi động lại khi đang xử lý" (xảy ra khi restart Docker giữa lúc job chạy), bấm **Chạy lại** ở tab Đối chiếu. Bước này không gọi Gemini, xong trong vài giây, kết quả giống hệt.
4. Chạy thử demo thật một lần (lệnh S-22-4 ở trên nhưng bỏ `--repeat-each`). Lượt này vừa để làm nóng, vừa giữ ảnh hai câu trả lời làm phương án dự phòng.
5. Mở trình duyệt ở 100% zoom, cửa sổ ≥ 1280 px, đóng các tab khác. Mở sẵn video dự phòng (mục 3).
6. Hạn mức Gemini miễn phí reset lúc 0h giờ Thái Bình Dương (khoảng 15h giờ Việt Nam). Đừng chạy benchmark trong ngày demo.

## 2. Chín bước (khoảng 10 phút)
Đường dẫn dùng môn demo `id=5` trên máy dev. Trên máy khác, thay bằng id môn đã dựng.

| # | Thời gian | Bấm / làm | Phải thấy | Nói |
|---|---|---|---|---|
| 1 | 0:00–1:30 | Mở `/`. Cuộn qua 5 bước kể chuyện, hoặc bấm timeline "Stacks 7", "Stacks 13" | h1 "Ôn thi từ đúng trang sách, không lạc giữa các slide". Cảnh 3D: camera bay qua mô hình môn học tới đúng ô tiểu mục của từng bước. Bảng số liệu bên phải đổi theo bước: Stacks 7 → 15.1.1, nhãn "Ngoài phần đọc"; Stacks 13 → "—", "Không có trong sách". Máy chiếu không có WebGL thì hiện minh họa phẳng, nội dung giữ nguyên | "Giáo trình là nguồn CHÍNH, slide là PHỤ. Mọi số trên trang này là kết quả thật của môn CTDL&GT." |
| 2 | 1:30–2:00 | Bấm **Mở thư viện môn học** | `/courses`, thẻ môn "CTDL&GT Java" | "Mỗi môn có một giáo trình PDF và nhiều bộ slide." |
| 3 | 2:00–3:00 | Mở môn → tab **Giáo trình** → bấm mục **6.1** | Mục lục 3 cấp, chi tiết "6.1 … tr. 226" | "Mục lục đọc từ chính sách, số trang là số in trên sách, không phải số trang PDF." |
| 4 | 3:00–4:00 | Tab **Tài liệu phụ** | `2A-Stacks.ppt` 19 slide. Danh sách đọc "6.1; 3.1–3.4" | "Giảng viên chỉ ghi phần đọc ở mức chương." |
| 5 | 4:00–5:30 | Tab **Đối chiếu**, chọn `2A-Stacks.ppt` | Slide 3 → 6.1 tr. 226, slide 4 → 6.1.1 tr. 227. Slide 7 nhãn "Ngoài danh sách đọc". Slide 13 nhãn "Không có trong sách" | "Hệ thống đi xuống mức tiểu mục và trang. Slide không có trong sách thì nói thẳng là không có, không gắn trích dẫn giả." |
| 6 | 5:30–7:00 | Tab **Kiểm tra lệch**, chọn `2A-Stacks.ppt`. Ở thẻ slide 5 bấm **Theo sách** | Ước lượng "cần 0 lượt" (đã rà sẵn). Thẻ slide 5 "Lệch sách": slide nói ném StackEmptyException, sách 6.1.1 tr. 227 "pop(): … (or null if the stack is empty)". Sau khi bấm: "Đã chọn: ôn theo sách" | "Mỗi chỗ lệch có câu nguyên văn của sách. Hệ thống không tự quyết, người học chọn theo bên nào." |
| 7 | 7:00–8:00 | Tab **Hỏi đáp**, hỏi: *Khi gọi pop() trên stack rỗng thì sao? Slide và sách có nói khác nhau không?* | Trả lời theo sách kèm `[6.1.1, tr. 227]`, câu "Slide nói khác" kèm `[2A-Stacks, slide 5]` | "Trả lời ưu tiên giáo trình. Slide chỉ là nguồn phụ và được ghi rõ là nói khác." |
| 8 | 8:00–8:45 | Hỏi: *Kubernetes là gì và dùng để làm gì?* | "Mình không thấy nội dung này trong tài liệu của môn." | "Ngoài tài liệu môn học thì từ chối, không bịa." |
| 9 | 8:45–10:00 | **Kết quả benchmark** trên thanh điều hướng | Ba bảng: Đối chiếu (Hit@3), Rà soát lệch (precision/recall), Hỏi đáp, kèm ngày, commit và ngưỡng đăng ký trước | Đọc đúng nhãn từng dòng: "Đạt" / "Không đạt" / "Chưa chạy" / "Chờ người chấm" / "Chờ tập test" (xem mục 5). Không làm tròn cho đẹp. |

**Nếu còn thời gian (sau bước 6):** tab **Lộ trình ôn** (US-14). Với `2A-Stacks.ppt`, phải thấy 5 tiểu mục trong phần đọc theo thứ tự sách (6.1 tr. 226 → 6.1.5 tr. 235–237), cờ ⚠ ở 6.1.1 (slide 5, 12), 6.1.2 (slide 10) và 6.1.3 (slide 11), khung "Ngoài phần đọc" có 15.1.1 tr. 688–690. Tick "Đã ôn" ở 6.1 rồi tải lại để thấy tiến độ còn nguyên. Nhớ bỏ tick sau demo. Lộ trình không gọi Gemini.

Bước 1–6 và 9 không gọi Gemini. Đối chiếu và rà soát đã chạy sẵn, rà soát đọc từ `llm_cache`. Chỉ bước 7–8 gọi Gemini: mỗi câu tốn 1 lượt viết lại câu hỏi, 1 embedding và 1 lượt trả lời.

## 3. Phương án dự phòng (S-22-X)
| Sự cố | Làm gì |
|---|---|
| `gemini-3.8-flash` 503 / quá tải | Không phải làm gì. Backend tự hỏi lại bằng `gemini-3.5-flash-lite`, câu trả lời chậm thêm vài giây. |
| Cả hai mô hình lỗi hoặc hết hạn mức (bước 7–8 báo lỗi) | Nói "Gemini miễn phí đang quá tải", rồi mở ảnh lượt chạy thử ở mục 1.4 (`live-r1-hoi-dap-pop.png`, `live-r1-hoi-dap-tu-choi.png`). Các bước khác vẫn chạy bình thường. |
| Docker / máy hỏng | Chiếu video 5–7 phút (người dùng quay theo đúng 9 bước trên). |
| Môn demo bị xóa hoặc dữ liệu lạc | `restore.bat -Dump backups\<ngày>.sql.gz` (khoảng 3 giây nạp dữ liệu + 1 phút chờ backend), rồi tải lại trang. |
| Trang trắng / lỗi giao diện | Tải lại. Nếu vẫn lỗi: `docker compose restart frontend`. |

## 4. Dựng môn demo (S-22-E)
**Cách nhanh: khôi phục từ dump.** Bản dump không có trong git vì chứa nội dung sách. Chép `backups/<ngày>.sql.gz` từ máy dev sang, rồi:
- Windows: `restore.bat -Dump backups\2026-12-06.sql.gz`, gõ `co` để xác nhận. Lệnh này XÓA dữ liệu hiện có.
- macOS / Linux: `make restore DUMP=backups/2026-12-06.sql.gz`.
- Thử dump mà không đụng DB đang dùng: `restore.bat -Dump … -Database restore_check -Yes`.

Bản dump ngày 2026-12-06 (8,7 MB) có môn 5 gồm sách 738 trang (864 đoạn có embedding), các bộ slide, kết quả đối chiếu và rà soát (32 khẳng định của 2A-Stacks), cache Gemini. Khôi phục mất khoảng 3 giây.

**Cách dựng từ đầu** (khoảng 25 phút, cần khóa Gemini và còn hạn mức embedding):
1. `seed.bat` (hoặc `make seed SEED_PDF="docs/demo/…pdf"`): tạo môn "CTDL&GT Java" và tải sách. Đợi khoảng 17 phút đến "Sẵn sàng".
2. Tab **Tài liệu phụ**: tải `2A-Stacks.ppt` và `1-ListDataStructures.ppt` (trong `docs/demo/1_CSD201.zip`). Nhập danh sách đọc `6.1; 3.1–3.4`.
3. Tab **Đối chiếu**: chọn từng bộ và chờ xong.
4. Tab **Kiểm tra lệch**: chọn `2A-Stacks.ppt` → **Rà soát** (18 slide nội dung, khoảng 36 lượt chat; gặp 429 thì tự chờ rồi thử lại).
5. `dump.bat` (hoặc `make dump`) để có bản khôi phục. Trước khi dump, mở `/courses` và kiểm chỉ còn **một** thẻ "CTDL&GT Java". `e2e-live.bat` tạo các môn `… live <số>`, còn lần tải lỗi để lại thẻ trùng tên. Hãy xóa chúng (ví dụ `delete from course where id <> <id môn demo>` trong psql) để người trình bày không bấm nhầm.

Môn 5 trên máy dev còn các bộ khác (2B-Queues, 4A/4B-Trees). Kịch bản luôn chọn `2A-Stacks.ppt`.

**Lưu ý benchmark:** `eval-discrepancy` tải deck tổng hợp `eval-dev-claims-*` vào môn được chỉ định. Hỏi đáp tìm trên **mọi** bộ slide của môn, nên deck này sẽ chen vào câu "Slide nói khác" (ví dụ câu hỏi về `pop()` ở bước 7). Sau khi đo trên môn demo, khôi phục bản dump sạch (`restore.bat -Dump backups\<ngày>.sql.gz`) hoặc xóa deck: `docker compose exec -T postgres psql -U app -d app -c "delete from document where course_id=5 and filename like 'eval-dev-claims-%'"`. Bản dump 2026-12-06 sau lượt QA không còn deck này.

## 5. Nói gì về số đo (trung thực)
- **Đối chiếu (US-17):** Hit@3 = 0,833 trên 60 slide, **dưới sàn 0,85**. Trên 25 slide độc lập (test) Hit@3 = 0,760; baseline chỉ từ khóa = 0,360. Slide không có trong sách: P/R = 1,0.
- **Rà soát lệch (US-18):** split dev (30 khẳng định do Claude viết) cho P = 1,000, R = 0,923. **Đây không phải số độc lập.** Số chính thức là tập test 70 khẳng định do người gán, chưa chạy. Trên 3 lệch đã biết của Stacks bắt được 2/3 (slide 5, 10; trượt slide 17).
- **Hỏi đáp (US-19):** 50 câu ngày 2026-12-06. Từ chối đúng 10/10, độ chính xác trích dẫn 0,817 (ngưỡng 0,80). Trả lời đúng **37/40 theo chấm SƠ BỘ của Claude**. Trang Kết quả ghi "Chờ người chấm" cho tới khi Gemini chấm B và người dùng phân xử cột `final` (`eval/results/qa/GRADING.md`).
