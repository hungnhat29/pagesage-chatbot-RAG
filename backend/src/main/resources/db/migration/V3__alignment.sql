-- S2 / US-06: kết quả đối chiếu slide → mục sách, lưu riêng theo chế độ (hybrid | keyword).
-- Nhãn phạm vi KHÔNG lưu: tính lúc đọc từ cờ dưới đây + danh sách đọc hiện tại.
CREATE TABLE alignment_slide (
    slide_id        BIGINT      NOT NULL REFERENCES slide_unit(id) ON DELETE CASCADE,
    mode            VARCHAR(16) NOT NULL CHECK (mode IN ('hybrid', 'keyword')),
    content         BOOLEAN     NOT NULL,
    max_similarity  DOUBLE PRECISION,
    not_in_book     BOOLEAN     NOT NULL DEFAULT false,
    PRIMARY KEY (slide_id, mode)
);

CREATE TABLE alignment (
    id          BIGSERIAL PRIMARY KEY,
    slide_id    BIGINT           NOT NULL REFERENCES slide_unit(id) ON DELETE CASCADE,
    mode        VARCHAR(16)      NOT NULL CHECK (mode IN ('hybrid', 'keyword')),
    section_id  BIGINT           NOT NULL REFERENCES section(id) ON DELETE CASCADE,
    rank        SMALLINT         NOT NULL CHECK (rank BETWEEN 1 AND 3),
    score       DOUBLE PRECISION NOT NULL,
    UNIQUE (slide_id, mode, rank)
);
CREATE INDEX ix_alignment_section ON alignment (section_id);
CREATE INDEX ix_job_document_type ON job (document_id, type, id);
