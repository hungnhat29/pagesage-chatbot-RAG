# Giấy Ôn Tập — Trợ lý ôn tập RAG

Web giúp sinh viên IT ôn thi từ giáo trình tiếng Anh (nguồn CHÍNH) và slide giảng viên (nguồn PHỤ, từ Sprint 2): tải giáo trình PDF → mục lục 3 cấp có số trang in → hỏi bằng tiếng Việt, nhận trả lời có trích dẫn `[6.1, tr. 226]`, bấm vào xem đoạn sách gốc.

Repo gồm mã nguồn (`backend/`, `frontend/`), quy trình SDD + TDD, spec từng user story, hệ thiết kế và bộ công cụ chạy/deploy.

**Trạng thái:** Sprint 1 xong; 11/15 AC đạt với sách thật + Gemini thật trên bản Docker local; còn chờ deploy server công khai (`docs/sprints/sprint-1/ACCEPTANCE.md`).

## Chạy trên Windows (bấm đúp file .bat)
Cần cài: **Docker Desktop** (đang chạy). Muốn chạy test thì thêm Java 21, Maven 3.9, Node 22.

| File | Làm gì |
|---|---|
| `run-local.bat` | Tạo `.env` nếu chưa có, build và chạy postgres + backend + frontend bằng Docker, mở http://localhost:3000 |
| `seed.bat` | Tạo môn "CTDL&GT Java", tải giáo trình trong `docs/demo/`, chờ xử lý xong, in thời gian xử lý |
| `stop-local.bat` | Dừng toàn bộ (dữ liệu vẫn giữ; xóa hẳn: `docker compose down -v`) |
| `test-all.bat` | Chạy toàn bộ test: backend, lint, typecheck, Vitest, Playwright mock (`test-all.bat -SkipE2E` để bỏ Playwright) |
| `e2e-live.bat` | Chạy 2 test `@live` (luồng chính, Gemini thật) trên bản đang chạy. Mặc định dùng PDF nhỏ cho nhanh; `e2e-live.bat -Pdf "docs\demo\...pdf"` để dùng sách thật (~17 phút) |
| `dev-local.bat` | Chế độ sửa code: chỉ postgres chạy trong Docker; backend (`mvn spring-boot:run`) và frontend (`next dev`) mở hai cửa sổ riêng |

Đặt `NOPAUSE=1` nếu chạy .bat từ script khác (không dừng ở `pause`). Các .bat gọi script PowerShell trong `scripts/windows/`.

**Bước đầu tiên:** lấy khóa Gemini miễn phí tại https://aistudio.google.com/apikey, mở `.env` và điền `GEMINI_API_KEY=...`. Không có khóa thì web vẫn chạy, nhưng xử lý giáo trình dừng ở 40% (bước tạo chỉ mục) với lý do và nút "Chạy lại", còn hỏi đáp báo "Chưa cấu hình khóa Gemini trên máy chủ."

## Chạy trên macOS / Linux
```bash
cp .env.example .env                 # điền GEMINI_API_KEY
docker compose up -d --build         # postgres (pgvector) + backend :8080 + frontend :3000
curl http://localhost:8080/health    # {"db":"UP","status":"UP"}
make seed SEED_PDF="docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf"
```

## Test
| Lệnh | Phủ | Ghi chú |
|---|---|---|
| `cd backend && mvn test` | 65 test: unit + contract (Testcontainers `pgvector/pgvector:pg16`, mô hình giả) + `RealBookTest` | cần Docker. `RealBookTest` chỉ chạy khi có sách trong `docs/demo/` |
| `cd frontend && npx vitest run` | 12 test component + API client | Windows: mở terminal ở `D:\…` (ổ chữ hoa), không phải `d:\…` |
| `cd frontend && npx playwright test --project=mock` | 20 test giao diện theo scenario, API giả lập | tự build và chạy Next ở cổng 3100 |
| `e2e-live.bat` / `BASE_URL=… LIVE_PDF=… npx playwright test --project=live` | 2 test luồng chính trên bản đang chạy | cần khóa Gemini |

Không test nào gọi Gemini thật. Chất lượng câu trả lời đo bằng `/rag-eval` (Sprint 3).

## Gemini (gói miễn phí)
- **Chat:** `gemini-3.8-flash`. Bản Stable, miễn phí ở free tier, hỗ trợ structured output. Kiểm trên https://aistudio.google.com/docs/models/gemini-3.8-flash ngày 2026-12-01.
- **Chat dự phòng:** `gemini-3.5-flash-lite` (miễn phí). Ngày 2026-12-03 `gemini-3.8-flash` trả 503 "high demand" liên tục ở free tier, nên khi mô hình chính lỗi, timeout (12 s, biến `GEMINI_CHAT_TIMEOUT_SECONDS`) hoặc hết hạn mức, backend hỏi lại đúng một lần bằng mô hình dự phòng (`GEMINI_CHAT_FALLBACK_MODEL`; để trống thì tắt dự phòng).
- **Embedding:** `gemini-embedding-001`, `outputDimensionality=768` (khớp `vector(768)`; HNSW của pgvector giới hạn 2000 chiều). Miễn phí ở free tier.
- Đổi mô hình qua biến môi trường `GEMINI_CHAT_MODEL` và `GEMINI_EMBEDDING_MODEL`, không sửa code. Đổi mô hình embedding thì phải xử lý lại toàn bộ giáo trình.
- Retry `GEMINI_MAX_RETRIES=3`, timeout `GEMINI_TIMEOUT_SECONDS=60`. Mỗi lời gọi chat ghi số token vào log.
- **Hạn mức free tier đã đo (2026-12-03, từ lỗi 429 thật của project):** embedding `gemini-embedding-001` = **100 đoạn/phút** và **30 000 token/phút**. Backend tự giới hạn `EMBEDDING_TPM=27000`, `EMBEDDING_RPM=90` (để dư 10%), lô 16 đoạn; gặp 429 thì chờ 60 s rồi thử lại tối đa 5 lần. Sách 738 trang ≈ 864 đoạn ≈ 470k token → **khoảng 18 phút** tạo chỉ mục. Hạn mức chat của `gemini-3.8-flash`: xem https://aistudio.google.com/rate-limit (Google không công bố trên trang tài liệu).
- **Dữ liệu:** ở free tier, Google có thể dùng dữ liệu gửi lên để cải thiện sản phẩm. Giáo trình và câu hỏi đều được gửi tới Gemini; giao diện hỏi đáp có ghi chú điều này.

