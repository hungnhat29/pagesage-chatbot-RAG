# STATE
Cập nhật: 2026-12-01 (cuối phiên)
Ngày làm việc: 2026-12-01
Pha: P8 Nghiệm thu — chờ người dùng phản hồi
Sprint: S1 xong phần code + test; nghiệm thu "đề xuất Đạt có điều kiện" (docs/sprints/sprint-1/ACCEPTANCE.md)
Task hôm nay: T-S1-US00 DONE (trừ R-00-3 phần người, R-00-4 CI GitHub, R-00-5 hạn mức), T-S1-US01 DONE (trừ R-01-6 đo sách thật), T-S1-US11 DONE phần tất định (deploy/live BLOCKED Q-2)
Chờ người dùng: Q-1 (20 mục sách thật), Q-2 (GEMINI_API_KEY + sách Goodrich + hạn mức), Q-3 (người duyệt spec thứ hai)
Bước tiếp theo khi có khóa: .env → docker compose up -d --build → make seed SEED_PDF=… → BASE_URL=http://localhost:3000 npx playwright test --project=live → cập nhật ACCEPTANCE.md, README "Số đo"/"Gemini"
Bước tiếp theo S2: đọc docs/sprints/sprint-2/IMPL_PLAN.md; /sdd-spec cho US-02, US-06, US-11 (đủ, R-11-2), US-12, US-17 (spec còn draft); làm tiếp việc tồn đọng S1 ở trên trước
Lệnh test: backend `cd backend && mvn -B test` (50) · frontend từ PowerShell `Set-Location 'D:\duanlinhtinh\mockprj\frontend'`: `npx vitest run` (12), `npx eslint .`, `npx tsc --noEmit`, `npx playwright test --project=mock` (20)
Trạng thái máy: docker compose đang chạy (mockprj-postgres/backend/frontend), .env tạo từ .env.example (khóa trống). Thư mục KHÔNG phải git repo.

## Cập nhật 2026-12-03
- Đã làm (lần 2): model gemini-3.8-flash (free, Stable) + gemini-embedding-001; S-01-13 bổ sung cấp 3 từ Contents in (spec US-01 v4); RealBookTest trên sách docs/demo: 20/20, 204/204; backend 55/55, Vitest 12/12, e2e mock 20/20; file .bat ở gốc (run-local, seed, stop-local, test-all, e2e-live, dev-local); deploy/ (Caddy HTTPS + Basic Auth, deploy.sh); README viết lại.
- Đang chờ người dùng: (1) GEMINI_API_KEY lưu vào .env (khuyên tạo ở AI Studio, project KHÔNG gắn billing để giữ free tier); (2) VM Google Cloud (trial 300 USD) e2-medium Ubuntu 24.04, mở HTTP/HTTPS, khóa SSH ~/.ssh/ontap_gcp, IP tĩnh; (3) deploy/.env.prod.
- (chiều 03/12) ĐÃ CÓ khóa Gemini; seed sách thật DONE 1.032 s (Docker local: course 5, doc 4); QA thật ≤ 20 s; e2e @live 2/2 local. Thêm S-01-14 EmbeddingRateLimiter (US-01 v5) và S-11-6 mô hình dự phòng gemini-3.5-flash-lite (US-11 v3). Test: backend 65, Vitest 12, mock 20. ACCEPTANCE 11/15 AC đạt. Khóa SSH đã tạo: C:\Users\hungp\.ssh\ontap_gcp(.pub). CÒN: VM Google Cloud + deploy/.env.prod từ người dùng.
- Khi có VM: SSH_KEY=~/.ssh/ontap_gcp deploy/deploy.sh ontap@<IP> → e2e live trên https://<IP>.sslip.io (Playwright cần httpCredentials cho Basic Auth) → cập nhật ACCEPTANCE.md (R-01-6, R-11-1/3/4) + README Số đo.

