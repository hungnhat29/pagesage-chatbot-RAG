# Sprint S2 — Slide, đối chiếu và câu trả lời tin được

**Thời gian:** Thứ 5 10/12/2026 (D1) → Thứ 6 11/12/2026 (D2) · **Mục tiêu tăng trưởng (increment):** Tải slide .ppt/.pptx/.pdf → xem bảng đối chiếu slide → tiểu mục + trang + nhãn phạm vi; hỏi đáp ưu tiên giáo trình, biết từ chối; có số Hit@3 đầu tiên.

> Ngày mặc định tính từ Thứ 3 08/12/2026. Nếu nhóm bắt đầu tuần khác, chỉ đổi ngày; nội dung giữ nguyên.
>
> **Cách chạy:** toàn bộ sprint trong **một phiên Claude**, không chia thành viên, không đóng khung giờ. Task đơn giản giao **Gemini 3.8 (Antigravity)**, Claude review rồi merge — xem `docs/process/SDD-TDD.md` mục 8–9 và `docs/process/AGENT_HANDOFF.md`.

## 1. Phạm vi
| US | Tên | Ưu tiên | Cách demo khi xong |
|---|---|---|---|
| US-02 | Tải slide làm nguồn phụ và nhập danh sách đọc | Must | Tải 2A-Stacks.ppt → thấy danh sách slide đã trích chữ, nhãn NGUỒN PHỤ; nhập danh sách đọc '6.1; 3.1–3.4'. |
| US-06 | Bản đồ đối chiếu slide → mục sách | Must | Trang Đối chiếu: bảng slide → 3 mục gợi ý + trang + nhãn phạm vi; lọc theo nhãn. |
| US-12 | Câu trả lời tin được: ưu tiên sách, biết từ chối | Must | Hỏi về Kubernetes → 'không tìm thấy trong tài liệu môn học'; hỏi pop() trên stack rỗng → trả lời theo sách, ghi chú slide nói khác. |
| US-17 | Độ chính xác đối chiếu trên bộ gold | Must | Chạy `make eval-align` → bảng Hit@1, Hit@3, MRR trên 60 slide, kèm ngày và cấu hình; hiển thị ở trang Kết quả. |
| US-19 | Chất lượng hỏi đáp và so với NotebookLM | Must | Trang Kết quả có bảng hỏi đáp: hệ thống vs NotebookLM (có/không custom instruction), kèm ngày chạy. |

**Không làm trong sprint này:** mọi US ngoài bảng trên; danh sách US đã bỏ ở `docs/backlog/Backlog-3-sprint.xlsx` (sheet "1. Define Scope").

## 2. Thứ tự pha và cổng (không đóng khung giờ)
| Pha | Việc | Cổng |
|---|---|---|
| 0. Mở sprint | Đọc file này + `.dev-memory/STATE.md`; kiểm điều kiện vào (S1 đã merge `main`, test xanh, Docker chạy); chốt vạch cắt | — |
| 1. Spec | `/sdd-spec` US-02, US-06, US-12 (+ phần còn lại US-11), US-17; mỗi spec trên nhánh US của nó | **Cổng 1:** spec `approved` (ủy quyền người dùng, như S1) |
| 2. Đỏ | Claude: test backend (`/tdd-cycle`). Gemini: e2e đỏ (`/e2e-from-spec`) | Test đỏ đúng lý do |
| 3. Xanh | Claude: code lõi. Gemini song song: giao diện + nháp gold. Claude review → merge vào nhánh US | Mỗi nhánh US qua cổng merge (SDD-TDD 9.2) |
| 4. Tích hợp | Merge từng US vào `main` theo thứ tự US-02 → US-06 → US-12 → US-17 → US-19; e2e `live` ở máy dev | **Cổng 2:** toàn bộ test xanh trên `main` |
| ✂ Điểm cắt | Trước khi sang pha 5: scenario nào chưa xanh thì cắt theo mục 7 | Ghi quyết định vào mục 9 |
| 5. Eval + soát | `/rag-eval align`, `/design-guard`, sửa lỗi chặn | Số liệu có ngày + commit |
| 6. Nghiệm thu | `/sprint-acceptance S2`; người dùng chạy kịch bản mục 6 | **Cổng 3:** bản deploy + ACCEPTANCE.md + tag `v0.2` |
| 7. Review | Claude tóm tắt; người dùng quyết định giữ/cắt US-14 ở S3 | Ghi vào mục 9 |

