# Quy trình SDD + TDD cho sprint 2 ngày

Mục tiêu: trong 2 ngày, mỗi user story đi hết **Spec → Test đỏ → Code xanh → Refactor → Deploy → Nghiệm thu**, và mọi dòng code truy được về một Scenario ID.

## 1. Hai mô hình khớp nhau thế nào

| Lớp | SDD (Spec-Driven Development) | TDD (Test-Driven Development) |
|---|---|---|
| Đơn vị | User story → requirement `R-xx-n` → scenario `S-xx-n` | Mỗi scenario → ít nhất một test |
| Sản phẩm | `specs/US-xx/spec.md`, `plan.md`, `tasks.md` | Test JUnit / Vitest / Playwright mang Scenario ID |
| Cổng chặn | Spec `status: approved` trước khi code | Test đỏ trước khi code; toàn bộ test xanh trước khi merge |
| Người giữ cổng | Người duyệt spec (khác người viết; từ S2: người dùng ủy quyền cho Claude) | Toàn bộ test xanh + Claude review trước khi tự merge (mục 9.2) |

Chuỗi truy vết: **AC (backlog) → R-xx-n → S-xx-n → test → commit → bằng chứng nghiệm thu**.

## 2. Nhịp một sprint 2 ngày

| Khung giờ | Việc | Đầu ra / cổng |
|---|---|---|
| D1 08:30–09:30 | Sprint planning: đọc IMPL_PLAN, chốt vạch cắt | Mỗi người biết task và thứ tự |
| D1 09:30–10:30 | **SDD:** `/sdd-spec` cho các US của sprint; duyệt chéo | **Cổng 1:** spec `approved` |
| D1 10:30–11:30 | **TDD đỏ:** contract test + unit test + e2e (`/tdd-cycle`, `/e2e-from-spec`) | Test đỏ đúng lý do, có Scenario ID |
| D1 13:30–16:30 | **TDD xanh:** code tối thiểu từng scenario; dữ liệu gold làm song song | PR nhỏ, CI xanh |
| D2 08:30–11:30 | Xanh nốt + **refactor**; tích hợp backend ↔ frontend; chạy e2e `live` ở máy dev | **Cổng 2:** toàn bộ test xanh trên `main` |
| D2 11:30 | **Điểm cắt:** task nào chưa xanh thì cắt theo vạch cắt trong IMPL_PLAN | Ghi vào IMPL_PLAN |
| D2 13:30–14:30 | Eval (nếu có), `/design-guard`, sửa lỗi chặn | Số liệu có ngày + commit |
| D2 14:30–15:30 | **`/sprint-acceptance`:** deploy máy demo, seed, hồi quy e2e `live`, biên bản nghiệm thu | **Cổng 3:** bản deploy + ACCEPTANCE.md |
| D2 15:30–16:30 | Review với người nghiệm thu + retro 15 phút | Tốc độ thật → chỉnh giờ sprint sau |

Một ngày làm việc tính 6 giờ (08:30–11:30, 13:30–16:30). Làm thêm giờ là dự phòng cho rủi ro, không phải kế hoạch.

> **Từ Sprint 2:** cả sprint chạy trong **một phiên Claude**, không chia theo thành viên và không đóng khung theo giờ. Bảng trên chỉ giữ **thứ tự pha và các cổng**; cách chạy cụ thể xem mục 8 (agent phụ) và mục 9 (Git).

## 3. Kim tự tháp test của dự án

| Mức | Công cụ | Phủ gì | Gọi Gemini thật? |
|---|---|---|---|
| Unit | JUnit 5 / Vitest | Parser PDF/PPT, chia đoạn, RRF, ngưỡng, kiểm trích dẫn, component | Không (mô hình giả) |
| Contract | MockMvc + Testcontainers (pgvector) | Hợp đồng REST trong `plan.md`, migration | Không |
| E2E mock | Playwright project `mock` | Mọi scenario giao diện, gồm rỗng/tải/lỗi/biên | Không |
| E2E live | Playwright project `live` (tag `@live`) | Luồng chính trên bản deploy | Có (ít câu, khóa trả phí ngày nghiệm thu) |
| Eval | `/rag-eval` | Chất lượng: Hit@3, precision/recall lệch, đúng/trích dẫn/từ chối | Có |

