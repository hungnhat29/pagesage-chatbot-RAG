package vn.ontap.ingest;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;

import java.util.List;

/**
 * Embedding theo lô có giới hạn token/đoạn mỗi phút và chờ-thử-lại khi gặp 429 (S-01-14).
 * Một bean dùng chung cho giáo trình (US-01) và slide (US-02) để cùng chịu một hạn mức Gemini.
 */
@Component
public class Embedder {
    private static final Logger log = LoggerFactory.getLogger(Embedder.class);

    private final EmbeddingModel model;
    private final EmbeddingRateLimiter limiter;
    private final int rateLimitRetries;
    private final long rateLimitWaitMs;

    public Embedder(EmbeddingModel model,
                    @Value("${app.embedding.tokens-per-minute}") int tokensPerMinute,
                    @Value("${app.embedding.requests-per-minute}") int requestsPerMinute,
                    @Value("${app.embedding.rate-limit-retries}") int rateLimitRetries,
                    @Value("${app.embedding.rate-limit-wait-ms}") long rateLimitWaitMs) {
        this.model = model;
        this.limiter = new EmbeddingRateLimiter(tokensPerMinute, requestsPerMinute, EmbeddingRateLimiter.SYSTEM);
        this.rateLimitRetries = rateLimitRetries;
        this.rateLimitWaitMs = rateLimitWaitMs;
    }

    /** @param onWait gọi trước mỗi lần chờ vì 429 (để báo tiến độ "Chờ hạn mức Gemini…"). */
    public List<float[]> embedAll(List<String> texts, List<Integer> wordCounts, Runnable onWait) throws InterruptedException {
        List<TextSegment> segments = texts.stream().map(TextSegment::from).toList();
        int tokens = wordCounts.stream().mapToInt(EmbeddingRateLimiter::estimateTokens).sum();
        for (int attempt = 0; ; attempt++) {
            limiter.acquire(tokens, segments.size());
            try {
                return model.embedAll(segments).content().stream().map(Embedding::vector).toList();
            } catch (RuntimeException e) {
                if (!AiErrors.isRateLimit(e) || attempt >= rateLimitRetries) throw e;
                log.info("embedding gặp 429, chờ {} ms rồi thử lại ({}/{})", rateLimitWaitMs, attempt + 1, rateLimitRetries);
                onWait.run();
                Thread.sleep(rateLimitWaitMs);
            }
        }
    }
}
