package vn.ontap.job;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.ontap.common.AppClock;

/**
 * US-25: đồng thời tạo job REEMBED khi cổng hạn mức của model chính mở lại (S-25-22).
 * Tự chạy tiếp job PAUSED khi tới {@code resume_at} (R-24-4, S-24-17), ví dụ sau 15:00 giờ Việt Nam khi Gemini reset hạn mức
 * ngày. Kiểm mỗi {@code app.embedding.resume-poll-ms} (mặc định 60 s).
 */
@Component
@EnableScheduling
public class ResumeScheduler {

    private final JobService jobs;
    private final AppClock clock;

    public ResumeScheduler(JobService jobs, AppClock clock) {
        this.jobs = jobs;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.embedding.resume-poll-ms:60000}",
            initialDelayString = "${app.embedding.resume-poll-ms:60000}")
    public void tick() {
        jobs.resumeDue(clock.now());
        jobs.createReembedJobs(clock.now());
    }
}
