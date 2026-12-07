package vn.ontap.job;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.ingest.QuotaGate;
import vn.ontap.ingest.IngestPipeline;
import vn.ontap.align.AlignmentPipeline;
import vn.ontap.discrepancy.DiscrepancyPipeline;
import vn.ontap.slides.SlideIngestPipeline;

import java.time.Instant;
import java.util.List;

/** Chạy job nền xử lý giáo trình, chạy lại job lỗi (S-01-4, S-01-5), chạy tiếp job nạp dở (S-24-4, S-24-18). */
@Service
public class JobService {

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final IngestPipeline pipeline;
    private final SlideIngestPipeline slidePipeline;
    private final AlignmentPipeline alignmentPipeline;
    private final DiscrepancyPipeline discrepancyPipeline;
    private final TaskExecutor executor;
    private final TaskExecutor featureExecutor;
    private final vn.ontap.ingest.ReembedPipeline reembedPipeline;
    private final vn.ontap.ingest.EmbeddingModels models;
    private final QuotaGate gate;
    private final JdbcTemplate jdbc;

    public JobService(JobRepository jobs, DocumentRepository documents, IngestPipeline pipeline, SlideIngestPipeline slidePipeline, AlignmentPipeline alignmentPipeline, DiscrepancyPipeline discrepancyPipeline,
                      @Qualifier("ingestExecutor") TaskExecutor executor,
                      @Qualifier("featureExecutor") TaskExecutor featureExecutor, QuotaGate gate,
                      JdbcTemplate jdbc, vn.ontap.ingest.ReembedPipeline reembedPipeline,
                      vn.ontap.ingest.EmbeddingModels models) {
        this.reembedPipeline = reembedPipeline;
        this.models = models;
        this.featureExecutor = featureExecutor;
        this.jobs = jobs;
        this.documents = documents;
        this.pipeline = pipeline;
        this.slidePipeline = slidePipeline;
        this.alignmentPipeline = alignmentPipeline;
        this.discrepancyPipeline = discrepancyPipeline;
        this.executor = executor;
        this.gate = gate;
        this.jdbc = jdbc;
    }

    public void submit(long jobId) {
        submit(jobId, false);
    }

    /** @param includeFailed với INGEST: xếp lại cả đoạn FAILED ("Chạy lại", "Chạy tiếp ngay") */
    public void submit(long jobId, boolean includeFailed) {
        String type = jobs.type(jobId);
        if (JobRepository.INGEST_SLIDES.equals(type)) executor.execute(() -> slidePipeline.run(jobId));
        else if (JobRepository.ALIGN.equals(type) || JobRepository.ALIGN_KEYWORD.equals(type)) {
            featureExecutor.execute(() -> alignmentPipeline.run(jobId));
        } else if (JobRepository.REEMBED.equals(type)) {
            executor.execute(() -> reembedPipeline.run(jobId));
        } else if (JobRepository.DISCREPANCY.equals(type)) {
            featureExecutor.execute(() -> discrepancyPipeline.run(jobId));
        }
        else executor.execute(() -> pipeline.run(jobId, includeFailed));
    }

    public JobRepository.JobView get(long jobId) {
        return jobs.findById(jobId).orElseThrow(JobService::notFound);
    }

    public JobRepository.JobView retry(long jobId) {
        var job = get(jobId);
        if (!"FAILED".equals(job.status())) throw ApiException.conflict("JOB_NOT_FAILED", Messages.JOB_NOT_FAILED);
        jobs.resetForRetry(jobId);
        String type = jobs.type(jobId);
        // R-25-1: giáo trình đã có đoạn vẫn dùng được trong lúc chạy lại
        if (JobRepository.isIngest(type)) documents.setStatus(job.documentId(),
                JobRepository.INGEST.equals(type) && hasChunks(job.documentId()) ? "PARTIAL" : "PROCESSING");
        var view = get(jobId);
        // S-24-3: INGEST đã có đoạn → chỉ embed phần thiếu, kể cả đoạn FAILED
        submit(jobId, JobRepository.INGEST.equals(type));
        return view;
    }

