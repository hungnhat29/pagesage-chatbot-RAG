package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import vn.ontap.support.FakeChatModel;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-25 R-25-10 (S-25-25): hỏi đáp nối tiếp có {@code history}; R-25-11 (S-25-27): hỏi trong phạm vi một mục
 * ({@code sectionId}).
 */
class QaChatContractTest extends IntegrationTest {

    static final String HISTORY_HEADER = "Hội thoại trước (chỉ để hiểu câu hỏi, không phải nguồn)";

    record Book(long courseId, long documentId) {}

    Book book() throws Exception {
        long[] c = courseWithDocument("QA trò chuyện " + tag(), FixturePdfFactory.goodrichLike());
        return new Book(c[0], c[1]);
    }

    ResultActions ask(long courseId, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/courses/{id}/qa", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    static Map<String, Object> turn(String q, String a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("question", q);
        m.put("answer", a);
        return m;
    }

    static String allText(ChatRequest req) {
        return FakeChatModel.systemText(req) + "\n" + FakeChatModel.userText(req);
    }

    /** Mô hình trả lời trích đoạn đầu của ngữ cảnh. */
    void answerCitingFirst() {
        fakeChat.respondWith(req -> {
            long id = QaPartialIndexContractTest.contextIds(FakeChatModel.userText(req)).get(0);
            return "{\"answer\":\"Queue là cấu trúc FIFO [#" + id + "].\",\"chunkIds\":[" + id + "]}";
        });
    }

    List<Long> subtree(long documentId, String number) {
        return jdbc.queryForList("""
                select c.id from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and (s.number = ? or s.number like ? || '.%') order by c.ord""",
                Long.class, documentId, number, number);
    }

    long sectionId(long documentId, String number) {
        return jdbc.queryForObject("select id from section where document_id = ? and number = ?", Long.class, documentId, number);
    }

    @Test
    @DisplayName("S-25-25: có history → prompt viết lại qa-rewrite-followup chứa lượt trước + câu hỏi tiếp; prompt trả lời qa-answer-chat có khối hội thoại trước; trích đoạn không tìm được ở lượt này bị loại")
    void followUpUsesHistory() throws Exception {
        Book b = book();
        fakeRewrite.respondWith(req -> "What is a queue?");
        List<Long> sentIds = new ArrayList<>();
        long notRetrieved = jdbc.queryForObject("select max(id) from chunk where document_id = ?", Long.class, b.documentId());
        fakeChat.respondWith(req -> {
            List<Long> ids = QaPartialIndexContractTest.contextIds(FakeChatModel.userText(req));
            sentIds.addAll(ids);
            long ok = ids.get(0);
            long bad = ids.contains(notRetrieved) ? 987654321L : notRetrieved;
            return "{\"answer\":\"Queue là cấu trúc FIFO [#" + ok + "]. Stack là LIFO [#" + bad + "].\",\"chunkIds\":["
                    + ok + "," + bad + "]}";
        });
        JsonNode res = body(ask(b.courseId(), Map.of("question", "Còn queue thì sao?",
                "history", List.of(turn("Stack là gì?", "Stack là cấu trúc LIFO [6.1, tr. 226].")))).andExpect(status().isOk()).andReturn());

        String rewrite = allText(fakeRewrite.lastRequest());
        assertThat(rewrite).contains("prompt: qa-rewrite-followup").contains("Stack là gì?").contains("Còn queue thì sao?");
        String answer = FakeChatModel.userText(fakeChat.lastRequest());
        assertThat(answer).contains("prompt: qa-answer-chat").contains(HISTORY_HEADER)
                .contains("Stack là gì?").contains("Stack là cấu trúc LIFO [6.1, tr. 226].").contains("Còn queue thì sao?");
        assertThat(res.get("answer").asText()).contains("Queue là cấu trúc FIFO").doesNotContain("Stack là LIFO");
        assertThat(res.get("citations")).hasSize(1);
        assertThat(res.get("citations").get(0).get("chunkId").asLong()).isEqualTo(sentIds.get(0));
    }

    @Test
    @DisplayName("S-25-25: 5 lượt history → chỉ 3 lượt cuối vào prompt; câu trả lời 3.000 ký tự cắt còn 1.500")
    void historyIsTrimmed() throws Exception {
        Book b = book();
        fakeRewrite.respondWith(req -> "What is a queue?");
        answerCitingFirst();
        List<Map<String, Object>> history = new ArrayList<>();
        for (int i = 1; i <= 4; i++) history.add(turn("Câu-hỏi-số-" + i, "Trả-lời-số-" + i));
        history.add(turn("Câu-hỏi-số-5", "Z".repeat(3000)));
        ask(b.courseId(), Map.of("question", "Còn queue thì sao?", "history", history)).andExpect(status().isOk());
        for (ChatRequest req : List.of(fakeRewrite.lastRequest(), fakeChat.lastRequest())) {
            String text = allText(req);
            assertThat(text).doesNotContain("Câu-hỏi-số-1").doesNotContain("Câu-hỏi-số-2")
                    .contains("Câu-hỏi-số-3").contains("Câu-hỏi-số-4").contains("Câu-hỏi-số-5")
                    .contains("Z".repeat(1500)).doesNotContain("Z".repeat(1501));
        }
    }

