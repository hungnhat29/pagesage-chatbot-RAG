package vn.ontap.job;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.ingest.IngestPipeline;
import vn.ontap.align.AlignmentPipeline;
import vn.ontap.discrepancy.DiscrepancyPipeline;
import vn.ontap.slides.SlideIngestPipeline;

/** Chạy job nền xử lý giáo trình, chạy lại job lỗi (S-01-4, S-01-5). */
@Service
public class JobService {

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final IngestPipeline pipeline;
    private final SlideIngestPipeline slidePipeline;
    private final AlignmentPipeline alignmentPipeline;
    private final DiscrepancyPipeline discrepancyPipeline;
    private final TaskExecutor executor;

    public JobService(JobRepository jobs, DocumentRepository documents, IngestPipeline pipeline, SlideIngestPipeline slidePipeline, AlignmentPipeline alignmentPipeline, DiscrepancyPipeline discrepancyPipeline,
                      @Qualifier("ingestExecutor") TaskExecutor executor) {
        this.jobs = jobs;
        this.documents = documents;
        this.pipeline = pipeline;
        this.slidePipeline = slidePipeline;
        this.alignmentPipeline = alignmentPipeline;
        this.discrepancyPipeline = discrepancyPipeline;
        this.executor = executor;
    }

    public void submit(long jobId) {
        String type = jobs.type(jobId);
        if (JobRepository.INGEST_SLIDES.equals(type)) executor.execute(() -> slidePipeline.run(jobId));
        else if (JobRepository.ALIGN.equals(type) || JobRepository.ALIGN_KEYWORD.equals(type)) {
            executor.execute(() -> alignmentPipeline.run(jobId));
        } else if (JobRepository.DISCREPANCY.equals(type)) {
            executor.execute(() -> discrepancyPipeline.run(jobId));
        }
        else executor.execute(() -> pipeline.run(jobId));
    }

    public JobRepository.JobView get(long jobId) {
        return jobs.findById(jobId).orElseThrow(JobService::notFound);
    }

    public JobRepository.JobView retry(long jobId) {
        var job = get(jobId);
        if (!"FAILED".equals(job.status())) throw ApiException.conflict("JOB_NOT_FAILED", Messages.JOB_NOT_FAILED);
        jobs.resetForRetry(jobId);
        if (JobRepository.isIngest(jobs.type(jobId))) documents.setStatus(job.documentId(), "PROCESSING");
        var view = get(jobId);
        submit(jobId);
        return view;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedJobs() {
        jobs.failInterrupted(Messages.RESTARTED);
    }

    /** STUB (US-24 đỏ). */
    public void recoverOnStartup() { throw new UnsupportedOperationException(); }

    static ApiException notFound() {
        return ApiException.notFound("JOB_NOT_FOUND", Messages.JOB_NOT_FOUND);
    }
}
