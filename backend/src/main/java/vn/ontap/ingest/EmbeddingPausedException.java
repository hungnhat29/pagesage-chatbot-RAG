package vn.ontap.ingest;

import java.time.Instant;

/** Embedding phải tạm dừng tới {@code resumeAt} (hết hạn mức ngày hoặc Gemini quá tải kéo dài) — không phải lỗi (R-24-4). */
public class EmbeddingPausedException extends RuntimeException {
    private final WaitReason reason;
    private final Instant resumeAt;

    public EmbeddingPausedException(WaitReason reason, Instant resumeAt) {
        super("embedding tạm dừng (" + reason + ") tới " + resumeAt);
        this.reason = reason;
        this.resumeAt = resumeAt;
    }

    public WaitReason reason() { return reason; }

    public Instant resumeAt() { return resumeAt; }
}
