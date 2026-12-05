# Tasks — US-17 (theo thứ tự TDD)

- [x] S-17-1..4, E, B – test unit python `test_eval_align.py` 11 test (đỏ) → `eval_align.py` (xanh)
- [x] Khóa ngưỡng `eval/thresholds.yaml#align` (locked_on 2026-12-06) TRƯỚC lượt chạy đầu — không đổi giá trị
- [x] S-17-5 – chạy thật trên sách + 5 bộ slide ở docs/demo (`eval/results/align/2026-12-06_c15483b.md`): Hit@3 toàn bộ 0,833 → **KHÔNG ĐẠT sàn 0,85**; test 0,76; từ khóa 0,667 / test 0,36
- [ ] κ: người dùng gán 15 slide `in_kappa_subset` vào `eval/gold/align_kappa_second.csv` (cột slide_id, gold_section)
- [x] Toàn bộ test xanh (cổng 9.2), đã commit + push nhánh feat/US-17-eval-align và merge vào main
