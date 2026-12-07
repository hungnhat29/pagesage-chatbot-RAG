package vn.ontap.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Hạ tầng test: PostgreSQL có pgvector (cùng image với Docker Compose) + mô hình giả. */
@TestConfiguration(proxyBeanMethods = false)
public class TestSupportConfig {

    public static final String PGVECTOR_IMAGE = "pgvector/pgvector:pg16";

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
        return new PostgreSQLContainer<>(DockerImageName.parse(PGVECTOR_IMAGE).asCompatibleSubstituteFor("postgres"))
                .withReuse(false);
    }

    @Bean
    @org.springframework.context.annotation.Primary
    FakeChatModel fakeChatModel() { return new FakeChatModel(); }

    /** Mô hình dự phòng giả (S-11-6). */
    @Bean("fallbackChatModel")
    FakeChatModel fakeFallbackChatModel() { return new FakeChatModel(); }

    /** Mô hình viết lại câu hỏi giả (US-12). Mặc định trả "" → hệ thống dùng câu hỏi gốc. */
    @Bean("rewriteChatModel")
    FakeChatModel fakeRewriteChatModel() { return new FakeChatModel(); }

    @Bean
    FakeEmbeddingModel fakeEmbeddingModel() { return new FakeEmbeddingModel(768); }

    /** US-24: đồng hồ giả — chờ backoff/hạn mức không tốn thời gian thật. */
    @Bean
    @org.springframework.context.annotation.Primary
    FakeClock fakeClock() { return new FakeClock(java.time.Instant.now()); }
}
