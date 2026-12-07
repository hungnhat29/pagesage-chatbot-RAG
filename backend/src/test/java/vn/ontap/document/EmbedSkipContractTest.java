package vn.ontap.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-25 S-25-16: xem và bật lại / bỏ lại phần đầu/cuối sách không tạo chỉ mục. */
class EmbedSkipContractTest extends IntegrationTest {

    record Up(long courseId, long documentId, long jobId) {}

    Up ready() throws Exception {
        long courseId = createCourse("Môn bỏ qua " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", FixturePdfFactory.frontBackBook(tag())), false));
        Up u = new Up(courseId, up.get("documentId").asLong(), up.get("jobId").asLong());
        assertThat(awaitJobEnd(u.jobId()).get("status").asText()).isEqualTo("DONE");
        return u;
    }

    long sectionId(long doc, String title) {
        return jdbc.queryForObject("select id from section where document_id=? and title=?", Long.class, doc, title);
    }

    String chunkStatus(long doc, String title) {
        return jdbc.queryForObject("""
                select c.embed_status from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and s.title = ?""", String.class, doc, title);
    }

    String docStatus(long doc) {
        return jdbc.queryForObject("select status from document where id=?", String.class, doc);
    }

    ResultActions setSkip(long doc, long section, boolean skipped) throws Exception {
        return mvc.perform(patch("/api/documents/{id}/embed-skips/{sid}", doc, section)
                .contentType(MediaType.APPLICATION_JSON).content("{\"skipped\":" + skipped + "}"));
    }

    @Test
    @DisplayName("S-25-16a: GET /embed-skips → 4 mục theo ord {sectionId, title, printedPage, chunks, skipped:true}")
    void listsSkippedSections() throws Exception {
        Up up = ready();
        JsonNode list = body(mvc.perform(get("/api/documents/{id}/embed-skips", up.documentId()))
                .andExpect(status().isOk()).andReturn());
        assertThat(list).hasSize(4);
        String[] titles = {"Preface", "Contents", "Bibliography", "Index"};
        int[] pages = {1, 2, 10, 11};
        for (int i = 0; i < 4; i++) {
            JsonNode it = list.get(i);
            assertThat(it.get("title").asText()).isEqualTo(titles[i]);
            assertThat(it.get("sectionId").asLong()).isEqualTo(sectionId(up.documentId(), titles[i]));
            assertThat(it.get("printedPage").asInt()).isEqualTo(pages[i]);
            assertThat(it.get("chunks").asInt()).isEqualTo(1);
            assertThat(it.get("skipped").asBoolean()).isTrue();
        }
    }

    @Test
    @DisplayName("S-25-16b: PATCH Index skipped:false → 202, đoạn PENDING, tài liệu PARTIAL, job INGEST chạy lại chỉ embed 1 đoạn → READY, skipped=false")
    void reEnableSection() throws Exception {
        Up up = ready();
        fakeEmbedding.reset();
        long index = sectionId(up.documentId(), "Index");
        fakeEmbedding.block();
        try {
            setSkip(up.documentId(), index, false).andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.sectionId").value(index))
                    .andExpect(jsonPath("$.skipped").value(false));
            assertThat(docStatus(up.documentId())).isEqualTo("PARTIAL");
            assertThat(chunkStatus(up.documentId(), "Index")).isEqualTo("PENDING");
        } finally {
            fakeEmbedding.release();
        }
        awaitJobStatus(up.jobId(), "DONE");
        await().atMost(Duration.ofSeconds(30)).until(() -> "READY".equals(docStatus(up.documentId())));
        assertThat(chunkStatus(up.documentId(), "Index")).isEqualTo("DONE");
        assertThat(fakeEmbedding.received()).hasSize(1);
        JsonNode list = body(mvc.perform(get("/api/documents/{id}/embed-skips", up.documentId())).andReturn());
        assertThat(list).hasSize(4);
        assertThat(list.get(3).get("title").asText()).isEqualTo("Index");
        assertThat(list.get(3).get("skipped").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("S-25-16c: bỏ lại khi job đang chạy → đoạn chưa DONE về SKIPPED (worker không ghi đè); đoạn đã DONE giữ vector, giữ DONE")
    void skipAgain() throws Exception {
        Up up = ready();
        long index = sectionId(up.documentId(), "Index");
        long bib = sectionId(up.documentId(), "Bibliography");
        // Bibliography: bật lại, chạy xong → DONE; bỏ lại → vẫn DONE
        setSkip(up.documentId(), bib, false).andExpect(status().isAccepted());
        awaitJobStatus(up.jobId(), "DONE");
        await().atMost(Duration.ofSeconds(30)).until(() -> "DONE".equals(chunkStatus(up.documentId(), "Bibliography")));
        setSkip(up.documentId(), bib, true).andExpect(status().isAccepted());
        assertThat(chunkStatus(up.documentId(), "Bibliography")).isEqualTo("DONE");

        // Index: bật lại, worker giữ lô (bị chặn) → bỏ lại → SKIPPED, không bị markDone ghi đè
        fakeEmbedding.block();
        try {
            setSkip(up.documentId(), index, false).andExpect(status().isAccepted());
            await().atMost(Duration.ofSeconds(30)).until(() -> "RUNNING".equals(job(up.jobId()).path("status").asText()));
            setSkip(up.documentId(), index, true).andExpect(status().isAccepted()).andExpect(jsonPath("$.skipped").value(true));
            assertThat(chunkStatus(up.documentId(), "Index")).isEqualTo("SKIPPED");
        } finally {
            fakeEmbedding.release();
        }
        awaitJobStatus(up.jobId(), "DONE");
        assertThat(chunkStatus(up.documentId(), "Index")).isEqualTo("SKIPPED");
        assertThat(jdbc.queryForObject("""
                select count(*) from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and s.title = 'Index' and c.embedding is null""", Integer.class, up.documentId()))
                .isEqualTo(1);
        await().atMost(Duration.ofSeconds(30)).until(() -> "READY".equals(docStatus(up.documentId())));
    }

    @Test
    @DisplayName("S-25-16: mục thường → 409 NOT_SKIPPABLE; tài liệu không tồn tại → 404 DOCUMENT_NOT_FOUND")
    void errors() throws Exception {
        Up up = ready();
        setSkip(up.documentId(), sectionId(up.documentId(), "1.1 Arrays"), true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_SKIPPABLE"))
                .andExpect(jsonPath("$.message").value("Mục này không thuộc phần đầu/cuối sách."));
        mvc.perform(get("/api/documents/{id}/embed-skips", 99_999_999L)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
    }
}
