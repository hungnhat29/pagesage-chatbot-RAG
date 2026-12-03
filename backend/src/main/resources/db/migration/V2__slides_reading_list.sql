-- S2 / US-02: slide nguồn PHỤ (mỗi slide một dòng, một đoạn tìm kiếm) + danh sách đọc của môn.
CREATE TABLE slide_unit (
    id           BIGSERIAL PRIMARY KEY,
    document_id  BIGINT  NOT NULL REFERENCES document(id) ON DELETE CASCADE,
    number       INT     NOT NULL,
    title        TEXT    NOT NULL DEFAULT '',
    text         TEXT    NOT NULL DEFAULT '',
    has_image    BOOLEAN NOT NULL DEFAULT false,
    UNIQUE (document_id, number)
);

-- Đoạn của slide không thuộc mục sách nào: section_id hoặc slide_id, đúng một trong hai.
ALTER TABLE chunk ALTER COLUMN section_id DROP NOT NULL;
ALTER TABLE chunk ADD COLUMN slide_id BIGINT REFERENCES slide_unit(id) ON DELETE CASCADE;
ALTER TABLE chunk ADD CONSTRAINT ck_chunk_owner CHECK ((section_id IS NOT NULL) <> (slide_id IS NOT NULL));
CREATE INDEX ix_chunk_slide ON chunk (slide_id);

CREATE TABLE reading_list (
    course_id   BIGINT       PRIMARY KEY REFERENCES course(id) ON DELETE CASCADE,
    text        VARCHAR(500) NOT NULL,
    items       JSONB        NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
