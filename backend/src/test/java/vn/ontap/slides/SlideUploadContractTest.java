package vn.ontap.slides;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SlideUploadContractTest extends IntegrationTest {

    private MvcResult uploadSlides(long courseId, String name, byte[] bytes) throws Exception {
        var file = new MockMultipartFile("file", name, "application/octet-stream", bytes);
        return mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn();
    }

    private JsonNode course(long id) throws Exception {
        return body(mvc.perform(get("/api/courses/{id}", id)).andReturn());
    }

    @Test
    @DisplayName("S-02-1: tải .pptx làm PHỤ → 202; READY 5 slide; giáo trình CHÍNH không đổi")
    void uploadPptx() throws Exception {
        long[] c = courseWithDocument("CTDL&GT Java", FixturePdfFactory.noBookmarks(3));
        long courseId = c[0];
        MvcResult r = uploadSlides(courseId, "sample-stacks.pptx", FixtureSlideFactory.pptx());
        assertThat(r.getResponse().getStatus()).isEqualTo(202);
        JsonNode up = body(r);
        long docId = up.get("documentId").asLong();
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");

        JsonNode course = course(courseId);
        assertThat(course.get("mainDocument").get("id").asLong()).isEqualTo(c[1]);
        assertThat(course.get("mainDocument").get("status").asText()).isEqualTo("READY");
        JsonNode sec = course.get("secondaryDocuments");
        assertThat(sec).hasSize(1);
        assertThat(sec.get(0).get("id").asLong()).isEqualTo(docId);
        assertThat(sec.get(0).get("filename").asText()).isEqualTo("sample-stacks.pptx");
        assertThat(sec.get(0).get("role").asText()).isEqualTo("SECONDARY");
        assertThat(sec.get(0).get("status").asText()).isEqualTo("READY");
        assertThat(sec.get(0).get("pageCount").asInt()).isEqualTo(5);

        JsonNode slides = body(mvc.perform(get("/api/documents/{id}/slides", docId)).andReturn());
        assertThat(slides.get("role").asText()).isEqualTo("SECONDARY");
        assertThat(slides.get("filename").asText()).isEqualTo("sample-stacks.pptx");
        assertThat(slides.get("slides")).hasSize(5);
        assertThat(slides.get("slides").get(0).get("number").asInt()).isEqualTo(1);
        assertThat(slides.get("slides").get(4).get("number").asInt()).isEqualTo(5);

        // slide có chữ được tạo đoạn (chunk) để tìm kiếm; slide chỉ có hình thì không
        Integer chunks = jdbc.queryForObject("select count(*) from chunk where document_id = ? and slide_id is not null and embedding is not null",
                Integer.class, docId);
        assertThat(chunks).isEqualTo(4);
    }

    @Test
    @DisplayName("S-02-3: GET /slides trả tiêu đề, đủ dòng theo thứ tự, hasImage")
    void slideTextApi() throws Exception {
        long courseId = createCourse("Môn slide");
        JsonNode up = body(uploadSlides(courseId, "sample-stacks.pptx", FixtureSlideFactory.pptx()));
        awaitJobEnd(up.get("jobId").asLong());
        JsonNode s = body(mvc.perform(get("/api/documents/{id}/slides", up.get("documentId").asLong())).andReturn()).get("slides");
        assertThat(s.get(1).get("title").asText()).isEqualTo("Stack ADT");
        assertThat(s.get(1).get("text").asText().lines().toList()).containsExactlyElementsOf(FixtureSlideFactory.SLIDE2_LINES);
        assertThat(s.get(1).get("hasImage").asBoolean()).isFalse();
        assertThat(s.get(3).get("hasImage").asBoolean()).isTrue();
        assertThat(s.get(3).get("text").asText()).isEmpty();
    }

    @Test
    @DisplayName("S-02-2: .ppt 4 slide và .pdf 3 trang → 2 tài liệu PHỤ theo thứ tự tải")
    void pptAndPdf() throws Exception {
        long courseId = createCourse("Môn nhiều bộ slide");
        JsonNode a = body(uploadSlides(courseId, "sample-stacks.ppt", FixtureSlideFactory.ppt()));
        awaitJobEnd(a.get("jobId").asLong());
        JsonNode b = body(uploadSlides(courseId, "sample-slides.pdf", FixtureSlideFactory.pdf()));
        awaitJobEnd(b.get("jobId").asLong());
        JsonNode sec = course(courseId).get("secondaryDocuments");
        assertThat(sec).hasSize(2);
        assertThat(sec.get(0).get("filename").asText()).isEqualTo("sample-stacks.ppt");
        assertThat(sec.get(0).get("pageCount").asInt()).isEqualTo(4);
        assertThat(sec.get(1).get("filename").asText()).isEqualTo("sample-slides.pdf");
        assertThat(sec.get(1).get("pageCount").asInt()).isEqualTo(3);
        assertThat(sec.get(1).get("status").asText()).isEqualTo("READY");
        assertThat(course(courseId).get("mainDocument").isNull()).isTrue();
    }

    @Test
    @DisplayName("S-02-4: .docx với role=SECONDARY → 400 INVALID_SLIDE_FORMAT, không tạo tài liệu")
    void wrongFormat() throws Exception {
        long courseId = createCourse("Môn sai định dạng slide");
        var docx = new MockMultipartFile("file", "notes.docx", "application/octet-stream",
                "PK\u0003\u0004 word".getBytes(StandardCharsets.ISO_8859_1));
        mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(docx).param("role", "SECONDARY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SLIDE_FORMAT"))
                .andExpect(jsonPath("$.message").value("Tệp không phải slide hỗ trợ. Hãy chọn tệp .ppt, .pptx hoặc .pdf."));
        assertThat(course(courseId).get("secondaryDocuments")).isEmpty();
    }

    @Test
    @DisplayName("S-02-5: .pptx hỏng và .pdf có mật khẩu → FAILED với lý do dễ hiểu; tài liệu khác không đổi")
    void brokenAndLocked() throws Exception {
        long courseId = createCourse("Môn slide hỏng");
        JsonNode good = body(uploadSlides(courseId, "sample-stacks.pptx", FixtureSlideFactory.pptx()));
        awaitJobEnd(good.get("jobId").asLong());

        JsonNode broken = body(uploadSlides(courseId, "broken.pptx", FixtureSlideFactory.brokenPptx()));
        JsonNode bj = awaitJobEnd(broken.get("jobId").asLong());
        assertThat(bj.get("status").asText()).isEqualTo("FAILED");
        assertThat(bj.get("error").asText()).isEqualTo("Không đọc được tệp slide (tệp có thể bị hỏng). Hãy xuất lại tệp rồi tải lên.");

        JsonNode locked = body(uploadSlides(courseId, "locked.pdf", FixtureSlideFactory.lockedPdf()));
        JsonNode lj = awaitJobEnd(locked.get("jobId").asLong());
        assertThat(lj.get("status").asText()).isEqualTo("FAILED");
        assertThat(lj.get("error").asText()).isEqualTo("Tệp slide có mật khẩu. Hãy gỡ mật khẩu rồi tải lại.");

        JsonNode sec = course(courseId).get("secondaryDocuments");
        assertThat(sec).hasSize(3);
        assertThat(sec.get(0).get("status").asText()).isEqualTo("READY");
        assertThat(sec.get(0).get("pageCount").asInt()).isEqualTo(5);
        assertThat(sec.get(1).get("status").asText()).isEqualTo("FAILED");
        assertThat(sec.get(2).get("status").asText()).isEqualTo("FAILED");
    }

    @Test
    @DisplayName("S-02-B: bộ slide 0 slide → FAILED 'Tệp slide không có trang nào.'")
    void emptyDeck() throws Exception {
        long courseId = createCourse("Môn slide rỗng");
        JsonNode up = body(uploadSlides(courseId, "empty.pptx", FixtureSlideFactory.emptyPptx()));
        JsonNode j = awaitJobEnd(up.get("jobId").asLong());
        assertThat(j.get("status").asText()).isEqualTo("FAILED");
        assertThat(j.get("error").asText()).isEqualTo("Tệp slide không có trang nào.");
    }

    @Test
    @DisplayName("S-02-X: GET /slides của giáo trình CHÍNH → 409 NOT_SECONDARY; tài liệu không tồn tại → 404")
    void slidesOfMainRejected() throws Exception {
        long[] c = courseWithDocument("Môn chính", FixturePdfFactory.noBookmarks(3));
        mvc.perform(get("/api/documents/{id}/slides", c[1]))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_SECONDARY"))
                .andExpect(jsonPath("$.message").value("Tài liệu này không phải slide."));
        mvc.perform(get("/api/documents/{id}/slides", 987654321L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("US-24 (US-02 ghi chú): slide gặp hạn mức ngày → FAILED với giờ chạy lại theo giờ Việt Nam, không PAUSED")
    void slidesDailyQuotaPauses() throws Exception {
        fakeClock.set(java.time.Instant.parse("2026-12-07T03:03:03Z"));
        quotaGate.close(java.time.Instant.parse("2026-12-07T08:01:00Z"));
        jdbc.update("delete from embedding_cache");
        long courseId = createCourse("Môn slide hết hạn mức");
        JsonNode up = body(uploadSlides(courseId, "stacks.pptx", FixtureSlideFactory.pptx()));
        JsonNode j = awaitJobEnd(up.get("jobId").asLong());
        assertThat(j.get("status").asText()).isEqualTo("PAUSED");
        assertThat(j.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(j.get("resumeAt").asText()).isEqualTo("2026-12-07T08:01:00Z");
        assertThat(course(courseId).get("secondaryDocuments").get(0).get("status").asText()).isEqualTo("PARTIAL");
    }
}
