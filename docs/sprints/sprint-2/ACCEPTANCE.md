# Biên bản nghiệm thu — Sprint S2

- Ngày: 2026-12-06 · Bản deploy: máy dev `http://localhost:3000` (Docker Compose — chưa có máy demo công khai, `.dev-memory/QUESTIONS.md` Q-4) · Tag: `v0.2` · Nhánh đóng băng: `release/S2`
- Người làm: Claude Code (một phiên, theo lệnh chủ dự án) · Người nghiệm thu: **chủ dự án — chưa ký** (các mục "Người kiểm: chờ" cần người khác người làm)
- Phạm vi: US-02, US-06, US-12 (gộp R-11-2 của US-11), US-17, US-19 (phần S2: gold 50 câu). Spec: US-02 v3, US-06 v5, US-12 v4, US-17 v2 — `approved` theo ủy quyền "chạy full sprint 2"; **chủ dự án cần đọc lại**.
- Dữ liệu thật: giáo trình `docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf` (738 trang, 329 mục, 864 đoạn) + 5 bộ slide trong `docs/demo/1_CSD201.zip` (2A-Stacks, 1-ListDataStructures, 2B-Queues, 4A-Trees1, 4B-Trees2), môn 5 trên DB máy dev.

## 1. Kiểm tra kỹ thuật
| Hạng mục | Kết quả | Bằng chứng |
|---|---|---|
| `docker compose up -d --build`, `/health` 200, trang chủ 200 | **Đạt** (máy dev) | `{"db":"UP","status":"UP"}`; 1 lần build lỗi tải thư viện Maven (mạng) → build lại thành công |
| Test backend (unit + contract, Testcontainers, mô hình giả, slide thật) | **xanh 136/136** | `mvn -B test` trên `release/S2` (S1: 65) |
| Test eval (Python, không mạng) | **xanh 14/14** | `python -m unittest eval/scripts/test_eval_align.py` |
| Frontend Vitest / tsc / eslint / `next build` | **xanh 13/13**, sạch, build OK | |
| E2E `mock` | **xanh 41/41** | `npx playwright test --project=mock` (S1: 20) |
| E2E `live` mọi sprint (S1 + S2) | **xanh 4/4** (72 s) | `BASE_URL=http://localhost:3000 LIVE_SLIDES=2A-Stacks.ppt npx playwright test --project=live` — Gemini thật |
| `/design-guard` (tự động, các tệp UI đổi từ v0.1) | **0 vi phạm** | 0 hex/rgb, 0 `[...]`, 0 easing/font lạ, 0 `outline:none`, 0 canvas |
| CI trên `main` (GitHub Actions) | **Chưa kiểm** | repo `hungnhat29/pagesage-chatbot-RAG` đã có, chưa xem lượt CI |
| Truy vết spec → test | **Đạt** | script truy vết: US-02 11/11, US-06 11/11, US-12 11/11, US-17 8/9 + S-17-5 là lượt chạy thật |

## 2. Kịch bản nghiệm thu (IMPL_PLAN mục 6) — chạy trên dữ liệu thật
| # | Kịch bản | Kết quả | Bằng chứng | Người kiểm |
|---|---|---|---|---|
| 1 | Tải 2A-Stacks.ppt, 1-ListDataStructures.ppt → đúng số slide, nhãn PHỤ | **Đạt (máy)** — 19 và 23 slide, mọi slide có chữ + tiêu đề; **cần người đối chiếu số slide với PowerPoint** | `evidence/S2-1-slides-2A-Stacks-1440.png`, `RealSlidesTest` | chờ |
| 2 | Danh sách đọc '6.1; 3.1–3.4', tải lại vẫn còn | **Đạt** | e2e S-02-6 (mock + `@live`), ảnh #1 | chờ |
| 3 | Activation record → 15.1.1 "ngoài danh sách đọc"; đổi thập phân → "không có trong sách" | **Đạt** | `evidence/S2-3-alignment-2A-Stacks-1440.png`, `…filter-out-of-list…` | chờ |
| 4 | Kubernetes → từ chối; pop() trên stack rỗng → theo sách, ghi chú slide khác | **Đạt** | `evidence/S2-4-qa-kubernetes-refusal-1440.png`, `evidence/S2-4-qa-pop-slide-note-1440.png` | chờ |
| 5 | Bấm chip mở đúng đoạn/trang, nhãn CHÍNH/PHỤ | **Đạt** | `evidence/S2-5-drawer-CHINH-1440.png`, `evidence/S2-5-drawer-PHU-1440.png` | chờ |
| 6 | Bảng Hit@1/Hit@3/MRR trên 60 slide so ngưỡng đăng ký trước; e2e live S1+S2 xanh | **Có bảng, KHÔNG ĐẠT sàn** (xem mục 4); live 4/4 xanh | `eval/results/align/2026-12-06_c15483b.md` | chờ |

