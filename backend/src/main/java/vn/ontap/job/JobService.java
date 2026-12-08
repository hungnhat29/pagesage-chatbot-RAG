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
    private final QuotaGate gate;
    private final JdbcTemplate jdbc;

    public JobService(JobRepository jobs, DocumentRepository documents, IngestPipeline pipeline, SlideIngestPipeline slidePipeline, AlignmentPipeline alignmentPipeline, DiscrepancyPipeline discrepancyPipeline,
                      @Qualifier("ingestExecutor") TaskExecutor executor, QuotaGate gate,
                      JdbcTemplate jdbc) {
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
            executor.execute(() -> alignmentPipeline.run(jobId));
        } else if (JobRepository.DISCREPANCY.equals(type)) {
            executor.execute(() -> discrepancyPipeline.run(jobId));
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
        if (JobRepository.isIngest(type)) documents.setStatus(job.documentId(), "PROCESSING");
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
        boolean resumable = JobRepository.isIngest(jobs.type(jobId))
                && !"PENDING".equals(job.status()) && !"RUNNING".equals(job.status())
                && (JobRepository.INGEST_SLIDES.equals(jobs.type(jobId))
                    ? hasUnfinishedSlides(job.documentId()) : hasUnfinishedChunks(job.documentId()));
        if (!resumable) throw ApiException.conflict("JOB_NOT_RESUMABLE", Messages.JOB_NOT_RESUMABLE);
        gate.open();
        jobs.resetForResume(jobId);
        documents.findById(job.documentId())
                .filter(d -> "FAILED".equals(d.status()) || JobRepository.INGEST_SLIDES.equals(jobs.type(jobId)))
                .ifPresent(d -> documents.setStatus(d.id(), "PROCESSING"));
        var view = get(jobId);
        submit(jobId, true);
        return view;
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
                "select exists (select 1 from chunk where document_id = ? and embed_status <> 'DONE')", Boolean.class, documentId);
        return Boolean.TRUE.equals(any);
    }

    private boolean hasUnfinishedSlides(long documentId) {
        Boolean any = jdbc.queryForObject("""
                select exists(select 1 from slide_unit s where s.document_id=? and btrim(s.text) <> ''
                  and not exists(select 1 from chunk c where c.slide_id=s.id and c.embed_status='DONE'))
                """, Boolean.class, documentId);
        return Boolean.TRUE.equals(any);
    }

    static ApiException notFound() {
        return ApiException.notFound("JOB_NOT_FOUND", Messages.JOB_NOT_FOUND);
    }
}