    /**
     * "Chạy tiếp ngay" (S-24-18): job INGEST không đang chạy mà tài liệu còn đoạn chưa DONE. Mở cổng hạn mức để thử lại
     * một lần; đoạn FAILED được xếp lại hàng.
     */
    public JobRepository.JobView resume(long jobId) {
        var job = get(jobId);
        boolean resumable = JobRepository.INGEST.equals(jobs.type(jobId))
                && !"PENDING".equals(job.status()) && !"RUNNING".equals(job.status())
                && hasUnfinishedChunks(job.documentId());
        if (!resumable) throw ApiException.conflict("JOB_NOT_RESUMABLE", Messages.JOB_NOT_RESUMABLE);
        gate.open();
        jobs.resetForResume(jobId);
        documents.findById(job.documentId())
                .filter(d -> "FAILED".equals(d.status()))
                .ifPresent(d -> documents.setStatus(d.id(), "PARTIAL"));
        var view = get(jobId);
        submit(jobId, true);
        return view;
    }

    /**
     * Có đoạn mới cần embed (bật lại phần bị bỏ, S-25-16b): job INGEST mới nhất của tài liệu chạy tiếp như "Chạy tiếp ngay"
     * nhưng không cần job PAUSED. Job đang PENDING/RUNNING thì không làm gì — worker nhận đoạn mới ở lô sau.
     */
    public void reindex(long documentId) {
        var job = jobs.latest(documentId, JobRepository.INGEST).orElse(null);
        if (job == null || "PENDING".equals(job.status()) || "RUNNING".equals(job.status())) return;
        jobs.resetForResume(job.id());
        submit(job.id(), false);
    }

    /**
     * US-25 R-25-9 (S-25-22): cổng hạn mức của model chính mở → mỗi tài liệu còn đoạn dự phòng mà không có job
     * PENDING/RUNNING/PAUSED được tạo một job REEMBED.
     */
    public void createReembedJobs(Instant now) {
        if (gate.blockedUntil(now).isPresent()) return;
        List<Long> docs = jdbc.queryForList("""
                select distinct c.document_id from chunk c
                where c.embed_status = 'DONE' and c.embed_model is not null and c.embed_model <> ? and c.embed_error is null
                  and not exists (select 1 from job j where j.document_id = c.document_id
                                  and j.status in ('PENDING', 'RUNNING', 'PAUSED'))
                order by c.document_id""", Long.class, models.primary().name());
        for (long doc : docs) submit(jobs.insert(doc, JobRepository.REEMBED));
    }

    /** Lịch chạy tiếp (S-24-17): job PAUSED đã tới giờ. */
    public void resumeDue(Instant now) {
        for (long id : jobs.claimDuePaused(now)) submit(id, false);
    }

    /**
     * Khởi động lại (S-24-4): job INGEST dở được đưa lại hàng đợi và chạy tiếp từ đoạn còn PENDING; loại job khác vẫn FAILED
     * "Máy chủ khởi động lại…".
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverOnStartup() {
        jobs.failInterrupted(Messages.RESTARTED);
        for (long id : jobs.interruptedIngest()) submit(id, false);
    }

    private boolean hasUnfinishedChunks(long documentId) {
        Boolean any = jdbc.queryForObject(
                "select exists (select 1 from chunk where document_id = ? and embed_status in ('PENDING', 'FAILED'))",
                Boolean.class, documentId);
        return Boolean.TRUE.equals(any);
    }

    private boolean hasChunks(long documentId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists (select 1 from chunk where document_id = ?)",
                Boolean.class, documentId));
    }

    static ApiException notFound() {
        return ApiException.notFound("JOB_NOT_FOUND", Messages.JOB_NOT_FOUND);
    }
}
