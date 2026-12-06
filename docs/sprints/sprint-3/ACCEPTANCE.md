# Biên bản nghiệm thu — Sprint S3

- Ngày: 2026-12-06 · Bản deploy: máy dev `http://localhost:3000` (Docker Compose — chưa có máy demo công khai, `.dev-memory/QUESTIONS.md` Q-4) · Tag: `v1.0` · Nhánh đóng băng: `release/S3`
- Người làm: Claude Code (một phiên, theo lệnh chủ dự án "chạy full sprint 3") · Người nghiệm thu: **chủ dự án — chưa ký** (cột "Người kiểm: chờ" cần người khác người làm)
- Phạm vi: US-08, US-18, US-19 (phần S3: công cụ đo + trang Kết quả), US-22 (landing + demo), US-14 (Should, giữ ở điểm cắt). Spec: US-08 v4, US-14 v4, US-18 v2, US-19 v2, US-22 v4 — `approved` theo ủy quyền; **chủ dự án cần đọc lại**.
- Dữ liệu thật: giáo trình Goodrich DSA Java 6th (738 trang, 329 mục, 864 đoạn) + bộ slide trong `docs/demo/1_CSD201.zip`; môn demo = môn 5 trên DB máy dev; danh sách đọc "6.1; 3.1–3.4".

## 1. Kiểm tra kỹ thuật
| Hạng mục | Kết quả | Bằng chứng |
|---|---|---|
| `docker compose up -d --build`, `/health` 200, trang chủ 200 | **Đạt** (máy dev) | build lại sau US-14 (V5 `study_progress` chạy tự động) |
| Test backend (unit + contract, Testcontainers, mô hình giả) | **xanh 164/164** | `mvn -B test` trên `main` sau mọi merge (S2: 136) |
| Test công cụ benchmark (Python, không mạng) | **xanh 36/36** | `python -m unittest discover -s eval/scripts -p "test_*.py"` |
| Frontend Vitest / tsc / eslint | **xanh 15/15**, sạch | |
| E2E `mock` | **xanh 80/80** | `npx playwright test --project=mock` (S2: 41) — gồm demo giả lập 9 bước × 375/768/1440 px và S-19-R (trang Kết quả 375 px) |
| E2E `live` mọi sprint (S1 + S2 + S3) | **xanh 5/5** | `BASE_URL=http://localhost:3000 npx playwright test --project=live`: US-01 (S1), US-02/06, US-11, US-12 (S2), US-22 `@demo` (S3) |
| Demo thật 3 lần liên tiếp (`@demo --repeat-each=3`) | **xanh 3/3** (5,8–7,0 s/lượt, 0 lỗi console) + 1 lượt sau khi dọn DB | `evidence/live-r{1,2,3}-*.png`. Lần đầu **đỏ** ở bước 9: image frontend thiếu `public/`, nên `/eval/results.json` trả 404. Đã sửa (`chore/docker-public`) |
| `/design-guard` (tự động, mọi tệp UI đổi trong S3) | **0 vi phạm** | 0 hex/rgb, 0 `[...]`, 0 `steps(`, 0 `outline:none`, 0 canvas |
| Truy vết spec → test | **Đạt** | US-08 12/12, US-14 7/7, US-18 9/9, US-19 8/8, US-22 8/8 scenario có test mang ID |
| Dump + khôi phục | **Đạt** | Bản sạch chỉ còn môn demo: `backups/2026-12-06.sql.gz` = `backups/S3.sql.gz` (5 MB, không commit). `restore.bat -Database restore_check` mất 4 s, số dòng course/document/chunk/claim/alignment/job khớp (1/6/994/32/711/35). Bản trước khi dọn: `2026-12-06-pre-clean.sql.gz` |

