package vn.ontap.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IngestJobContractTest extends IntegrationTest {

    @Test
    @DisplayName("S-01-4: tiến độ job lưu trong DB, không giảm, kết thúc DONE 100% và tài liệu READY")
    void progressPersisted() throws Exception {
        long courseId = createCourse("CTDL&GT Java");
        JsonNode up = body(upload(courseId, pdf("goodrich.pdf", FixturePdfFactory.goodrichLike()), false));
        long jobId = up.get("jobId").asLong();
        List<Integer> progress = new ArrayList<>();
        final JsonNode[] last = new JsonNode[1];
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(20)).until(() -> {
            last[0] = job(jobId);
            progress.add(last[0].get("progress").asInt());
            assertThat(last[0].get("documentId").asLong()).isEqualTo(up.get("documentId").asLong());
            assertThat(last[0].get("status").asText()).isIn("PENDING", "RUNNING", "DONE");
            return last[0].get("status").asText().equals("DONE");
        });
        assertThat(progress).isSorted();
        assertThat(last[0].get("progress").asInt()).isEqualTo(100);
        assertThat(last[0].get("error").isNull()).isTrue();
        Integer dbProgress = jdbc.queryForObject("select progress from job where id = ?", Integer.class, jobId);
        assertThat(dbProgress).isEqualTo(100);
        mvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(jsonPath("$.mainDocument.status").value("READY"))
                .andExpect(jsonPath("$.mainDocument.pageCount").value(288));
    }

    @Test
    @DisplayName("S-01-7/S-01-11: GET /toc trả cây 3 cấp; 6.1 có printedPage 226, pdfPage 244, level 2; role MAIN")
    void tocEndpoint() throws Exception {
        long[] ids = courseWithDocument("Môn mục lục", FixturePdfFactory.goodrichLike());
        JsonNode toc = body(mvc.perform(get("/api/documents/{id}/toc", ids[1])).andExpect(status().isOk()).andReturn());
        assertThat(toc.get("role").asText()).isEqualTo("MAIN");
        assertThat(toc.get("warning").isNull()).isTrue();
        JsonNode ch6 = toc.get("sections").get(0);
        assertThat(ch6.get("number").asText()).isEqualTo("6");
        assertThat(ch6.get("level").asInt()).isEqualTo(1);
        JsonNode s61 = ch6.get("children").get(0);
        assertThat(s61.get("number").asText()).isEqualTo("6.1");
        assertThat(s61.get("title").asText()).isEqualTo("6.1 Stacks");
        assertThat(s61.get("printedPage").asInt()).isEqualTo(226);
        assertThat(s61.get("pdfPage").asInt()).isEqualTo(244);
        assertThat(s61.get("level").asInt()).isEqualTo(2);
        JsonNode s611 = s61.get("children").get(0);
        assertThat(s611.get("level").asInt()).isEqualTo(3);
        assertThat(s611.get("children").size()).isZero();
        assertThat(toc.get("sections").size()).isEqualTo(2);
    }

    @Test
    @DisplayName("S-01-10: chunk có embedding 768 chiều, trang in, ≤ 400 từ, tsv tách camelCase")
    void chunksIndexed() throws Exception {
        long[] ids = courseWithDocument("Môn chỉ mục", FixturePdfFactory.goodrichLike());
        long doc = ids[1];
        Integer total = jdbc.queryForObject("select count(*) from chunk where document_id=?", Integer.class, doc);
        Integer embedded = jdbc.queryForObject(
                "select count(*) from chunk where document_id=? and vector_dims(embedding)=768", Integer.class, doc);
        assertThat(total).isPositive();
        assertThat(embedded).isEqualTo(total);
        Integer tooLong = jdbc.queryForObject("select count(*) from chunk where document_id=? and token_count>400", Integer.class, doc);
        assertThat(tooLong).isZero();
        Integer camel = jdbc.queryForObject("""
                select count(*) from chunk where document_id=? and text like '%ArrayStack%'
                and tsv @@ to_tsquery('english', 'array & stack')""", Integer.class, doc);
        assertThat(camel).isPositive();
        Integer page = jdbc.queryForObject("""
                select c.page from chunk c join section s on s.id=c.section_id
                where c.document_id=? and s.number='6.1' order by c.ord limit 1""", Integer.class, doc);
        assertThat(page).isEqualTo(226);
    }

    @Test
    @DisplayName("S-01-9: sách không bookmark → toc 3 phần + cảnh báo")
    void noBookmarkWarning() throws Exception {
        long[] ids = courseWithDocument("Môn không bookmark", FixturePdfFactory.noBookmarks(25));
        mvc.perform(get("/api/documents/{id}/toc", ids[1]))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warning").value(
                        "Giáo trình không có mục lục (bookmark). Hệ thống chia theo trang, mỗi phần 10 trang."))
                .andExpect(jsonPath("$.sections.length()").value(3))
                .andExpect(jsonPath("$.sections[2].title").value("Trang 21–25"));
        mvc.perform(get("/api/courses/{id}", ids[0]))
                .andExpect(jsonPath("$.mainDocument.warning").isString());
    }

    @Test
    @DisplayName("S-01-5: PDF hỏng → job FAILED có lý do; retry job FAILED → 202; retry job DONE → 409")
    void failedJobAndRetry() throws Exception {
        long courseId = createCourse("Môn tệp hỏng");
        JsonNode up = body(upload(courseId, pdf("broken.pdf", FixturePdfFactory.broken()), false));
        long jobId = up.get("jobId").asLong();
        JsonNode end = awaitJobEnd(jobId);
        assertThat(end.get("status").asText()).isEqualTo("FAILED");
        assertThat(end.get("error").asText()).isEqualTo(
                "Không đọc được tệp PDF (tệp hỏng hoặc có mật khẩu). Hãy kiểm tra tệp rồi bấm Chạy lại.");
        mvc.perform(get("/api/courses/{id}", courseId)).andExpect(jsonPath("$.mainDocument.status").value("FAILED"));

        MvcResult retry = mvc.perform(post("/api/jobs/{id}/retry", jobId)).andReturn();
        assertThat(retry.getResponse().getStatus()).isEqualTo(202);
        assertThat(body(retry).get("status").asText()).isIn("PENDING", "RUNNING", "FAILED");
        assertThat(body(retry).get("id").asLong()).isEqualTo(jobId);
        JsonNode again = awaitJobEnd(jobId);
        assertThat(again.get("status").asText()).isEqualTo("FAILED");

        long[] ok = courseWithDocument("Môn job xong", FixturePdfFactory.noBookmarks(2));
        mvc.perform(post("/api/jobs/{id}/retry", ok[2]))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("JOB_NOT_FAILED"));
    }

    @Test
    @DisplayName("S-01-14: embedding gặp 429 hai lần → chờ rồi thử lại, job vẫn DONE")
    void rateLimitIsRetried() throws Exception {
        fakeEmbedding.failNext(2, () -> new dev.langchain4j.exception.RateLimitException("429 RESOURCE_EXHAUSTED"));
        long courseId = createCourse("Môn hạn mức tạm thời");
        JsonNode up = body(upload(courseId, pdf("a.pdf", FixturePdfFactory.noBookmarks(5)), false));
        JsonNode end = awaitJobEnd(up.get("jobId").asLong());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("progress").asInt()).isEqualTo(100);
    }

    @Test
    @DisplayName("S-01-14 (US-01 v6, thay bởi S-24-15): 429 liên tục → KHÔNG FAILED: job PAUSED (DAILY_QUOTA), tài liệu PARTIAL, error null")
    void rateLimitGivesUp() throws Exception {
        fakeEmbedding.failNext(50, () -> new dev.langchain4j.exception.RateLimitException("429 RESOURCE_EXHAUSTED"));
        long courseId = createCourse("Môn hết hạn mức");
        JsonNode up = body(upload(courseId, pdf("a.pdf", FixturePdfFactory.uniqueBook(tag(), 5)), false));
        JsonNode end = awaitJobStatus(up.get("jobId").asLong(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(end.get("error").isNull()).isTrue();
        mvc.perform(get("/api/courses/{id}", courseId)).andExpect(jsonPath("$.mainDocument.status").value("PARTIAL"));
        fakeEmbedding.reset();
    }

    @Test
    @DisplayName("S-01-X: job/tài liệu không tồn tại → 404")
    void notFound() throws Exception {
        mvc.perform(get("/api/jobs/{id}", 999_999_999L)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("JOB_NOT_FOUND"));
        mvc.perform(get("/api/documents/{id}/toc", 999_999_999L)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
    }
}
