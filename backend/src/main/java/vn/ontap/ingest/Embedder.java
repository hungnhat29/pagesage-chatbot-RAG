package vn.ontap.ingest;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.common.AppClock;
import vn.ontap.ingest.GeminiErrors.Classified;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Embedding theo lô cho giáo trình (US-01/US-24) và slide (US-02), dùng chung một hạn mức Gemini:
 * <ul>
 *   <li>giới hạn token/đoạn mỗi phút ({@link EmbeddingRateLimiter}, S-01-14);</li>
 *   <li>429 theo phút / 5xx / timeout → backoff mũ có jitter, chờ {@code max(backoff, RetryInfo)} (S-24-8, 9);</li>
 *   <li>hết hạn mức ngày (quotaId PerDay, retryDelay dài, hoặc 8 lần 429 liên tiếp) → {@link EmbeddingPausedException}
 *       và đóng {@link QuotaGate} (S-24-14, 15, 16);</li>
 *   <li>5xx liên tục quá {@code overload-pause-after-ms} → tạm dừng (S-24-13);</li>
 *   <li>400/401/403/chưa cấu hình → ném ngay, không thử lại (S-24-10, 11);</li>
 *   <li>vector được chuẩn hóa L2; vector toàn 0 → {@code null} (S-24-25).</li>
 * </ul>
 */
@Component
public class Embedder {
    private static final Logger log = LoggerFactory.getLogger(Embedder.class);

    public interface Listener {
        /** Trước mỗi lời gọi tới Gemini (đếm {@code job.api_calls}). */
        default void apiCall() {}

        /** Trước mỗi lần chờ để thử lại. */
        default void waiting(WaitReason reason, long seconds) {}
    }

    public static final Listener SILENT = new Listener() {};

    private final EmbeddingModel model;
    private final EmbeddingProperties props;
    private final AppClock clock;
    private final QuotaGate gate;
    private final EmbeddingRateLimiter limiter;
    private final BackoffPolicy backoff;
    @Value("${app.ai.embedding-model:gemini-embedding-001}")
    private String modelName = "gemini-embedding-001";

    @Autowired
    public Embedder(EmbeddingModel model, EmbeddingProperties props, AppClock clock, QuotaGate gate) {
        this(model, props, clock, gate, new Random());
    }

    public Embedder(EmbeddingModel model, EmbeddingProperties props, AppClock clock, QuotaGate gate, Random random) {
        this.model = model;
        this.props = props;
        this.clock = clock;
        this.gate = gate;
        this.limiter = new EmbeddingRateLimiter(props.tokensPerMinute(), props.requestsPerMinute(),
                new EmbeddingRateLimiter.Clock() {
                    @Override public long nowMs() { return clock.nowMs(); }
                    @Override public void sleepMs(long ms) throws InterruptedException { clock.sleep(ms); }
                });
        this.backoff = new BackoffPolicy(props.backoffInitialMs(), props.backoffMaxMs(), props.backoffJitter(), random);
    }

    /** @return vector đã chuẩn hóa L2, cùng thứ tự với {@code texts}; phần tử {@code null} nếu Gemini trả vector toàn 0 */
    public List<float[]> embedAll(List<String> texts, List<Integer> wordCounts, Listener listener) throws InterruptedException {
        // Embedding 2 aggregates multiple input contents into one vector. Keep the chunk→vector mapping 1:1.
        if ("gemini-embedding-2".equals(modelName) && texts.size() > 1) {
            List<float[]> vectors = new ArrayList<>(texts.size());
            for (int i = 0; i < texts.size(); i++) {
                vectors.addAll(embedAll(List.of(texts.get(i)), List.of(wordCounts.get(i)), listener));
            }
            return vectors;
        }
        List<TextSegment> segments = texts.stream().map(TextSegment::from).toList();
        int tokens = wordCounts.stream().mapToInt(EmbeddingRateLimiter::estimateTokens).sum();
        int failures = 0;
        int consecutive429 = 0;
        Instant overloadedSince = null;
        while (true) {
            Instant blocked = gate.blockedUntil(clock.now()).orElse(null);
            if (blocked != null) throw new EmbeddingPausedException(WaitReason.DAILY_QUOTA, blocked);
            limiter.acquire(tokens, segments.size());
            listener.apiCall();
            try {
                List<Embedding> out = model.embedAll(segments).content();
                List<float[]> vectors = new ArrayList<>(out.size());
                for (Embedding e : out) vectors.add(normalize(e.vector()));
                return vectors;
            } catch (RuntimeException e) {
                Classified c = GeminiErrors.classify(e, props.dailyQuotaRetryDelayS() * 1000);
                Instant now = clock.now();
                switch (c.kind()) {
                    case DAILY_QUOTA -> throw pauseDaily(now, c.retryDelayMs());
                    case RATE_LIMIT -> {
                        overloadedSince = null;
                        if (++consecutive429 >= props.dailyQuotaAfter429()) throw pauseDaily(now, null);
                        failures++;
                        waitBeforeRetry(WaitReason.RATE_LIMIT, failures, c.retryDelayMs(), listener);
                    }
                    case TRANSIENT -> {
                        consecutive429 = 0;
                        if (overloadedSince == null) overloadedSince = now;
                        if (now.toEpochMilli() - overloadedSince.toEpochMilli() >= props.overloadPauseAfterMs()) {
                            log.warn("Gemini quá tải liên tục {} ms → tạm dừng", props.overloadPauseAfterMs());
                            throw new EmbeddingPausedException(WaitReason.OVERLOADED, now.plusMillis(props.overloadPauseAfterMs()));
                        }
                        failures++;
                        waitBeforeRetry(WaitReason.OVERLOADED, failures, c.retryDelayMs(), listener);
                    }
                    default -> throw e;
                }
            }
        }
    }

    private void waitBeforeRetry(WaitReason reason, int failures, Long retryDelayMs, Listener listener)
            throws InterruptedException {
        long wait = Math.max(backoff.delayMs(failures), retryDelayMs == null ? 0 : retryDelayMs);
        log.info("embedding gặp {} (lần {}), chờ {} ms rồi thử lại", reason, failures, wait);
        listener.waiting(reason, (wait + 999) / 1000);
        clock.sleep(wait);
    }

    private EmbeddingPausedException pauseDaily(Instant now, Long retryDelayMs) {
        Instant base = retryDelayMs != null ? now.plusMillis(retryDelayMs) : QuotaReset.nextReset(now, props.resetZone());
        Instant resumeAt = base.plusMillis(props.resumeMarginMs());
        gate.close(resumeAt);
        log.warn("hết hạn mức ngày embedding Gemini → tạm dừng tới {}", resumeAt);
        return new EmbeddingPausedException(WaitReason.DAILY_QUOTA, resumeAt);
    }

    static float[] normalize(float[] v) {
        double sum = 0;
        for (float x : v) sum += (double) x * x;
        if (sum == 0) return null;
        float[] out = new float[v.length];
        double n = Math.sqrt(sum);
        for (int i = 0; i < v.length; i++) out[i] = (float) (v[i] / n);
        return out;
    }
}
