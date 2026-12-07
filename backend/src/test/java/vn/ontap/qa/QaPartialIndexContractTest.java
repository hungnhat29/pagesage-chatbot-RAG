package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import vn.ontap.ingest.GeminiErrorsTest;
import vn.ontap.support.FakeChatModel;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-25 R-25-2 (S-25-3..7): hỏi đáp khi giáo trình chưa đủ vector — nhánh vector trên đoạn đã có vector, nhánh từ khóa trên
 * mọi đoạn; tầng 1 không từ chối khi có kết quả từ khóa; không embed câu hỏi khi 0 % hoặc cổng hạn mức đóng; lỗi embedding
 * → chỉ từ khóa; {@code indexNote}.
 * <p>Vector câu hỏi giả có mọi thành phần âm → cosine ≤ 0 với mọi đoạn, tức dưới ngưỡng tầng 1 của profile test (0,05).
 */
class QaPartialIndexContractTest extends IntegrationTest {

    static final Pattern CTX_ID = Pattern.compile("\\[#(\\d+)]");
    static final String QUERY = "What is a stack? " + FixturePdfFactory.STACK_INTRO;

    record Book(long courseId, long documentId, List<Long> s61) {}

    /** Giáo trình goodrichLike READY rồi chuyển về PARTIAL: đoạn có vector giữ theo {@code keepVector}. */
    Book partialBook(java.util.function.BiPredicate<Integer, Long> keepVector) throws Exception {
        long[] c = courseWithDocument("QA thiếu vector " + tag(), FixturePdfFactory.goodrichLike());
        long doc = c[1];
        List<Long> s61 = jdbc.queryForList("""
                select c.id from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and (s.number = '6.1' or s.number like '6.1.%') order by c.ord""", Long.class, doc);
        record Row(long id, int ord) {}
        for (Row r : jdbc.query("select id, ord from chunk where document_id = ?", (rs, i) -> new Row(rs.getLong(1), rs.getInt(2)), doc)) {
            if (!keepVector.test(r.ord(), r.id())) {
                jdbc.update("update chunk set embedding = null, embed_status = 'PENDING', embed_model = null where id = ?", r.id());
            }
        }
        jdbc.update("update document set status = 'PARTIAL' where id = ?", doc);
        jdbc.update("update job set status = 'PAUSED', wait_reason = 'DAILY_QUOTA', resume_at = '2099-01-01' where document_id = ?", doc);
        return new Book(c[0], doc, s61);
    }

    int percent(long doc) {
        return jdbc.queryForObject("""
                select (100 * count(*) filter (where embed_status = 'DONE') / count(*))::int from chunk
                where document_id = ? and embed_status <> 'SKIPPED'""", Integer.class, doc);
    }

