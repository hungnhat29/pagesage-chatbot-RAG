package vn.ontap.ingest;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;

import java.nio.file.Path;
import java.util.List;

/**
 * Xử lý một giáo trình (S-01-4, 5, 9, 10). Tiến độ: đọc PDF 0–30%, chia đoạn 30–40%, tạo chỉ mục 40–100%.
 * Embedding theo lô, nghỉ {@code batch-delay-ms} giữa các lô để giãn tốc độ gọi Gemini.
 */
@Component
public class IngestPipeline {

    private static final Logger log = LoggerFactory.getLogger(IngestPipeline.class);

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final IndexRepository index;
    private final EmbeddingModel embeddingModel;
    private final PdfOutlineParser parser = new PdfOutlineParser();
    private final Chunker chunker = new Chunker();
    private final int batchSize;
    private final long batchDelayMs;
    private final EmbeddingRateLimiter limiter;
    private final int rateLimitRetries;
    private final long rateLimitWaitMs;

    public IngestPipeline(JobRepository jobs, DocumentRepository documents, IndexRepository index,
                          EmbeddingModel embeddingModel,
                          @Value("${app.embedding.batch-size}") int batchSize,
                          @Value("${app.embedding.batch-delay-ms}") long batchDelayMs,
                          @Value("${app.embedding.tokens-per-minute}") int tokensPerMinute,
                          @Value("${app.embedding.requests-per-minute}") int requestsPerMinute,
                          @Value("${app.embedding.rate-limit-retries}") int rateLimitRetries,
                          @Value("${app.embedding.rate-limit-wait-ms}") long rateLimitWaitMs) {
        this.jobs = jobs;
        this.documents = documents;
        this.index = index;
        this.embeddingModel = embeddingModel;
        this.batchSize = batchSize;
        this.batchDelayMs = batchDelayMs;
        this.limiter = new EmbeddingRateLimiter(tokensPerMinute, requestsPerMinute, EmbeddingRateLimiter.SYSTEM);
        this.rateLimitRetries = rateLimitRetries;
        this.rateLimitWaitMs = rateLimitWaitMs;
    }

    public void run(long jobId) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        var doc = documents.findById(job.documentId()).orElse(null);
        if (doc == null) return;
        long started = System.currentTimeMillis();
        jobs.start(jobId);
        try {
            ParsedDocument parsed = parser.parse(Path.of(doc.storagePath()),
                    pct -> jobs.progress(jobId, pct * 30 / 100, "Đọc PDF"));
            index.clear(doc.id());
            List<Long> sectionIds = index.insertSections(doc.id(), parsed.sections());
            jobs.progress(jobId, 35, "Chia đoạn");
            List<ChunkDraft> chunks = chunker.chunk(parsed);
            jobs.progress(jobId, 40, "Tạo chỉ mục");
            for (int from = 0; from < chunks.size(); from += batchSize) {
                List<ChunkDraft> batch = chunks.subList(from, Math.min(chunks.size(), from + batchSize));
                List<float[]> vectors = embedWithLimits(jobId, batch);
                index.insertChunks(doc.id(), sectionIds, batch, vectors);
                int done = from + batch.size();
                jobs.progress(jobId, 40 + 60 * done / chunks.size(), "Tạo chỉ mục");
                if (done < chunks.size() && batchDelayMs > 0) Thread.sleep(batchDelayMs);
            }
            documents.markReady(doc.id(), parsed.pageCount(), parsed.warning());
            jobs.done(jobId);
            log.info("ingest document={} pages={} sections={} chunks={} ms={}", doc.id(), parsed.pageCount(),
                    parsed.sections().size(), chunks.size(), System.currentTimeMillis() - started);
        } catch (PdfUnreadableException e) {
            fail(jobId, doc.id(), Messages.PDF_UNREADABLE, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(jobId, doc.id(), Messages.INGEST_FAILED, e);
        } catch (RuntimeException e) {
            fail(jobId, doc.id(), AiErrors.ingestMessage(e), e);
        }
    }

    /** S-01-14: chờ theo hạn mức token/đoạn mỗi phút; gặp 429 thì chờ rồi thử lại tối đa {@code rateLimitRetries} lần. */
    private List<float[]> embedWithLimits(long jobId, List<ChunkDraft> batch) throws InterruptedException {
        List<TextSegment> segments = batch.stream().map(c -> TextSegment.from(c.text())).toList();
        int tokens = batch.stream().mapToInt(c -> EmbeddingRateLimiter.estimateTokens(c.wordCount())).sum();
        for (int attempt = 0; ; attempt++) {
            limiter.acquire(tokens, batch.size());
            try {
                return embeddingModel.embedAll(segments).content().stream().map(Embedding::vector).toList();
            } catch (RuntimeException e) {
                if (!AiErrors.isRateLimit(e) || attempt >= rateLimitRetries) throw e;
                log.info("ingest job={} gặp 429, chờ {} ms rồi thử lại ({}/{})", jobId, rateLimitWaitMs, attempt + 1, rateLimitRetries);
                jobs.progress(jobId, 0, "Chờ hạn mức Gemini…");
                Thread.sleep(rateLimitWaitMs);
            }
        }
    }

    private void fail(long jobId, long documentId, String message, Exception e) {
        log.warn("ingest job={} lỗi: {}", jobId, e.toString());
        try {
            jobs.fail(jobId, message);
            documents.setStatus(documentId, "FAILED");
        } catch (RuntimeException ignored) {
            // tài liệu có thể đã bị thay thế (xóa) trong lúc chạy
        }
    }
}
