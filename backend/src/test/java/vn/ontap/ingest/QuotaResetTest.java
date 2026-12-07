package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class QuotaResetTest {

    static final ZoneId PACIFIC = ZoneId.of("America/Los_Angeles");

    @Test
    @DisplayName("S-24-15: 2026-12-07T03:03:03Z → reset 00:00 PST = 2026-12-07T08:00:00Z (15:00 giờ Việt Nam)")
    void nextMidnightPacificWinter() {
        assertThat(QuotaReset.nextReset(Instant.parse("2026-12-07T03:03:03Z"), PACIFIC))
                .isEqualTo(Instant.parse("2026-12-07T08:00:00Z"));
    }

    @Test
    @DisplayName("S-24-15: đúng lúc 00:00 Pacific → lần reset KẾ TIẾP (ngày sau)")
    void exactlyAtMidnight() {
        assertThat(QuotaReset.nextReset(Instant.parse("2026-12-07T08:00:00Z"), PACIFIC))
                .isEqualTo(Instant.parse("2026-12-08T08:00:00Z"));
    }

    @Test
    @DisplayName("S-24-B: ngày đổi giờ mùa hè 2026-03-08 → nửa đêm 2026-03-09 theo PDT = 07:00Z (14:00 giờ Việt Nam)")
    void daylightSaving() {
        assertThat(QuotaReset.nextReset(Instant.parse("2026-03-08T09:00:00Z"), PACIFIC))
                .isEqualTo(Instant.parse("2026-03-09T07:00:00Z"));
    }
}