    ResultActions ask(long courseId, String question) throws Exception {
        return mvc.perform(post("/api/courses/{id}/qa", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", question))));
    }

    static List<Long> contextIds(String userText) {
        List<Long> ids = new java.util.ArrayList<>();
        Matcher m = CTX_ID.matcher(userText);
        while (m.find()) ids.add(Long.parseLong(m.group(1)));
        return ids;
    }

    /** Mô hình trả lời trích đoạn 6.1 đầu tiên có trong ngữ cảnh (không có thì đoạn đầu). */
    void answerCiting(List<Long> s61) {
        fakeRewrite.respondWith(req -> QUERY);
        fakeChat.respondWith(req -> {
            List<Long> ids = contextIds(FakeChatModel.userText(req));
            long id = ids.stream().filter(s61::contains).findFirst().orElse(ids.get(0));
            return "{\"answer\":\"Stack là cấu trúc LIFO [#" + id + "].\",\"chunkIds\":[" + id + "]}";
        });
    }

    static void cites61(JsonNode res) {
        assertThat(res.get("citations")).isNotEmpty();
        // mục 6.1 gồm các tiểu mục 6.1.x (nhánh từ khóa chuẩn hóa độ dài có thể xếp 6.1.1 trên đoạn mở đầu 6.1)
        assertThat(res.get("citations").get(0).get("section").asText()).matches("6\\.1(\\..+)?");
    }

    @Test
    @DisplayName("S-25-3: 0 % vector → chỉ từ khóa, trích 6.1, indexNote (0%), không gọi embedding câu hỏi")
    void noVectors() throws Exception {
        Book b = partialBook((ord, id) -> false);
        answerCiting(b.s61());
        JsonNode res = body(ask(b.courseId(), "Stack là gì?").andExpect(status().isOk()).andReturn());
        cites61(res);
        assertThat(res.get("indexNote").asText()).isEqualTo("Đang hoàn tất chỉ mục (0%) — kết quả có thể chưa đầy đủ");
        assertThat(fakeEmbedding.queryCalls()).isZero();
        assertThat(fakeEmbedding.calls()).isZero();
    }

    @Test
    @DisplayName("S-25-4: độ phủ một phần, cosine < ngưỡng → không từ chối nhờ từ khóa; ngữ cảnh có đoạn 6.1 chưa có vector; indexNote (x%)")
    void partialKeywordRescuesTier1() throws Exception {
        Book b = partialBook((ord, id) -> ord % 2 == 0 && !isS61(id));
        int pct = percent(b.documentId());
        assertThat(pct).isBetween(30, 60);
        answerCiting(b.s61());
        fakeEmbedding.queryVector(t -> fakeEmbedding.negativeVector());
        JsonNode res = body(ask(b.courseId(), "Stack là gì?").andExpect(status().isOk()).andReturn());
        cites61(res);
        assertThat(res.get("indexNote").asText()).isEqualTo("Đang hoàn tất chỉ mục (" + pct + "%) — kết quả có thể chưa đầy đủ");
        assertThat(fakeEmbedding.queryCalls()).isEqualTo(1);
        List<Long> ctx = contextIds(FakeChatModel.userText(fakeChat.lastRequest()));
        assertThat(ctx).anyMatch(b.s61()::contains);
        assertThat(jdbc.queryForObject("select embedding is null from chunk where id = ?", Boolean.class, b.s61().get(0))).isTrue();
    }

    private boolean isS61(long id) {
        return jdbc.queryForObject("""
                select exists (select 1 from chunk c join section s on s.id = c.section_id
                        where c.id = ? and (s.number = '6.1' or s.number like '6.1.%'))""",
                Boolean.class, id);
    }

    @Test
    @DisplayName("S-25-5: độ phủ một phần, không có kết quả từ khóa → câu từ chối chuẩn, citations rỗng, có indexNote, không gọi mô hình trả lời")
    void partialNoKeywordRefuses() throws Exception {
        Book b = partialBook((ord, id) -> ord % 2 == 0);
        fakeRewrite.respondWith(req -> "beef pho recipe");
        fakeEmbedding.queryVector(t -> fakeEmbedding.negativeVector());
        JsonNode res = body(ask(b.courseId(), "Công thức nấu phở bò?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).startsWith("Mình không thấy nội dung này trong tài liệu của môn.");
        assertThat(res.get("citations")).isEmpty();
        assertThat(res.get("indexNote").asText()).contains("(" + percent(b.documentId()) + "%)");
        assertThat(fakeChat.calls()).isZero();
    }

    @Test
    @DisplayName("S-25-6: (a) embedding câu hỏi 429 hạn mức ngày, (b) cổng hạn mức đóng → 200 + trích 6.1 + indexNote; (b) không gọi embedding; READY thì lỗi như cũ")
    void embeddingErrorFallsBackToKeyword() throws Exception {
        Book b = partialBook((ord, id) -> ord % 2 == 0);
        answerCiting(b.s61());
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.failQueries(() -> new RateLimitException(daily));
        JsonNode a = body(ask(b.courseId(), "Stack là gì?").andExpect(status().isOk()).andReturn());
        cites61(a);
        assertThat(a.get("indexNote").isNull()).isFalse();

        fakeEmbedding.failQueries(null);
        int before = fakeEmbedding.queryCalls();
        fakeClock.set(Instant.parse("2026-12-07T03:03:03Z"));
        quotaGate.close(Instant.parse("2026-12-07T08:01:00Z"));
        JsonNode bb = body(ask(b.courseId(), "Stack là gì?").andExpect(status().isOk()).andReturn());
        cites61(bb);
        assertThat(bb.get("indexNote").isNull()).isFalse();
        assertThat(fakeEmbedding.queryCalls()).isEqualTo(before);
        quotaGate.open();

        long[] ready = courseWithDocument("QA đủ vector " + tag(), FixturePdfFactory.goodrichLike());
        fakeEmbedding.failQueries(() -> new RateLimitException(daily));
        ask(ready[0], "Stack là gì?").andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("S-25-7: READY (100 %) → tầng 1 từ chối khi cosine < ngưỡng như US-12, indexNote null")
    void readyUnchanged() throws Exception {
        long[] ready = courseWithDocument("QA READY " + tag(), FixturePdfFactory.goodrichLike());
        fakeRewrite.respondWith(req -> QUERY);
        fakeEmbedding.queryVector(t -> fakeEmbedding.negativeVector());
        JsonNode res = body(ask(ready[0], "Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(res.get("answer").asText()).startsWith("Mình không thấy nội dung này trong tài liệu của môn.");
        assertThat(res.get("indexNote").isNull()).isTrue();
        assertThat(fakeChat.calls()).isZero();

        fakeEmbedding.queryVector(null);
        fakeChat.respondWith(req -> {
            long id = contextIds(FakeChatModel.userText(req)).get(0);
            return "{\"answer\":\"Stack là LIFO [#" + id + "].\",\"chunkIds\":[" + id + "]}";
        });
        JsonNode ok = body(ask(ready[0], "Stack là gì?").andExpect(status().isOk()).andReturn());
        assertThat(ok.get("citations")).isNotEmpty();
        assertThat(ok.get("indexNote").isNull()).isTrue();
    }
}
