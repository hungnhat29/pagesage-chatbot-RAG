package vn.ontap.job;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import vn.ontap.ingest.GeminiErrorsTest;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** US-25 R-25-9 (S-25-22): khi cổng hạn mức của model chính mở lại, job REEMBED làm lại các đoạn dùng model dự phòng. */
@TestPropertySource(properties = "app.ai.embedding-fallback-model=test-fallback")
class ReembedContractTest extends IntegrationTest {

    static final Instant T0 = Instant.parse("2026-12-07T03:03:03Z");
    static final Instant AFTER_RESET = Instant.parse("2026-12-07T08:01:00Z");
    static final String PRIMARY = "gemini-embedding-001";

    @Autowired ResumeScheduler scheduler;

    record Setup(long courseId, long bookId, long deckId) {}

    /** Giáo trình 12 đoạn: 4 đoạn model chính, 8 đoạn dự phòng; bộ slide nạp khi cổng model chính đóng → toàn dự phòng. */
    Setup fallbackCourse() throws Exception {
        // tài liệu còn đoạn dự phòng của test khác không được tạo job ở đây
        jdbc.update("update chunk set embed_model = ? where embed_model is not null and embed_model <> ?", PRIMARY, PRIMARY);
        // job PAUSED của test khác (DB dùng chung) không được chạy tiếp trong tick() của test này
        jdbc.update("update job set status = 'FAILED' where status in ('PAUSED', 'PENDING')");
        // đoạn slide của alignmentDeck() có thể đã nằm trong cache theo model chính (test trước) → bỏ để slide phải dùng dự phòng
        jdbc.update("delete from embedding_cache");
        fakeClock.set(T0);
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> fakeEmbedding.calls() >= 2 ? new RateLimitException(daily) : null);
        long courseId = createCourse("Môn làm lại " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", FixturePdfFactory.uniqueBook(tag(), 60)), false));
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode deck = body(mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(deck.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        long deckId = deck.get("documentId").asLong();
        assertThat(jdbc.queryForList("select distinct embed_model from chunk where document_id = ? and embedding is not null",
                String.class, deckId)).containsExactly("test-fallback");
        return new Setup(courseId, up.get("documentId").asLong(), deckId);
    }

    int reembedJobs(long documentId) {
        return jdbc.queryForObject("select count(*) from job where document_id = ? and type = 'REEMBED'", Integer.class, documentId);
    }

    long latestReembed(long documentId) {
        return jdbc.queryForObject("select max(id) from job where document_id = ? and type = 'REEMBED'", Long.class, documentId);
    }

    @Test
    @DisplayName("S-25-22: tick() trước giờ reset → không tạo job; sau giờ reset → REEMBED cho giáo trình và slide, model chính làm 8 đoạn sách + đoạn slide; giáo trình READY; tick lại không tạo thêm")
    void reembedsAfterReset() throws Exception {
        Setup s = fallbackCourse();
        scheduler.tick();
        assertThat(reembedJobs(s.bookId())).isZero();
        assertThat(reembedJobs(s.deckId())).isZero();

        List<String> bookFallbackTexts = jdbc.queryForList(
                "select text from chunk where document_id = ? and embed_model = 'test-fallback' order by ord", String.class, s.bookId());
        assertThat(bookFallbackTexts).hasSize(8);
        int deckFallback = jdbc.queryForObject("select count(*) from chunk where document_id = ? and embed_model = 'test-fallback'",
                Integer.class, s.deckId());
        fakeEmbedding.reset();
        fakeEmbeddingFallback.reset();
        fakeClock.set(AFTER_RESET);
        scheduler.tick();
        assertThat(reembedJobs(s.bookId())).isEqualTo(1);
        assertThat(reembedJobs(s.deckId())).isEqualTo(1);
        assertThat(awaitJobEnd(latestReembed(s.bookId())).get("status").asText()).isEqualTo("DONE");
        assertThat(awaitJobEnd(latestReembed(s.deckId())).get("status").asText()).isEqualTo("DONE");

        assertThat(fakeEmbedding.received()).containsAll(bookFallbackTexts);
        assertThat(fakeEmbedding.received()).hasSizeLessThanOrEqualTo(8 + deckFallback);
        assertThat(fakeEmbeddingFallback.calls()).isZero();
        for (long doc : new long[]{s.bookId(), s.deckId()}) {
            assertThat(jdbc.queryForList("select distinct embed_model from chunk where document_id = ? and embedding is not null",
                    String.class, doc)).containsExactly(PRIMARY);
        }
        await().atMost(Duration.ofSeconds(30)).until(() -> "READY".equals(
                jdbc.queryForObject("select status from document where id = ?", String.class, s.bookId())));
        assertThat(jdbc.queryForObject("select status from document where id = ?", String.class, s.deckId())).isEqualTo("READY");

        scheduler.tick();
        assertThat(reembedJobs(s.bookId())).isEqualTo(1);
    }

    @Test
    @DisplayName("S-25-22: REEMBED gặp hạn mức ngày → PAUSED, không dùng lại model dự phòng; tài liệu có job đang chạy → không tạo thêm job")
    void reembedPausesAndSkipsBusyDocuments() throws Exception {
        Setup s = fallbackCourse();
        fakeEmbedding.reset();
        fakeEmbeddingFallback.reset();
        // bộ slide đang có job RUNNING → không tạo REEMBED cho nó
        long busy = jdbc.queryForObject("insert into job(document_id, type, status, progress, stage) values (?, 'INGEST_SLIDES', 'RUNNING', 50, 'x') returning id",
                Long.class, s.deckId());
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> new RateLimitException(daily));
        fakeClock.set(AFTER_RESET);
        quotaGate.open();
        scheduler.tick();
        assertThat(reembedJobs(s.deckId())).isZero();
        JsonNode j = awaitJobStatus(latestReembed(s.bookId()), "PAUSED", "DONE", "FAILED");
        assertThat(j.get("status").asText()).isEqualTo("PAUSED");
        assertThat(j.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(fakeEmbeddingFallback.calls()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id = ? and embed_model = 'test-fallback'",
                Integer.class, s.bookId())).isEqualTo(8);
        jdbc.update("update job set status = 'FAILED' where id = ?", busy);
        jdbc.update("update job set status = 'FAILED' where document_id = ? and type = 'REEMBED'", s.bookId());
    }
}