## 3. Kiến trúc thay đổi trong sprint
### API
| Phương thức | Đường dẫn | Mô tả | US |
|---|---|---|---|
| POST | `/api/courses/{id}/documents` (`role=SECONDARY`, .ppt/.pptx/.pdf) | Tải slide/tài liệu phụ | US-02 |
| GET | `/api/documents/{id}/slides` | Danh sách slide + chữ trích | US-02 |
| PUT / GET | `/api/courses/{id}/reading-list` | Danh sách đọc `"6.1; 3.1–3.4"` | US-02 |
| POST | `/api/documents/{id}/alignments` | Chạy đối chiếu (job) | US-06 |
| GET | `/api/documents/{id}/alignments?label=` | Slide → top-3 mục + trang + nhãn phạm vi | US-06 |
| POST | `/api/courses/{id}/qa` (mở rộng) | Viết lại Việt→Anh, tìm kết hợp, ưu tiên MAIN, từ chối, hậu kiểm trích dẫn | US-11, US-12 |

### Dữ liệu
`V2__slides_alignment.sql`: slide_unit (document, number, text, has_image), reading_list (course, ranges), alignment (slide, section, rank, score, label IN_LIST/OUT_OF_LIST/NOT_IN_BOOK), eval_run (kind, date, commit, config, metrics jsonb).

## 4. Kế hoạch test (TDD)
| Scenario (dự kiến) | Loại | Gọi Gemini? |
|---|---|---|
| Số slide đúng cho 2A-Stacks.ppt, 1-ListDataStructures.ppt, 1 .pptx, 1 .pdf | unit | Không |
| File hỏng / có mật khẩu → lỗi dễ hiểu | contract | Không |
| RRF, cộng điểm danh sách đọc, ngưỡng 'không có trong sách' | unit | Không |
| 35 nhãn mô phỏng: ≥ 30/35 trong top-3 | integration (FakeEmbedding = embedding đã lưu) | Không* |
| Trích dẫn ngoài đoạn tìm được bị loại; ngữ cảnh rỗng → từ chối; 2 nguồn lệch → theo MAIN | unit (FakeChatModel) | Không |
| Giao diện: tải slide, danh sách đọc, bảng đối chiếu + lọc, chip trích dẫn + ngăn đoạn gốc | e2e mock | Không |
| 20 câu thật (15 có / 5 không) | kiểm thử thật, chấm tay | Có |
| Hit@3 trên 60 slide gold | eval | Có (embedding) |

\* Test 30/35 dùng embedding đã tính sẵn lưu trong fixture để tất định.

## 5. Task (thứ tự thực hiện)
**Thực hiện:** `Claude` · `Gemini → Claude review` (brief ở `docs/sprints/sprint-2/handoff/T-xx.md`) · `Người dùng`.
**Nhánh:** việc của US nào nằm trên `feat/US-xx-…` của US đó; task Gemini trên `agent/T-xx-…` tách từ nhánh US.

