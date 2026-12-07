package vn.ontap.job;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.ingest.GeminiErrorsTest;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** S-24-18: POST /api/jobs/{id}/resume — "Chạy tiếp ngay". */
class JobResumeContractTest extends IntegrationTest {

    long[] upload(byte[] pdf) throws Exception {
        long courseId = createCourse("Môn resume " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdf), false));
        return new long[]{courseId, up.get("documentId").asLong(), up.get("jobId").asLong()};
    }

    String docStatus(long doc) {
        return jdbc.queryForObject("select status from document where id=?", String.class, doc);
    }

    @Test
    @DisplayName("S-24-18 (a): job PAUSED (hạn mức ngày) → 202; cổng được mở; còn hết hạn mức → PAUSED lại sau đúng 1 lời gọi; hết thì DONE")
    void resumePaused() throws Exception {
        fakeClock.set(Instant.parse("2026-12-07T03:03:03Z"));
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(t -> fakeEmbedding.calls() >= 2 ? new RateLimitException(daily) : null);
        long[] ids = upload(FixturePdfFactory.uniqueBook(tag(), 60));
        assertThat(awaitJobStatus(ids[2], "PAUSED", "DONE", "FAILED").get("status").asText()).isEqualTo("PAUSED");

        int before = fakeEmbedding.calls();
        JsonNode r = body(mvc.perform(post("/api/jobs/{id}/resume", ids[2])).andExpect(status().isAccepted()).andReturn());
        assertThat(r.get("status").asText()).isIn("PENDING", "RUNNING", "PAUSED");
        await().atMost(Duration.ofSeconds(30)).until(() -> fakeEmbedding.calls() == before + 1
                && job(ids[2]).get("status").asText().equals("PAUSED"));

        fakeEmbedding.reset();
        mvc.perform(post("/api/jobs/{id}/resume", ids[2])).andExpect(status().isAccepted());
        assertThat(awaitJobEnd(ids[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(docStatus(ids[1])).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-18 (b): job DONE + tài liệu PARTIAL có 1 đoạn FAILED → 202, embed lại đoạn FAILED, READY")
    void resumeRetriesFailedChunks() throws Exception {
        fakeEmbedding.script(t -> t.stream().anyMatch(x -> x.contains("POISON")) ? new InvalidRequestException("400 bad") : null);
        long[] ids = upload(FixturePdfFactory.uniqueBook(tag(), 20, Map.of(1, "POISON")));
        assertThat(awaitJobEnd(ids[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(docStatus(ids[1])).isEqualTo("PARTIAL");
        fakeEmbedding.reset();
        mvc.perform(post("/api/jobs/{id}/resume", ids[2])).andExpect(status().isAccepted());
        assertThat(awaitJobEnd(ids[2]).get("failedChunks").asInt()).isZero();
        assertThat(fakeEmbedding.received()).hasSize(1).allMatch(t -> t.contains("POISON"));
        assertThat(docStatus(ids[1])).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-18 (c)(d): READY hoặc đang RUNNING → 409 JOB_NOT_RESUMABLE; job không tồn tại → 404")
    void notResumable() throws Exception {
        long[] ready = upload(FixturePdfFactory.uniqueBook(tag(), 5));
        assertThat(awaitJobEnd(ready[2]).get("status").asText()).isEqualTo("DONE");
        mvc.perform(post("/api/jobs/{id}/resume", ready[2])).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("JOB_NOT_RESUMABLE"))
                .andExpect(jsonPath("$.message").value("Không có phần nào cần chạy tiếp."));

        fakeEmbedding.block();
        try {
            long[] running = upload(FixturePdfFactory.uniqueBook(tag(), 25));
            await().atMost(Duration.ofSeconds(30)).until(() -> job(running[2]).get("status").asText().equals("RUNNING")
                    && job(running[2]).get("totalChunks").asInt() == 5);
            mvc.perform(post("/api/jobs/{id}/resume", running[2])).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("JOB_NOT_RESUMABLE"));
        } finally {
            fakeEmbedding.release();
        }
        mvc.perform(post("/api/jobs/{id}/resume", 999_999_999L)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("JOB_NOT_FOUND"));
    }
}
