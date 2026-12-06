# Tasks — US-19 (theo thứ tự TDD)

- [x] R-19-1 gold 50 câu (S2: T-20 Gemini + T-36 Claude)
- [x] S-19-1, 2 – test python `test_eval_qa.py` 7 test (đỏ) → `eval_qa.py` (xanh), có ghi dần + chạy tiếp khi hết hạn mức
- [x] `test_build_results.py` 2 test (đỏ) → `build_results.py` (xanh)
- [x] S-19-3, 4, E, L, X, B – e2e mock `US-19.spec.ts` 5 test (đỏ) → trang `/results` theo artboard (xanh)
- [x] Chạy 50 câu thật (2026-12-06, `42b0681`: từ chối 10/10, trích dẫn 0,817); Claude chấm A sơ bộ 37/40; bảng blind + brief Gemini chấm B (`handoff/T-44.md`); `results.json` commit
- [ ] Gemini chấm B; người dùng phân xử cột `final` → `--score` → `make results`
- [ ] NotebookLM 25 câu × 2 chế độ — người dùng
- [x] Toàn bộ test xanh (e2e mock 57, Vitest 13, Python 4 bộ), commit + push nhánh feat/US-19-qa-eval, merge main (công cụ + trang) — số đo thật chạy tiếp sau khi hạn mức embedding ngày reset
- [x] S-19-R – e2e mock 375/1024 (đỏ: bảng cuộn ngang trong thẻ) → hàng xếp dọc + nhãn ô dưới 640 px (xanh); soát ảnh Docker 375/768/1440