| ID | Pha | US | Thực hiện | Nhánh | Task | Phụ thuộc | Xong khi |
|---|---|---|---|---|---|---|---|
| T-19 | 0 | — | Claude | `chore/s2-open` | **Mở sprint S2** — Kiểm điều kiện vào; xác nhận vạch cắt; tạo thư mục `handoff/`. | S1 merge `main` | Kế hoạch S2 chốt, ghi mục 9. |
| T-21 | 1 | US-02 | Claude | `feat/US-02-slides` | **Spec + plan US-02** — /sdd-spec: slide (.ppt/.pptx/.pdf), danh sách đọc, có scenario UI + data-testid. | T-19 | Spec `approved`. |
| T-21b | 1 | US-06 | Claude | `feat/US-06-alignment` | **Spec + plan US-06** — Đối chiếu, nhãn phạm vi, ngưỡng 'không có trong sách', scenario UI (rỗng, đang tải, lỗi, lọc nhãn). | T-21 | Spec `approved`. |
| T-23 | 1 | US-12 | Claude | `feat/US-12-trusted-qa` | **Spec + plan US-12 và phần còn lại US-11** — Viết lại Việt→Anh, ưu tiên CHÍNH, từ chối, hậu kiểm trích dẫn, chip CHÍNH/PHỤ, lỗi thân thiện. | T-19 | Spec `approved`. |
| T-23b | 1 | US-17 | Claude | `feat/US-17-eval-align` | **Spec + plan US-17** — Định dạng `eval/gold/align.csv`, lệnh eval, cách tính Hit@1/3, MRR, baseline từ khóa. | T-21b | Spec `approved`. |
| T-20 | 3 | US-19 | Gemini → Claude review | `feat/US-19-gold-qa` | **25 câu hỏi gold đầu tiên** — 25 câu tiếng Việt + đáp án ngắn + mục/trang in từ sách (5 câu không trả lời được). | T-19 | `eval/gold/qa.csv` 25 dòng; Claude kiểm ≥ 5 câu với sách. |
| T-20b | 3 | US-19 | Người dùng | — | **Thử NotebookLM 10 câu** — Chạy tay 10 câu trong T-20, chụp màn hình có ngày; Claude ghi biên bản. | T-20 | Biên bản NotebookLM có ngày trong `eval/results/`. |
| T-22 | 2 | US-02 | Claude | `feat/US-02-slides` | **Test đỏ: trích slide .ppt/.pptx/.pdf** — Fixture nhỏ tự tạo (không commit slide gốc): số slide, chữ trích, file hỏng/có mật khẩu. | T-21 | Test đỏ đúng lý do. |
| T-25 | 2 | US-06 | Claude | `feat/US-06-alignment` | **Test đỏ: tìm kiếm kết hợp + đối chiếu** — RRF, ưu tiên danh sách đọc, ngưỡng; 35 nhãn mô phỏng (≥ 30/35 top-3, embedding lưu sẵn). | T-21b | Test đỏ đúng lý do. |
| T-27 | 2 | US-12 | Claude | `feat/US-12-trusted-qa` | **Test đỏ: viết lại câu hỏi, ưu tiên nguồn, từ chối, kiểm trích dẫn** — FakeChatModel: trích dẫn ngoài đoạn bị loại; ngữ cảnh rỗng → từ chối; 2 nguồn lệch → theo CHÍNH. | T-23 | Test đỏ đúng lý do. |
| T-28 | 2 | US-02, 06, 11 | Gemini → Claude review | `agent/T-28-e2e-red` | **E2E đỏ cho US-02, US-06, US-11** — /e2e-from-spec với API giả lập theo `plan.md`. | T-21, T-21b, T-23 | ≥ 10 test đỏ có Scenario ID, đỏ đúng lý do. |
| T-26 | 3 | US-02 | Claude | `feat/US-02-slides` | **Đọc slide bằng POI HSLF/XSLF + PDFBox; API slide và danh sách đọc** — Lưu slide_unit vai trò PHỤ, chunk + embedding. | T-22 | Test US-02 backend xanh. |
| T-32 | 3 | US-02 | Gemini → Claude review | `agent/T-32-slides-ui` | **Giao diện tải slide + danh sách đọc** — Badge PHỤ, khay giấy theo DESIGN.md. | T-28 | e2e US-02 xanh (mock); `/design-guard` sạch. |
| T-30 | 3 | US-06 | Claude | `feat/US-06-alignment` | **pgvector + FTS + RRF; job và API đối chiếu** | T-25, T-26 | Test xanh, kể cả 30/35. |
| T-33 | 3 | US-06, 11 | Gemini → Claude review | `agent/T-33-alignment-ui` | **Trang Đối chiếu + chip trích dẫn CHÍNH/PHỤ** — Bảng giấy phẳng, tag phạm vi, lọc nhãn. | T-28 | e2e US-06, US-11 xanh; `/design-guard` sạch. |
| T-29 | 3 | US-17 | Gemini → Claude review | `feat/US-17-eval-align` | **Gold đối chiếu 25 slide mới + κ** — Gemini nháp 25 slide (Queue/Tree). Gemini và Claude gán **độc lập** 15 slide chung → Claude tính κ; người dùng phân xử chỗ lệch. | T-21b | `eval/gold/align.csv` 60 slide; κ ghi trong file kết quả. |
| T-31 | 3 | US-12 | Claude | `feat/US-12-trusted-qa` | **Hỏi đáp tin được** — Rewrite VI→EN + dùng chung hàm tìm kết hợp của T-30; prompt ưu tiên CHÍNH; từ chối; hậu kiểm trích dẫn; bắt lỗi hạn mức. | T-27, T-30 | Test xanh. |
| T-36 | 3 | US-19 | Claude (Gemini rà chéo) | `feat/US-19-gold-qa` | **Thêm 25 câu gold (đủ 50)** — Claude viết 25 câu mới (khác người viết T-20); Gemini rà chéo 25 câu của Claude. | T-20 | `eval/gold/qa.csv` 50 câu, 10 câu không trả lời được. |
| T-M | 4 | — | Claude | `main` | **Tích hợp** — Merge lần lượt US-02 → US-06 → US-12 → US-17 → US-19 qua cổng 9.2; e2e `live` máy dev. | các task pha 3 | Cổng 2 xanh trên `main`. |
| T-34 | 5 | US-17 | Claude | `feat/US-17-eval-align` | **Lệnh eval đối chiếu + lượt đo đầu** — /rag-eval align: Hit@1/3, MRR, baseline từ khóa; `eval/results/` kèm ngày + commit. | T-30, T-29 | Có Hit@3 so với ngưỡng đã ghi trước; ghi chú 10 slide trượt. |
| T-35 | 5 | US-12 | Claude + Người dùng | `feat/US-12-trusted-qa` | **20 câu thật** — Claude chạy 15 có + 5 không trên Gemini thật và chấm sơ bộ; người dùng xác nhận chấm; sửa prompt 1 vòng nếu dưới ngưỡng. | T-31 | ≥ 11/15 đúng, ≥ 4/5 từ chối đúng (hoặc ghi rõ thiếu bao nhiêu). |
| T-37 | 6 | — | Claude + Người dùng | `main` | **Deploy S2 và nghiệm thu** — /sprint-acceptance S2: deploy, e2e S1 + S2 trên bản deploy, ACCEPTANCE.md; người dùng kiểm kịch bản mục 6; tag `v0.2`. | T-M, T-34 | ACCEPTANCE.md đủ bằng chứng; e2e S1 vẫn xanh. |
| T-38 | 7 | — | Claude + Người dùng | — | **Review S2** — Claude tóm tắt kết quả, task Gemini (đạt/trả lại); người dùng quyết định US-14 ở S3. | T-37 | Quyết định ghi mục 9. |

