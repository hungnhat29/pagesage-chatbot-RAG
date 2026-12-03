-- S1: môn học, tài liệu, job nền, mục lục, đoạn + chỉ mục (US-00, US-01, US-11)
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE course (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE document (
    id            BIGSERIAL PRIMARY KEY,
    course_id     BIGINT       NOT NULL REFERENCES course(id) ON DELETE CASCADE,
    role          VARCHAR(16)  NOT NULL CHECK (role IN ('MAIN', 'SECONDARY')),
    filename      VARCHAR(512) NOT NULL,
    storage_path  TEXT,
    size_bytes    BIGINT       NOT NULL,
    page_count    INT,
    status        VARCHAR(16)  NOT NULL CHECK (status IN ('PROCESSING', 'READY', 'FAILED')),
    warning       TEXT,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- R-01-3: mỗi môn tối đa một giáo trình CHÍNH
CREATE UNIQUE INDEX ux_document_one_main ON document (course_id) WHERE role = 'MAIN';

CREATE TABLE job (
    id           BIGSERIAL PRIMARY KEY,
    document_id  BIGINT      NOT NULL REFERENCES document(id) ON DELETE CASCADE,
    type         VARCHAR(32) NOT NULL DEFAULT 'INGEST',
    status       VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'RUNNING', 'DONE', 'FAILED')),
    progress     INT         NOT NULL DEFAULT 0 CHECK (progress BETWEEN 0 AND 100),
    stage        TEXT,
    error        TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_job_document ON job (document_id);

CREATE TABLE section (
    id            BIGSERIAL PRIMARY KEY,
    document_id   BIGINT   NOT NULL REFERENCES document(id) ON DELETE CASCADE,
    parent_id     BIGINT   REFERENCES section(id) ON DELETE CASCADE,
    ord           INT      NOT NULL,
    number        VARCHAR(32),
    title         TEXT     NOT NULL,
    level         SMALLINT NOT NULL CHECK (level BETWEEN 1 AND 3),
    pdf_page      INT      NOT NULL,
    printed_page  INT      NOT NULL
);
CREATE INDEX ix_section_document ON section (document_id, ord);

CREATE TABLE chunk (
    id           BIGSERIAL PRIMARY KEY,
    document_id  BIGINT      NOT NULL REFERENCES document(id) ON DELETE CASCADE,
    section_id   BIGINT      NOT NULL REFERENCES section(id) ON DELETE CASCADE,
    ord          INT         NOT NULL,
    text         TEXT        NOT NULL,
    kind         VARCHAR(16) NOT NULL DEFAULT 'TEXT',
    page         INT         NOT NULL,
    pdf_page     INT         NOT NULL,
    token_count  INT         NOT NULL,
    embedding    vector(768),
    tsv          tsvector
);
CREATE INDEX ix_chunk_document ON chunk (document_id);
CREATE INDEX ix_chunk_section ON chunk (section_id);
CREATE INDEX ix_chunk_embedding ON chunk USING hnsw (embedding vector_cosine_ops);
CREATE INDEX ix_chunk_tsv ON chunk USING gin (tsv);
