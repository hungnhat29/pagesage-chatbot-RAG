package vn.ontap.align;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AlignmentContractTest extends IntegrationTest {

    /** {courseId, mainDocId, slideDocId} — môn có giáo trình Goodrich-like + bộ 5 slide đối chiếu, cả hai READY. */
    private long[] courseWithSlides(String name) throws Exception {
        long[] c = courseWithDocument(name, FixturePdfFactory.goodrichLike());
        long slideDoc = uploadSlides(c[0], FixtureSlideFactory.alignmentDeck());
        return new long[]{c[0], c[1], slideDoc};
    }

    private long uploadSlides(long courseId, byte[] bytes) throws Exception {
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", bytes);
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn());
        JsonNode end = awaitJobEnd(up.get("jobId").asLong());
        if (!end.get("status").asText().equals("DONE")) throw new IllegalStateException("slides failed: " + end);
        return up.get("documentId").asLong();
    }

    private JsonNode runAlignment(long slideDoc, String mode) throws Exception {
        var req = post("/api/documents/{id}/alignments", slideDoc);
        if (mode != null) req.param("mode", mode);
        MvcResult r = mvc.perform(req).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(202);
        JsonNode end = awaitJobEnd(body(r).get("jobId").asLong());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        return end;
    }

    private JsonNode results(long slideDoc, String query) throws Exception {
        return body(mvc.perform(get("/api/documents/{id}/alignments" + (query == null ? "" : "?" + query), slideDoc)).andReturn());
    }

    private static JsonNode slide(JsonNode res, int number) {
        for (JsonNode s : res.get("slides")) if (s.get("number").asInt() == number) return s;
        throw new AssertionError("không có slide " + number + " trong " + res);
    }

    private void putReadingList(long courseId, String text) throws Exception {
        mvc.perform(put("/api/courses/{id}/reading-list", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text)))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("S-06-1: POST → 202 job tới DONE; GET trả DONE + 5 slide; GET lại vẫn vậy; không gọi mô hình chat")
    void runAndPersist() throws Exception {
        long[] c = courseWithSlides("Môn đối chiếu");
        runAlignment(c[2], null);
        JsonNode res = results(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("DONE");
        assertThat(res.get("mode").asText()).isEqualTo("hybrid");
        assertThat(res.get("progress").asInt()).isEqualTo(100);
        assertThat(res.get("filename").asText()).isEqualTo("2A-Stacks.pptx");
        assertThat(res.get("slides")).hasSize(5);
        assertThat(results(c[2], null).get("slides")).hasSize(5);
        assertThat(fakeChat.calls()).isZero();
    }

    @Test
    @DisplayName("S-06-2: slide 2 → tối đa 3 gợi ý khác mục, hạng 1 là 6.1 tr. 226; slide không nội dung → không gợi ý, nhãn null")
    void suggestions() throws Exception {
        long[] c = courseWithSlides("Môn gợi ý");
        runAlignment(c[2], null);
        JsonNode res = results(c[2], null);
        JsonNode s2 = slide(res, 2);
        assertThat(s2.get("content").asBoolean()).isTrue();
        assertThat(s2.get("title").asText()).isEqualTo("What is a stack?");
        JsonNode sug = s2.get("suggestions");
        assertThat(sug.size()).isBetween(1, 3);
        assertThat(sug.get(0).get("rank").asInt()).isEqualTo(1);
        assertThat(sug.get(0).get("number").asText()).isEqualTo("6.1");
        assertThat(sug.get(0).get("printedPage").asInt()).isEqualTo(226);
        assertThat(sug.get(0).get("title").asText()).isEqualTo("6.1 Stacks");
        List<String> numbers = new ArrayList<>();
        sug.forEach(x -> numbers.add(x.get("number").asText()));
        assertThat(numbers).doesNotHaveDuplicates();

        for (int n : new int[]{1, 4}) {
            JsonNode s = slide(res, n);
            assertThat(s.get("content").asBoolean()).as("slide " + n).isFalse();
            assertThat(s.get("suggestions")).isEmpty();
            assertThat(s.get("label").isNull()).isTrue();
        }
    }

    @Test
    @DisplayName("S-06-3: slide Kubernetes (cosine lớn nhất < 0,60) → NOT_IN_BOOK, không gợi ý")
    void notInBook() throws Exception {
        long[] c = courseWithSlides("Môn ngoài sách");
        runAlignment(c[2], null);
        JsonNode s3 = slide(results(c[2], null), 3);
        assertThat(s3.get("label").asText()).isEqualTo("NOT_IN_BOOK");
        assertThat(s3.get("suggestions")).isEmpty();
    }

    @Test
    @DisplayName("S-06-4: nhãn tính lúc đọc — chưa có danh sách → IN_BOOK; '3.1–3.4' → OUT_OF_LIST; '6.1' → IN_LIST, không job mới")
    void labelsFollowReadingList() throws Exception {
        long[] c = courseWithSlides("Môn nhãn phạm vi");
        runAlignment(c[2], null);
        assertThat(slide(results(c[2], null), 2).get("label").asText()).isEqualTo("IN_BOOK");
        putReadingList(c[0], "3.1–3.4");
        JsonNode r1 = results(c[2], null);
        assertThat(r1.get("readingList").asText()).isEqualTo("3.1–3.4");
        assertThat(slide(r1, 2).get("label").asText()).isEqualTo("OUT_OF_LIST");
        Integer jobsBefore = jdbc.queryForObject("select count(*) from job where document_id = ?", Integer.class, c[2]);
        putReadingList(c[0], "6.1");
        assertThat(slide(results(c[2], null), 2).get("label").asText()).isEqualTo("IN_LIST");
        Integer jobsAfter = jdbc.queryForObject("select count(*) from job where document_id = ?", Integer.class, c[2]);
        assertThat(jobsAfter).isEqualTo(jobsBefore);
    }

    @Test
    @DisplayName("S-06-6: lọc ?label=NOT_IN_BOOK chỉ trả slide có nhãn đó; nhãn lạ → 400 INVALID_LABEL")
    void filterByLabel() throws Exception {
        long[] c = courseWithSlides("Môn lọc nhãn");
        runAlignment(c[2], null);
        JsonNode res = results(c[2], "label=NOT_IN_BOOK");
        assertThat(res.get("slides")).hasSize(1);
        assertThat(res.get("slides").get(0).get("number").asInt()).isEqualTo(3);
        mvc.perform(get("/api/documents/{id}/alignments", c[2]).param("label", "WHATEVER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_LABEL"))
                .andExpect(jsonPath("$.message").value("Nhãn lọc không hợp lệ."));
    }

    @Test
    @DisplayName("S-06-7: mode=keyword lưu riêng, không ghi đè kết quả hybrid")
    void keywordModeSeparate() throws Exception {
        long[] c = courseWithSlides("Môn chế độ từ khóa");
        runAlignment(c[2], null);
        assertThat(results(c[2], "mode=keyword").get("status").asText()).isEqualTo("NONE");
        runAlignment(c[2], "keyword");
        JsonNode kw = results(c[2], "mode=keyword");
        assertThat(kw.get("mode").asText()).isEqualTo("keyword");
        assertThat(kw.get("status").asText()).isEqualTo("DONE");
        assertThat(slide(kw, 2).get("suggestions").get(0).get("number").asText()).isEqualTo("6.1");
        JsonNode hybrid = results(c[2], null);
        assertThat(hybrid.get("status").asText()).isEqualTo("DONE");
        assertThat(slide(hybrid, 3).get("label").asText()).isEqualTo("NOT_IN_BOOK");
    }

    @Test
    @DisplayName("S-06-E: chưa chạy → status NONE, slides rỗng")
    void notRunYet() throws Exception {
        long[] c = courseWithSlides("Môn chưa đối chiếu");
        JsonNode res = results(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("NONE");
        assertThat(res.get("jobId").isNull()).isTrue();
        assertThat(res.get("slides")).isEmpty();
    }

    @Test
    @DisplayName("S-06-X: giáo trình CHÍNH chưa READY → 409 NO_DOCUMENT; tài liệu CHÍNH → 409 NOT_SECONDARY; không tồn tại → 404")
    void preconditions() throws Exception {
        long courseId = createCourse("Môn chưa có giáo trình");
        long slideDoc = uploadSlides(courseId, FixtureSlideFactory.alignmentDeck());
        mvc.perform(post("/api/documents/{id}/alignments", slideDoc))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_DOCUMENT"))
                .andExpect(jsonPath("$.message").value("Môn chưa có giáo trình CHÍNH đã xử lý xong để đối chiếu."));

        long[] c = courseWithDocument("Môn có giáo trình", FixturePdfFactory.noBookmarks(3));
        mvc.perform(post("/api/documents/{id}/alignments", c[1]))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NOT_SECONDARY"));
        mvc.perform(post("/api/documents/{id}/alignments", 987654321L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
        mvc.perform(post("/api/documents/{id}/alignments", slideDoc).param("mode", "magic"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_MODE"));
    }

    @Test
    @DisplayName("S-06-X: bộ slide chưa READY → 409 SLIDES_NOT_READY")
    void slidesNotReady() throws Exception {
        long[] c = courseWithSlides("Môn slide chưa xong");
        jdbc.update("update document set status = 'PROCESSING' where id = ?", c[2]);
        mvc.perform(post("/api/documents/{id}/alignments", c[2]))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLIDES_NOT_READY"))
                .andExpect(jsonPath("$.message").value("Bộ slide chưa xử lý xong."));
    }

    @Test
    @DisplayName("S-06-B: đang có job đối chiếu cùng chế độ → 409 ALIGN_RUNNING; GET báo RUNNING, slides rỗng")
    void alreadyRunning() throws Exception {
        long[] c = courseWithSlides("Môn đang đối chiếu");
        jdbc.update("insert into job(document_id, type, status, progress, stage) values (?, 'ALIGN', 'RUNNING', 40, 'Đối chiếu')", c[2]);
        mvc.perform(post("/api/documents/{id}/alignments", c[2]))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALIGN_RUNNING"))
                .andExpect(jsonPath("$.message").value("Đang đối chiếu bộ slide này, bạn chờ chút nhé."));
        JsonNode res = results(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("RUNNING");
        assertThat(res.get("progress").asInt()).isEqualTo(40);
        assertThat(res.get("slides")).isEmpty();
        // job đối chiếu không làm đổi trạng thái tài liệu slide
        assertThat(jdbc.queryForObject("select status from document where id = ?", String.class, c[2])).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-06-X: job đối chiếu lỗi → GET trả FAILED + lý do, slides rỗng; POST chạy lại được")
    void failedJob() throws Exception {
        long[] c = courseWithSlides("Môn đối chiếu lỗi");
        jdbc.update("insert into job(document_id, type, status, progress, stage, error) values (?, 'ALIGN', 'FAILED', 40, 'Lỗi', ?)",
                c[2], "Có lỗi khi đối chiếu. Bạn bấm Chạy lại.");
        JsonNode res = results(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("FAILED");
        assertThat(res.get("error").asText()).isEqualTo("Có lỗi khi đối chiếu. Bạn bấm Chạy lại.");
        assertThat(res.get("slides")).isEmpty();
        runAlignment(c[2], null);
        assertThat(results(c[2], null).get("status").asText()).isEqualTo("DONE");
    }

    @Test
    @DisplayName("S-06-B: chạy lại sau khi xong → thay kết quả cũ, không nhân đôi")
    void rerunReplaces() throws Exception {
        long[] c = courseWithSlides("Môn chạy lại");
        runAlignment(c[2], null);
        runAlignment(c[2], null);
        JsonNode s2 = slide(results(c[2], null), 2);
        assertThat(s2.get("suggestions").size()).isBetween(1, 3);
        Integer rows = jdbc.queryForObject("""
                select count(*) from alignment a join slide_unit s on s.id = a.slide_id
                where s.document_id = ? and s.number = 2 and a.mode = 'hybrid'""", Integer.class, c[2]);
        assertThat(rows).isEqualTo(s2.get("suggestions").size());
    }
}
