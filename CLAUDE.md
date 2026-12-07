# CLAUDE.md — Trợ lý ôn tập RAG

Web giúp sinh viên IT ôn thi từ giáo trình tiếng Anh (nguồn CHÍNH) và slide của giảng viên (nguồn PHỤ): đối chiếu slide ↔ tiểu mục/trang sách, rà soát chỗ slide lệch sách, hỏi đáp tiếng Việt có trích dẫn. Dự án chạy 3 sprint × 2 ngày theo **SDD + TDD**; mỗi sprint kết thúc bằng một bản deploy được nghiệm thu.

## Đọc trước khi làm bất cứ việc gì
1. `docs/process/SDD-TDD.md` — quy trình bắt buộc.
2. `docs/sprints/sprint-<n>/IMPL_PLAN.md` — kế hoạch sprint hiện tại.
3. `specs/US-xx/` của US đang làm.
4. `DESIGN.md` — mọi quyết định thị giác.

## Luật cứng
- **Không code sản phẩm khi spec chưa `status: approved`.** Dùng `/sdd-spec US-xx`.
- **Test trước, code sau.** Dùng `/tdd-cycle S-xx-n` cho backend/unit, `/e2e-from-spec US-xx` cho giao diện. Không sửa, xóa hay skip test để cho qua.
- **Không gọi Gemini thật trong test.** Dùng `FakeChatModel` / `FakeEmbeddingModel`. Chất lượng LLM đo bằng `/rag-eval`.
- **Không sửa ngưỡng trong `eval/thresholds.yaml` sau khi đã thấy kết quả.**
- **Giao diện theo `DESIGN.md`:** không thêm màu, font, bóng, easing ngoài token. Chạy `/design-guard` trước PR giao diện. Trang dữ liệu không dùng canvas 3D để **trình bày dữ liệu**. Được phép dùng **một** canvas nền trang trí (`AmbientBackground`, `aria-hidden`, không nhận chuột, có nút tắt, đứng yên khi reduced-motion) theo `design/handoff/glass-ui/README.md`. Bảng, khung đọc, hội thoại luôn nằm trên lớp `surface-solid`. Cảnh 3D kể chuyện chỉ có ở landing `/` (US-23).
- **Không commit** khóa API, `.env`, giáo trình đầy đủ, dump DB có nội dung sách.
- Hook `Stop` (`.claude/hooks/check-spec-sync.sh`) chặn kết thúc lượt nếu code sản phẩm đổi mà không có test/spec đổi theo. Không tắt hook.

## Bản đồ skill
| Việc | Skill |
|---|---|
| Viết/cập nhật spec, plan, tasks cho US | `/sdd-spec` (dự án) |
| Vòng đỏ → xanh → refactor | `/tdd-cycle` (dự án) |
| Scenario giao diện → Playwright | `/e2e-from-spec` (dự án) |
| Code AI: LangChain4j + Gemini | `langchain4j-gemini` (dự án, tự nạp khi đụng code AI) |
| Benchmark | `/rag-eval` (dự án) |
| Soát giao diện với DESIGN.md / Figma | `/design-guard` (dự án) + `figma-implement-design` (Figma, chính chủ) |
| Deploy + nghiệm thu cuối sprint | `/sprint-acceptance` (dự án) |
| Cảnh 3D (landing `/`, US-23) | `EnzeD/r3f-skills`; mã bàn giao `design/handoff/landing-3d` |
| Kính + nền cầu mờ (mọi trang trừ `/`, US-26) | mã bàn giao `design/handoff/glass-ui`; DESIGN.md mục "Kính và nền 3D (v2.1)" |

## Kiến trúc
- `backend/` Java 21 + Spring Boot 3.4+, LangChain4j (spring-boot-starter), PostgreSQL 16/17 + pgvector, Flyway, Apache POI (.ppt/.pptx), PDFBox (.pdf).
- `frontend/` Next.js (App Router) + Tailwind v4; token sinh từ `DESIGN.md`; Vitest + Testing Library; Playwright (project `mock` và `live`).
- `eval/` bộ gold (`gold/`), ngưỡng (`thresholds.yaml`), kết quả (`results/`).
- `specs/US-xx/{spec,plan,tasks}.md` — nguồn sự thật về hành vi.
- Docker Compose: `postgres`, `backend`, `frontend`.

## Lệnh
| Lệnh | Việc |
|---|---|
| `make up` | Chạy toàn bộ bằng Docker Compose ở máy dev |
| `make test` | Test backend + frontend (unit, contract) |
| `make e2e` | Playwright project `mock` |
| `make deploy` / `make seed` / `make dump` | Deploy máy demo / tạo môn demo / sao lưu DB |
| `make eval-align` / `make eval-discrepancy` / `make eval-qa` | Benchmark |

## Quy ước Git (cả 3 sprint — chi tiết `docs/process/SDD-TDD.md` mục 9)
- **Mỗi US một nhánh** `feat/US-xx-<mô-tả>` tách từ `main` mới nhất → spec → test đỏ → code xanh → refactor → **commit + push nhánh** → toàn bộ test xanh (cổng 9.2) → **Claude tự merge `--no-ff` vào `main` và push**. Không PR, không chờ người duyệt.
- Commit: `spec(US-xx): …`, `test(US-xx): S-xx-n …`, `feat(US-xx): S-xx-n …`, `refactor(US-xx): …`, `data(US-xx): …`, `eval(US-xx): …`, `chore: …`. Commit `test` đỏ đi trước `feat` xanh.
- Không merge khi còn test đỏ; không `push --force` lên `main`. Tag sau nghiệm thu: `v0.1`, `v0.2`, `v1.0`.

## Sprint 2–3: một phiên Claude + agent phụ
- Không chia thành viên, không đóng khung giờ; IMPL_PLAN chỉ giữ thứ tự pha và cổng.
- Task đơn giản (e2e đỏ, trang UI theo spec, nháp/gán nhãn gold) giao **Gemini 3.8 (Antigravity)** bằng brief `docs/sprints/sprint-<n>/handoff/T-xx.md` (mẫu `docs/process/AGENT_HANDOFF.md`), làm trong worktree `../mockprj-agent`, nhánh `agent/T-xx-…`. **Claude review theo checklist rồi mới merge vào nhánh US.**
- Claude giữ: spec, code lõi, prompt, eval, deploy, merge.
