package vn.ontap.align;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-25 R-25-3: đối chiếu và rà soát chạy được khi giáo trình CHÍNH PARTIAL, trên luồng riêng (S-25-8); đối chiếu khi độ
 * phủ &lt; 100 % (S-25-9). Bộ slide {@code alignmentDeck()}: slide 2 "What is a stack?" khớp 6.1 theo từ khóa, slide 3
 * "Kubernetes" không có từ nào trong sách.
 */
class AlignmentPartialContractTest extends IntegrationTest {

    long uploadSlides(long courseId) throws Exception {
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        return up.get("documentId").asLong();
    }

    JsonNode runAlignment(long deck) throws Exception {
        MvcResult r = mvc.perform(post("/api/documents/{id}/alignments", deck)).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(202);
        JsonNode end = awaitJobEnd(body(r).get("jobId").asLong());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        return body(mvc.perform(get("/api/documents/{id}/alignments", deck)).andReturn());
    }

    static JsonNode slide(JsonNode res, int number) {
        for (JsonNode s : res.get("slides")) if (s.get("number").asInt() == number) return s;
        throw new AssertionError("không có slide " + number + " trong " + res);
    }

    @Test
    @DisplayName("S-25-8: CHÍNH PARTIAL, job INGEST đang chạy (bị chặn) → POST đối chiếu và rà soát 202; job ALIGN DONE trong lúc INGEST vẫn RUNNING; CHÍNH PROCESSING/FAILED → 409")
    void featuresRunWhileIngesting() throws Exception {
        long course = createCourse("Môn song song " + tag());
        long deck = uploadSlides(course);
        fakeEmbedding.block();
        try {
            JsonNode up = body(upload(course, pdf("book.pdf", FixturePdfFactory.uniqueBook(tag(), 60)), false));
            long ingestJob = up.get("jobId").asLong();
            long mainDoc = up.get("documentId").asLong();
            await().atMost(Duration.ofSeconds(30)).until(() -> "PARTIAL".equals(
                    jdbc.queryForObject("select status from document where id = ?", String.class, mainDoc)));
            assertThat(job(ingestJob).get("status").asText()).isEqualTo("RUNNING");

            MvcResult a = mvc.perform(post("/api/documents/{id}/alignments", deck)).andReturn();
            assertThat(a.getResponse().getStatus()).as(a.getResponse().getContentAsString()).isEqualTo(202);
            assertThat(awaitJobEnd(body(a).get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
            MvcResult d = mvc.perform(post("/api/documents/{id}/discrepancies", deck)).andReturn();
            assertThat(d.getResponse().getStatus()).as(d.getResponse().getContentAsString()).isEqualTo(202);
            assertThat(awaitJobEnd(body(d).get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
            assertThat(job(ingestJob).get("status").asText()).isEqualTo("RUNNING");
        } finally {
            fakeEmbedding.release();
        }

        for (String st : new String[]{"PROCESSING", "FAILED"}) {
            long c2 = createCourse("Môn chưa dùng được " + tag());
            long deck2 = uploadSlides(c2);
            jdbc.update("insert into document(course_id, role, filename, size_bytes, status) values (?, 'MAIN', 'b.pdf', 1, ?)", c2, st);
            mvc.perform(post("/api/documents/{id}/alignments", deck2)).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("NO_DOCUMENT"));
            mvc.perform(post("/api/documents/{id}/discrepancies", deck2)).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("NO_DOCUMENT"));
        }
    }

    @Test
    @DisplayName("S-25-9: 0 % vector → slide 2 gợi ý 6.1 nhờ từ khóa (notInBook=false, indexPending=false); slide Kubernetes indexPending, không gợi ý; indexCoverage 0; READY → như S-06-3, indexCoverage 100")
    void partialCoverage() throws Exception {
        long[] c = courseWithDocument("Môn đối chiếu thiếu vector " + tag(), FixturePdfFactory.goodrichLike());
        long deck = uploadSlides(c[0]);
        jdbc.update("update chunk set embedding = null, embed_status = 'PENDING', embed_model = null where document_id = ?", c[1]);
        jdbc.update("update document set status = 'PARTIAL' where id = ?", c[1]);
        jdbc.update("update job set status = 'PAUSED', wait_reason = 'DAILY_QUOTA', resume_at = '2099-01-01' where document_id = ?", c[1]);

        JsonNode res = runAlignment(deck);
        assertThat(res.get("indexCoverage").asInt()).isZero();
        JsonNode s2 = slide(res, 2);
        assertThat(s2.get("indexPending").asBoolean()).isFalse();
        assertThat(s2.get("label").asText()).isNotEqualTo("NOT_IN_BOOK");
        assertThat(s2.get("suggestions").get(0).get("number").asText()).isEqualTo("6.1");
        JsonNode s3 = slide(res, 3);
        assertThat(s3.get("indexPending").asBoolean()).isTrue();
        assertThat(s3.get("label").isNull() || !"NOT_IN_BOOK".equals(s3.get("label").asText())).isTrue();
        assertThat(s3.get("suggestions")).isEmpty();
        assertThat(jdbc.queryForObject("""
                select not_in_book from alignment_slide a join slide_unit s on s.id = a.slide_id
                where s.document_id = ? and s.number = 3 and a.mode = 'hybrid'""", Boolean.class, deck)).isFalse();

        long[] ready = courseWithDocument("Môn đối chiếu đủ vector " + tag(), FixturePdfFactory.goodrichLike());
        long deckReady = uploadSlides(ready[0]);
        JsonNode r = runAlignment(deckReady);
        assertThat(r.get("indexCoverage").asInt()).isEqualTo(100);
        assertThat(slide(r, 3).get("label").asText()).isEqualTo("NOT_IN_BOOK");
        assertThat(slide(r, 3).get("indexPending").asBoolean()).isFalse();
    }
}
