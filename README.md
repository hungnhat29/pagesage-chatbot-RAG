# Giấy Ôn Tập — Trợ lý ôn tập RAG

Web giúp sinh viên IT ôn thi từ giáo trình tiếng Anh (nguồn CHÍNH) và slide giảng viên (nguồn PHỤ):
- tải giáo trình PDF → mục lục 3 cấp có số trang in;
- tải slide (.ppt/.pptx/.pdf) → đối chiếu từng slide với tiểu mục và trang sách, gắn nhãn "Ngoài danh sách đọc" / "Không có trong sách";
- rà soát chỗ slide nói khác sách, có câu trích nguyên văn của sách để người học chọn ôn theo bên nào;
- hỏi bằng tiếng Việt, nhận trả lời có trích dẫn `[6.1, tr. 226]`, bấm vào xem đoạn sách gốc;
- lộ trình ôn theo từng bộ slide: tiểu mục cần đọc theo thứ tự sách, khoảng trang, cờ lệch, tick "Đã ôn" (không gọi Gemini);
- trang Kết quả benchmark: ba phép đo so với ngưỡng đã đăng ký trước.

Trang `/` là trang giới thiệu 3D kể chuyện theo cuộn (US-23: mô hình môn CTDL&GT dựng bằng three.js + React Three Fiber, camera đi qua 6 bước theo cuộn trang); thư viện môn học nằm ở `/courses`. Các trang dữ liệu không dùng canvas 3D.

Repo gồm mã nguồn (`backend/`, `frontend/`), quy trình SDD + TDD, spec từng user story, hệ thiết kế và bộ công cụ chạy/deploy.

**Trạng thái:** S1 (`v0.1`) và S2 (`v0.2`) đã nghiệm thu (`docs/sprints/sprint-<n>/ACCEPTANCE.md`). S3 (rà soát lệch, benchmark, demo) đang làm; mọi bản chạy đều trên Docker máy dev, chưa có server công khai.

## Chạy trên Windows (bấm đúp file .bat)
Cần cài: **Docker Desktop** (đang chạy). Muốn chạy test thì thêm Java 21, Maven 3.9, Node 22.

