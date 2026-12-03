package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmbeddingRateLimiterTest {

    /** Đồng hồ giả: sleep chỉ cộng thời gian, ghi lại các lần chờ. */
    static final class FakeClock implements EmbeddingRateLimiter.Clock {
        long now = 0;
        final List<Long> sleeps = new ArrayList<>();
        @Override public long nowMs() { return now; }
        @Override public void sleepMs(long ms) { sleeps.add(ms); now += ms; }
    }

    @Test
    @DisplayName("S-01-14: trong 60 s không vượt 27.000 token — lô thứ hai phải chờ tới khi lô đầu ra khỏi cửa sổ")
    void tokensPerMinute() throws Exception {
        FakeClock clock = new FakeClock();
        EmbeddingRateLimiter limiter = new EmbeddingRateLimiter(27_000, 90, clock);
        assertThat(limiter.acquire(16_000, 16)).isZero();
        clock.now = 5_000;
        long waited = limiter.acquire(16_000, 16);
        assertThat(waited).isEqualTo(55_000);          // lô đầu ở t=0 hết hiệu lực ở t=60 000
        assertThat(clock.now).isEqualTo(60_000);
        assertThat(limiter.acquire(10_000, 10)).isZero(); // 16k + 10k ≤ 27k trong cửa sổ hiện tại
    }

    @Test
    @DisplayName("S-01-14: không vượt 90 đoạn/phút")
    void requestsPerMinute() throws Exception {
        FakeClock clock = new FakeClock();
        EmbeddingRateLimiter limiter = new EmbeddingRateLimiter(1_000_000, 90, clock);
        limiter.acquire(100, 60);
        clock.now = 1_000;
        assertThat(limiter.acquire(100, 40)).isEqualTo(59_000);
    }

    @Test
    @DisplayName("S-01-14: một lô lớn hơn cả hạn mức vẫn được chạy khi cửa sổ trống (không treo vĩnh viễn)")
    void oversizedBatchDoesNotDeadlock() throws Exception {
        FakeClock clock = new FakeClock();
        EmbeddingRateLimiter limiter = new EmbeddingRateLimiter(1_000, 90, clock);
        assertThat(limiter.acquire(5_000, 1)).isZero();
        assertThat(limiter.acquire(5_000, 1)).isEqualTo(60_000);
    }

    @Test
    @DisplayName("S-01-14: ước lượng token = số từ × 1,4 (làm tròn lên)")
    void estimate() {
        assertThat(EmbeddingRateLimiter.estimateTokens(400)).isEqualTo(560);
        assertThat(EmbeddingRateLimiter.estimateTokens(1)).isEqualTo(2);
    }
}