## Cập nhật 2026-12-03 (quy trình S2–S3)
- Đổi quy trình theo yêu cầu người dùng: S2/S3 chạy trong 1 phiên Claude, không chia TV/giờ; task đơn giản giao Gemini 3.8 (Antigravity) qua brief `docs/sprints/sprint-<n>/handoff/T-xx.md` (mẫu `docs/process/AGENT_HANDOFF.md`), worktree `../mockprj-agent`, nhánh `agent/T-xx-…`; Claude review rồi merge vào nhánh US.
- Rule Git cả 3 sprint (`docs/process/SDD-TDD.md` §9, CLAUDE.md): mỗi US nhánh `feat/US-xx-…` từ main → spec → test đỏ → xanh → commit + push nhánh → cổng 9.2 xanh → Claude tự merge --no-ff vào main + push. Tag v0.1/v0.2/v1.0.
- Việc đầu tiên trước S2: `git init`, commit baseline S1 lên `main`, tag v0.1, thêm remote (chờ Q-5). Khi có git, hook check-spec-sync bắt đầu có hiệu lực.
- S3: tập test lệch khóa ở `eval/gold/locked/`, thêm deny `Read(eval/gold/locked/**)` vào .claude/settings.json ở T-39.

## Cập nhật 2026-12-03 (tối) — UI v2 + Git + mở S2
- UI S1 đã chuyển sang design/DESIGN.md v2: `frontend/app/styles/ui.css` thay `paper.css`, tokens.css chép từ design/tokens.css, `Loader` thay `PaperLoader`, `CourseHeader` mới, CourseTabs dạng pill bar, QA có cột "Nguồn của câu trả lời". Vitest 12/12, e2e mock 20/20, tsc/eslint sạch. Ảnh: docs/sprints/sprint-1/evidence/S1-v2-*.png. design-guard skill đã cập nhật luật v2.
- Git: `git init -b main`, `.gitattributes` (eol=lf, *.pdf binary), commit baseline + tag `v0.1` (CỤC BỘ). user.name hungnhat29 (repo config).
- GitHub: đã cài gh 2.106 (winget, scope user — PowerShell cần nạp lại Path). CHƯA đăng nhập: auto-mode chặn lấy token từ Credential Manager → người dùng phải tự `gh auth login`. Sau đó: `gh repo create <tên> --private --source . --push` → `git push origin --tags` → `gh release create v0.1 -F docs/releases/v0.1.md`.
- File Gemini S2 (eval/gold/qa.csv, align_draft_25_gemini.csv, GEMINI_S2_RESULT.md) chưa commit — chờ review, sẽ vào nhánh feat/US-19-gold-qa và feat/US-17-eval-align.

## Checkpoint 2026-12-03 — S2: US-02 XONG (merge main e0678b9)
- Remote: https://github.com/hungnhat29/pagesage-chatbot-RAG.git (origin). main đã có v0.1 (tag đã push), US-19 gold 25 câu, PR #1 (người dùng tự merge feat/US-17-eval-align trên GitHub), US-02.
- Release GitHub v0.1: CHƯA tạo — cần người dùng `gh auth login` (gh đã cài, Path user) rồi `gh release create v0.1 -F docs/releases/v0.1.md`.
- US-02: spec v3; backend 99/99; Vitest 12/12; e2e mock 30/30. Claude tự làm T-28(US-02)/T-32 thay Gemini.
- Quy tắc người dùng: sau MỖI US (code→test→commit→push→merge main) DỪNG và hỏi có tiếp tục không.
- Tiếp theo (khi người dùng đồng ý): US-06 — spec v2 đã commit ở nhánh feat/US-06-alignment (fe3ac1f); cần rebase/merge main vào nhánh, viết V3 migration bảng alignment + alignment_slide, HybridRanker, SearchRepository, AlignmentService/Pipeline/Controller, trang Đối chiếu. Sau đó US-12 (spec chưa viết), US-17 (cần 35 slide Stacks/List + κ do người dùng gán), T-35/T-20b cần người dùng.

