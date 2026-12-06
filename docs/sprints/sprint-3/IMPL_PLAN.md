# Sprint S3 — Kiểm tra lệch, benchmark và bản demo

**Thời gian:** Thứ 7 12/12/2026 (D1) → Chủ nhật 13/12/2026 (D2) · **Mục tiêu tăng trưởng (increment):** Rà soát lệch slide ↔ sách có trích nguyên văn và nút xác nhận; trang kết quả benchmark (đối chiếu, lệch, hỏi đáp, so NotebookLM); demo 10 phút chạy 3 lần không lỗi.

> Ngày mặc định tính từ Thứ 3 08/12/2026. Nếu nhóm bắt đầu tuần khác, chỉ đổi ngày; nội dung giữ nguyên.
>
> **Cách chạy:** toàn bộ sprint trong **một phiên Claude**, không chia thành viên, không đóng khung giờ. Task đơn giản giao **Gemini 3.8 (Antigravity)**, Claude review rồi merge — xem `docs/process/SDD-TDD.md` mục 8–9 và `docs/process/AGENT_HANDOFF.md`.

## 1. Phạm vi
| US | Tên | Ưu tiên | Cách demo khi xong |
|---|---|---|---|
| US-08 | Rà soát chỗ slide lệch so với sách | Must | Trang Kiểm tra lệch: bấm 'Rà soát' → danh sách khẳng định 3 nhãn, slide và câu sách cạnh nhau, nút Xác nhận / Bác bỏ. |
| US-14 | Lộ trình ôn theo bài giảng (nếu còn thời gian) | Should | Trang Lộ trình: chọn bài Stacks, thấy checklist mục cần đọc (tr.226–237), cờ ⚠, tick và lưu tiến độ. |
| US-18 | Độ chính xác rà soát lệch trên bộ gold | Must | Chạy `make eval-discrepancy` → precision/recall lớp 'mâu thuẫn', tách cài cắm và lệch thật. |
| US-19 | Chất lượng hỏi đáp và so với NotebookLM | Must | Trang Kết quả có bảng hỏi đáp: hệ thống vs NotebookLM (có/không custom instruction), kèm ngày chạy. |
| US-22 | Demo trọn luồng trên bản deploy | Must | Mở web → tạo môn → tải giáo trình + slide → đối chiếu → kiểm tra lệch → hỏi 2 câu → xem trang Kết quả. |

**Không làm trong sprint này:** mọi US ngoài bảng trên; danh sách US đã bỏ ở `docs/backlog/Backlog-3-sprint.xlsx` (sheet "1. Define Scope").

## 2. Thứ tự pha và cổng (không đóng khung giờ)
| Pha | Việc | Cổng |
|---|---|---|
| 0. Mở sprint | Đọc file này + `.dev-memory/STATE.md`; kiểm `v0.2` trên `main`; chốt US-14 giữ/bỏ theo quyết định review S2; khóa tập test lệch (mục 5, T-47) | — |
| 1. Spec | `/sdd-spec` US-08 (gồm scenario UI), trang Kết quả (US-17/18/19), US-18, US-22 | **Cổng 1:** spec `approved` (ủy quyền người dùng) |
| 2. Đỏ | Claude: test backend. Gemini: e2e đỏ US-08 + trang Kết quả | Test đỏ đúng lý do |
| 3. Xanh | Claude: pipeline rà soát lệch. Gemini song song: giao diện + gold. Claude review → merge vào nhánh US | Mỗi nhánh US qua cổng merge (SDD-TDD 9.2) |
| 4. Tích hợp | Merge US-08 → US-18 → US-19 → (US-14) → US-22 vào `main`; e2e `live` máy dev | **Cổng 2:** toàn bộ test xanh trên `main` |
| ✂ Điểm cắt | Trước khi sang pha 5: cắt theo mục 7 | Ghi vào mục 9 |
| 5. Eval + soát | Đo lệch (dev → test một lần), 50 câu QA, so NotebookLM; `/design-guard` | Số liệu có ngày + commit |
| 6. Nghiệm thu | `/sprint-acceptance S3`; demo 3 lần; người dùng kiểm kịch bản mục 6 + quay video | **Cổng 3:** bản deploy + ACCEPTANCE.md + tag `v1.0` |
| 7. Review cuối | Claude tóm tắt tồn đọng; người dùng nghiệm thu với giảng viên | Biên bản |

