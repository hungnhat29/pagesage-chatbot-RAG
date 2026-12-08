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
 * Láº¥p vector cho cĂ¡c Ä‘oáº¡n PENDING cá»§a má»™t tĂ i liá»‡u (R-24-1..3): nháº­n lĂ´ tá»« {@link EmbeddingQueue}, láº¥y tá»«
 * {@link EmbeddingCache} náº¿u cĂ³, pháº§n cĂ²n láº¡i cáº¯t lĂ´ theo ngĂ¢n sĂ¡ch token ({@link EmbeddingBatcher}) rá»“i gá»i {@link Embedder}.
 * <ul>
 *   <li>400 â†’ chia lĂ´ thĂ nh tá»«ng Ä‘oáº¡n, Ä‘Ăºng Ä‘oáº¡n lá»—i FAILED (S-24-10);</li>
 *   <li>401/403 â†’ Ä‘oáº¡n cá»§a lĂ´ FAILED, dá»«ng job (S-24-11);</li>
 *   <li>háº¿t háº¡n má»©c / quĂ¡ táº£i kĂ©o dĂ i â†’ tráº£ {@link Outcome.Paused}, Ä‘oáº¡n cĂ²n láº¡i giá»¯ PENDING (S-24-13, 14);</li>
 *   <li>vector toĂ n 0 â†’ Ä‘oáº¡n FAILED "vector rá»—ng" (S-24-25).</li>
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

    /** Dá»«ng job ngay (khĂ³a sai, chÆ°a cáº¥u hĂ¬nh, lá»—i láº¡). */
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

    public EmbeddingWorker(EmbeddingQueue queue, EmbeddingCache cache, Embedder embedder, EmbeddingProperties props,
                           JobRepository jobs, IngestTexts texts) {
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
                log.warn("embedding job={} dá»«ng: {}", jobId, s.getCause() == null ? s.userMessage : s.getCause().toString());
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
        Map<String, List<EmbeddingQueue.Claimed>> missesByText = new java.util.LinkedHashMap<>();
        List<Long> hitIds = new ArrayList<>();
        List<float[]> hitVectors = new ArrayList<>();
        for (EmbeddingQueue.Claimed c : claimed) {
            float[] v = hits.get(c.text());
            if (v != null) {
                hitIds.add(c.id());
                hitVectors.add(v);
            } else {
                missesByText.computeIfAbsent(c.text(), ignored -> new ArrayList<>()).add(c);
            }
        }
        List<EmbeddingQueue.Claimed> misses = missesByText.values().stream().map(items -> items.get(0)).toList();
        if (!hitIds.isEmpty()) queue.markDone(hitIds, hitVectors, false);
        for (List<EmbeddingQueue.Claimed> batch : EmbeddingBatcher.split(misses,
                c -> EmbeddingRateLimiter.estimateTokens(c.wordCount()), props.batchSize(), props.tokensPerMinute(),
                props.requestsPerMinute())) {
            List<EmbeddingQueue.Claimed> expanded = new ArrayList<>();
            for (EmbeddingQueue.Claimed one : batch) expanded.addAll(missesByText.get(one.text()));
            embedBatch(batch, expanded, listener);
        }
    }

    private void embedBatch(List<EmbeddingQueue.Claimed> batch, List<EmbeddingQueue.Claimed> expanded,
                            Embedder.Listener listener) throws InterruptedException {
        List<Long> ids = expanded.stream().map(EmbeddingQueue.Claimed::id).toList();
        List<String> textList = batch.stream().map(EmbeddingQueue.Claimed::text).toList();
        List<float[]> vectors;
        try {
            vectors = embedder.embedAll(textList.stream().map(EmbeddingWorker::embeddingInput).toList(),
                    batch.stream().map(EmbeddingQueue.Claimed::wordCount).toList(), listener);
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
                        for (EmbeddingQueue.Claimed one : batch) {
                            List<EmbeddingQueue.Claimed> sameText = expanded.stream().filter(duplicate -> duplicate.text().equals(one.text())).toList();
                            embedBatch(List.of(one), sameText, listener);
                        }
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
        List<Long> emptyIds = expanded.stream().filter(c -> vectors.get(indexOf(batch, c.text())) == null)
                .map(EmbeddingQueue.Claimed::id).toList();
        cache.store(textList, vectors);
        if (emptyIds.size() < expanded.size()) {
            Map<Long, float[]> vectorById = new java.util.HashMap<>();
            for (int i = 0; i < batch.size(); i++) if (vectors.get(i) != null) {
                for (EmbeddingQueue.Claimed c : expanded) if (c.text().equals(batch.get(i).text())) vectorById.put(c.id(), vectors.get(i));
            }
            List<Long> expandedDoneIds = new ArrayList<>(vectorById.keySet());
            queue.markDone(expandedDoneIds, expandedDoneIds.stream().map(vectorById::get).toList(), true);
        }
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

    private static String embeddingInput(String text) {
        return "title: none | text: " + text;
    }

    private static int indexOf(List<EmbeddingQueue.Claimed> batch, String text) {
        for (int i = 0; i < batch.size(); i++) if (batch.get(i).text().equals(text)) return i;
        throw new IllegalStateException("text not found in unique embedding batch");
    }
}