## 3. Nghiệm thu theo AC
| US | AC | Kết quả | Bằng chứng | Người kiểm |
|---|---|---|---|---|
| US-02 | R-02-1 nhận .ppt/.pptx/.pdf, đúng số slide | **Đạt** | `SlideUploadContractTest`, `RealSlidesTest` (4 bộ thật), e2e US-02 | chờ |
| US-02 | R-02-2 chữ không mất dòng | **Đạt (máy) / cần kiểm tay 10 slide** | `SlideExtractorTest` (dòng, bảng, chân trang); phát hiện + sửa chân trang lặp trên slide thật (spec v3) | chờ |
| US-02 | R-02-3 tệp sai/hỏng/mật khẩu | **Đạt** | S-02-4, S-02-5 contract + e2e | chờ |
| US-02 | R-02-4 danh sách đọc lưu được | **Đạt** | S-02-6 contract + e2e mock + `@live` | chờ |
| US-06 | R-06-1 20 slide ≤ 2 phút, có tiến độ, lưu | **Đạt** | 19 slide thật < 10 s; S-06-1 | chờ |
| US-06 | R-06-2 ≤ 3 mục + trang hoặc "không có trong sách" | **Đạt** | S-06-2/3, ảnh #3 | chờ |
| US-06 | R-06-3 ≥ 30/35 slide Stacks/List có mục đúng trong top-3 | **Đạt trên dev 31/35** — nhưng 35 slide này là tập hiệu chỉnh (không độc lập); tập test độc lập 19/25 | `eval/results/align/…c15483b.md` | chờ |
| US-06 | R-06-4 activation record → ngoài danh sách; thập phân→nhị phân → không có trong sách | **Đạt** (dữ liệu thật) | ảnh #3, spec v5 | chờ |
| US-11 | R-11-2 viết lại VI→EN + tìm kết hợp, ≥ 8/10 câu có đoạn đúng | **Đạt 10/10** | `eval/results/qa-s2/GRADING.md` | chờ |
| US-12 | R-12-1 ≥ 11/15 đúng, ≥ 4/5 từ chối | **15/15, 5/5 — Claude chấm sơ bộ, chờ người dùng xác nhận** | `eval/results/qa-s2/GRADING.md` | **chờ (bắt buộc)** |
| US-12 | R-12-2 trích dẫn chỉ trong đoạn đã tìm, câu không hợp lệ bị bỏ | **Đạt** | `AnswerPostCheckTest` 7, `TrustedQaContractTest`; T-35 lần 1 lộ dấu gộp `[#a, #b]` → sửa (spec v4), lần 2: 0 lộ | chờ |
| US-12 | R-12-3 theo CHÍNH, nêu PHỤ nói khác | **Đạt** | S2Q-01 thật, ảnh #4 | chờ |
| US-12 | R-12-4 lỗi thân thiện | **Đạt** | S-12-7 (e2e + Vitest), S-12-X | chờ |
| US-17 | R-17-1 gold 60 slide, κ trên 15 slide | **Một phần** — 60 slide có (35 dev Claude gán sau khi thấy đầu ra; 25 test Gemini); **κ chưa có** (cần người gán thứ hai) | `eval/gold/align.csv` | chờ |
| US-17 | R-17-2 ngưỡng khóa trước khi chạy | **Đạt** | `thresholds.yaml` locked_on 2026-12-06, commit d2228d8 trước lượt chạy | chờ |
| US-17 | R-17-3 một lệnh chạy qua API, ghi ngày + commit | **Đạt** | `make eval-align COURSE=5` / `eval-align.bat 5` | chờ |
| US-17 | R-17-4 cạnh baseline từ khóa, 10 slide trượt | **Đạt** | báo cáo align | chờ |
| US-19 | Gold 50 câu (10 không trả lời được) | **Đạt** — QA-01..25 Gemini (Claude review), QA-26..50 Claude; 40/40 mục/trang khớp sách; **Gemini rà chéo QA-26..50 chưa làm** (brief T-36) | `eval/gold/qa.csv` | chờ |
| US-19 | Thử NotebookLM 10 câu (T-20b) | **Chưa làm** — cần người dùng chạy tay | — | — |

