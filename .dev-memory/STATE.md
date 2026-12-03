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