## 2. Kịch bản nghiệm thu (IMPL_PLAN mục 6) — dữ liệu thật
| # | Kịch bản | Kết quả | Bằng chứng | Người kiểm |
|---|---|---|---|---|
| 1 | Trên bộ Stacks bấm "Rà soát": thấy ước lượng lượt gọi, rồi danh sách khẳng định 3 nhãn | **Đạt** | 18 slide nội dung, 36 lượt; chạy lại 0 lượt (cache); `eval/results/discrepancy/known-stacks-2026-12-06.md` | chờ |
| 2 | Mỗi "mâu thuẫn" có câu trích sách nguyên văn + trang; "không tìm thấy" trung tính; bắt ≥ 2/3 lệch đã biết | **Đạt 2/3** (slide 5, 10; trượt 17) | như trên; `evidence/demo-1440-6-kiem-tra-lech.png` | chờ |
| 3 | Xác nhận / bác bỏ một cảnh báo, tải lại vẫn giữ | **Đạt** | e2e S-08-6 (mock), `@demo` live 3/3 (`live-r*-kiem-tra-lech.png`) | chờ |
| 4 | Trang Kết quả: Hit@3 (60 slide), P/R lệch (test 70), hỏi đáp 50 câu, NotebookLM 25 câu — có ngày + commit, so ngưỡng | **Một phần** — xem mục 4 | `/results`, `frontend/public/eval/results.json` | chờ |
| 5 | Demo 10 phút 3 lần liên tiếp không lỗi chặn; e2e live 3 sprint xanh | **Đạt** (tự động; demo có người nói chưa diễn tập) | `@demo` 3/3, live 5/5; `docs/DEMO.md` | chờ |
| 6 | Dump DB, video 5–7 phút, README dựng lại + mục Giới hạn | dump **Đạt**, README **Đạt**, video **chờ người dùng** | `README.md` mục Demo / Benchmark / Giới hạn; `docs/DEMO.md` | chờ |

