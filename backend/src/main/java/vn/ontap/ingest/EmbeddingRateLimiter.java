package vn.ontap.ingest;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Giới hạn embedding theo cửa sổ trượt 60 giây: tổng token ước lượng ≤ TPM và số đoạn ≤ RPM (S-01-14).
 * Free tier Gemini (đọc từ lỗi 429 thật 2026-12-03): 100 đoạn/phút, 30 000 token/phút cho mỗi project.
 */
public class EmbeddingRateLimiter {

    public interface Clock {
        long nowMs();

        void sleepMs(long ms) throws InterruptedException;
    }

    public static final Clock SYSTEM = new Clock() {
        @Override public long nowMs() { return System.currentTimeMillis(); }
        @Override public void sleepMs(long ms) throws InterruptedException { Thread.sleep(ms); }
    };

    static final long WINDOW_MS = 60_000;

    private record Use(long at, int tokens, int requests) {}

    private final int tokensPerMinute;
    private final int requestsPerMinute;
    private final Clock clock;
    private final Deque<Use> window = new ArrayDeque<>();

    public EmbeddingRateLimiter(int tokensPerMinute, int requestsPerMinute, Clock clock) {
        this.tokensPerMinute = tokensPerMinute;
        this.requestsPerMinute = requestsPerMinute;
        this.clock = clock;
    }

    /** Chờ tới khi lô vừa với hạn mức rồi ghi nhận nó. Lô lớn hơn cả hạn mức được chạy khi cửa sổ trống. @return số ms đã chờ */
    public synchronized long acquire(int tokens, int requests) throws InterruptedException {
        long waited = 0;
        while (true) {
            long now = clock.nowMs();
            while (!window.isEmpty() && window.peekFirst().at() + WINDOW_MS <= now) window.pollFirst();
            int usedTokens = window.stream().mapToInt(Use::tokens).sum();
            int usedRequests = window.stream().mapToInt(Use::requests).sum();
            boolean fits = window.isEmpty()
                    || (usedTokens + tokens <= tokensPerMinute && usedRequests + requests <= requestsPerMinute);
            if (fits) {
                window.addLast(new Use(now, tokens, requests));
                return waited;
            }
            long sleep = window.peekFirst().at() + WINDOW_MS - now;
            clock.sleepMs(sleep);
            waited += sleep;
        }
    }

    /** Ước lượng token tiếng Anh: số từ × 1,4 (làm tròn lên). */
    public static int estimateTokens(int words) {
        return (int) Math.ceil(words * 1.4);
    }
}
