package vn.ontap.ingest;

import java.util.Random;

/**
 * Backoff mũ có jitter (S-24-8): danh nghĩa = initial × 2^(lần−1), trần {@code maxMs};
 * thực tế = danh nghĩa × (1 ± jitter), không vượt trần.
 */
public class BackoffPolicy {
    private final long initialMs;
    private final long maxMs;
    private final double jitter;
    private final Random random;

    public BackoffPolicy(long initialMs, long maxMs, double jitter, Random random) {
        this.initialMs = initialMs;
        this.maxMs = maxMs;
        this.jitter = jitter;
        this.random = random;
    }

    /** @param attempt lần thử lỗi thứ mấy (từ 1) */
    public long nominalMs(int attempt) {
        int shift = Math.min(Math.max(0, attempt - 1), 30);
        return Math.min(maxMs, initialMs << shift);
    }

    public long delayMs(int attempt) {
        long nominal = nominalMs(attempt);
        if (jitter <= 0) return nominal;
        double factor;
        synchronized (random) {
            factor = 1 + jitter * (2 * random.nextDouble() - 1);
        }
        return Math.max(0, Math.min(maxMs, Math.round(nominal * factor)));
    }
}
