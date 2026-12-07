-- US-25: dùng được ngay khi PARTIAL, thứ tự embed, bỏ phần đầu/cuối sách, model embedding dự phòng (specs/US-25/plan.md).
-- Placeholder Flyway: ${embedding_model} (model chính).

-- 1. Đoạn phần đầu/cuối sách không embed (R-25-5). Tên constraint do Postgres đặt ở V6.
ALTER TABLE chunk DROP CONSTRAINT chunk_embed_status_check;
ALTER TABLE chunk ADD CONSTRAINT chunk_embed_status_check
    CHECK (embed_status IN ('PENDING', 'DONE', 'FAILED', 'SKIPPED'));

-- 2. Thứ tự embed theo danh sách đọc (R-25-4): 1 = thuộc danh sách đọc của môn.
ALTER TABLE chunk ADD COLUMN embed_priority SMALLINT NOT NULL DEFAULT 0;
DROP INDEX ix_chunk_embed_queue;
CREATE INDEX ix_chunk_embed_queue ON chunk (document_id, embed_priority DESC, ord) WHERE embed_status = 'PENDING';

-- 3. Model đã tạo vector của đoạn (R-25-9). NULL = chưa có vector. job.type không có CHECK nên thêm REEMBED không cần đổi.
ALTER TABLE chunk ADD COLUMN embed_model VARCHAR(64);
UPDATE chunk SET embed_model = '${embedding_model}' WHERE embedding IS NOT NULL;
CREATE INDEX ix_chunk_fallback ON chunk (document_id)
    WHERE embed_model IS NOT NULL AND embed_model <> '${embedding_model}';

-- 4. Kết quả chạy khi chỉ mục chưa đủ (R-25-3).
ALTER TABLE alignment_slide ADD COLUMN index_pending  BOOLEAN NOT NULL DEFAULT false,
                            ADD COLUMN index_coverage SMALLINT;
ALTER TABLE claim ADD COLUMN index_partial  BOOLEAN NOT NULL DEFAULT false,
                  ADD COLUMN index_coverage SMALLINT;