## Số đo
| Ngày | Máy | Sách | Trang | Kết quả | Ghi chú |
|---|---|---|---|---|---|
| 2026-12-01 | máy dev, test | fixture tổng hợp | 288 | ~1 s | mô hình giả, không gọi Gemini |
| 2026-12-01 | máy dev, test (`RealBookTest`) | Goodrich 6th ed. (`docs/demo`) | 738 | đọc PDF + mục lục ~5,7 s; 329 mục (22 chương / 103 mục / 204 tiểu mục), 864 đoạn | 20/20 mục mẫu khớp mục lục in; 204/204 tiểu mục nằm đúng trang; 6.1 → tr. 226 |
| 2026-12-01 | máy dev, Docker (`seed.bat`) | Goodrich 6th ed. | 738 | tải lên qua proxy + đọc + chia đoạn xong; dừng ở 40% (chưa có khóa) | DB: 329 mục, 6.1.1 @ tr. 227 |
| 2026-12-03 | máy dev, Docker, Gemini free tier (`seed.bat`) | Goodrich 6th ed. | 738 | **1.032 s (~17,2 phút) tới DONE**; 864/864 đoạn có embedding | bị giới hạn bởi 30k token/phút của free tier |
| 2026-12-03 | máy dev, Docker, Gemini free tier | hỏi "Stack khác queue thế nào?" / "Stack là gì?" | — | **5,5 s / 13,6 s** | trích dẫn `[6.1, tr. 226]`, `[6.2, tr. 238]`, `[6.1.1, tr. 227]`; trả lời bởi mô hình dự phòng vì `gemini-3.8-flash` đang 503 |

## Deploy lên server
Cấu hình tối thiểu: VPS Linux **2 vCPU, ≥ 2 GB RAM** (Spring Boot ~600 MB, Postgres ~200 MB, Next ~150 MB; script tự tạo thêm 2 GB swap). Không cần GPU.
1. `cp deploy/.env.prod.example deploy/.env.prod` rồi điền khóa Gemini, mật khẩu DB, `SITE_ADDRESS` (tên miền, hoặc `<IP>.sslip.io` để có HTTPS miễn phí) và mật khẩu vào web (`BASIC_HASH`).
2. Mở cổng 80 và 443 trên firewall của nhà cung cấp.
3. Từ Git Bash ở gốc repo: `SSH_KEY=~/.ssh/<khóa> deploy/deploy.sh ubuntu@<IP>`. Script tự cài Docker, chép mã nguồn (không chép sách), build và chạy với `deploy/docker-compose.prod.yml`.

Ngoài Internet chỉ thấy **Caddy**: HTTPS tự động và có mật khẩu (Basic Auth), vì app chưa có đăng nhập. Không có mật khẩu thì ai cũng dùng được hạn mức Gemini và đọc được trích đoạn sách có bản quyền. Postgres và backend không mở cổng ra ngoài.

## Bắt đầu đọc từ đâu (thành viên nhóm / Claude Code)
1. `docs/process/SDD-TDD.md` — quy trình bắt buộc.
2. `docs/sprints/sprint-<n>/IMPL_PLAN.md`, `specs/US-xx/`.
3. `design/DESIGN.md` — mọi quyết định thị giác.
4. `.dev-memory/STATE.md` và `.dev-memory/PROJECT_MAP.md` — điểm dừng và bản đồ mã nguồn, để khỏi đọc lại cả repo.

## Cấu trúc
```
backend/          Java 21, Spring Boot 3.5, JdbcTemplate, Flyway, PDFBox, LangChain4j (Gemini)
frontend/         Next.js 16, Tailwind 4, Vitest, Playwright (mock + live)
deploy/           compose production (Caddy), deploy.sh, .env.prod.example
scripts/          seed.sh, scripts/windows/*.ps1 (được các .bat ở gốc gọi)
specs/US-xx/      spec.md, plan.md, tasks.md — nguồn sự thật về hành vi
docs/             backlog, quy trình, IMPL_PLAN + ACCEPTANCE từng sprint, demo/ (sách + slide, KHÔNG commit)
design/           DESIGN.md + tokens.css
eval/             thresholds.yaml (khóa trước khi chạy), gold/, results/
.claude/          7 skill dự án + hook Stop kiểm spec/test
.dev-memory/      bộ nhớ phát triển giữa các phiên
```

## Ba sprint
| Sprint | Bản deploy nghiệm thu |
|---|---|
| S1 | Tạo môn → tải giáo trình → mục lục có trang → hỏi 1 câu có trích dẫn |
| S2 | Tải slide (.ppt/.pptx/.pdf) → bảng đối chiếu slide ↔ tiểu mục + trang; hỏi đáp ưu tiên giáo trình, biết từ chối; có Hit@3 |
| S3 | Rà soát lệch có trích nguyên văn; trang kết quả 3 phép đo + so với NotebookLM; demo 10 phút |
