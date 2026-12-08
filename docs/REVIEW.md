# Hồ sơ đánh giá — Giấy Ôn Tập (trợ lý ôn tập RAG)

Tài liệu này dành cho người review dự án. Đọc 5 phút để biết dự án làm được gì, số đo nào đạt hay chưa, và kiểm lại từng con số ở đâu, bằng lệnh nào.
Cập nhật: 2026-12-08 · commit đo: xem từng dòng · nhánh chính: `main`.

## 1. Tóm tắt một bảng

| Câu hỏi của người review | Trả lời ngắn | Bằng chứng |
|---|---|---|
| Sản phẩm chạy được không? | Có, trên Docker máy dev. Demo 9 bước chạy thật 3 lần liên tiếp, không lỗi chặn | `docs/DEMO.md`, `docs/sprints/sprint-3/evidence/live-r{1,2,3}-*.png` |
| Có test không, có xanh không? | Backend 295 · Vitest 65 · Playwright mock 143 · công cụ đo Python 45, tất cả xanh ở lần merge gần nhất | mục 3 |
| Làm đúng quy trình SDD + TDD không? | Mọi US có spec được duyệt trước code; commit `test(...)` đỏ đi trước `feat(...)` xanh | mục 4 |
| Chất lượng AI đo thế nào? | 3 benchmark trên bộ gold, ngưỡng **đăng ký trước** trong `eval/thresholds.yaml` | mục 2 |
| Chỗ nào chưa đạt? | Liệt kê đủ, không giấu | mục 5 |

## 2. Benchmark (chất lượng AI)

**Ngưỡng đăng ký trước.** Giá trị ngưỡng align/discrepancy/qa đã có từ commit baseline `1c5b629` (2026-12-03), trước mọi lượt đo, và không đổi từ đó. Lệnh kiểm: `git diff 1c5b629 HEAD -- eval/thresholds.yaml`. Diff chỉ điền ngày khóa và thêm 2 khối mới cho US-25 (khóa ở `6bfe565`, trước lượt chạy đầu).

Lượt đo lại ngày **2026-12-08** trên DB vừa reset, chạy ở môn riêng cho benchmark. Gemini thật; mọi lượt chat do mô hình dự phòng `gemini-3.5-flash-lite` trả lời (mô hình chính hết hạn mức free tier).

| Phép đo | Chỉ số | 08/12 | Lượt trước | Ngưỡng | Kết luận | Tệp |
|---|---|---|---|---|---|---|
| Đối chiếu slide → mục sách (US-17) | Hit@3, 60 slide | **0,833** | 0,833 (06/12) | ≥ 0,85 | ❌ Không đạt | `eval/results/align/2026-12-08_aba1d25.json` |
| | Hit@3, 25 slide test độc lập | 0,760 | 0,760 | — | chỉ báo: dev 0,886 → test 0,760, khớp quá sát tập dev | như trên |
| | Baseline chỉ từ khóa, Hit@3 | 0,633 | 0,667 | — | tìm kiếm lai hơn baseline 20 điểm | như trên |
| | κ giữa hai người gán (15 slide) | — | — | mục tiêu 0,6 | ⏳ Chờ người gán thứ hai | `eval/gold/align_kappa_second.TODO.csv` |
| Hỏi đáp 50 câu (US-19) | Trích dẫn giáo trình đúng mục | **0,877** (50/57) | 0,817 | ≥ 0,80 | ✅ Đạt | `eval/results/qa/2026-12-08_202805b.json` |
| | Trả lời đúng, 40 câu có trong sách | **36/40** | 37/40 | ≥ 30/40 | ✅ Đạt (sơ bộ: Claude chấm A) | `eval/results/qa/GRADING.md` |
| | Từ chối đúng, 10 câu ngoài sách | 10/10 | 10/10 | ≥ 7/10 (chỉ báo) | ✅ Đạt | như trên |
| | Từ chối nhầm | 1/40 | 1/40 | — | chỉ báo | như trên |
| Hỏi đáp khi chỉ mục chưa xong (US-25) | 0 % vector: từ chối nhầm | 9/40 | 5/40 | ≤ 10/40 | ✅ Đạt (sát ngưỡng) | `eval/results/qa/2026-12-08_e403993_novec-0.json` |
| | 0 % vector: đúng | 27/40 | 31/40 | ≥ 24/40 | ✅ Đạt (sơ bộ) | như trên |
| | 30 % vector: từ chối nhầm | **11/40** | 13/40 | ≤ 6/40 | ❌ Không đạt | `eval/results/qa/2026-12-08_e403993_novec-30.json` |
| | 30 % vector: đúng | 24/40 | 24/40 | ≥ 27/40 | ❌ Không đạt (sơ bộ) | như trên |
| Rà soát slide lệch sách (US-18) | Precision / recall, split dev (30) | 1,000 / **0,846** | 1,000 / 0,923 | P ≥ 0,80, R ≥ 0,50 | ⚠️ Không độc lập | `eval/results/discrepancy/2026-12-08_738d400_dev.json` |
| | Precision / recall, tập test khóa (70) | — | — | như trên | ⏳ Chờ tập test | `docs/sprints/sprint-3/handoff/T-43.md` |

Mọi thay đổi giữa hai lượt đều nhỏ hơn sai số mẫu, nên **chưa đủ để kết luận** có thay đổi thật. Riêng recall dev 12/13 → 11/13 chỉ chênh một khẳng định.

Mỗi lượt đo ghi `eval/results/<loại>/<ngày>_<commit>.json` gồm ngày, commit, mô hình, cấu hình, số mẫu, chỉ số và danh sách mẫu sai. Trang `/results` trong app dựng từ các tệp này (`make results`).

