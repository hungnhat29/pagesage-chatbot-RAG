package vn.ontap.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.ingest.GeminiErrors.Classified;
import vn.ontap.job.JobRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lấp vector cho các đoạn PENDING của một tài liệu (R-24-1..3): nhận lô từ {@link EmbeddingQueue}, lấy từ
 * {@link EmbeddingCache} nếu có, phần còn lại cắt lô theo ngân sách token ({@link EmbeddingBatcher}) rồi gọi {@link Embedder}.
 * <ul>
 *   <li>400 → chia lô thành từng đoạn, đúng đoạn lỗi FAILED (S-24-10);</li>
 *   <li>401/403 → đoạn của lô FAILED, dừng job (S-24-11);</li>
 *   <li>hết hạn mức / quá tải kéo dài → trả {@link Outcome.Paused}, đoạn còn lại giữ PENDING (S-24-13, 14);</li>
 *   <li>vector toàn 0 → đoạn FAILED "vector rỗng" (S-24-25).</li>
 * </ul>
 */
@Component
public class EmbeddingWorker {
    private static final Logger log = LoggerFactory.getLogger(EmbeddingWorker.class);

    public sealed interface Outcome {
        record Completed(int failed) implements Outcome {}

        record Paused(WaitReason reason, Instant resumeAt) implements Outcome {}

        record Failed(String message) implements Outcome {}
    }

    /** Dừng job ngay (khóa sai, chưa cấu hình, lỗi lạ). */
    private static final class Stop extends RuntimeException {
        final String userMessage;

        Stop(String userMessage, Throwable cause) {
            super(userMessage, cause);
            this.userMessage = userMessage;
        }
    }

    private final EmbeddingQueue queue;
    private final EmbeddingCache cache;
    private final Embedder embedder;
    private final EmbeddingProperties props;
    private final JobRepository jobs;
    private final IngestTexts texts;
    private final IndexSignature signature;

    public EmbeddingWorker(EmbeddingQueue queue, EmbeddingCache cache, Embedder embedder, EmbeddingProperties props,
                           JobRepository jobs, IngestTexts texts, IndexSignature signature) {
        this.signature = signature;
        this.queue = queue;
        this.cache = cache;
        this.embedder = embedder;
        this.props = props;
        this.jobs = jobs;
        this.texts = texts;
    }

    public Outcome drain(long jobId, long documentId) throws InterruptedException {
        reportProgress(jobId, documentId);
        Embedder.Listener listener = listener(jobId);
        while (true) {
            List<EmbeddingQueue.Claimed> claimed = queue.claim(documentId, Math.max(1, props.batchSize()));
            if (claimed.isEmpty()) break;
            try {
                process(claimed, listener);
            } catch (EmbeddingPausedException p) {
                return new Outcome.Paused(p.reason(), p.resumeAt());
            } catch (Stop s) {
                log.warn("embedding job={} dừng: {}", jobId, s.getCause() == null ? s.userMessage : s.getCause().toString());
                return new Outcome.Failed(s.userMessage);
            } finally {
                queue.release(claimed.stream().map(EmbeddingQueue.Claimed::id).toList());
            }
            reportProgress(jobId, documentId);
        }
        return new Outcome.Completed(queue.counts(documentId).failed());
    }

    private void process(List<EmbeddingQueue.Claimed> claimed, Embedder.Listener listener) throws InterruptedException {
        Map<String, float[]> hits = cache.lookup(claimed.stream().map(EmbeddingQueue.Claimed::text).toList());
        List<EmbeddingQueue.Claimed> misses = new ArrayList<>();
        List<Long> hitIds = new ArrayList<>();
        List<float[]> hitVectors = new ArrayList<>();
        for (EmbeddingQueue.Claimed c : claimed) {
            float[] v = hits.get(c.text());
            if (v != null) {
                hitIds.add(c.id());
                hitVectors.add(v);
            } else {
                misses.add(c);
            }
        }
        if (!hitIds.isEmpty()) queue.markDone(hitIds, hitVectors, false, signature.model());
        for (List<EmbeddingQueue.Claimed> batch : EmbeddingBatcher.split(misses,
                c -> EmbeddingRateLimiter.estimateTokens(c.wordCount()), props.batchSize(), props.tokensPerMinute(),
                props.requestsPerMinute())) {
            embedBatch(batch, listener);
        }
    }

    private void embedBatch(List<EmbeddingQueue.Claimed> batch, Embedder.Listener listener) throws InterruptedException {
        List<Long> ids = batch.stream().map(EmbeddingQueue.Claimed::id).toList();
        List<String> textList = batch.stream().map(EmbeddingQueue.Claimed::text).toList();
        List<float[]> vectors;
        try {
            vectors = embedder.embedAll(textList, batch.stream().map(EmbeddingQueue.Claimed::wordCount).toList(), listener);
        } catch (EmbeddingPausedException p) {
            queue.countAttempt(ids);
            throw p;
        } catch (RuntimeException e) {
            Classified c = GeminiErrors.classify(e, props.dailyQuotaRetryDelayS() * 1000);
            switch (c.kind()) {
                case BAD_REQUEST -> {
                    if (batch.size() == 1) {
                        queue.markFailed(ids, c.summary());
                    } else {
                        queue.countAttempt(ids);
                        for (EmbeddingQueue.Claimed one : batch) embedBatch(List.of(one), listener);
                    }
                    return;
                }
                case AUTH -> {
                    queue.markFailed(ids, c.summary());
                    throw new Stop(Messages.EMBEDDING_AUTH, e);
                }
                case NOT_CONFIGURED -> throw new Stop(AiErrors.ingestMessage(e), e);
                default -> throw new Stop(Messages.INGEST_FAILED, e);
            }
        }
        List<Long> doneIds = new ArrayList<>();
        List<float[]> doneVectors = new ArrayList<>();
        List<Long> emptyIds = new ArrayList<>();
        for (int i = 0; i < batch.size(); i++) {
            if (vectors.get(i) == null) {
                emptyIds.add(ids.get(i));
            } else {
                doneIds.add(ids.get(i));
                doneVectors.add(vectors.get(i));
            }
        }
        cache.store(textList, vectors);
        if (!doneIds.isEmpty()) queue.markDone(doneIds, doneVectors, true, signature.model());
        if (!emptyIds.isEmpty()) queue.markFailed(emptyIds, Messages.EMPTY_VECTOR);
    }

    private void reportProgress(long jobId, long documentId) {
        EmbeddingQueue.Counts c = queue.counts(documentId);
        jobs.embeddingProgress(jobId, c.done(), c.total());
    }

    private Embedder.Listener listener(long jobId) {
        return new Embedder.Listener() {
            @Override public void apiCall() { jobs.countApiCall(jobId); }

            @Override public void waiting(WaitReason reason, long seconds) {
                jobs.waiting(jobId, reason.name(), texts.waiting(reason, seconds));
            }
        };
    }
}