    @Test
    @DisplayName("S-25-25: history không phải mảng → 400 INVALID_HISTORY")
    void invalidHistory() throws Exception {
        Book b = book();
        for (String bad : List.of("\"abc\"", "{\"question\":\"x\"}", "42")) {
            mvc.perform(post("/api/courses/{id}/qa", b.courseId()).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"question\":\"Còn queue thì sao?\",\"history\":" + bad + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_HISTORY"))
                    .andExpect(jsonPath("$.message").value("Lịch sử hỏi đáp không hợp lệ."));
        }
        assertThat(fakeChat.calls()).isZero();
    }

    @Test
    @DisplayName("S-25-25: không có history → prompt như US-12 (qa-rewrite, qa-answer), không có khối hội thoại")
    void singleQuestionUnchanged() throws Exception {
        Book b = book();
        fakeRewrite.respondWith(req -> "What is a stack?");
        answerCitingFirst();
        ask(b.courseId(), Map.of("question", "Stack là gì?")).andExpect(status().isOk());
        assertThat(allText(fakeRewrite.lastRequest())).contains("prompt: qa-rewrite v").doesNotContain("qa-rewrite-followup");
        String answer = FakeChatModel.userText(fakeChat.lastRequest());
        assertThat(answer).contains("prompt: qa-answer v").doesNotContain("qa-answer-chat").doesNotContain(HISTORY_HEADER)
                .doesNotContain("Câu hỏi về mục");
    }

    @Test
    @DisplayName("S-25-27: sectionId 6.1 → ngữ cảnh chỉ đoạn của 6.1 và 6.1.x, đủ min(6, số đoạn), không slide; dòng 'Câu hỏi về mục'; không từ chối tầng 1")
    void scopedToSection() throws Exception {
        Book b = book();
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", b.courseId()).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        List<Long> slideChunks = jdbc.queryForList("select id from chunk where document_id = ?", Long.class,
                up.get("documentId").asLong());

        List<Long> s61 = subtree(b.documentId(), "6.1");
        long s61Id = sectionId(b.documentId(), "6.1");
        // câu hỏi không liên quan, vector âm → cosine ≤ 0 với mọi đoạn: không phạm vi thì bị từ chối tầng 1
        fakeRewrite.respondWith(req -> "main idea of this section");
        fakeEmbedding.queryVector(t -> fakeEmbedding.negativeVector());
        answerCitingFirst();

        JsonNode res = body(ask(b.courseId(), Map.of("question", "Ý chính của mục này là gì?", "sectionId", s61Id))
                .andExpect(status().isOk()).andReturn());
        String prompt = FakeChatModel.userText(fakeChat.lastRequest());
        List<Long> ctx = QaPartialIndexContractTest.contextIds(prompt);
        assertThat(ctx).hasSize(Math.min(6, s61.size())).allMatch(s61::contains).noneMatch(slideChunks::contains);
        assertThat(prompt).contains("Câu hỏi về mục 6.1 Stacks (tr. 226)");
        assertThat(res.get("citations")).hasSize(1);
        assertThat(res.get("citations").get(0).get("section").asText()).matches("6\\.1(\\..+)?");
    }

    @Test
    @DisplayName("S-25-27: sectionId + history → vẫn giữ phạm vi mục, có cả khối hội thoại")
    void scopedFollowUp() throws Exception {
        Book b = book();
        List<Long> s61 = subtree(b.documentId(), "6.1");
        fakeRewrite.respondWith(req -> "What about queues?");
        answerCitingFirst();
        ask(b.courseId(), Map.of("question", "Còn ví dụ thì sao?", "sectionId", sectionId(b.documentId(), "6.1"),
                "history", List.of(turn("Ý chính của mục này là gì?", "Stack là LIFO [6.1, tr. 226].")))).andExpect(status().isOk());
        String prompt = FakeChatModel.userText(fakeChat.lastRequest());
        assertThat(prompt).contains(HISTORY_HEADER).contains("Câu hỏi về mục 6.1 Stacks (tr. 226)");
        assertThat(QaPartialIndexContractTest.contextIds(prompt)).isNotEmpty().allMatch(s61::contains);
        assertThat(allText(fakeRewrite.lastRequest())).contains("6.1");
    }

    @Test
    @DisplayName("S-25-27: sectionId thuộc giáo trình môn khác → 400 SECTION_NOT_IN_COURSE")
    void sectionOfOtherCourse() throws Exception {
        Book b = book();
        Book other = book();
        ask(b.courseId(), Map.of("question", "Ý chính của mục này là gì?", "sectionId", sectionId(other.documentId(), "6.1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SECTION_NOT_IN_COURSE"))
                .andExpect(jsonPath("$.message").value("Mục này không thuộc giáo trình của môn."));
        assertThat(fakeChat.calls()).isZero();
    }
}