## 4. Số liệu
| Phép đo | Ngưỡng đăng ký | Kết quả | Ghi chú |
|---|---|---|---|
| Đối chiếu Hit@3 — 60 slide (hybrid) | sàn 0,85 / mục tiêu 0,90 | **0,833 — KHÔNG ĐẠT sàn** | Hit@1 0,717; MRR 0,775; baseline từ khóa 0,667 |
| Đối chiếu Hit@3 — test 25 (độc lập) | (chỉ báo) | 0,760 | từ khóa 0,360; trượt đều là mục anh em/cha-con cùng chương |
| Đối chiếu Hit@3 — dev 35 (đã hiệu chỉnh) | R-06-3 ≥ 30/35 | 31/35 = 0,886 | không độc lập |
| "Không có trong sách" P / R | — | 1,0 / 1,0 | 2 slide gold |
| κ 15 slide | 0,6 (chỉ báo) | chưa có | |
| Hỏi đáp 20 câu thật | ≥ 11/15, ≥ 4/5 | 15/15, 5/5 (chờ xác nhận) | chậm nhất 13,4 s; từ chối tầng 1 ≈ 1 s |

## 5. Bị cắt / tồn đọng
| Hạng mục | Lý do | Chuyển sang |
|---|---|---|
| Hit@3 dưới sàn 0,85 | Trượt sát mục anh em/cha-con; không chỉnh theo tập test (luật) | S3: cải thiện trên dev mới + tập giữ riêng mới; ghi trong báo cáo align |
| κ đối chiếu | Cần người gán thứ hai độc lập | Người dùng gán `eval/gold/align_kappa_second.csv` |
| Xác nhận chấm T-35 | Người chấm phải khác người làm | Người dùng đánh dấu cột "Người dùng" trong GRADING.md |
| NotebookLM T-20b | Thao tác tay trên NotebookLM | Người dùng (S3 T-50 dùng chung) |
| Gemini rà chéo T-36, e2e/UI T-28/T-32/T-33 | Phiên Claude không gọi được Gemini; Claude tự làm T-28/32/33 | Brief `handoff/T-36.md` cho Gemini |
| Máy demo công khai | Chưa có VM (Q-4) | Khi có VM: `deploy/deploy.sh` + chạy lại `@live` |
| Release GitHub | `gh` chưa đăng nhập | Người dùng `gh auth login` |
| Chữ chân trang không gắn placeholder ở vài slide Trees | Cần lọc dòng lặp ở mức bộ slide | S3 |
| Mô hình chính gemini-3.8-flash quá tải nhiều lượt | Ngoài tầm kiểm soát; dự phòng S-11-6 gánh | Theo dõi |

## 6. Kết luận
- [ ] Đạt
- [x] **Đề xuất Đạt có điều kiện** — chức năng S2 hoạt động trọn luồng trên dữ liệu thật và mọi test xanh; điều kiện: (1) người dùng xác nhận chấm T-35; (2) Hit@3 đối chiếu dưới sàn — ghi nhận, cải thiện ở S3; (3) κ, NotebookLM, rà chéo T-36 chờ người; (4) chưa có máy demo công khai.
- [ ] Chưa đạt
