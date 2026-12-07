package vn.ontap.ingest;

import java.time.Instant;
import java.time.ZoneId;

/** Giờ reset hạn mức ngày của Gemini: 00:00 kế tiếp theo giờ Pacific (S-24-15). */
public final class QuotaReset {
    private QuotaReset() {}

    public static Instant nextReset(Instant now, ZoneId zone) { throw new UnsupportedOperationException(); }
}