| File | Làm gì |
|---|---|
| `run-local.bat` | Tạo `.env` nếu chưa có, build và chạy postgres + backend + frontend bằng Docker, mở http://localhost:3000 |
| `seed.bat` | Tạo môn "CTDL&GT Java", tải giáo trình trong `docs/demo/`, chờ xử lý xong, in thời gian xử lý |
| `stop-local.bat` | Dừng toàn bộ (dữ liệu vẫn giữ; xóa hẳn: `docker compose down -v`) |
| `test-all.bat` | Chạy toàn bộ test: backend, lint, typecheck, Vitest, Playwright mock (`test-all.bat -SkipE2E` để bỏ Playwright) |
| `e2e-live.bat` | Chạy 5 test `@live` của 3 sprint (luồng chính + `@demo`, Gemini thật) trên bản đang chạy. Mặc định dùng PDF nhỏ cho nhanh; `e2e-live.bat -Pdf "docs\demo\...pdf"` để dùng sách thật (~17 phút) |
| `dump.bat` / `restore.bat -Dump backups\<ngày>.sql.gz` | Sao lưu DB vào `backups\` / khôi phục từ dump (XÓA dữ liệu hiện có). `backups\` không commit |
| `reset-db.bat` [`-ClearCache`] [`-Seed`] [`-Yes`] [`-NoBackup`] | Đưa DB về trống: tự sao lưu `backups\<ngày-giờ>-before-reset.sql.gz`, xóa mọi môn/tài liệu + tệp đã tải lên, **giữ cache Gemini** (nạp lại sách gần như không tốn hạn mức). `-ClearCache` xóa sạch cả cache; `-Seed` tạo lại môn demo |
| `eval-align.bat <id môn>` / `eval-discrepancy.bat <id môn> [dev\|test]` / `eval-qa.bat <id môn>` | Chạy benchmark qua API (xem mục "Benchmark") |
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
| `cd backend && mvn test` | 152 test: unit + contract (Testcontainers `pgvector/pgvector:pg16`, mô hình giả) + `RealBookTest` | cần Docker. `RealBookTest` chỉ chạy khi có sách trong `docs/demo/` |
| `cd frontend && npx vitest run` | 13 test component + API client | Windows: mở terminal ở `D:\…` (ổ chữ hoa), không phải `d:\…`; đừng chạy song song với Playwright |
| `cd frontend && npx playwright test --project=mock` | 65 test giao diện theo scenario, API giả lập, gồm kịch bản demo giả lập ở 375 / 768 / 1440 px | tự build và chạy Next ở cổng 3100 |
| `e2e-live.bat` / `BASE_URL=… npx playwright test --project=live` | các test `@live` của 3 sprint trên bản đang chạy, gồm `@demo` | cần khóa Gemini |
| `python -m unittest discover eval/scripts` | 30 test công cụ benchmark (tính chỉ số, hash tập test, ghi dần) | không gọi API |

Không test nào gọi Gemini thật. Chất lượng đo bằng benchmark (mục dưới).

## Demo
Kịch bản 10 phút, phương án dự phòng và cách dựng môn demo: [`docs/DEMO.md`](docs/DEMO.md). Ảnh từng bước của lượt giả lập: `docs/sprints/sprint-3/evidence/`.

## Benchmark (chạy lại)
Ngưỡng được khóa trong `eval/thresholds.yaml` **trước** khi chạy và không sửa sau khi thấy kết quả. Cần backend đang chạy và một môn có giáo trình READY (máy dev: môn 5).

| Phép đo | Lệnh (macOS/Linux · Windows) | Gold | Kết quả |
|---|---|---|---|
| Đối chiếu slide → mục (US-17) | `make eval-align COURSE=5` · `eval-align.bat 5` | `eval/gold/align.csv` (60 slide) | `eval/results/align/` |
| Rà soát lệch (US-18) | `make eval-discrepancy COURSE=5 SPLIT=dev` · `eval-discrepancy.bat 5 dev` | dev: `eval/gold/discrepancy-dev.csv`; test: `eval/gold/locked/` (người gán, Claude không đọc) | `eval/results/discrepancy/` |
| Hỏi đáp 50 câu (US-19) | `make eval-qa COURSE=5` · `eval-qa.bat 5` | `eval/gold/qa.csv` | `eval/results/qa/` + bảng chấm `_grading.csv` |
| Trang Kết quả | `make results` (`python -I eval/scripts/build_results.py`) | — | `frontend/public/eval/results.json` → `/results` |

Hỏi đáp: hết hạn mức giữa chừng thì chạy lại đúng lệnh đó, script tự làm tiếp từ `eval/results/qa/partial.json`. Chấm xong bảng `_grading.csv` (cột `grader_a`, `grader_b`, `final`) thì chạy `python -I eval/scripts/eval_qa.py --score <tệp _grading.csv>` rồi `make results`.

Rà soát lệch: script tải deck tổng hợp `eval-dev-claims-*` vào môn được chỉ định. Deck này sẽ lẫn vào câu "Slide nói khác" của hỏi đáp, nên sau khi đo trên môn demo hãy khôi phục bản dump sạch hoặc xóa deck (`docs/DEMO.md` mục 4).

Kết quả hiện có (2026-12-06): Hit@3 0,833 (dưới sàn 0,85); rà soát lệch dev P 1,000 / R 0,923 (không độc lập); hỏi đáp từ chối đúng 10/10, trích dẫn 0,817, trả lời đúng 37/40 **sơ bộ** (chờ chấm B + phân xử, `eval/results/qa/GRADING.md`).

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

## Giới hạn
- **Chưa có server công khai.** Mọi nghiệm thu chạy trên Docker máy dev. Kịch bản deploy VPS có sẵn (mục dưới) nhưng chưa chạy thật.
- **Gemini free tier:** embedding 1000 lượt/ngày/dự án, giới hạn số lượt/phút cho chat. Tải một cuốn sách mới khoảng 17 phút, benchmark hỏi đáp có thể phải chạy qua hai ngày. Ở free tier, Google có thể dùng dữ liệu gửi lên.
- **Đối chiếu:** Hit@3 = 0,833 trên 60 slide, **dưới sàn 0,85 đã đăng ký**. Trên 25 slide độc lập chỉ 0,760, nghĩa là bộ tham số còn khớp quá sát tập dev.
- **Rà soát lệch:** số trên split dev (P 1,000 / R 0,923) do Claude, người chỉnh prompt, viết gold nên **không độc lập**. Số chính thức cần tập test 70 khẳng định do người gán. Trên 3 lệch đã biết của bộ Stacks bắt được 2/3. Mỗi bộ slide tốn khoảng 2 lượt chat/slide ở lần đầu (sau đó dùng cache).
- **Hỏi đáp:** người chấm A (Claude) và B (Gemini) đều là LLM; điểm chính thức là cột `final` do người phân xử.
- **Không có đăng nhập.** Ra Internet phải đặt sau Caddy có mật khẩu (mục Deploy).
- Chỉ hỗ trợ giáo trình PDF có lớp chữ (không OCR) và mục lục in; slide `.ppt` cũ đọc bằng Apache POI nên có thể mất bố cục.
- **Landing 3D (US-23):** chỉ chạy ở trình duyệt (`dynamic(..., { ssr: false })`), HTML ban đầu chỉ có khung chờ nền `sky`. Chunk cảnh 3D khoảng 1,0 MB (≈ 290 KB gzip), chỉ tải ở `/`. Máy không có WebGL thấy minh họa CSS thay cho canvas, nội dung và timeline vẫn dùng được. `@react-three/fiber@9.7.0` khai peer `react <19.3` trong khi app dùng React 19.3.1: `package.json` có `overrides` cho riêng gói này; toàn bộ e2e (kể cả so ảnh với bản mẫu) chạy xanh trên 19.3.1. Test Playwright vẽ WebGL bằng swiftshader (CPU) nên chậm: bộ US-23 mất khoảng 10 phút.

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
| S3 | Landing + rà soát lệch có trích nguyên văn; trang kết quả 3 phép đo + so với NotebookLM; demo 10 phút (`docs/DEMO.md`) |
