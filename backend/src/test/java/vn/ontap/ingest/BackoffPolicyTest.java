package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class BackoffPolicyTest {

    @Test
    @DisplayName("S-24-8: backoff danh nghĩa 2, 4, 8, 16, 32, 60, 60, 60 giây (trần 60 s)")
    void nominalSequence() {
        BackoffPolicy p = new BackoffPolicy(2_000, 60_000, 0.2, new Random(42));
        long[] expected = {2_000, 4_000, 8_000, 16_000, 32_000, 60_000, 60_000, 60_000};
        for (int attempt = 1; attempt <= 8; attempt++) {
            assertThat(p.nominalMs(attempt)).as("lần %d", attempt).isEqualTo(expected[attempt - 1]);
        }
    }

    @Test
    @DisplayName("S-24-8: jitter ±20 % quanh danh nghĩa, không vượt trần 60 s, không âm")
    void jitterBounds() {
        BackoffPolicy p = new BackoffPolicy(2_000, 60_000, 0.2, new Random(7));
        for (int round = 0; round < 200; round++) {
            for (int attempt = 1; attempt <= 8; attempt++) {
                long nominal = p.nominalMs(attempt);
                long d = p.delayMs(attempt);
                assertThat(d).isBetween((long) Math.floor(nominal * 0.8), Math.min(60_000, (long) Math.ceil(nominal * 1.2)));
            }
        }
    }

    @Test
    @DisplayName("S-24-8: cùng hạt giống → cùng dãy chờ (tất định cho test)")
    void deterministicWithSeed() {
        BackoffPolicy a = new BackoffPolicy(2_000, 60_000, 0.2, new Random(1));
        BackoffPolicy b = new BackoffPolicy(2_000, 60_000, 0.2, new Random(1));
        for (int attempt = 1; attempt <= 8; attempt++) assertThat(a.delayMs(attempt)).isEqualTo(b.delayMs(attempt));
    }

    @Test
    @DisplayName("S-24-8: jitter = 0 → đúng giá trị danh nghĩa")
    void noJitter() {
        BackoffPolicy p = new BackoffPolicy(2_000, 60_000, 0, new Random(1));
        assertThat(p.delayMs(3)).isEqualTo(8_000);
        assertThat(p.delayMs(30)).isEqualTo(60_000);
    }
}