**Vì sao tách eval khỏi test:** LLM không tất định. Hành vi tất định (định dạng, trích dẫn phải nằm trong đoạn đã tìm, từ chối khi ngữ cảnh rỗng, hạ nhãn khi câu trích không có thật) được test bằng mô hình giả. Chất lượng nội dung đo bằng eval có ngưỡng đăng ký trước.

## 4. Definition of Ready (US được phép vào code)
- Spec `approved`, có scenario rỗng/tải/lỗi/biên.
- Hợp đồng API trong `plan.md` đã thống nhất giữa backend và frontend.
- Fixture test có sẵn (file nhỏ trong `src/test/resources/fixtures/`).

## 5. Definition of Done (US được tính là xong)
- Mọi scenario có test xanh; toàn bộ test của repo xanh trong CI.
- `tasks.md` đã tick hết (hoặc ghi rõ cắt).
- `/design-guard` không còn lỗi chặn (với US có giao diện).
- Chạy được trên bản deploy; AC có bằng chứng trong ACCEPTANCE.md, người kiểm khác người làm.
- Eval liên quan (nếu có) đã chạy, kết quả ghi so với ngưỡng đã đăng ký.

## 6. Khi phải đổi
- Đổi hành vi: sửa spec (`/sdd-spec`, tăng version) → duyệt → sửa test → sửa code. Không đi tắt.
- Không kịp: cắt theo vạch cắt của sprint, ghi vào IMPL_PLAN và ACCEPTANCE.md; không hạ AC lặng lẽ.

## 7. Công cụ kiểm soát
- 7 skill dự án trong `.claude/skills/` (xem bảng trong `CLAUDE.md`).
- Hook `Stop` chặn kết thúc lượt khi code đổi mà test/spec không đổi.
- Figma remote MCP + skill `figma-implement-design` (cài từ github.com/figma/mcp-server-guide) để dựng giao diện từ frame Figma. Gói Figma Education miễn phí cho sinh viên có hạn mức 200 lượt gọi/ngày.
- Context7 MCP để tra tài liệu LangChain4j, Spring Boot, Next.js đúng phiên bản.

## 8. Một phiên Claude + agent phụ (áp dụng S2, S3)

### 8.1 Vai trò
| Vai | Ai | Làm gì |
|---|---|---|
| **Claude** (phiên chính) | Claude Code | Điều phối sprint; viết spec; TDD phần lõi (backend, tìm kiếm, AI, pipeline); eval; deploy; **review và merge mọi việc của agent phụ**. |
| **Agent phụ** | Gemini 3.8 trong Antigravity | Task đơn giản, đầu vào rõ, kiểm được bằng test có sẵn: e2e đỏ từ spec đã duyệt, trang giao diện theo spec + DESIGN.md, nháp dữ liệu gold, gán nhãn độc lập, rà chéo. |
| **Người dùng** | Bạn | Việc bắt buộc là người: chạy NotebookLM bằng tay, phân xử nhãn lệch, xác nhận chấm tay, kiểm kịch bản nghiệm thu, quay video, cấp khóa/VM. |

Cột **Thực hiện** trong IMPL_PLAN dùng đúng 3 giá trị: `Claude`, `Gemini → Claude review`, `Người dùng`.

### 8.2 Tiêu chí giao cho agent phụ
Giao khi **đủ cả 4**: (1) spec của US đã `approved`; (2) có test hoặc tiêu chí "xong khi" máy kiểm được; (3) không đụng hợp đồng API, migration, prompt hay `eval/thresholds.yaml`; (4) không cần ngữ cảnh ngoài file brief + các file được liệt kê.
Không giao: viết/đổi spec, code lõi backend, prompt LLM, chỉnh ngưỡng, deploy, bất cứ việc gì cần khóa Gemini thật.

