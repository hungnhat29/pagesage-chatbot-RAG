# US-24 — Số đo trước / sau (S-24-29)

Ngày đo: 2026-12-07 · nhánh `feat/US-24-nap-ben-cache` · commit `0812d22` · Docker dev (Postgres 16 + pgvector 0.8.7), giáo trình *Data Structures and Algorithms in Java, 6th Edition* (738 trang, 864 đoạn, 10.420.464 byte).

## Bảng

| Chỉ số | Trước US-24 | Sau US-24 | Mục tiêu |
|---|---|---|---|
| Nạp lần đầu (cache trống) | 1.032 giây (seed 2026-12-03) | **1.008 giây** tới `DONE`, 52 lời gọi, không tạm dừng (đo 2026-12-07 sau 15:00, code nhánh US-25 `a49d081`, xem mục dưới) | ghi lại thời gian, kể cả lúc tạm dừng |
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

## Nạp lần đầu khi cache trống (đo 2026-12-07, sau 15:00)
Đo trên nhánh `feat/US-25-dung-duoc-ngay` (commit `a49d081`, đã gồm US-24).
- Cách đo: sao lưu `embedding_cache` sang một bảng tạm, `delete from embedding_cache`, tạo môn mới, tải bản PDF khác byte (thêm 4 byte cuối tệp), poll mỗi 0,2 giây.
- Kết quả: **1.008,42 giây** tới `DONE`, **52 lời gọi** Gemini, **0 giây tạm dừng**, 820/820 đoạn `gemini-embedding-001` (44 đoạn phần đầu/cuối sách bị bỏ theo US-25), không cần dùng model dự phòng.
- So với trước (1.032 giây, 864 đoạn): gần bằng nhau, vì thời gian vẫn do hạn mức 100 đoạn/phút quyết định. US-24 không nhằm làm nhanh lần nạp đầu. Mục tiêu của US-24 là không hỏng và nạp lại trong 1,39 giây.
- Sau khi đo đã khôi phục cache (994 dòng) và xóa bảng tạm. Môn đo (môn 25) còn trong DB dev.