## 3. Kiến trúc thay đổi trong sprint
### API
| Phương thức | Đường dẫn | Mô tả | US |
|---|---|---|---|
| GET | `/api/documents/{id}/discrepancies/estimate` | Ước lượng số lượt gọi trước khi rà | US-08 |
| POST | `/api/documents/{id}/discrepancies` | Chạy rà soát (job, có cache) | US-08 |
| GET | `/api/documents/{id}/discrepancies?label=` | Khẳng định + nhãn + câu trích slide/sách + trang | US-08 |
| PATCH | `/api/discrepancies/{id}` | `{status: CONFIRMED|REJECTED}` | US-08 |
| GET | `/api/eval/results` | Kết quả benchmark mới nhất cho trang Kết quả | US-17–19 |
| GET / PATCH | `/api/courses/{id}/study-path` | Lộ trình ôn + tick (chỉ khi làm US-14) | US-14 |

### Dữ liệu
`V3__discrepancy.sql`: claim (slide, text_vi, text_en), claim_verdict (claim, label CONSISTENT/CONFLICT/NOT_FOUND, slide_quote, book_quote, page, status, prompt_version), llm_cache (key, response jsonb). `V4__study_path.sql` chỉ khi làm US-14.

## 4. Kế hoạch test (TDD)
| Scenario (dự kiến) | Loại | Gọi Gemini? |
|---|---|---|
| Tách khẳng định đúng định dạng record (FakeChatModel) | unit | Không |
| Câu trích sách không có trong đoạn → hạ nhãn khỏi CONFLICT | unit | Không |
| Chạy lại bộ đã rà không gọi mô hình (cache) | contract | Không |
| 3 lệch đã biết của bộ Stacks (fixture phản hồi ghi sẵn) | integration | Không |
| Xác nhận / bác bỏ lưu trạng thái | contract | Không |
| Giao diện: rỗng, đang rà, lỗi hạn mức, hai cột trích dẫn, xác nhận/bác bỏ, trang Kết quả | e2e mock | Không |
| Bộ Stacks thật: ≥ 2/3 lệch đã biết | kiểm thử thật | Có |
| Precision/recall trên test 70 khẳng định; 50 câu hỏi; NotebookLM 25 câu | eval | Có |
| Toàn bộ luồng demo trên bản deploy, 3 lần | e2e live | Có |

## 5. Task (thứ tự thực hiện)
**Thực hiện:** `Claude` · `Gemini → Claude review` (brief ở `docs/sprints/sprint-3/handoff/T-xx.md`) · `Người dùng`.
**Tách người chỉnh prompt khỏi tập test lệch:** Claude chỉnh prompt rà soát nên **không được đọc** tập test 70 khẳng định. Tập test nằm ở `eval/gold/locked/discrepancy-test.csv`, chặn bằng quy tắc `deny` `Read(eval/gold/locked/**)` trong `.claude/settings.json`; script eval đọc file và chỉ in số liệu. Gemini + người dùng tạo và gán nhãn tập test.

