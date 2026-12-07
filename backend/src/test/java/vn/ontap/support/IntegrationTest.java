package vn.ontap.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.Map;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Lớp nền cho contract test: Spring context đầy đủ + Testcontainers pgvector + mô hình giả. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestSupportConfig.class)
public abstract class IntegrationTest {

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected FakeChatModel fakeChat;
    @Autowired @org.springframework.beans.factory.annotation.Qualifier("fallbackChatModel") protected FakeChatModel fakeFallback;
    @Autowired protected FakeEmbeddingModel fakeEmbedding;
    @Autowired @org.springframework.beans.factory.annotation.Qualifier("fallbackEmbeddingModel") protected FakeEmbeddingModel fakeEmbeddingFallback;
    @Autowired @org.springframework.beans.factory.annotation.Qualifier("rewriteChatModel") protected FakeChatModel fakeRewrite;
    @Autowired protected FakeClock fakeClock;
    @Autowired protected vn.ontap.ingest.QuotaGate quotaGate;

    @BeforeEach
    void resetFakes() {
        fakeChat.reset();
        fakeFallback.reset();
        fakeEmbedding.reset();
        fakeEmbeddingFallback.reset();
        fakeRewrite.reset();
        fakeRewrite.respondWith(req -> "");
        fakeClock.reset(java.time.Instant.now());
        quotaGate.open();
    }

    /** Chờ job tới một trong các trạng thái cho trước, trả JSON cuối. */
    protected JsonNode awaitJobStatus(long jobId, String... statuses) {
        final JsonNode[] last = new JsonNode[1];
        java.util.Set<String> want = java.util.Set.of(statuses);
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(50)).until(() -> {
            last[0] = job(jobId);
            return want.contains(last[0].path("status").asText());
        });
        return last[0];
    }

    /** Từ riêng cho mỗi lần gọi (chỉ chữ thường a–z) để fixture không trùng cache của test khác. */
    protected static String tag() {
        StringBuilder sb = new StringBuilder("zq");
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        for (int i = 0; i < 8; i++) sb.append((char) ('a' + r.nextInt(26)));
        return sb.toString();
    }

    protected JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsByteArray());
    }

    protected long createCourse(String name) throws Exception {
        MvcResult r = mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", name)))).andReturn();
        if (r.getResponse().getStatus() != 201) throw new IllegalStateException("createCourse " + r.getResponse().getStatus());
        return body(r).get("id").asLong();
    }

    protected MvcResult upload(long courseId, MockMultipartFile file, boolean replace) throws Exception {
        var req = multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "MAIN");
        if (replace) req.param("replace", "true");
        return mvc.perform(req).andReturn();
    }

    protected static MockMultipartFile pdf(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/pdf", bytes);
    }

    protected JsonNode job(long jobId) throws Exception {
        return body(mvc.perform(get("/api/jobs/{id}", jobId)).andReturn());
    }

    /** Chờ job tới trạng thái kết thúc (DONE hoặc FAILED), trả JSON cuối. */
    protected JsonNode awaitJobEnd(long jobId) {
        final JsonNode[] last = new JsonNode[1];
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(50)).until(() -> {
            last[0] = job(jobId);
            String s = last[0].path("status").asText();
            return s.equals("DONE") || s.equals("FAILED");
        });
        return last[0];
    }

    /** Tạo môn + tải tệp + chờ xử lý xong; trả {courseId, documentId, jobId}. */
    protected long[] courseWithDocument(String name, byte[] pdfBytes) throws Exception {
        long courseId = createCourse(name);
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdfBytes), false));
        long jobId = up.get("jobId").asLong();
        JsonNode end = awaitJobEnd(jobId);
        if (!end.get("status").asText().equals("DONE")) throw new IllegalStateException("job failed: " + end);
        return new long[]{courseId, up.get("documentId").asLong(), jobId};
    }
}