## 6. Bản deploy để nghiệm thu
Chạy `/sprint-acceptance S2` trên máy demo. Kịch bản nghiệm thu (người dùng kiểm, Claude ghi bằng chứng):

1. Tải 2A-Stacks.ppt và 1-ListDataStructures.ppt, thấy đúng số slide, nhãn NGUỒN PHỤ.
2. Nhập danh sách đọc '6.1; 3.1–3.4', tải lại trang vẫn còn.
3. Bảng đối chiếu: slide activation record → 15.1.1 nhãn 'ngoài danh sách đọc'; slide đổi thập phân → 'không có trong sách'.
4. Hỏi về Kubernetes → từ chối; hỏi pop() trên stack rỗng → theo sách, ghi chú slide khác.
5. Bấm chip trích dẫn mở đúng đoạn và trang, có nhãn CHÍNH/PHỤ.
6. Có bảng Hit@1/Hit@3/MRR trên 60 slide so với ngưỡng đã ghi trước; e2e live S1 + S2 xanh.

Biên bản: `docs/sprints/sprint-2/ACCEPTANCE.md` (từ `docs/sprints/ACCEPTANCE_TEMPLATE.md`), ảnh bằng chứng trong `docs/sprints/sprint-2/evidence/`. Tag: `v0.2`.

## 7. Vạch cắt
Nếu đến điểm cắt (hết pha 4) vẫn chưa xanh: (1) bộ lọc nhãn trên bảng đối chiếu; (2) bản .pdf của slide (giữ .ppt/.pptx). Không cắt: đối chiếu top-3 + nhãn, từ chối, hậu kiểm trích dẫn, eval đối chiếu. Phần bị cắt không merge vào `main`.

## 8. Rủi ro
- Gold 25 slide mới cần bộ slide khác → nhờ bạn cùng lớp/giảng viên gửi trước S2; nếu không có thì dùng slide công khai của môn CTDL.
- Tìm kết hợp chạm hạn mức khi chạy eval → cache embedding câu truy vấn.
- Claude là điểm nghẽn (slide + tìm kiếm + QA + eval) → giao Gemini mọi việc giao diện/e2e/gold ngay khi spec approved; T-31 dùng lại hàm tìm kiếm của T-30, không viết lại.
- Gemini và Claude sửa cùng file → mỗi task Gemini một worktree; brief liệt kê file được sửa.

## 9. Ghi chép trong sprint
- Quyết định ở điểm cắt (2026-12-06): không cắt hạng mục nào — bộ lọc nhãn và slide .pdf đều xong. Hit@3 dưới sàn được ghi nhận (không cắt AC, không đổi ngưỡng).
- Task giao Gemini: số task / đạt vòng 1 / trả lại / Claude tự làm: T-20, T-29 (nháp) đạt vòng 1 (`handoff/REVIEW-gemini-round1.md`). T-28 phần US-02 và T-32 do **Claude tự làm** (2026-12-03): phiên Claude không gọi được Gemini và người dùng yêu cầu mỗi US xong trọn code → test rồi hỏi tiếp.
- Lệch kế hoạch: `ui.css` bọc trong `@layer components` để utility Tailwind thắng lớp thành phần; migration tách `V2__slides_reading_list.sql` (US-02) và migration riêng cho bảng đối chiếu (US-06).
- Việc chuyển sang sprint sau: cải thiện Hit@3 (dev mới + tập giữ riêng mới); lọc dòng chân trang lặp ở mức bộ slide; κ (người dùng); NotebookLM T-20b; Gemini rà chéo T-36; xác nhận chấm T-35; deploy máy demo công khai.
- Hiệu chỉnh trên dữ liệu thật trong sprint: US-06 v5 (boost 0,002, ngưỡng 0,68, slide nội dung theo phần thân), US-12 v3–v4 (tầng 1 theo ngưỡng 0,60, prompt viết lại v2, dấu gộp nhiều ID).