### 8.3 Vòng giao → review
1. Claude viết brief `docs/sprints/sprint-<n>/handoff/T-xx.md` theo `docs/process/AGENT_HANDOFF.md` (mục tiêu, Scenario ID, file được sửa, file cấm sửa, lệnh kiểm, "xong khi").
2. Agent phụ làm trong **worktree riêng** (mục 9.3), nhánh `agent/T-xx-<mô-tả>` tách từ nhánh US; commit theo quy ước; báo xong.
3. Claude review theo checklist trong `AGENT_HANDOFF.md`: diff chỉ nằm trong file được phép; test không bị sửa/xóa/skip để cho qua; Scenario ID đủ; chạy lại lệnh kiểm; UI thì chạy `/design-guard`.
4. Đạt → Claude merge `agent/T-xx` vào nhánh US. Không đạt → ghi nhận xét vào cuối brief (mục "Review"), trả lại tối đa 2 vòng; vòng 3 thì Claude tự làm và ghi vào mục 9 của IMPL_PLAN.
5. Trong lúc agent phụ làm, Claude làm task khác **không sửa cùng file**.

## 9. Quy ước Git (áp dụng cả 3 sprint)

### 9.1 Một nhánh cho mỗi US, tự merge vào `main`
```
git switch main && git pull
git switch -c feat/US-xx-<mô-tả>          # tạo nhánh từ main mới nhất
# spec → test đỏ → code xanh → refactor, commit nhỏ theo quy ước
git push -u origin feat/US-xx-<mô-tả>      # đẩy nhánh sau mỗi cụm commit xanh
# toàn bộ test xanh (cổng merge 9.2) →
git switch main && git pull
git merge --no-ff feat/US-xx-<mô-tả> -m "merge(US-xx): <tên US> — S-xx-1..n"
git push origin main
```
- Commit: `spec(US-xx): …`, `test(US-xx): S-xx-n …`, `feat(US-xx): S-xx-n …`, `refactor(US-xx): …`, `chore: …`, `data(US-xx): …` (gold), `eval(US-xx): …` (kết quả đo).
- Commit `test` (đỏ) đi trước commit `feat` (xanh) của cùng scenario — lịch sử Git là bằng chứng TDD.
- Không PR, không chờ người duyệt; **Claude tự merge** khi qua cổng 9.2. Không `push --force` lên `main`; không sửa lịch sử đã push.
- Việc chung không thuộc US (hạ tầng, tài liệu sprint): nhánh `chore/<mô-tả>`, cùng quy trình.

### 9.2 Cổng merge vào `main`
1. Spec US `approved`, `tasks.md` đã tick (hoặc ghi rõ cắt).
2. `mvn -B test`, `npx vitest run`, `npx eslint .`, `npx tsc --noEmit`, `npx playwright test --project=mock` đều xanh **trên nhánh US đã rebase/merge `main` mới nhất**.
3. US có giao diện: `/design-guard` không còn lỗi chặn.
4. Claude tự review diff toàn nhánh (`git diff main...HEAD`): không có khóa/`.env`/sách/slide đầy đủ, không có test bị skip.
Một cổng đỏ → không merge; sửa trên nhánh rồi kiểm lại.

### 9.3 Agent phụ dùng worktree riêng
Claude và Antigravity cùng sửa một thư mục sẽ giẫm nhánh của nhau. Mỗi task giao đi:
```
git worktree add ../mockprj-agent -b agent/T-xx-<mô-tả> feat/US-xx-<mô-tả>
# Antigravity mở D:\duanlinhtinh\mockprj-agent, làm, commit
git merge --no-ff agent/T-xx-<mô-tả>       # Claude, đứng ở nhánh US, sau khi review đạt
git worktree remove ../mockprj-agent && git branch -d agent/T-xx-<mô-tả>
```
Agent phụ **không** push lên `main` và không merge nhánh US.

### 9.4 Mốc sprint
Sau nghiệm thu: tag trên `main` — `v0.1` (S1), `v0.2` (S2), `v1.0` (S3) — và `git push origin --tags`.
