package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import vn.ontap.ai.AiNotConfiguredException;
import vn.ontap.support.FakeChatModel;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class QaContractTest extends IntegrationTest {

    static final Pattern CTX_ID = Pattern.compile("\\[#(\\d+)]");

    long courseA;
    long docA;
    long courseB;
    long docB;

    @BeforeAll
    void setUp() throws Exception {
        long[] a = courseWithDocument("QA môn A", FixturePdfFactory.goodrichLike());
        courseA = a[0];
        docA = a[1];
        long[] b = courseWithDocument("QA môn B", FixturePdfFactory.noBookmarks(25));
        courseB = b[0];
        docB = b[1];
    }

    private ResultActions ask(long courseId, String question) throws Exception {
        return mvc.perform(post("/api/courses/{id}/qa", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", question))));
    }

    static List<Long> contextIds(String userText) {
        List<Long> ids = new ArrayList<>();
        Matcher m = CTX_ID.matcher(userText);
        while (m.find()) ids.add(Long.parseLong(m.group(1)));
        return ids;
    }

    @Test
    @DisplayName("S-11-1: trả lời có trích dẫn [6.1, tr. 226] lấy từ metadata DB, không từ chữ mô hình")
    void answerWithCitationFromMetadata() throws Exception {
        fakeChat.respondWith(req -> {
            long first = contextIds(FakeChatModel.userText(req)).get(0);
            return "{\"answer\":\"Stack là cấu trúc LIFO [#" + first + "].\",\"chunkIds\":[" + first + "]}";
        });
        String question = "Stack là gì? A stack keeps objects so that the last object inserted is the first one removed. "
                + "This last in first out behaviour appears in browser history and in undo features of text editors.";
        JsonNode res = body(ask(courseA, question).andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).isEqualTo("Stack là cấu trúc LIFO [6.1, tr. 226].");
        JsonNode c = res.get("citations").get(0);
        assertThat(c.get("section").asText()).isEqualTo("6.1");
        assertThat(c.get("page").asInt()).isEqualTo(226);
        assertThat(c.get("role").asText()).isEqualTo("MAIN");
        assertThat(c.get("label").asText()).isEqualTo("[6.1, tr. 226]");
        Long sectionOfChunk = jdbc.queryForObject("""
                select count(*) from chunk c join section s on s.id=c.section_id where c.id=? and s.number='6.1'""",
                Long.class, c.get("chunkId").asLong());
        assertThat(sectionOfChunk).isEqualTo(1L);
    }

    @Test
    @DisplayName("S-11-2: ID đoạn không nằm trong các đoạn đã tìm bị loại khỏi citations và answer")
    void hallucinatedIdsDropped() throws Exception {
        fakeChat.respondWith(req -> {
            long first = contextIds(FakeChatModel.userText(req)).get(0);
            return "{\"answer\":\"Ý một [#" + first + "]. Ý bịa [#999999].\",\"chunkIds\":[" + first + ",999999]}";
        });
        JsonNode res = body(ask(courseA, "Stack và queue khác nhau thế nào?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("citations").size()).isEqualTo(1);
        assertThat(res.get("citations").get(0).get("chunkId").asLong()).isNotEqualTo(999999L);
        assertThat(res.get("answer").asText()).doesNotContain("999999").doesNotContain("[#");
    }

    @Test
    @DisplayName("S-11-3: ngữ cảnh gửi mô hình có đúng 5 đoạn của tài liệu MAIN môn A, đúng định dạng, prompt có phiên bản")
    void topFiveFromCourse() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Trả lời.\",\"chunkIds\":[]}");
        ask(courseA, "array based queue implementation").andExpect(status().isOk());
        String user = FakeChatModel.userText(fakeChat.lastRequest());
        List<Long> ids = contextIds(user);
        assertThat(ids).hasSize(5).doesNotHaveDuplicates();
        for (Long id : ids) {
            Long d = jdbc.queryForObject("select document_id from chunk where id=?", Long.class, id);
            assertThat(d).isEqualTo(docA);
        }
        assertThat(user).containsPattern("\\[#\\d+] \\[CHÍNH] \\([^,]+, tr\\. \\d+\\) ");
        assertThat(user).contains("array based queue implementation");
        String all = FakeChatModel.systemText(fakeChat.lastRequest()) + user;
        assertThat(all).contains("prompt: qa-answer v2"); // US-12: prompt tăng phiên bản
    }

    @Test
    @DisplayName("S-11-E: câu hỏi rỗng → 400 EMPTY_QUESTION")
    void emptyQuestion() throws Exception {
        ask(courseA, "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_QUESTION"))
                .andExpect(jsonPath("$.message").value("Bạn hãy nhập câu hỏi."));
        assertThat(fakeChat.calls()).isZero();
    }

    @Test
    @DisplayName("S-11-E: môn chưa có giáo trình READY → 409 NO_DOCUMENT")
    void noDocument() throws Exception {
        long empty = createCourse("QA môn trống");
        ask(empty, "Stack là gì?").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NO_DOCUMENT"))
                .andExpect(jsonPath("$.message").value(
                        "Môn này chưa có giáo trình đã xử lý xong. Hãy tải giáo trình trước khi hỏi."));
    }

    @Test
    @DisplayName("S-11-E: giáo trình READY nhưng 0 đoạn → không gọi mô hình, trả câu từ chối, citations rỗng")
    void noChunksNoModelCall() throws Exception {
        long[] blank = courseWithDocument("QA môn trang trắng", FixturePdfFactory.blankPages(3));
        JsonNode res = body(ask(blank[0], "Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).isEqualTo(
                "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.");
        assertThat(res.get("citations").size()).isZero();
        assertThat(fakeChat.calls()).isZero();
    }

    @Test
    @DisplayName("S-11-X: hết hạn mức → 429 QUOTA_EXCEEDED")
    void quota() throws Exception {
        fakeChat.failWith(new RateLimitException("429 RESOURCE_EXHAUSTED"));
        fakeFallback.failWith(new RateLimitException("429 RESOURCE_EXHAUSTED"));
        ask(courseA, "Stack là gì?").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("QUOTA_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé."));
    }

    @Test
    @DisplayName("S-11-X: thiếu khóa → 503 AI_NOT_CONFIGURED; lỗi khác → 502 AI_ERROR")
    void otherAiErrors() throws Exception {
        fakeChat.failWith(new AiNotConfiguredException());
        fakeFallback.failWith(new AiNotConfiguredException());
        ask(courseA, "Stack là gì?").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_NOT_CONFIGURED"))
                .andExpect(jsonPath("$.message").value("Chưa cấu hình khóa Gemini trên máy chủ."));
        fakeChat.failWith(new IllegalStateException("boom"));
        fakeFallback.failWith(new IllegalStateException("boom"));
        ask(courseA, "Stack là gì?").andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_ERROR"))
                .andExpect(jsonPath("$.message").value("Có lỗi khi tạo câu trả lời. Bạn thử lại sau ít phút."));
    }

    @Test
    @DisplayName("S-11-6: mô hình chính quá tải (503) → hỏi lại một lần bằng mô hình dự phòng, cùng ngữ cảnh, vẫn có trích dẫn")
    void fallbackWhenPrimaryOverloaded() throws Exception {
        fakeChat.failWith(new IllegalStateException("503 UNAVAILABLE: This model is currently experiencing high demand"));
        fakeFallback.respondWith(req -> {
            long first = contextIds(FakeChatModel.userText(req)).get(0);
            return "{\"answer\":\"Trả lời dự phòng [#" + first + "].\",\"chunkIds\":[" + first + "]}";
        });
        JsonNode res = body(ask(courseA, "Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("citations").size()).isEqualTo(1);
        assertThat(res.get("answer").asText()).startsWith("Trả lời dự phòng [").doesNotContain("[#");
        assertThat(fakeChat.calls()).isEqualTo(1);
        assertThat(fakeFallback.calls()).isEqualTo(1);
        assertThat(FakeChatModel.userText(fakeFallback.lastRequest())).isEqualTo(FakeChatModel.userText(fakeChat.lastRequest()));
    }

    @Test
    @DisplayName("S-11-6: mô hình chính trả lời được → không gọi mô hình dự phòng")
    void noFallbackWhenPrimaryWorks() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        ask(courseA, "Stack là gì?").andExpect(status().isOk());
        assertThat(fakeFallback.calls()).isZero();
    }

    @Test
    @DisplayName("S-11-6: chính hết hạn mức, dự phòng trả lời → 200")
    void fallbackOnQuota() throws Exception {
        fakeChat.failWith(new RateLimitException("429"));
        fakeFallback.respondWith(req -> "{\"answer\":\"Ok dự phòng.\",\"chunkIds\":[]}");
        ask(courseA, "Stack là gì?").andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Ok dự phòng."));
    }

    @Test
    @DisplayName("S-11-B: 1001 ký tự → 400 QUESTION_TOO_LONG; đúng 1000 ký tự → 200")
    void questionLength() throws Exception {
        ask(courseA, "s".repeat(1001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("QUESTION_TOO_LONG"))
                .andExpect(jsonPath("$.message").value("Câu hỏi dài quá 1000 ký tự. Bạn rút gọn giúp mình nhé."));
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        ask(courseA, "s".repeat(1000)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("S-11-B: mô hình không trả trích dẫn hợp lệ → 200, citations rỗng")
    void noValidCitation() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Câu trả lời không trích dẫn.\",\"chunkIds\":[123456789]}");
        JsonNode res = body(ask(courseA, "Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("citations").size()).isZero();
        assertThat(res.get("answer").asText()).isEqualTo("Câu trả lời không trích dẫn.");
    }

    @Test
    @DisplayName("S-01-X: hỏi trên môn không tồn tại → 404 COURSE_NOT_FOUND")
    void unknownCourse() throws Exception {
        ask(999_999_999L, "Stack là gì?").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }
}