| ID | Pha | US | Thực hiện | Nhánh | Task | Phụ thuộc | Xong khi |
|---|---|---|---|---|---|---|---|
| T-39 | 0 | — | Claude | `chore/s3-open` | **Mở sprint S3** — Kiểm điều kiện vào; chốt US-14 giữ/bỏ; thêm `deny Read(eval/gold/locked/**)`; tạo `handoff/`. | T-38 | Kế hoạch S3 chốt, ghi mục 9. |
| T-40 | 1 | US-08 | Claude | `feat/US-08-discrepancy` | **Spec + plan US-08** — Tách khẳng định, 3 nhãn, câu trích nguyên văn bắt buộc, ước lượng lượt gọi, xác nhận/bác bỏ; scenario UI (rỗng, đang rà, lỗi hạn mức) + trang Kết quả. | T-39 | Spec `approved`. |
| T-40b | 1 | US-18, 22 | Claude | `feat/US-18-eval-discrepancy` | **Spec US-18, US-22** — Định dạng gold lệch, chia dev/test 30/70, cách tính precision/recall; kịch bản demo. | T-40 | Spec `approved`. |
| T-43 | 3 | US-18 | Gemini → Claude review | `agent/T-43-gold-claims` | **Tạo ~100 khẳng định gold** — ~35 mâu thuẫn cài cắm (đổi số, phủ định, đổi thực thể, tráo định nghĩa, phiên bản cũ), ~30 nhất quán (15 diễn đạt lại), ~25 không có trong sách + lệch thật (grow(), EmptyStackException, java.util.Stack). Gemini tự chia ngẫu nhiên dev 30 / test 70 → test vào `eval/gold/locked/`. | T-40b | `eval/gold/discrepancy-dev.csv` (Claude review) + file test khóa (Claude **không** mở). |
| T-47 | 3 | US-18 | Gemini + Người dùng | `agent/T-43-gold-claims` | **Gán nhãn độc lập, phân xử, khóa tập test** — Gemini và người dùng gán độc lập toàn bộ 100; người dùng phân xử chỗ lệch; ghi tỉ lệ đồng thuận; hash SHA-256 của file test ghi vào `eval/thresholds.yaml` (chỉ thêm hash, không đổi ngưỡng). | T-43 | Đồng thuận được ghi; tập test khóa bằng hash. |
| T-41 | 2 | US-08 | Claude | `feat/US-08-discrepancy` | **Test đỏ: tách khẳng định, chấm nhãn, hạ nhãn khi câu trích không có thật** — FakeChatModel trả JSON cố định; cache (chạy lại không gọi mô hình); 3 lệch đã biết của bộ Stacks bằng fixture. | T-40 | Test đỏ đúng lý do. |
| T-42 | 3 | US-08 | Claude | `feat/US-08-discrepancy` | **Tìm đoạn sách cho từng khẳng định (TDD)** — Mục đã đối chiếu + top-3 đoạn; khẳng định Việt → Anh. | T-40 | Test xanh. |
| T-45 | 2 | US-08 | Gemini → Claude review | `agent/T-45-e2e-red` | **E2E đỏ cho US-08 và trang Kết quả** — /e2e-from-spec với API giả lập theo `plan.md`. | T-40 | ≥ 8 test đỏ có Scenario ID, đỏ đúng lý do. |
| T-46 | 3 | US-08 | Claude | `feat/US-08-discrepancy` | **Pipeline rà soát lệch** — AiService tách khẳng định; tìm đoạn sách (T-42); AiService chấm nhãn trả record; kiểm câu trích; job nền có cache; API /discrepancies. | T-41, T-42 | Test xanh; chạy thật trên bộ Stacks bắt được ≥ 2/3 lệch đã biết. |
| T-48 | 3 | US-08 | Gemini → Claude review | `agent/T-48-discrepancy-ui` | **Trang Kiểm tra lệch + trang Kết quả benchmark** — Hai cột slide ↔ sách, câu trích tô nền, tag 3 nhãn, nút Xác nhận/Bác bỏ; trang Kết quả đọc `/api/eval/results`. | T-45 | e2e xanh (mock); `/design-guard` sạch. |
| T-51 | 3 | US-14 | Claude (UI: Gemini → Claude review) | `feat/US-14-study-path` | **Lộ trình ôn** *(Should, dưới vạch cắt)* — /sdd-spec + /tdd-cycle: API gom tiểu mục từ đối chiếu/lệch, không gọi Gemini; trang checklist lưu tiến độ do Gemini làm. | T-30, T-46 | Test xanh; deploy cùng S3. Chỉ bắt đầu khi mọi task Must pha 3 đã xanh; nếu không thì bỏ. |
| T-M | 4 | — | Claude | `main` | **Tích hợp** — Merge US-08 → US-18 → US-19 → (US-14) → US-22 qua cổng 9.2; e2e `live` máy dev. | các task pha 3 | Cổng 2 xanh trên `main`. |
| T-52 | 5 | US-18 | Claude | `feat/US-18-eval-discrepancy` | **Đo lệch trên dev rồi test** — /rag-eval discrepancy: chỉnh prompt chỉ trên dev 30; chạy **một lần** trên test 70 (script kiểm hash trước khi chạy); ghi kết quả + 10 lỗi tiêu biểu sau lượt test. | T-46, T-47 | Precision/recall trên test có ngày + commit. |
| T-49 | 5 | US-19 | Claude + Gemini + Người dùng | `feat/US-19-qa-eval` | **Chạy 50 câu hỏi và chấm** — Claude chạy eval, xuất bảng chấm; Claude và Gemini chấm **độc lập**; người dùng phân xử chỗ lệch. | T-36, T-31 | Bảng chấm đủ 50 câu, có tỉ lệ đồng thuận. |
| T-50 | 5 | US-19 | Người dùng (chấm: Claude) | `feat/US-19-qa-eval` | **Baseline NotebookLM 25 câu** — Người dùng chạy tay 25 câu × 2 chế độ (có/không custom instruction) + 1 bộ slide, chụp màn hình có ngày; Claude chấm cùng tiêu chí T-49. | T-36 | Bảng so sánh hệ thống vs NotebookLM. |
| T-53 | 5 | US-22 | Claude | `feat/US-22-demo` | **Benchmark cuối + tài liệu kết quả** — Chạy lại 3 phép đo trên bản đóng băng; `docs/results.md` so với ngưỡng đã ghi trước; README dựng lại + Giới hạn. | T-52, T-49, T-34 | `docs/results.md` và README hoàn chỉnh. |
| T-54 | 6 | US-22 | Claude + Người dùng | `main` | **Deploy bản demo + hồi quy + video** — /sprint-acceptance S3: deploy, môn demo dựng sẵn, e2e 3 sprint xanh trên bản deploy, kịch bản demo 3 lần, dump DB; người dùng quay video; tag `v1.0`. | T-M, T-53 | ACCEPTANCE.md S3 + video + dump. |
| T-55 | 7 | — | Người dùng + Claude | — | **Review cuối** — Nghiệm thu với giảng viên/khách; Claude ghi việc tồn đọng. | T-54 | Biên bản nghiệm thu. |