## 3. Nghiệm thu theo AC
| US | AC | Kết quả | Bằng chứng | Người kiểm |
|---|---|---|---|---|
| US-08 | R-08-1 ước lượng lượt gọi; chạy lại không tốn lượt | **Đạt** | contract S-08-1 (`DiscrepancyContractTest`), thật: lần 2 = 0 lượt | chờ |
| US-08 | R-08-2 "Lệch sách" có câu trích nguyên văn + trang; trích bịa → hạ nhãn | **Đạt** | `QuoteCheckTest`, S-08-2/3 contract | chờ |
| US-08 | R-08-3 "Không tìm thấy" trung tính; "Cần người xác nhận" tới khi chọn | **Đạt** | e2e S-08-5/7 | chờ |
| US-08 | R-08-4 ≥ 2/3 lệch đã biết trên 2A-Stacks thật | **Đạt 2/3** — prompt v2 chỉnh trên chính bộ này (không độc lập) | `known-stacks-2026-12-06.md` | chờ |
| US-08 | R-08-5 xác nhận/bác bỏ lưu được, còn sau chạy lại | **Đạt** | S-08-6 contract + e2e (gồm lỗi hover phát hiện nhờ demo giả lập, đã sửa) | chờ |
| US-18 | R-18-1 ~100 khẳng định theo kiểu | **Một phần** — dev 30 (Claude) xong; test 70 **chờ người dùng + Gemini** (`handoff/T-43.md`) | `eval/gold/discrepancy-dev.csv` | chờ |
| US-18 | R-18-2 người gán ≠ người chỉnh prompt, 2 người + phân xử | **Chưa đạt** — chờ người | deny `Read(eval/gold/locked/**)` trong `.claude/settings.json` | chờ |
| US-18 | R-18-3 dev/test 30/70, test chạy 1 lần, kiểm sha256 | **Đạt về công cụ** (S-18-4: từ chối khi hash sai/đã chạy); lượt test chưa có | `test_eval_discrepancy.py` | chờ |
| US-18 | R-18-4 ngưỡng ghi trước, không hạ ngưỡng | **Đạt về công cụ**; dev P 1,000 / R 0,923 (chỉ báo) | `eval/results/discrepancy/2026-12-06_b43b7b3_dev.md` | chờ |
| US-19 | R-19-1 50 câu gold | **Đạt** (S2) | `eval/gold/qa.csv` | chờ |
| US-19 | R-19-2 2 người chấm + phân xử | **Một phần**: Claude đã chấm A sơ bộ. Gemini chấm B (bảng blind) và người dùng phân xử **chờ** (`handoff/T-44.md`) | `eval/results/qa/2026-12-06_42b0681_grading.csv`, `GRADING.md` | chờ |
| US-19 | R-19-3 đúng ≥ 30/40, trích dẫn ≥ 0,80, từ chối ≥ 7/10 | Trích dẫn **0,817 Đạt**, từ chối **10/10 Đạt**; đúng **37/40 sơ bộ**, chưa chính thức tới khi có `final` | `eval/results/qa/2026-12-06_42b0681.json` | chờ |
| US-19 | R-19-4/5 NotebookLM 25 câu | **Chờ người dùng** (T-20b) | | chờ |
| US-19 | R-19-6 trang Kết quả | **Đạt** | e2e US-19 (7, gồm S-19-R thêm ở spec v3 sau khi soát ảnh 375 px trên Docker); `evidence/live-results-{375,768,1440}.png` | chờ |
| US-22 | R-22-1 demo 10 phút 3 lần trên Docker | **Đạt** (máy dev, tự động) | `@demo --repeat-each=3` xanh 3/3 | chờ |
| US-22 | R-22-2 môn demo dựng sẵn | **Đạt** | DB chỉ còn môn 5, đã gỡ 15 môn test/FAILED và deck tổng hợp `eval-dev-claims`. Job mới nhất của mọi bộ = DONE, kể cả sau khi restart Docker (L-007) | chờ |
| US-22 | R-22-3 e2e 3 sprint xanh trên bản deploy | **Đạt** (Docker máy dev; chưa có máy demo công khai) | live 5/5 | chờ |
| US-22 | R-22-4 dump + video | dump **Đạt**; video **chờ người dùng** | | chờ |
| US-22 | R-22-5 README dựng lại + benchmark + Giới hạn | **Đạt** | `README.md` | chờ |
| US-22 | R-22-6 landing, thư viện `/courses` | **Đạt** | e2e S-22-1/2/B/L; số liệu landing truy được về DB (spec v4 sửa "Stacks 3" → "Stacks 4") | chờ |
| US-22 | R-22-7 demo giả lập 3 khổ không tràn, không lỗi console | **Đạt** | e2e S-22-3 ×3; `evidence/demo-<khổ>-<bước>.png` (27 ảnh) | chờ |
| US-14 | R-14-1 không gọi Gemini | **Đạt** | contract S-14-1 (0 lượt chat, embedding bị cài lỗi vẫn 200) | chờ |
| US-14 | R-14-2 tiểu mục, trang, slide, cờ lệch, liên kết | **Đạt** | e2e S-14-2; thật: 2A-Stacks 5 mục tr. 226–237, cờ 6.1.1/6.1.2/6.1.3; `evidence/US-14-live-study-path.png` | chờ |
| US-14 | R-14-3 tick lưu, còn sau tải lại | **Đạt** | contract + e2e S-14-3; thật trên Docker | chờ |

## 4. Số liệu
| Phép đo | Ngưỡng đăng ký (`eval/thresholds.yaml`, khóa 2026-12-06) | Kết quả | Ghi chú |
|---|---|---|---|
| Đối chiếu Hit@3 (60 slide) | sàn 0,85 / mục tiêu 0,90 | **0,833 — KHÔNG ĐẠT sàn** | test 25 slide độc lập: 0,760; baseline từ khóa 0,667 (S2, không đổi ở S3) |
| Rà soát lệch (test 70) | P ≥ 0,80, R ≥ 0,50 | **Chưa chạy** — chờ tập test của người | dev 30 (không độc lập): P 1,000, R 0,923 |
| Hỏi đáp đúng (40 câu trả lời được) | ≥ 30/40 | **37/40 — sơ bộ** (Claude chấm A) | Chờ chấm B và phân xử. Sai: QA-02 (từ chối nhầm). Một phần: QA-03, QA-07 |
| Trích dẫn đúng | ≥ 0,80 | **0,817 — ĐẠT** | 49/60 trích dẫn CHÍNH (tự động) |
| Từ chối đúng (10 câu) | ≥ 7/10 (chỉ báo) | **10/10 — ĐẠT** | Từ chối nhầm 1/40 |
| So NotebookLM (25 câu) | chênh ≤ 15 điểm = tương đương | **Chưa chạy** — người dùng | |

## 5. Bị cắt / tồn đọng
| Hạng mục | Lý do | Chuyển sang |
|---|---|---|
| Tập test lệch 70 khẳng định + 2 người gán + phân xử | cần người khác người chỉnh prompt (R-18-2) | người dùng + Gemini theo `handoff/T-43.md` |
| Chấm B (Gemini) + phân xử QA; NotebookLM 25 câu | cần người / công cụ ngoài | người dùng |
| κ đối chiếu (15 slide gán chung) | cần người gán thứ hai | người dùng |
| Máy demo công khai, video 5–7 phút | chưa có VM (Q-4) | người dùng |
| Ngày thi + câu hỏi luyện (artboard StudyPath) | cần Gemini, ngoài R-14 | sau 3 sprint |
| Cảnh 3D landing (R3F) | CLAUDE.md: chưa dùng trong 3 sprint | sau 3 sprint |

## 6. Kết luận
- [ ] Đạt
- [x] **Đạt có điều kiện** (Claude đề xuất, chờ chủ dự án ký). Mọi US Must đã có code, test và bằng chứng; hồi quy live 3 sprint xanh; demo thật 3/3. Còn các điều kiện sau:
  1. **Đối chiếu Hit@3 0,833 < sàn 0,85** (không đổi từ v0.2). Ghi là KHÔNG ĐẠT, không hạ ngưỡng.
  2. Rà soát lệch chưa có số độc lập: tập test 70 cần người gán (T-43).
  3. Hỏi đáp 37/40 mới là số sơ bộ: chờ chấm B + phân xử (T-44). NotebookLM, κ, video, máy demo công khai: người dùng.
- [ ] Chưa đạt

## 7. Lỗi phát hiện và sửa trong lúc nghiệm thu
| Lỗi | Phát hiện bằng | Sửa |
|---|---|---|
| Trang Kết quả trên Docker không có dữ liệu (`/eval/results.json` 404 vì Next standalone không kèm `public/`). `results.json` cũng chưa từng được commit | `@demo` live đỏ ở bước 9 | `chore/docker-public` (Dockerfile chép `public/`); commit `results.json` |
| Ở 375 px trang Kết quả cắt cột Kết quả/Ghi chú (bảng `min-w-160` cuộn ngang trong thẻ). Demo giả lập chỉ kiểm tràn cả trang nên không bắt được | Soát ảnh Docker 375 px | US-19 spec v3, thêm S-19-R (test đỏ → xếp dọc dưới 640 px) |
| Deck tổng hợp `eval-dev-claims` (do `eval-discrepancy` tạo) chen vào "Slide nói khác" của hỏi đáp trên môn demo. DEMO.md ghi sai là "không ảnh hưởng" | Đọc câu trả lời lượt QA (QA-06/09/11) | Gỡ deck khỏi môn 5; sửa DEMO.md mục 4 + README |
| Thư viện có 4 thẻ cùng tên "CTDL&GT Java" (3 thẻ FAILED) và 11 môn test live, dễ bấm nhầm khi demo | Soát DB trước khi dump | Xóa mọi môn khác 5 (đã dump `pre-clean` trước); dump sạch `S3.sql.gz` |