**Đọc số cho đúng:**
- Mẫu nhỏ: 60 slide, 40 + 10 câu hỏi. Sai số Hit@3 vào khoảng ±9 điểm, nên chênh lệch nhỏ hơn mức đó coi là "chưa đủ để kết luận".
- Cột "đúng" của hỏi đáp do Claude chấm sơ bộ (A). Điểm chính thức là cột `final` do người phân xử.
- Số rà soát lệch trên split `dev` **không độc lập**, vì người viết gold cũng là người chỉnh prompt. Số chính thức cần tập test 70 khẳng định bị khóa.

## 3. Test tự động

| Tầng | Số test | Lệnh chạy lại |
|---|---|---|
| Backend (JUnit 5, MockMvc, Testcontainers, mô hình giả, không gọi Gemini) | 295 | `cd backend && ./mvnw clean test` (cần Docker) |
| Frontend unit (Vitest + Testing Library) | 65 | `cd frontend && npx vitest run` |
| E2E giả lập (Playwright `mock`, 3 viewport, so ảnh) | 143 | `make e2e` |
| E2E thật (Playwright `live`, Gemini thật) | 5 + `@demo` | `e2e-live.bat` |
| Công cụ benchmark (Python, không mạng) | 45 | `python -m unittest discover -s eval/scripts -p "test_*.py"` |

Hoặc chạy một lệnh: `make test` / `test-all.bat`.

## 4. Quy trình (SDD + TDD) — kiểm bằng git

- Spec: `specs/US-xx/spec.md` (16 US). Mỗi hành vi có ID `S-xx-n`.
- Truy vết Scenario → test: 190 trên 225 ID trong spec có test mang đúng ID. Phần còn lại chủ yếu là scenario đo (eval) và kiểm tay, xem biên bản nghiệm thu từng sprint.
  Lệnh kiểm một ID: `git grep -n "S-25-19" -- specs backend/src/test frontend eval/scripts`.
- Đỏ trước xanh: trên `main` có 60 commit `test(...)` và 40 commit `feat(...)`. Ví dụ `git log --oneline | grep "US-26"`: mỗi `feat` đều có `test` (đỏ) đứng ngay trước.
- Mỗi US một nhánh, merge `--no-ff`: `git log --graph --oneline --merges main`.
- Quy tắc hiệu lực bằng máy: hook `.claude/hooks/check-spec-sync.sh` chặn đổi code sản phẩm mà không đổi test/spec. `.claude/settings.json` cấm đọc tập test khóa `eval/gold/locked/`.

## 5. Chưa đạt / chưa độc lập (trung thực)

- **Đối chiếu dưới sàn đã đăng ký:** Hit@3 0,833 < 0,85. Trên 25 slide test độc lập chỉ đạt 0,760, nghĩa là tham số khớp quá sát tập dev.
- **Hỏi đáp khi chỉ mục mới có 30 % vector:** từ chối nhầm 11/40, ngưỡng ≤ 6/40. Nguyên nhân đã rõ: đoạn có vector nhưng sai chủ đề đẩy đoạn trúng từ khóa ra khỏi top 5. Hướng sửa (spec US-25 v5) đang chờ duyệt. Ngưỡng **không** hạ.
- **Chấm hỏi đáp chưa chính thức:** cột `grader_a` do Claude chấm. Cần người chấm B (bảng blind `eval/results/qa/2026-12-08_202805b_blind.csv`, không có cột của A) và người phân xử cột `final`.
- **Rà soát lệch chưa có số độc lập:** gold dev do chính người chỉnh prompt viết. Tập test 70 khẳng định phải do người khác viết, khóa sha256 rồi mới chạy một lần; Claude bị cấm đọc tệp này.
- **κ:** cần một người thật gán 15 slide độc lập.
- **So với NotebookLM (25 câu):** phải hỏi tay, chưa làm.
- **Môi trường:** chỉ chạy trên Docker máy dev, chưa có server công khai. Gemini free tier cho mô hình chính 20 lượt/ngày, nên benchmark hỏi đáp đo phần lớn trên mô hình dự phòng.

## 6. Biên bản và bằng chứng theo sprint

| Mốc | Biên bản | Ảnh / số đo |
|---|---|---|
| S1 (`v0.1`) | `docs/sprints/sprint-1/ACCEPTANCE.md` | `docs/sprints/sprint-1/evidence/` |
| S2 (`v0.2`) | `docs/sprints/sprint-2/ACCEPTANCE.md` | `docs/sprints/sprint-2/evidence/` |
| S3 (`v1.0`) | `docs/sprints/sprint-3/ACCEPTANCE.md` | `docs/sprints/sprint-3/evidence/` (43 ảnh: demo 9 bước × 375/768/1440, live ×3, trang Kết quả) |
| v1.1 (US-23/24/25) | `docs/sprints/v1.1/US-24-SO-DO.md`, `US-25-SO-DO.md` | `docs/sprints/v1.1/evidence/` |
| v1.2 (US-26) | — (chờ nghiệm thu) | `docs/sprints/v1.2/evidence/` (ảnh trước/sau) |

## 7. Người review tự kiểm trong 15 phút

1. `run-local.bat` (hoặc `make up`) → mở `http://localhost:3000`.
2. Làm theo `docs/DEMO.md` mục 2 (9 bước). Bước 9 là trang `/results`: so từng con số với mục 2 ở trên.
3. `test-all.bat` → mọi bộ test xanh.
4. Chọn ngẫu nhiên một ID `S-xx-n` trong spec rồi `git grep` để thấy test tương ứng.
5. Chạy lại một benchmark: `make eval-align COURSE=<id môn có giáo trình>`. Cần `GEMINI_API_KEY`, free tier có giới hạn 20 lượt/ngày cho mỗi mô hình.
