package vn.ontap.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;

/**
 * Job REEMBED (US-25 R-25-9, S-25-22): làm lại bằng model chính các đoạn đang dùng model dự phòng (giáo trình hoặc slide).
 * Xong mà giáo trình CHÍNH đủ chỉ mục của model chính → READY. Hết hạn mức → PAUSED (không dùng lại model dự phòng).
 */
@Component
public class ReembedPipeline {
    private static final Logger log = LoggerFactory.getLogger(ReembedPipeline.class);

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final EmbeddingWorker worker;
    private final EmbeddingQueue queue;
    private final EmbeddingModels models;
    private final IngestTexts texts;

    public ReembedPipeline(JobRepository jobs, DocumentRepository documents, EmbeddingWorker worker, EmbeddingQueue queue,
                           EmbeddingModels models, IngestTexts texts) {
        this.jobs = jobs;
        this.documents = documents;
        this.worker = worker;
        this.queue = queue;
        this.models = models;
        this.texts = texts;
    }

    public void run(long jobId) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        long documentId = job.documentId();
        jobs.start(jobId);
        jobs.progress(jobId, 0, Messages.STAGE_REEMBED);
        try {
            switch (worker.upgrade(jobId, documentId)) {
                case EmbeddingWorker.Outcome.Completed c -> {
                    markReadyIfComplete(documentId);
                    jobs.done(jobId, Messages.STAGE_DONE);
                }
                case EmbeddingWorker.Outcome.Paused p ->
                        jobs.pause(jobId, p.reason().name(), p.resumeAt(), texts.paused(p.reason(), p.resumeAt()));
                case EmbeddingWorker.Outcome.Failed f -> jobs.fail(jobId, f.message());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            jobs.fail(jobId, Messages.INGEST_FAILED);
        } catch (RuntimeException e) {
            log.warn("reembed job={} lỗi: {}", jobId, e.toString());
            jobs.fail(jobId, AiErrors.ingestMessage(e));
        }
    }

    private void markReadyIfComplete(long documentId) {
        var doc = documents.findById(documentId).orElse(null);
        if (doc == null || !"MAIN".equals(doc.role()) || !"PARTIAL".equals(doc.status())) return;
        EmbeddingQueue.Counts c = queue.counts(documentId);
        if (c.done() == c.total() && queue.fallbackCount(documentId, models.primary().name()) == 0) {
            documents.setStatus(documentId, "READY");
        }
    }
}
