package vn.ontap.ingest;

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
    private final Embedder embedder;
    private final PdfOutlineParser parser = new PdfOutlineParser();
    private final Chunker chunker = new Chunker();
    private final int batchSize;
    private final long batchDelayMs;

    public IngestPipeline(JobRepository jobs, DocumentRepository documents, IndexRepository index, Embedder embedder,
                          @Value("${app.embedding.batch-size}") int batchSize,
                          @Value("${app.embedding.batch-delay-ms}") long batchDelayMs) {
        this.jobs = jobs;
        this.documents = documents;
        this.index = index;
        this.embedder = embedder;
        this.batchSize = batchSize;
        this.batchDelayMs = batchDelayMs;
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

    /** S-01-14: chờ theo hạn mức token/đoạn mỗi phút; gặp 429 thì chờ rồi thử lại. */
    private List<float[]> embedWithLimits(long jobId, List<ChunkDraft> batch) throws InterruptedException {
        return embedder.embedAll(batch.stream().map(ChunkDraft::text).toList(),
                batch.stream().map(ChunkDraft::wordCount).toList(),
                new Embedder.Listener() {
                    @Override public void waiting(WaitReason reason, long seconds) { jobs.progress(jobId, 0, "Chờ hạn mức Gemini…"); }
                });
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
