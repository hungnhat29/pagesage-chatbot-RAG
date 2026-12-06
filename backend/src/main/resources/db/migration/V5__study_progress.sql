-- S3 / US-14: tick "Đã ôn" theo (môn, tiểu mục) — dùng chung cho mọi bộ slide của môn.
CREATE TABLE study_progress (
    course_id   BIGINT      NOT NULL REFERENCES course(id) ON DELETE CASCADE,
    section_id  BIGINT      NOT NULL REFERENCES section(id) ON DELETE CASCADE,
    done        BOOLEAN     NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (course_id, section_id)
);
