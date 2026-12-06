-- S3 / US-08: khẳng định tách từ slide + nhãn so với sách + quyết định người dùng; cache lượt gọi mô hình.
CREATE TABLE claim (
    id              BIGSERIAL PRIMARY KEY,
    slide_id        BIGINT      NOT NULL REFERENCES slide_unit(id) ON DELETE CASCADE,
    ord             INT         NOT NULL,
    text_vi         TEXT        NOT NULL,
    text_en         TEXT        NOT NULL,
    slide_quote     TEXT,
    label           VARCHAR(16) NOT NULL CHECK (label IN ('CONSISTENT', 'CONFLICT', 'NOT_FOUND')),
    chunk_id        BIGINT      REFERENCES chunk(id) ON DELETE SET NULL,
    book_quote      TEXT,
    explanation     TEXT,
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED')),
    follow          VARCHAR(8)  CHECK (follow IN ('BOOK', 'SLIDE')),
    prompt_version  VARCHAR(64) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_claim_slide ON claim (slide_id, ord);

CREATE TABLE llm_cache (
    key         VARCHAR(64) PRIMARY KEY,
    kind        VARCHAR(32) NOT NULL,
    response    TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
