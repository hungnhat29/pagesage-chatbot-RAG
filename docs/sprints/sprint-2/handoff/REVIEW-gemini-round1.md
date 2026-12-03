# Review vòng 1 — việc Gemini làm trước khi mở S2

Người review: Claude · Ngày: 2026-12-03 · Nguồn: `docs/sprints/sprint-2/GEMINI_S2_RESULT.md`
Cách kiểm: đối chiếu với bảng `section`/`chunk` của sách Goodrich thật đã seed (document 4, 329 mục, 864 đoạn).

## T-20 — 25 câu hỏi gold (`eval/gold/qa.csv`) → **ĐẠT**
- Định dạng: 25 dòng, 6 cột, 20 `true` + 5 `false`. Đúng brief.
- Mục + trang in: **20/20 khớp** mục lục sách thật (script so `gold_section` → `section.printed_page`).
- Nội dung (kiểm mẫu 6/20 = 30%, tìm nguyên văn trong đoạn sách):
  - QA-06 `pop()` trả `null` khi rỗng — có ở 6.1.1 ✔
  - QA-07 `IllegalStateException("Stack is full")` — có ở 6.1.2 ✔
  - QA-09 `avail = (f + sz) % data.length` — có ở 6.2.2 ✔
  - QA-13 `nE = nI + 1` — có ở 8.2.2 ✔
  - QA-15 heap-order property — có ở 9.3.1 ✔
  - QA-18 height-balance property — có ở 11.3 ✔
- Ghi chú nhỏ (không chặn): QA-20 điều kiện "trọng số không âm" nằm ở cả 14.6.1 và 14.6.2; lúc chấm nên chấp nhận cả hai mục.
- 5 câu không trả lời được nằm ngoài môn thật sự (Kubernetes, HTTP/3, MVCC, Transformer, Raft) ✔

## T-29 — nháp 25 slide Queue/Tree (`eval/gold/align_draft_25_gemini.csv`) → **ĐẠT phần nháp**
- 25 dòng, 9 cột, đúng 15 dòng `in_kappa_subset=true`.
- Mục + trang in: **24/24 khớp** sách thật; AL-60 (ký pháp Ba Lan) `NOT_IN_BOOK` đúng — sách không có "Polish notation", chỉ có "postfix" trong bài tập 6.4/8.5.
- **Chưa đủ để đóng T-29:**
  1. `eval/gold/align.csv` cần 60 slide = 35 slide bộ Stacks/List + 25 slide này. 35 slide "cũ" **chưa tồn tại** trong repo → Claude tạo ở nhánh `feat/US-17-eval-align`.
  2. κ: Claude đã đọc nhãn của Gemini khi review nên **không còn là người gán độc lập**. Để κ có nghĩa, người dùng (hoặc một phiên Gemini mới không thấy file này) gán 15 slide `in_kappa_subset=true` chỉ từ tiêu đề slide + mục lục. Chuyển thành việc của người dùng (κ chỉ là chỉ báo theo `eval/thresholds.yaml`).

## Kết luận
| Task | Kết quả | Merge vào |
|---|---|---|
| T-20 | Đạt vòng 1 | `feat/US-19-gold-qa` → `main` |
| T-29 (nháp) | Đạt vòng 1, còn 2 việc ở trên | `feat/US-17-eval-align` (chưa merge `main` đến khi US-17 xong) |
| T-28, T-32, T-33, T-36 | Gemini báo chặn đúng (spec chưa approved) | — |
