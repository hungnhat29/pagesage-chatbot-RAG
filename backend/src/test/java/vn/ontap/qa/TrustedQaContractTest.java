package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeAll;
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
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.junit.jupiter.api.TestInstance(org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS)
class TrustedQaContractTest extends IntegrationTest {

    static final Pattern LINE = Pattern.compile("^\\[#(\\d+)] \\[(CHÍNH|PHỤ)] \\(([^)]*)\\)", Pattern.MULTILINE);
    static final String NOT_FOUND =
            "Mình không thấy nội dung này trong tài liệu của môn. Bạn thử hỏi cách khác hoặc kiểm tra lại giáo trình.";

    long course;
    long mainDoc;
    long slideDoc;
    long chunk61;

    @BeforeAll
    void setUp() throws Exception {
        long[] c = courseWithDocument("QA tin được", FixturePdfFactory.goodrichLike());
        course = c[0];
        mainDoc = c[1];
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", course).file(file).param("role", "SECONDARY")).andReturn());
        awaitJobEnd(up.get("jobId").asLong());
        slideDoc = up.get("documentId").asLong();
        chunk61 = jdbc.queryForObject("""
                select c.id from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and s.number = '6.1' order by c.ord limit 1""", Long.class, mainDoc);
    }

    private ResultActions ask(String question) throws Exception {
        return mvc.perform(post("/api/courses/{id}/qa", course).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", question))));
    }

    record CtxLine(long id, String role, String where) {}

    static List<CtxLine> context(String userText) {
        List<CtxLine> out = new ArrayList<>();
        Matcher m = LINE.matcher(userText);
        while (m.find()) out.add(new CtxLine(Long.parseLong(m.group(1)), m.group(2), m.group(3)));
        return out;
    }

    @Test
    @DisplayName("S-12-1: câu hỏi được viết lại sang tiếng Anh; tìm bằng câu đã viết lại (6.1 đứng đầu); mô hình trả lời nhận câu gốc")
    void rewriteThenSearch() throws Exception {
        fakeRewrite.respondWith(req -> FakeChatModel.userText(req).contains("Ngăn xếp hoạt động thế nào?") ? FixturePdfFactory.STACK_INTRO : "");
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        ask("Ngăn xếp hoạt động thế nào?").andExpect(status().isOk());

        String rewritePrompt = FakeChatModel.systemText(fakeRewrite.lastRequest()) + FakeChatModel.userText(fakeRewrite.lastRequest());
        assertThat(rewritePrompt).contains("prompt: qa-rewrite v2").contains("Ngăn xếp hoạt động thế nào?");
        String answerUser = FakeChatModel.userText(fakeChat.lastRequest());
        List<CtxLine> ctx = context(answerUser);
        assertThat(ctx.get(0).id()).isEqualTo(chunk61);
        assertThat(answerUser).contains("Ngăn xếp hoạt động thế nào?");
    }

    @Test
    @DisplayName("S-12-2: viết lại lỗi → dùng câu gốc, câu hỏi vẫn thành công; mô hình trả lời gọi đúng 1 lần")
    void rewriteFailureFallsBackToOriginal() throws Exception {
        fakeRewrite.failWith(new IllegalStateException("503 overloaded"));
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        ask("Stack là gì?").andExpect(status().isOk());
        assertThat(fakeChat.calls()).isEqualTo(1);
    }

    @Test
    @DisplayName("S-12-X: viết lại gặp hết hạn mức (429) → câu hỏi vẫn thành công bằng câu gốc, không trả QUOTA_EXCEEDED")
    void rewriteQuotaDoesNotFailQuestion() throws Exception {
        fakeRewrite.failWith(new dev.langchain4j.exception.RateLimitException("429 RESOURCE_EXHAUSTED"));
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        ask("Stack là gì?").andExpect(status().isOk());
        assertThat(fakeChat.calls()).isEqualTo(1);
    }

    @Test
    @DisplayName("S-12-X: mô hình trả lời hết hạn mức → 429 QUOTA_EXCEEDED, thông điệp không lộ lỗi kỹ thuật")
    void answerQuotaFriendly() throws Exception {
        fakeChat.failWith(new dev.langchain4j.exception.RateLimitException("429 RESOURCE_EXHAUSTED quota metric generativelanguage"));
        fakeFallback.failWith(new dev.langchain4j.exception.RateLimitException("429"));
        JsonNode err = body(ask("Stack là gì?").andExpect(status().isTooManyRequests()).andReturn());
        assertThat(err.get("code").asText()).isEqualTo("QUOTA_EXCEEDED");
        assertThat(err.get("message").asText()).isEqualTo("Hôm nay đã dùng hết lượt hỏi. Bạn quay lại sau nhé.")
                .doesNotContain("429").doesNotContain("Exception").doesNotContain("RESOURCE_EXHAUSTED");
    }

    @Test
    @DisplayName("S-12-E: môn không có slide → ngữ cảnh chỉ 5 đoạn CHÍNH")
    void noSlidesOnlyMain() throws Exception {
        long[] other = courseWithDocument("QA không slide", FixturePdfFactory.goodrichLike());
        fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
        mvc.perform(post("/api/courses/{id}/qa", other[0]).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", "What is a stack?")))).andExpect(status().isOk());
        assertThat(context(FakeChatModel.userText(fakeChat.lastRequest())))
                .hasSize(5).allSatisfy(l -> assertThat(l.role()).isEqualTo("CHÍNH"));
    }

    @Test
    @DisplayName("S-12-3: câu có trích dẫn không hợp lệ bị bỏ khỏi câu trả lời (qua API)")
    void postCheckViaApi() throws Exception {
        fakeChat.respondWith(req -> {
            long first = context(FakeChatModel.userText(req)).get(0).id();
            return "{\"answer\":\"Stack là LIFO [#" + first + "]. Queue là FIFO [#999999]. Tóm lại nên ôn kỹ.\",\"chunkIds\":[" + first + ",999999]}";
        });
        JsonNode res = body(ask("Stack là gì?").andExpect(status().isOk()).andReturn());
        String label = res.get("citations").get(0).get("label").asText();
        assertThat(res.get("answer").asText()).isEqualTo("Stack là LIFO " + label + ". Tóm lại nên ôn kỹ.");
        assertThat(res.get("citations")).hasSize(1);
    }

    @Test
    @DisplayName("S-12-4: ngữ cảnh 5 đoạn CHÍNH rồi 1–2 đoạn PHỤ; prompt v2 có quy tắc 'Slide nói khác'; trích dẫn slide có nhãn PHỤ")
    void secondaryContextAndCitation() throws Exception {
        fakeChat.respondWith(req -> {
            List<CtxLine> ctx = context(FakeChatModel.userText(req));
            long main = ctx.get(0).id();
            long slide = ctx.stream().filter(l -> l.role().equals("PHỤ")).findFirst().orElseThrow().id();
            return "{\"answer\":\"Sách nói thế này [#" + main + "]. Slide nói khác: xem slide [#" + slide + "].\",\"chunkIds\":[" + main + "," + slide + "]}";
        });
        JsonNode res = body(ask("What is a stack?").andExpect(status().isOk()).andReturn());

        List<CtxLine> ctx = context(FakeChatModel.userText(fakeChat.lastRequest()));
        assertThat(ctx.subList(0, 5)).allSatisfy(l -> assertThat(l.role()).isEqualTo("CHÍNH"));
        List<CtxLine> sec = ctx.subList(5, ctx.size());
        assertThat(sec.size()).isBetween(1, 2);
        assertThat(sec).allSatisfy(l -> assertThat(l.where()).matches("2A-Stacks, slide \\d+"));
        assertThat(FakeChatModel.systemText(fakeChat.lastRequest())).contains("prompt: qa-system v2").contains("Slide nói khác");

        JsonNode slideCit = res.get("citations").get(1);
        assertThat(slideCit.get("role").asText()).isEqualTo("SECONDARY");
        assertThat(slideCit.get("section").asText()).isEqualTo("2A-Stacks");
        int n = slideCit.get("page").asInt();
        assertThat(slideCit.get("label").asText()).isEqualTo("[2A-Stacks, slide " + n + "]");
        assertThat(res.get("answer").asText()).contains("[2A-Stacks, slide " + n + "]").doesNotContain("[#");

        JsonNode chunk = body(mvc.perform(get("/api/chunks/{id}", slideCit.get("chunkId").asLong())).andReturn());
        assertThat(chunk.get("role").asText()).isEqualTo("SECONDARY");
        assertThat(chunk.get("section").asText()).isEqualTo("2A-Stacks");
        assertThat(chunk.get("page").asInt()).isEqualTo(n);
        assertThat(chunk.get("sectionTitle").asText()).isNotBlank();
    }

    @Test
    @DisplayName("S-12-5: câu ngoài môn (cosine thấp, không khớp từ khóa) → từ chối, KHÔNG gọi mô hình trả lời")
    void tierOneRefusal() throws Exception {
        JsonNode res = body(ask("Kubernetes horizontal pod autoscaler").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).isEqualTo(NOT_FOUND);
        assertThat(res.get("citations")).isEmpty();
        assertThat(fakeChat.calls()).isZero();
        assertThat(fakeFallback.calls()).isZero();
    }

    @Test
    @DisplayName("S-12-6: mô hình báo không thấy → chuẩn hóa thành câu từ chối, citations rỗng")
    void tierTwoRefusal() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Mình không thấy nội dung này trong tài liệu.\",\"chunkIds\":[]}");
        JsonNode res = body(ask("Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).isEqualTo(NOT_FOUND);
        assertThat(res.get("citations")).isEmpty();
    }

    @Test
    @DisplayName("S-12-B: mọi câu đều trích dẫn không hợp lệ → câu từ chối chuẩn")
    void allInvalid() throws Exception {
        fakeChat.respondWith(req -> "{\"answer\":\"Bịa ra [#999999].\",\"chunkIds\":[999999]}");
        JsonNode res = body(ask("Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).isEqualTo(NOT_FOUND);
        assertThat(res.get("citations")).isEmpty();
    }

    @Test
    @DisplayName("S-12-B: bộ slide chưa READY → ngữ cảnh không có đoạn PHỤ")
    void noSecondaryWhenNotReady() throws Exception {
        jdbc.update("update document set status = 'PROCESSING' where id = ?", slideDoc);
        try {
            fakeChat.respondWith(req -> "{\"answer\":\"Ok.\",\"chunkIds\":[]}");
            ask("What is a stack?").andExpect(status().isOk());
            assertThat(context(FakeChatModel.userText(fakeChat.lastRequest())))
                    .hasSize(5).allSatisfy(l -> assertThat(l.role()).isEqualTo("CHÍNH"));
        } finally {
            jdbc.update("update document set status = 'READY' where id = ?", slideDoc);
        }
    }
}
