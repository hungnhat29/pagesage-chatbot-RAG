# Plan — US-17

## Lệnh
- `make eval-align` / `eval-align.bat` → `python -I eval/scripts/eval_align.py --base http://localhost:8080 --course <id> [--zip docs/demo/1_CSD201.zip]`
- Kiểm định dạng + công thức: `python -m unittest eval/scripts/test_eval_align.py` (không cần mạng; chạy trong `test-all.bat`).

## Thiết kế `eval/scripts/eval_align.py` (chỉ thư viện chuẩn)
- `load_gold(path)`, `metrics(rows, predictions, mode)`, `kappa(a, b)`, `parse_thresholds(path)` (đọc YAML phẳng đơn giản).
- Gọi API: `GET /api/courses/{id}` (tìm `secondaryDocuments` theo tên tệp; thiếu → tải từ zip, chờ job), `POST/GET /api/documents/{id}/alignments?mode=`.
- Kết quả: `eval/results/align/<YYYY-MM-DD>_<commit>.json` + `.md`.

## Dữ liệu
- `eval/gold/align.csv` (60), `eval/gold/align_kappa_second.csv` (người gán thứ hai — chờ người dùng), `eval/thresholds.yaml#align`.

## Test
| Scenario | Loại | File |
|---|---|---|
| S-17-1..4, E, B | unit (python) | `eval/scripts/test_eval_align.py` |
| S-17-5, L, X | chạy thật | `eval/results/align/` |
