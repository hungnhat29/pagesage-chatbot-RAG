# US-24 — Số đo trước / sau (S-24-29)

Ngày đo: 2026-12-07 · nhánh `feat/US-24-nap-ben-cache` · commit `0812d22` · Docker dev (Postgres 16 + pgvector 0.8.7), giáo trình *Data Structures and Algorithms in Java, 6th Edition* (738 trang, 864 đoạn, 10.420.464 byte).

## Bảng

| Chỉ số | Trước US-24 | Sau US-24 | Mục tiêu |
|---|---|---|---|
| Nạp lần đầu (cache trống) | 1.032 giây (seed 2026-12-03) | **Chưa đo**: cần hạn mức ngày, xem mục "Còn phải đo" | ghi lại thời gian, kể cả lúc tạm dừng |
| Nạp lại đúng tệp đó vào môn khác | như nạp lần đầu (đọc PDF + 864 đoạn gọi Gemini) | **1,39 giây** tới `DONE` (HTTP 202 sau 0,57 giây; dựng chỉ mục 450 ms) | ≤ 10 giây |
| Số lời gọi Gemini khi nạp lại | ≥ 54 lời gọi (864 đoạn ÷ lô 16; mỗi lô hỏng tốn tới 24 lời gọi) | **0** (`apiCalls=0`, stage "Dùng lại chỉ mục có sẵn") | 0 |
| 503 kéo dài 3 phút | `FAILED` sau 20 phút 24 giây và 5 phút 26 giây (2026-12-07), **0 đoạn được lưu** | **không hỏng**: `DONE` + `READY`, 11 lời gọi (8 lần lỗi), các đoạn đã xong được giữ (S-24-12, đồng hồ ảo) | không `FAILED` |
| Hết hạn mức ngày | `FAILED`, mất toàn bộ phần đã làm | `PAUSED` + tài liệu `PARTIAL`, giữ mọi đoạn `DONE`, tự chạy tiếp lúc 15:01 giờ Việt Nam (S-24-14, 17) | không mất phần đã làm |

## Cách đo
- **Nạp lại:** khôi phục `backups/S3.sql.gz` (bản demo, đang ở V5) vào DB dev → build backend mới → V6 chạy khi khởi động → `DocumentHashBackfill` tính `content_sha256` cho giáo trình cũ → tạo môn mới, `POST /api/courses/{id}/documents` đúng tệp đó → poll `GET /api/jobs/{id}` mỗi 0,2 giây tới `DONE`. Bản sao có 329 mục, 864/864 vector giống hệt nguồn. Môn dùng để đo đã xóa sau đó.
- **503 kéo dài:** `ResumableIngestContractTest.survivesSustained503`, in ra `SO-DO S-24-12: 503 liên tục 180 s → DONE, apiCalls=11 (lỗi 8)`.

## V6 trên dump demo (S-24-2, dữ liệu thật)
- Flyway V5 → V6 mất 1,35 giây.
- 994 đoạn (864 sách + 130 slide) → `DONE`, `embed_attempts=1`; `embedding_cache` điền 994 dòng.
- Mọi vector sau `l2_normalize` có độ dài trong khoảng 0,999999–1,000001. Cosine không đổi, nên các ngưỡng và kết quả eval cũ vẫn giữ giá trị (không sửa `eval/thresholds.yaml`).
- `GET /api/documents/4/coverage` trên sách demo: `READY`, 864/864, liên tục tới trang 719, 22/22 chương.
- DB dev trước khi khôi phục đã sao lưu ở `backups/2026-12-07-before-v6.sql.gz` (không commit).

## Còn phải đo
**Nạp lần đầu khi cache trống** cần hạn mức ngày của Gemini, mà hạn mức này reset lúc 15:00 giờ Việt Nam. Hạn mức của ngày 2026-12-07 đã bị dùng ở 2 lần hỏng buổi sáng. Phép đo này còn tốn gần hết hạn mức của một ngày (864/1.000 đoạn), nên chưa chạy. Cách đo sau 15:00:
```sh
docker compose exec -T postgres psql -U app app -c "delete from embedding_cache"
# tạo môn mới, tải một bản PDF khác byte (ví dụ ghi thêm 1 byte vào cuối tệp) để không trúng cache cấp file,
# poll GET /api/jobs/{id} tới DONE/PAUSED; ghi tổng thời gian (kể cả lúc PAUSED) và apiCalls vào bảng trên
```
