# Plan — US-19

## Lệnh
- `make eval-qa COURSE=<id>` / `eval-qa.bat <id>`: chạy 50 câu qua API → `eval/results/qa/<ngày>_<commit>.json` + bảng chấm `…_grading.csv` (cột grader_a điền sơ bộ bởi Claude sau khi đọc; grader_b, final để trống).
- `python -I eval/scripts/eval_qa.py --score <grading.csv>`: tính đúng/40, đồng thuận A–B.
- `python -I eval/scripts/build_results.py` → `frontend/public/eval/results.json` (trang Kết quả đọc tệp tĩnh — không cần API backend; thay cho `GET /api/eval/results` dự kiến trong IMPL_PLAN).

## Frontend
- `app/results/page.tsx` (artboard Results): `results-meta` (Khóa ngày — v4 bỏ Người khóa, Commit), bảng `results-align`, `results-discrepancy`, `results-qa`, nhãn `verdict` (Đạt / Không đạt / Chưa chạy / Chờ người chấm), `results-empty`, `results-loading`, `page-error`.
- Thanh điều hướng: liên kết "Kết quả benchmark" (`aria-current` khi ở `/results`).

## Test
| Scenario | Loại | File |
|---|---|---|
| S-19-1, 2 | unit python | `eval/scripts/test_eval_qa.py` |
| build_results | unit python | `eval/scripts/test_build_results.py` |
| S-19-3, 4, E, L, X, B | e2e mock | `frontend/e2e/US-19.spec.ts` |
