package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.AuthenticationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import vn.ontap.align.SearchRepository;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-25 R-25-1, R-25-5: tài liệu dùng được ngay sau khi lưu đoạn (PARTIAL), job hỏng sau khi lưu đoạn không làm tài liệu
 * FAILED, phần đầu/cuối sách SKIPPED (không embed, vẫn tìm theo từ khóa), độ phủ không tính SKIPPED.
 */
class UsablePartialContractTest extends IntegrationTest {

    static final String PARTIAL_NOTE = "Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong (%d%%).";

    @Autowired SearchRepository search;

    record Up(long courseId, long documentId, long jobId) {}

    Up start(byte[] pdf) throws Exception {
        long courseId = createCourse("Môn " + tag());
        return start(courseId, pdf);
    }

    Up start(long courseId, byte[] pdf) throws Exception {
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdf), false));
        return new Up(courseId, up.get("documentId").asLong(), up.get("jobId").asLong());
    }

    JsonNode mainDoc(long courseId) throws Exception {
        return body(mvc.perform(get("/api/courses/{id}", courseId)).andExpect(status().isOk()).andReturn()).get("mainDocument");
    }

    int qaStatus(long courseId, String question) throws Exception {
        return mvc.perform(post("/api/courses/{id}/qa", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", question)))).andReturn().getResponse().getStatus();
    }

    Map<String, String> statusByTitle(long doc) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        jdbc.query("""
                select s.title, c.embed_status from chunk c join section s on s.id = c.section_id
                where c.document_id = ? order by c.ord""", rs -> { out.put(rs.getString(1), rs.getString(2)); }, doc);
        return out;
    }

    @Test
    @DisplayName("S-25-1: PARTIAL ngay sau khi lưu đoạn (trước lời gọi embedding đầu); 5 tính năng mở, 4 có ghi chú 0%; QA 200; xong → READY 100%")
    void partialRightAfterChunksSaved() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Mình không thấy nội dung này trong tài liệu của môn.\",\"chunkIds\":[]}");
        fakeEmbedding.block();
        Up up;
        try {
            String t = tag();
            up = start(FixturePdfFactory.uniqueBook(t, 60));
            await().atMost(Duration.ofSeconds(30)).until(() -> "PARTIAL".equals(mainDoc(up.courseId()).path("status").asText()));
            JsonNode main = mainDoc(up.courseId());
            assertThat(main.get("indexPercent").asInt()).isZero();
            assertThat(main.get("indexPercent").isNumber()).isTrue();
            JsonNode job = job(up.jobId());
            assertThat(job.get("status").asText()).isEqualTo("RUNNING");
            assertThat(job.get("totalChunks").asInt()).isEqualTo(12);
            assertThat(job.get("embeddedChunks").asInt()).isZero();

            JsonNode cov = body(mvc.perform(get("/api/documents/{id}/coverage", up.documentId())).andReturn());
            for (JsonNode f : cov.get("features")) {
                assertThat(f.get("available").asBoolean()).as(f.get("key").asText()).isTrue();
                if (f.get("key").asText().equals("TOC")) assertThat(f.get("note").isNull()).isTrue();
                else assertThat(f.get("note").asText()).isEqualTo(String.format(PARTIAL_NOTE, 0));
            }
            assertThat(qaStatus(up.courseId(), "Câu hỏi " + t)).isEqualTo(200);
            assertThat(fakeEmbedding.calls()).isZero();
        } finally {
            fakeEmbedding.release();
        }
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
        JsonNode main = mainDoc(up.courseId());
        assertThat(main.get("status").asText()).isEqualTo("READY");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(100);
    }

    @Test
    @DisplayName("S-25-2: 403 ở lô 2 → job FAILED thông điệp khóa, tài liệu PARTIAL, QA 200; Chạy lại chỉ embed phần thiếu; PDF hỏng vẫn FAILED")
    void failedJobKeepsDocumentUsable() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Mình không thấy nội dung này trong tài liệu của môn.\",\"chunkIds\":[]}");
        fakeEmbedding.script(texts -> fakeEmbedding.calls() == 2 ? new AuthenticationException("403 PERMISSION_DENIED") : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("FAILED");
        assertThat(end.get("error").asText())
                .isEqualTo("Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại.");
        JsonNode main = mainDoc(up.courseId());
        assertThat(main.get("status").asText()).isEqualTo("PARTIAL");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(33);
        assertThat(qaStatus(up.courseId(), "Stack là gì?")).isEqualTo(200);

        fakeEmbedding.reset();
        mvc.perform(post("/api/jobs/{id}/retry", up.jobId())).andExpect(status().isAccepted());
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
        assertThat(fakeEmbedding.received()).hasSize(8);
        assertThat(mainDoc(up.courseId()).get("status").asText()).isEqualTo("READY");

        Up broken = start(FixturePdfFactory.broken());
        assertThat(awaitJobEnd(broken.jobId()).get("status").asText()).isEqualTo("FAILED");
        assertThat(mainDoc(broken.courseId()).get("status").asText()).isEqualTo("FAILED");
        assertThat(mainDoc(broken.courseId()).get("indexPercent").isNull()).isTrue();
    }

    @Test
    @DisplayName("S-25-15: Preface/Contents/Bibliography/Index SKIPPED (embedding NULL, tsv có); Appendix, 3.2 Exercises PENDING→DONE; total 7, skipped 4, apiCalls 2; từ khóa vẫn tìm được Bibliography")
    void frontBackMatterSkipped() throws Exception {
        String t = tag();
        Up up = start(FixturePdfFactory.frontBackBook(t));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("totalChunks").asInt()).isEqualTo(7);
        assertThat(end.get("embeddedChunks").asInt()).isEqualTo(7);
        assertThat(end.get("skippedChunks").asInt()).isEqualTo(4);
        assertThat(end.get("apiCalls").asInt()).isEqualTo(2);
        Map<String, String> st = statusByTitle(up.documentId());
        assertThat(st).containsEntry("Preface", "SKIPPED").containsEntry("Contents", "SKIPPED")
                .containsEntry("Bibliography", "SKIPPED").containsEntry("Index", "SKIPPED")
                .containsEntry("Appendix A Java Review", "DONE").containsEntry("3.2 Exercises", "DONE")
                .containsEntry("1.1 Arrays", "DONE");
        assertThat(jdbc.queryForObject("""
                select count(*) from chunk where document_id = ? and embed_status = 'SKIPPED'
                  and embedding is null and tsv is not null""", Integer.class, up.documentId())).isEqualTo(4);
        assertThat(fakeEmbedding.received()).noneMatch(x -> x.startsWith("Preface") || x.startsWith("Contents")
                || x.startsWith("Bibliography") || x.startsWith("Index"));
        JsonNode main = mainDoc(up.courseId());
        assertThat(main.get("status").asText()).isEqualTo("READY");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(100);
        JsonNode cov = body(mvc.perform(get("/api/documents/{id}/coverage", up.documentId())).andReturn());
        assertThat(cov.get("totalChunks").asInt()).isEqualTo(7);
        assertThat(cov.get("skippedChunks").asInt()).isEqualTo(4);

        long bib = jdbc.queryForObject("""
                select c.id from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and s.title = 'Bibliography'""", Long.class, up.documentId());
        assertThat(search.keywordTopK(List.of(up.documentId()), "bibliography " + t, 20)).contains(bib);

        // S-25-B: "Chạy tiếp ngay" không đổi đoạn SKIPPED (không còn đoạn đủ điều kiện chưa DONE → 409)
        mvc.perform(post("/api/jobs/{id}/resume", up.jobId())).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embed_status='SKIPPED'",
                Integer.class, up.documentId())).isEqualTo(4);
    }

    @Test
    @DisplayName("S-25-E: PDF không có chữ → READY, indexPercent 100, không qua PARTIAL; GET /embed-skips trả []")
    void emptyDocument() throws Exception {
        Up up = start(FixturePdfFactory.blankPages(3));
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
        JsonNode main = mainDoc(up.courseId());
        assertThat(main.get("status").asText()).isEqualTo("READY");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(100);
        mvc.perform(get("/api/documents/{id}/embed-skips", up.documentId())).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("S-25-B: mọi đoạn SKIPPED (Preface + Index) → READY ngay sau đọc PDF, 100%, 0 lời gọi; 99/100 DONE → 99%")
    void edges() throws Exception {
        Up up = start(FixturePdfFactory.flatOutlineBook(tag(), List.of("Preface", "Index")));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("apiCalls").asInt()).isZero();
        assertThat(end.get("skippedChunks").asInt()).isEqualTo(2);
        JsonNode main = mainDoc(up.courseId());
        assertThat(main.get("status").asText()).isEqualTo("READY");
        assertThat(main.get("indexPercent").asInt()).isEqualTo(100);

        long course = createCourse("Môn 99 " + tag());
        long doc = jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status, page_count) values (?, 'MAIN', 'b.pdf', 1, 'PARTIAL', 10)
                returning id""", Long.class, course);
        long sec = jdbc.queryForObject("""
                insert into section(document_id, ord, number, title, level, pdf_page, printed_page) values (?, 0, '1', '1 A', 1, 1, 1)
                returning id""", Long.class, doc);
        for (int ord = 0; ord < 100; ord++) {
            jdbc.update("""
                    insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv, embed_status)
                    values (?, ?, ?, 'x', 1, 1, 1, to_tsvector('english', 'x'), ?)""", doc, sec, ord, ord == 99 ? "PENDING" : "DONE");
        }
        jdbc.update("insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv, embed_status) "
                + "values (?, ?, 100, 'y', 1, 1, 1, to_tsvector('english', 'y'), 'SKIPPED')", doc, sec);
        assertThat(mainDoc(course).get("indexPercent").asInt()).isEqualTo(99);
        JsonNode cov = body(mvc.perform(get("/api/documents/{id}/coverage", doc)).andReturn());
        assertThat(cov.get("features").get(1).get("note").asText()).isEqualTo(String.format(PARTIAL_NOTE, 99));
    }

    @Test
    @DisplayName("S-25-B: sao chép chỉ mục từ nguồn (S-24-20) giữ SKIPPED và đặt embed_priority theo danh sách đọc của môn ĐÍCH")
    void reuseKeepsSkippedAndTargetPriority() throws Exception {
        byte[] pdf = FixturePdfFactory.frontBackBook(tag());
        Up donor = start(pdf);
        assertThat(awaitJobEnd(donor.jobId()).get("status").asText()).isEqualTo("DONE");
        // nguồn còn dở: các đoạn chương 3 chưa có vector
        jdbc.update("""
                update chunk set embed_status = 'PENDING', embedding = null, embed_model = null
                where document_id = ? and section_id in (select id from section where document_id = ? and number like '3.%')""",
                donor.documentId(), donor.documentId());
        jdbc.update("update document set status = 'PARTIAL' where id = ?", donor.documentId());

        long target = createCourse("Môn đích " + tag());
        mvc.perform(put("/api/courses/{id}/reading-list", target).contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"3.2\"}")).andExpect(status().isOk());
        Up copy = start(target, pdf);
        assertThat(awaitJobEnd(copy.jobId()).get("status").asText()).isEqualTo("DONE");
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embed_status='SKIPPED'",
                Integer.class, copy.documentId())).isEqualTo(4);
        Map<String, Integer> priority = new java.util.HashMap<>();
        jdbc.query("""
                select s.title, c.embed_priority from chunk c join section s on s.id = c.section_id where c.document_id = ?""",
                rs -> { priority.put(rs.getString(1), rs.getInt(2)); }, copy.documentId());
        assertThat(priority.get("3.2 Exercises")).isEqualTo(1);
        assertThat(priority.get("3.1 Queues")).isZero();
        // 2 đoạn chương 3 lấy từ cache đoạn (nguồn đã embed) → không gọi thêm
        assertThat(fakeEmbedding.received()).hasSize(7);
    }
}
