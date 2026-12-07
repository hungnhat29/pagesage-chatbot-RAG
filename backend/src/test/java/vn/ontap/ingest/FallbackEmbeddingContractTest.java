package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * US-25 R-25-9 (S-25-21, S-25-23a): model chính hết hạn mức ngày → embed phần còn lại bằng model dự phòng.
 * Fixture {@code uniqueBook(tag, 60)} = 12 đoạn, lô 4.
 */
@TestPropertySource(properties = "app.ai.embedding-fallback-model=test-fallback")
class FallbackEmbeddingContractTest extends IntegrationTest {

    static final Instant T0 = Instant.parse("2026-12-07T03:03:03Z");
    static final String PRIMARY = "gemini-embedding-001";
    static final String FALLBACK = "test-fallback";

    record Up(long courseId, long documentId, long jobId) {}

    Up start(byte[] pdf) throws Exception {
        long courseId = createCourse("Môn dự phòng " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdf), false));
        return new Up(courseId, up.get("documentId").asLong(), up.get("jobId").asLong());
    }

    @Test
    @DisplayName("S-25-21: 429 hạn mức ngày từ lô 2 → model chính 2 lời gọi, dự phòng 2 lô (ord 4–11); embed_model theo đoạn; job DONE stage dự phòng; PARTIAL 100%, fallbackChunks 8; cache theo test-fallback")
    void switchesToFallback() throws Exception {
        fakeClock.set(T0);
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> fakeEmbedding.calls() >= 2 ? new RateLimitException(daily) : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("stage").asText())
                .isEqualTo("Xong — 8 đoạn dùng model dự phòng, sẽ làm lại bằng model chính lúc 15:01 07/12 (giờ Việt Nam)");
        assertThat(fakeEmbedding.calls()).isEqualTo(2);
        assertThat(fakeEmbeddingFallback.calls()).isEqualTo(2);
        assertThat(fakeEmbeddingFallback.received()).hasSize(8);

        List<String> models = jdbc.queryForList("select embed_model from chunk where document_id=? order by ord", String.class,
                up.documentId());
        assertThat(models.subList(0, 4)).containsOnly(PRIMARY);
        assertThat(models.subList(4, 12)).containsOnly(FALLBACK);
        assertThat(jdbc.queryForList("select embed_status from chunk where document_id=?", String.class, up.documentId()))
                .hasSize(12).containsOnly("DONE");

        JsonNode main = body(mvc.perform(get("/api/courses/{id}", up.courseId())).andReturn()).get("mainDocument");
        assertThat(main.get("status").asText()).isEqualTo("PARTIAL");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(100);
        assertThat(main.get("fallbackChunks").asInt()).isEqualTo(8);

        List<String> fallbackTexts = jdbc.queryForList("select text from chunk where document_id=? and ord >= 4 order by ord",
                String.class, up.documentId());
        for (String t : fallbackTexts) {
            assertThat(jdbc.queryForObject("select count(*) from embedding_cache where key = ? and model = ?", Integer.class,
                    EmbeddingCacheKey.of(FALLBACK, 768, "NONE", t), FALLBACK)).isEqualTo(1);
            assertThat(jdbc.queryForObject("select count(*) from embedding_cache where key = ?", Integer.class,
                    EmbeddingCacheKey.of(PRIMARY, 768, "NONE", t))).isZero();
        }
    }

    @Test
    @DisplayName("S-25-23a: cả hai model hết hạn mức ngày → PAUSED DAILY_QUOTA, tài liệu PARTIAL, model dự phòng nhận đúng 1 lời gọi rồi đóng cổng riêng")
    void bothExhaustedPauses() throws Exception {
        fakeClock.set(T0);
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> new RateLimitException(daily));
        fakeEmbeddingFallback.script(texts -> new RateLimitException(daily));
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        JsonNode end = awaitJobStatus(up.jobId(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(fakeEmbedding.calls()).isEqualTo(1);
        assertThat(fakeEmbeddingFallback.calls()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select status from document where id=?", String.class, up.documentId()))
                .isEqualTo("PARTIAL");
        assertThat(quotaGate.blockedUntil(FALLBACK, T0)).isPresent();
    }
}