## Checkpoint 2026-12-06 — S2: US-02, US-06, US-12 XONG (main a581e19)
- US-06: hiệu chỉnh thật trên 35 slide dev (boost 0,002, ngưỡng 0,68, slide nội dung theo phần thân) → Hit@3 31/35, R-06-4 đạt. Gold `eval/gold/align.csv` 60 dòng (35 dev Claude gán sau khi thấy đầu ra; 25 test Gemini) trên nhánh feat/US-17-eval-align.
- US-12: viết lại VI→EN (rewriteChatModel = dự phòng), RRF 5 CHÍNH + 2 PHỤ, từ chối tầng 1 cosine < 0,60, hậu kiểm theo câu + dấu gộp [#a, #b]. T-35 thật: 15/15, 5/5, R-11-2 10/10 (chờ người dùng xác nhận `eval/results/qa-s2/GRADING.md`).
- DB dev (Docker): môn 5 = sách thật (doc 4) + 2A-Stacks (doc 7) + 1-ListDataStructures (doc 8); danh sách đọc "6.1; 3.1–3.4".
- Mô hình chính gemini-3.8-flash quá tải ~90% lượt (2026-12-06) — dự phòng gánh.
- Tiếp: US-17 (spec, eval_align.py, khóa thresholds, đo test 25 slide), US-19 T-36 (25 câu gold), nghiệm thu S2.

## Cập nhật 2026-12-06 — S2 HOÀN THÀNH (tag v0.2, đề xuất Đạt có điều kiện)
- Biên bản: docs/sprints/sprint-2/ACCEPTANCE.md; release notes docs/releases/v0.2.md; bằng chứng docs/sprints/sprint-2/evidence/S2-*.png.
- Test: backend 136, Python eval 14, Vitest 13, e2e mock 41, live 4/4 (LIVE_SLIDES=2A-Stacks.ppt giải nén từ docs/demo/1_CSD201.zip).
- Số đo: align Hit@3 0,833/60 (DƯỚI sàn 0,85), test 0,76; QA T-35 15/15 + 5/5 (chờ người dùng xác nhận GRADING.md).
- Chờ người dùng: xác nhận T-35; κ (eval/gold/align_kappa_second.csv); NotebookLM T-20b; giao Gemini handoff/T-36.md; gh auth login (release v0.1, v0.2); VM demo (Q-4); đọc lại spec US-02/06/12/17.
- Tiếp: Sprint 3 (docs/sprints/sprint-3/IMPL_PLAN.md) — US-08, US-18, US-19 eval, US-22, US-14 (Should).

## Checkpoint 2026-12-06 — S3: US-08, US-18 XONG (main e71c137)
- US-08: backend `vn.ontap.discrepancy` (CachedChat + llm_cache, QuoteCheck, prompt v2, chờ-thử-lại 429), trang `/courses/[id]/discrepancy` theo artboard. R-08-4 thật 2/3 (slide 5, 10; trượt 17).
- US-18: `eval/scripts/eval_discrepancy.py` (PDF bộ khẳng định → API), gold dev 30 (Claude) → P 1,00 R 0,92 (không độc lập). Test 70: chờ người dùng + Gemini (handoff/T-43.md), `.claude/settings.json` deny đọc eval/gold/locked.
- DB dev môn 5 có thêm bộ "eval-dev-claims-*.pdf" (tài liệu PHỤ do eval tạo) và 2B-Queues/4A/4B-Trees.
- Tiếp: US-19 (eval_qa + trang Kết quả), US-22 (landing "/", thư viện chuyển "/courses", kịch bản demo + chạy giả lập 3 viewport + live 3 lần, README, dump), US-14 quyết định ở điểm cắt.

## Checkpoint 2026-12-06 (chiều) — S3: US-19, US-22 XONG; US-14 đang ở nhánh
- US-22 (main 65e423f, 5fa42e0): landing `/` (CSS phẳng, không 3D, số liệu từ DB — bước 1 là Stacks 4 → 6.1.1 tr. 227 vì Stacks 3 hạng 1 là 6.1), thư viện `/courses`, demo giả lập 9 bước × 375/768/1440 (`e2e/US-22.spec.ts`, ảnh `docs/sprints/sprint-3/evidence/`), `docs/DEMO.md`, README (Demo, Benchmark, Giới hạn), `dump.bat`/`restore.bat` + `make restore` (thử khôi phục vào DB riêng 3 s). Dump: `backups/2026-12-06.sql.gz` (8,7 MB, không commit).
- Lỗi tìm ra nhờ demo giả lập: `.choice:hover` đè trạng thái chọn (S-08-6, đã sửa); landing 375 bảng số liệu nằm trên hero (S-22-B).
- US-14 (nhánh feat/US-14-study-path): spec v4, V5 study_progress, GET/PATCH `/api/courses/{id}/study-path`, trang `/courses/[id]/study-path` + tab "Lộ trình ôn". Còn: soát DB thật môn 5, cổng 9.2, merge.
- Test hiện tại: backend 152 (+12 US-14), Vitest 15, e2e mock 74, Python 30.
- Chờ hạn mức Gemini (reset 15:00 ICT): eval QA 50 câu (resume partial.json), `@demo` live ×3, live e2e S1–S2.

## Cập nhật 2026-12-06 (tối) — S3 HOÀN THÀNH (tag v1.0, đề xuất Đạt có điều kiện)
- Biên bản docs/sprints/sprint-3/ACCEPTANCE.md; release notes docs/releases/v1.0.md; bằng chứng docs/sprints/sprint-3/evidence/ (demo giả lập 27 ảnh, live-r{1,2,3}-*, live-results-*).
- Test: backend 164, Python 36, Vitest 15, e2e mock 80, live 5/5 (S1–S3), `@demo` 3/3.
- QA 50 câu thật (`42b0681`): từ chối 10/10, trích dẫn 0,817, đúng 37/40 SƠ BỘ (Claude A). Chờ Gemini chấm B trên bảng blind + người dùng phân xử (handoff/T-44.md).
- Sửa khi nghiệm thu: Dockerfile chép public/ (L-009); trang Kết quả 375 px (US-19 spec v3, S-19-R, L-010); DB demo dọn chỉ còn môn 5, gỡ deck eval-dev-claims (L-011).
- Dump: backups/S3.sql.gz = backups/2026-12-06.sql.gz (sạch, 5 MB); 2026-12-06-pre-clean.sql.gz, 2026-12-06-before-qa.sql.gz (có môn test + deck eval).
- Chờ người dùng: ký ACCEPTANCE S3; T-43 tập test 70 + hash; T-44 chấm B + phân xử QA; NotebookLM T-20b; κ; video; VM demo (Q-4); gh auth login (release); đọc lại spec US-08/14/18/19/22.

## Cập nhật 2026-12-06 (tối) — US-23 landing 3D (v1.1)
- US-23 merge vào main (9b36936): `/` là cảnh R3F kể chuyện theo cuộn (components/landing3d, chép nguyên bàn giao design/handoff/landing-3d), route group `app/(app)` cho courses/results.
- Test: e2e mock 99 (US-23 22 test, ~10 phút vì swiftshader), Vitest 15, backend 164, @demo live 1/1 trên Docker. Ảnh preview ↔ app: docs/sprints/v1.1/evidence/.
- Chờ người dùng: xác nhận spec US-23 v3 (làm rõ phép so ảnh S-23-2/3, "Chờ chủ dự án xác nhận" trong Lịch sử); nghiệm thu theo danh sách tick; tag v1.1 sau nghiệm thu; vẫn chờ ký ACCEPTANCE S3.
