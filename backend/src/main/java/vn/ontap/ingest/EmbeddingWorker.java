package vn.ontap.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.AppClock;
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
 *   <li>US-25 R-25-9: model chính hết hạn mức NGÀY mà model dự phòng có cổng mở → lô đó và các lô sau dùng model dự phòng
 *       (S-25-21); cả hai hết → Paused theo giờ của model chính (S-25-23a);</li>
 *   <li>vector toàn 0 → đoạn FAILED "vector rỗng" (S-24-25).</li>
 * </ul>
 * Chế độ {@link #upgrade} (job REEMBED, S-25-22): làm lại đoạn dự phòng bằng model chính, không bao giờ dùng model dự phòng.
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

    /** Nơi ghi kết quả: lấp đoạn PENDING (nạp) hay thay vector đoạn dự phòng (làm lại). */
    private interface Sink {
        void done(List<Long> ids, List<float[]> vectors, boolean countAttempt, String model);

        /** Lỗi của từng đoạn (400, vector rỗng). */
        void failed(List<Long> ids, String error);

        /** 401/403: lô hỏng trước khi dừng job. */
        void authFailed(List<Long> ids, String error);
    }

    private final EmbeddingQueue queue;
    private final EmbeddingCache cache;
    private final EmbeddingModels models;
    private final EmbeddingProperties props;
    private final JobRepository jobs;
    private final IngestTexts texts;
    private final QuotaGate gate;
    private final AppClock clock;

    public EmbeddingWorker(EmbeddingQueue queue, EmbeddingCache cache, EmbeddingModels models, EmbeddingProperties props,
                           JobRepository jobs, IngestTexts texts, QuotaGate gate, AppClock clock) {
        this.queue = queue;
        this.cache = cache;
        this.models = models;
        this.props = props;
        this.jobs = jobs;
        this.texts = texts;
        this.gate = gate;
        this.clock = clock;
    }

    private final Sink fill = new Sink() {
        @Override public void done(List<Long> ids, List<float[]> v, boolean count, String model) {
            queue.markDone(ids, v, count, model);
        }

        @Override public void failed(List<Long> ids, String error) { queue.markFailed(ids, error); }

        @Override public void authFailed(List<Long> ids, String error) { queue.markFailed(ids, error); }
    };

    private final Sink upgradeSink = new Sink() {
        @Override public void done(List<Long> ids, List<float[]> v, boolean count, String model) {
            queue.markUpgraded(ids, v, count, model);
        }

        @Override public void failed(List<Long> ids, String error) { queue.markUpgradeError(ids, error); }

        /** Khóa sai: giữ vector dự phòng, job dừng; lần sau làm lại được. */
        @Override public void authFailed(List<Long> ids, String error) {}
    };

    public Outcome drain(long jobId, long documentId) throws InterruptedException {
        reportProgress(jobId, documentId);
        Embedder.Listener listener = listener(jobId);
        while (true) {
            List<EmbeddingQueue.Claimed> claimed = queue.claim(documentId, Math.max(1, props.batchSize()));
            if (claimed.isEmpty()) break;
            List<Long> ids = claimed.stream().map(EmbeddingQueue.Claimed::id).toList();
            try {
                try {
                    process(claimed, listener, models.primary(), fill);
                } catch (EmbeddingPausedException p) {
                    var fb = models.fallback().orElse(null);
                    if (p.reason() != WaitReason.DAILY_QUOTA || fb == null
                            || gate.blockedUntil(fb.gateKey(), clock.now()).isPresent()) {
                        return new Outcome.Paused(p.reason(), p.resumeAt());
                    }
                    List<Long> left = queue.stillPending(ids);
                    log.info("model chính hết hạn mức ngày → {} đoạn dùng model dự phòng {}", left.size(), fb.name());
                    try {
                        process(claimed.stream().filter(c -> left.contains(c.id())).toList(), listener, fb, fill);
                    } catch (EmbeddingPausedException p2) {
                        return new Outcome.Paused(p.reason(), p.resumeAt());
                    }
                }
            } catch (Stop s) {
                log.warn("embedding job={} dừng: {}", jobId, s.getCause() == null ? s.userMessage : s.getCause().toString());
                return new Outcome.Failed(s.userMessage);
            } finally {
                queue.release(ids);
            }
            reportProgress(jobId, documentId);
        }
        return new Outcome.Completed(queue.counts(documentId).failed());
    }

    /** Job REEMBED (S-25-22): đoạn dự phòng → model chính, lấy từ cache trước; hết hạn mức thì Paused. */
    public Outcome upgrade(long jobId, long documentId) throws InterruptedException {
        Embedder.Listener listener = listener(jobId);
        EmbeddingModels.Model primary = models.primary();
        int total = queue.fallbackCount(documentId, primary.name());
        int done = 0;
        while (true) {
            List<EmbeddingQueue.Claimed> claimed = queue.claimUpgrade(documentId, primary.name(), Math.max(1, props.batchSize()));
            if (claimed.isEmpty()) break;
            try {
                process(claimed, listener, primary, upgradeSink);
            } catch (EmbeddingPausedException p) {
                return new Outcome.Paused(p.reason(), p.resumeAt());
            } catch (Stop s) {
                log.warn("làm lại chỉ mục job={} dừng: {}", jobId, s.getCause() == null ? s.userMessage : s.getCause().toString());
                return new Outcome.Failed(s.userMessage);
            } finally {
                queue.releaseAll(claimed.stream().map(EmbeddingQueue.Claimed::id).toList());
            }
            done += claimed.size();
            jobs.progress(jobId, total == 0 ? 100 : Math.min(99, 100 * done / total), Messages.STAGE_REEMBED);
        }
        return new Outcome.Completed(0);
    }

    private void process(List<EmbeddingQueue.Claimed> claimed, Embedder.Listener listener, EmbeddingModels.Model model,
                         Sink sink) throws InterruptedException {
        if (claimed.isEmpty()) return;
        Map<String, float[]> hits = cache.lookup(claimed.stream().map(EmbeddingQueue.Claimed::text).toList(), model.name());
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
        if (!hitIds.isEmpty()) sink.done(hitIds, hitVectors, false, model.name());
        for (List<EmbeddingQueue.Claimed> batch : EmbeddingBatcher.split(misses,
                c -> EmbeddingRateLimiter.estimateTokens(c.wordCount()), props.batchSize(), props.tokensPerMinute(),
                props.requestsPerMinute())) {
            embedBatch(batch, listener, model, sink);
        }
    }

    private void embedBatch(List<EmbeddingQueue.Claimed> batch, Embedder.Listener listener, EmbeddingModels.Model model,
                            Sink sink) throws InterruptedException {
        List<Long> ids = batch.stream().map(EmbeddingQueue.Claimed::id).toList();
        List<String> textList = batch.stream().map(EmbeddingQueue.Claimed::text).toList();
        List<float[]> vectors;
        try {
            vectors = model.embedder().embedAll(textList, batch.stream().map(EmbeddingQueue.Claimed::wordCount).toList(), listener);
        } catch (EmbeddingPausedException p) {
            queue.countAttempt(ids);
            throw p;
        } catch (RuntimeException e) {
            Classified c = GeminiErrors.classify(e, props.dailyQuotaRetryDelayS() * 1000);
            switch (c.kind()) {
                case BAD_REQUEST -> {
                    if (batch.size() == 1) {
                        sink.failed(ids, c.summary());
                    } else {
                        queue.countAttempt(ids);
                        for (EmbeddingQueue.Claimed one : batch) embedBatch(List.of(one), listener, model, sink);
                    }
                    return;
                }
                case AUTH -> {
                    sink.authFailed(ids, c.summary());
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
        cache.store(textList, vectors, model.name());
        if (!doneIds.isEmpty()) sink.done(doneIds, doneVectors, true, model.name());
        if (!emptyIds.isEmpty()) sink.failed(emptyIds, Messages.EMPTY_VECTOR);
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
