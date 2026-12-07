package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** US-25 S-25-23b: không cấu hình model dự phòng (profile test mặc định) → hết hạn mức ngày thì PAUSED như S-24-14. */
class FallbackDisabledContractTest extends IntegrationTest {

    @Test
    @DisplayName("S-25-23b: embedding-fallback-model rỗng → PAUSED DAILY_QUOTA, model dự phòng không nhận lời gọi nào")
    void noFallbackConfigured() throws Exception {
        fakeClock.set(Instant.parse("2026-12-07T03:03:03Z"));
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> fakeEmbedding.calls() >= 2 ? new RateLimitException(daily) : null);
        long courseId = createCourse("Môn không dự phòng " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", FixturePdfFactory.uniqueBook(tag(), 60)), false));
        JsonNode end = awaitJobStatus(up.get("jobId").asLong(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(fakeEmbeddingFallback.calls()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embed_model is not null and embed_model <> 'gemini-embedding-001'",
                Integer.class, up.get("documentId").asLong())).isZero();
    }
}
