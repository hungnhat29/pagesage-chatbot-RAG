package vn.ontap.ingest;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Giờ reset hạn mức ngày của Gemini: 00:00 kế tiếp theo giờ Pacific (S-24-15), đúng cả ngày đổi giờ (S-24-B). */
public final class QuotaReset {
    private QuotaReset() {}

    public static Instant nextReset(Instant now, ZoneId zone) {
        LocalDate tomorrow = now.atZone(zone).toLocalDate().plusDays(1);
        return tomorrow.atStartOfDay(zone).toInstant();
    }
}
