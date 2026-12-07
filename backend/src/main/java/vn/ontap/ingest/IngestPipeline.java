package vn.ontap.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;

import java.nio.file.Path;
import java.util.List;

/**
 * Xử lý một giáo trình (US-01, US-24). Tiến độ: đọc PDF 0–30 %, chia đoạn 30–40 %, tạo chỉ mục 40–100 % theo số đoạn DONE.
 * <ol>
 *   <li>Tài liệu đã có đoạn (chạy tiếp/chạy lại/khởi động lại) → bỏ qua đọc PDF (S-24-3, 4).</li>
 *   <li>Chưa có đoạn → dùng lại chỉ mục của tài liệu cùng nội dung nếu có (S-24-20), không thì đọc PDF và lưu mục lục + đoạn
 *       PENDING trong một transaction (S-24-1).</li>
 *   <li>{@link EmbeddingWorker} lấp vector; kết thúc READY, PARTIAL (đoạn lỗi hoặc tạm dừng) hoặc FAILED.</li>
 * </ol>
 */
@Component
public class IngestPipeline {

    private static final Logger log = LoggerFactory.getLogger(IngestPipeline.class);

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final IndexRepository index;
    private final IndexReuse reuse;
    private final EmbeddingQueue queue;
    private final EmbeddingWorker worker;
    private final IngestTexts texts;
    private final TransactionTemplate tx;
    private final EmbeddingPriority priority;
    private final EmbeddingModels models;
    private final QuotaGate gate;
    private final vn.ontap.common.AppClock clock;
    private final PdfOutlineParser parser = new PdfOutlineParser();
    private final Chunker chunker = new Chunker();

    public IngestPipeline(JobRepository jobs, DocumentRepository documents, IndexRepository index, IndexReuse reuse,
                          EmbeddingQueue queue, EmbeddingWorker worker, IngestTexts texts, TransactionTemplate tx,
                          EmbeddingPriority priority, EmbeddingModels models, QuotaGate gate,
                          vn.ontap.common.AppClock clock) {
        this.models = models;
        this.gate = gate;
        this.clock = clock;
        this.jobs = jobs;
        this.documents = documents;
        this.index = index;
        this.reuse = reuse;
        this.queue = queue;
        this.worker = worker;
        this.texts = texts;
        this.tx = tx;
        this.priority = priority;
    }

    public void run(long jobId) { run(jobId, false); }

    /** @param includeFailed "Chạy lại"/"Chạy tiếp ngay": xếp lại cả đoạn FAILED (S-24-3, S-24-18b) */
    public void run(long jobId, boolean includeFailed) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        var doc = documents.findById(job.documentId()).orElse(null);
        if (doc == null) return;
        long started = System.currentTimeMillis();
        boolean resuming = index.hasChunks(doc.id());
        jobs.start(jobId, resuming);
        try {
            boolean reused = false;
            if (!resuming) {
                reused = reuse.tryCopy(doc.id(), doc.contentSha256(), doc.indexSignature());
                if (!reused) parseAndStore(jobId, doc);
            }
            if (includeFailed) queue.requeueFailed(doc.id());
            markUsable(doc.id());
            EmbeddingWorker.Outcome outcome = worker.drain(jobId, doc.id());
            finish(jobId, doc.id(), outcome, reused);
            log.info("ingest document={} resuming={} reused={} outcome={} ms={}", doc.id(), resuming, reused, outcome,
                    System.currentTimeMillis() - started);
        } catch (PdfUnreadableException e) {
            fail(jobId, doc.id(), Messages.PDF_UNREADABLE, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(jobId, doc.id(), Messages.INGEST_FAILED, e);
        } catch (RuntimeException e) {
            fail(jobId, doc.id(), AiErrors.ingestMessage(e), e);
        }
    }

    private void parseAndStore(long jobId, DocumentRepository.DocumentRow doc) throws PdfUnreadableException {
        ParsedDocument parsed = parser.parse(Path.of(doc.storagePath()),
                pct -> jobs.progress(jobId, pct * 30 / 100, "Đọc PDF"));
        jobs.progress(jobId, 35, "Chia đoạn");
        List<ChunkDraft> chunks = chunker.chunk(parsed);
        tx.executeWithoutResult(status -> {
            index.clear(doc.id());
            List<Long> sectionIds = index.insertSections(doc.id(), parsed.sections());
            index.insertChunks(doc.id(), sectionIds, chunks, FrontBackMatter.skippedIndexes(parsed.sections()));
            documents.setParsed(doc.id(), parsed.pageCount(), parsed.warning());
        });
        priority.recompute(doc.id());
        jobs.progress(jobId, 40, "Tạo chỉ mục");
    }

    private void finish(long jobId, long documentId, EmbeddingWorker.Outcome outcome, boolean reused) {
        switch (outcome) {
            case EmbeddingWorker.Outcome.Completed c when c.failed() == 0 -> {
                int fallback = queue.fallbackCount(documentId, models.primary().name());
                if (fallback > 0) {
                    // R-25-9: còn đoạn dự phòng → chưa READY; job REEMBED làm lại khi cổng model chính mở
                    documents.setStatus(documentId, "PARTIAL");
                    java.time.Instant at = gate.blockedUntil(clock.now()).orElse(clock.now());
                    jobs.done(jobId, String.format(Messages.STAGE_DONE_FALLBACK, fallback, texts.vnTime(at)));
                } else {
                    documents.setStatus(documentId, "READY");
                    jobs.done(jobId, reused && jobs.apiCalls(jobId) == 0 ? Messages.STAGE_REUSED : Messages.STAGE_DONE);
                }
            }
            case EmbeddingWorker.Outcome.Completed c -> {
                documents.setStatus(documentId, "PARTIAL");
                jobs.done(jobId, String.format(Messages.STAGE_DONE_WITH_FAILED, c.failed()));
            }
            case EmbeddingWorker.Outcome.Paused p -> {
                documents.setStatus(documentId, "PARTIAL");
                jobs.pause(jobId, p.reason().name(), p.resumeAt(), texts.paused(p.reason(), p.resumeAt()));
            }
            case EmbeddingWorker.Outcome.Failed f -> {
                jobs.fail(jobId, f.message());
                documents.setStatus(documentId, statusAfterFailure(documentId));
            }
        }
    }

    /**
     * R-25-1: đã lưu đoạn mà còn đoạn đủ điều kiện chưa DONE → tài liệu dùng được ngay ({@code PARTIAL}) trong lúc tạo
     * chỉ mục. Không có đoạn đủ điều kiện (PDF không chữ, toàn phần đầu/cuối sách) → giữ nguyên, kết thúc thẳng READY.
     */
    private void markUsable(long documentId) {
        EmbeddingQueue.Counts c = queue.counts(documentId);
        if (c.total() > 0 && c.done() < c.total()) documents.setStatus(documentId, "PARTIAL");
    }

    /** R-25-1: job hỏng sau khi đã lưu đoạn → tài liệu vẫn dùng được; chưa có đoạn nào → FAILED như US-01. */
    private String statusAfterFailure(long documentId) {
        return index.hasChunks(documentId) ? "PARTIAL" : "FAILED";
    }

    private void fail(long jobId, long documentId, String message, Exception e) {
        log.warn("ingest job={} lỗi: {}", jobId, e.toString());
        try {
            jobs.fail(jobId, message);
            documents.setStatus(documentId, e instanceof PdfUnreadableException ? "FAILED" : statusAfterFailure(documentId));
        } catch (RuntimeException ignored) {
            // tài liệu có thể đã bị thay thế (xóa) trong lúc chạy
        }
    }
}
