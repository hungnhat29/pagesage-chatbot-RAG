package vn.ontap.job;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
public class ExecutorConfig {

    /** Một luồng: xử lý tuần tự từng giáo trình để không vượt hạn mức embedding của Gemini. */
    @Bean(name = "ingestExecutor")
    TaskExecutor ingestExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setThreadNamePrefix("ingest-");
        ex.setWaitForTasksToCompleteOnShutdown(false);
        ex.initialize();
        return ex;
    }

    /**
     * US-25 R-25-3: đối chiếu và rà soát chạy trên luồng riêng nên không phải chờ job tạo chỉ mục (có thể chạy nhiều giờ
     * hoặc đang tạm dừng vì hạn mức) — S-25-8.
     */
    @Bean(name = "featureExecutor")
    TaskExecutor featureExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setThreadNamePrefix("feature-");
        ex.setWaitForTasksToCompleteOnShutdown(false);
        ex.initialize();
        return ex;
    }
}