## 6. Bản deploy để nghiệm thu
Chạy `/sprint-acceptance S3` trên máy demo. Kịch bản nghiệm thu (người dùng kiểm, Claude ghi bằng chứng):

1. Trên bộ Stacks bấm 'Rà soát': thấy ước lượng lượt gọi, rồi danh sách khẳng định 3 nhãn.
2. Mỗi 'mâu thuẫn' có câu trích sách nguyên văn + trang; 'không tìm thấy' hiển thị trung tính; bắt được ≥ 2/3 lệch đã biết.
3. Xác nhận / Bác bỏ một cảnh báo, tải lại vẫn giữ trạng thái.
4. Trang Kết quả: Hit@3 (60 slide), precision/recall lệch (test 70), hỏi đáp 50 câu, so NotebookLM 25 câu — tất cả có ngày + commit và so với ngưỡng đã đăng ký.
5. Kịch bản demo 10 phút chạy 3 lần liên tiếp không lỗi chặn; e2e live của 3 sprint xanh.
6. Có dump DB, video 5–7 phút, README dựng lại và mục Giới hạn.

Biên bản: `docs/sprints/sprint-3/ACCEPTANCE.md` (từ `docs/sprints/ACCEPTANCE_TEMPLATE.md`), ảnh bằng chứng trong `docs/sprints/sprint-3/evidence/`. Tag: `v1.0`.

## 7. Vạch cắt
Nếu đến điểm cắt (hết pha 4) vẫn chưa xanh: (1) dừng US-14 (Should) nếu đang làm dở, không merge nhánh `feat/US-14-…`; (2) trang Kết quả hiển thị file markdown `docs/results.md` thay vì bảng động. Không cắt: rà soát lệch có trích dẫn, ba phép đo, baseline NotebookLM, deploy + video.

## 8. Rủi ro
- Gán nhãn 100 khẳng định + chấm 50 câu cần người dùng → giao Gemini nháp T-43 ngay sau Cổng 1, người dùng gán nhãn song song khi Claude code pipeline.
- Claude chỉnh prompt không được thấy tập test lệch → file khóa + quy tắc `deny` + hash; nếu lỡ đọc, ghi rõ vào `docs/results.md` (không giấu).
- Gemini đổi hành vi hoặc hạn mức vào cuối tuần → cache toàn bộ lượt chạy eval; mô hình dự phòng (S-11-6).
- Claude và Gemini cùng chấm QA đều là LLM → báo cáo tỉ lệ đồng thuận và số câu người dùng phải phân xử.

## 9. Ghi chép trong sprint
- Mở sprint (T-39, 2026-12-06): điều kiện vào đạt (S2 merge main, tag v0.2, test xanh). `.claude/settings.json` có `deny Read(eval/gold/locked/**)`. US-14 (Should) giữ dưới vạch cắt: chỉ bắt đầu khi US-08/18/19/22 xanh.
- Landing page (US-22): theo artboard Landing nhưng **không canvas 3D** (CLAUDE.md: R3F chưa dùng trong 3 sprint) — dùng minh họa CSS phẳng là phương án dự phòng DESIGN.md mục 3D.
- Quyết định ở điểm cắt (2026-12-06): mọi US Must (08, 18, 19, 22) xanh về code trên `main` → **giữ US-14** (Should) và làm xong (merge c322b2a). Phần không làm của artboard StudyPath (ngày thi, câu hỏi luyện — cần Gemini) ghi ở Ngoài phạm vi spec US-14. Các lượt đo thật (QA 50 câu, @demo ×3) chờ hạn mức Gemini, không chặn code.
- Task giao Gemini: số task / đạt vòng 1 / trả lại / Claude tự làm:
- Việc chuyển sang sau dự án:
