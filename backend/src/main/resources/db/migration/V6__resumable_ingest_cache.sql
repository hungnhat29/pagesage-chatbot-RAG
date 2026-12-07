-- US-24: nạp bền, chạy tiếp được, có cache (specs/US-24/plan.md). Chạy được trên DB đã có dữ liệu (S-24-2).
-- Placeholder Flyway: ${embedding_model}, ${embedding_dim}, ${index_signature} (application.yml → spring.flyway.placeholders).

-- 1. Trạng thái từng đoạn (R-24-1): đoạn cũ có vector → DONE, chưa có → PENDING.
ALTER TABLE chunk ADD COLUMN embed_status VARCHAR(16) NOT NULL DEFAULT 'DONE'
    CHECK (embed_status IN ('PENDING', 'DONE', 'FAILED'));
UPDATE chunk SET embed_status = 'PENDING' WHERE embedding IS NULL;
ALTER TABLE chunk ALTER COLUMN embed_status SET DEFAULT 'PENDING';
ALTER TABLE chunk ADD COLUMN embed_attempts    INT NOT NULL DEFAULT 0,
                  ADD COLUMN embed_error       TEXT,
                  ADD COLUMN embed_lease_until TIMESTAMPTZ;
UPDATE chunk SET embed_attempts = 1 WHERE embed_status = 'DONE';
CREATE INDEX ix_chunk_embed_queue ON chunk (document_id, ord) WHERE embed_status <> 'DONE';

-- 2. Chuẩn hóa L2 vector cũ (R-24-6). Cosine (<=>) không đổi nên ngưỡng/eval cũ giữ giá trị.
UPDATE chunk SET embedding = l2_normalize(embedding) WHERE embedding IS NOT NULL;

-- 3. Tài liệu: trạng thái PARTIAL, mã băm nội dung, chữ ký chỉ mục (R-24-4, R-24-5).
ALTER TABLE document DROP CONSTRAINT document_status_check;
ALTER TABLE document ADD CONSTRAINT document_status_check
    CHECK (status IN ('PROCESSING', 'READY', 'PARTIAL', 'FAILED'));
ALTER TABLE document ADD COLUMN content_sha256  CHAR(64),
                     ADD COLUMN index_signature TEXT;
CREATE INDEX ix_document_sha ON document (content_sha256) WHERE content_sha256 IS NOT NULL;
UPDATE document SET index_signature = '${index_signature}' WHERE status = 'READY';

-- 4. Job: PAUSED + lý do chờ + giờ chạy tiếp + số lời gọi Gemini (R-24-4, R-24-8).
ALTER TABLE job DROP CONSTRAINT job_status_check;
ALTER TABLE job ADD CONSTRAINT job_status_check
    CHECK (status IN ('PENDING', 'RUNNING', 'PAUSED', 'DONE', 'FAILED'));
ALTER TABLE job ADD COLUMN wait_reason  VARCHAR(16),
                ADD COLUMN resume_at    TIMESTAMPTZ,
                ADD COLUMN api_calls    INT NOT NULL DEFAULT 0,
                ADD COLUMN heartbeat_at TIMESTAMPTZ;
CREATE INDEX ix_job_paused ON job (resume_at) WHERE status = 'PAUSED';

-- 5. Cache embedding theo đoạn, dùng chung mọi tài liệu (R-24-5). Vector đã chuẩn hóa L2.
CREATE TABLE embedding_cache (
    key        CHAR(64)    PRIMARY KEY,   -- hex(sha256(model|dim|task_type|text))
    model      VARCHAR(64) NOT NULL,
    dim        INT         NOT NULL,
    task_type  VARCHAR(32) NOT NULL,
    embedding  vector(768) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
INSERT INTO embedding_cache (key, model, dim, task_type, embedding)
SELECT DISTINCT ON (k) k, '${embedding_model}', ${embedding_dim}, 'NONE', embedding
FROM (SELECT encode(sha256(convert_to('${embedding_model}|${embedding_dim}|NONE|' || text, 'UTF8')), 'hex') AS k,
             embedding, id
      FROM chunk WHERE embedding IS NOT NULL) t
ORDER BY k, id
ON CONFLICT (key) DO NOTHING;
