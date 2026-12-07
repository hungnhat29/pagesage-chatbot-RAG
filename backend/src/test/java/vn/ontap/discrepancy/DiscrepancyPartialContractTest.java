package vn.ontap.discrepancy;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.ingest.GeminiErrorsTest;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * US-25 S-25-10: rà soát khi giáo trình CHÍNH PARTIAL. Mô hình giả theo kịch bản S-08-1 ({@link DiscrepancyContractTest#fake}):
 * slide 2 → CONFLICT, slide 3 (Kubernetes) → NOT_FOUND.
 */
class DiscrepancyPartialContractTest extends IntegrationTest {

    @BeforeEach
    void clearCache() {
        jdbc.update("delete from llm_cache");
    }

    /** {courseId, mainDocId, deckId}: giáo trình chuyển về PARTIAL, giữ vector cho đoạn có ord chẵn khi {@code half}. */
    long[] partialCourse(boolean half) throws Exception {
        long[] c = courseWithDocument("Rà soát thiếu vector " + tag(), FixturePdfFactory.goodrichLike());
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", c[0]).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        jdbc.update("update chunk set embedding = null, embed_status = 'PENDING', embed_model = null where document_id = ?"
                + (half ? " and ord % 2 = 1" : ""), c[1]);
        jdbc.update("update document set status = 'PARTIAL' where id = ?", c[1]);
        jdbc.update("update job set status = 'PAUSED', wait_reason = 'DAILY_QUOTA', resume_at = '2099-01-01' where document_id = ?", c[1]);
        return new long[]{c[0], c[1], up.get("documentId").asLong()};
    }

    JsonNode run(long deck) throws Exception {
        MvcResult r = mvc.perform(post("/api/documents/{id}/discrepancies", deck)).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(202);
        return awaitJobEnd(body(r).get("jobId").asLong());
    }

    JsonNode list(long deck) throws Exception {
        return body(mvc.perform(get("/api/documents/{id}/discrepancies", deck)).andReturn());
    }

    @Test
    @DisplayName("S-25-10: 0 % vector → không embed khẳng định; NOT_FOUND có indexPartial, CONFLICT không; indexCoverage 0")
    void noVectors() throws Exception {
        long[] c = partialCourse(false);
        fakeChat.respondWith(DiscrepancyContractTest.fake(false));
        assertThat(run(c[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(fakeEmbedding.queryCalls()).isZero();
        JsonNode res = list(c[2]);
        assertThat(res.get("indexCoverage").asInt()).isZero();
        JsonNode notFound = DiscrepancyContractTest.item(res, 3);
        assertThat(notFound.get("label").asText()).isEqualTo("NOT_FOUND");
        assertThat(notFound.get("indexPartial").asBoolean()).isTrue();
        JsonNode conflict = DiscrepancyContractTest.item(res, 2);
        assertThat(conflict.get("label").asText()).isEqualTo("CONFLICT");
        assertThat(conflict.get("indexPartial").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("S-25-10: độ phủ một phần, embedding khẳng định lỗi 429 → dùng từ khóa, job DONE (không FAILED \"Hết hạn mức Gemini…\")")
    void embeddingErrorFallsBackToKeyword() throws Exception {
        long[] c = partialCourse(true);
        fakeChat.respondWith(DiscrepancyContractTest.fake(false));
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.failQueries(() -> new RateLimitException(daily));
        JsonNode end = run(c[2]);
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(fakeEmbedding.queryCalls()).isPositive();
        JsonNode res = list(c[2]);
        assertThat(res.get("indexCoverage").asInt()).isBetween(1, 99);
        assertThat(DiscrepancyContractTest.item(res, 2).get("label").asText()).isEqualTo("CONFLICT");
    }
}
