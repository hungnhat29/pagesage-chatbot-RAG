# Plan — US-18

## Lệnh
- `make eval-discrepancy COURSE=<id> [SPLIT=dev|test]` / `eval-discrepancy.bat <id> [dev|test]`
- `python -I eval/scripts/eval_discrepancy.py --base … --course … --split dev|test`
- Test: `python -m unittest eval/scripts/test_eval_discrepancy.py` (không mạng)

## Thiết kế `eval/scripts/eval_discrepancy.py` (thư viện chuẩn)
- `load_gold`, `build_pdf(claims) -> bytes` (PDF tối giản Helvetica, mỗi trang một khẳng định), `page_label(labels)`, `metrics(gold, pred)`, `check_test_hash(path, thresholds)`.
- Gọi API: tải PDF `<split>-claims-<prompt>.pdf` làm PHỤ → chờ job → `POST/GET /discrepancies` (dùng lại `eval_align._req/_upload/_wait_job`).
- Kết quả: `eval/results/discrepancy/<ngày>_<commit>_<split>.json|.md`.

## Dữ liệu
- `eval/gold/discrepancy-dev.csv` (Claude), `eval/gold/locked/discrepancy-test.csv` (người dùng + Gemini, brief `docs/sprints/sprint-3/handoff/T-43.md`).
