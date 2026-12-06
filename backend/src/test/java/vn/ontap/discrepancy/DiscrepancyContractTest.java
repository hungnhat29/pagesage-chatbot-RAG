package vn.ontap.discrepancy;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.model.chat.request.ChatRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FakeChatModel;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DiscrepancyContractTest extends IntegrationTest {

    static final Pattern CLAIM = Pattern.compile("^Khẳng định (\\d+): (.*)$", Pattern.MULTILINE);
    static final Pattern CHUNK = Pattern.compile("^\\[#(\\d+)] \\(([^)]*)\\) (.*)$", Pattern.MULTILINE);
    static final String QUOTE_61 = "the last object inserted is the first one removed";

    // ---------- mô hình giả ----------

    /** Tách khẳng định: 1 khẳng định/slide, slideQuote = câu đầu của phần thân slide (nguyên văn). */
    static String extract(ChatRequest req) {
        String user = FakeChatModel.userText(req);
        if (user.contains("Kubernetes")) {
            return "{\"claims\":[{\"textVi\":\"HPA co giãn bản sao\",\"textEn\":\"Horizontal pod autoscaler scales replicas from cluster metrics\","
                    + "\"slideQuote\":\"Horizontal pod autoscaler scales replicas from cluster metrics\"}]}";
        }
        if (user.contains("What is a stack?")) {
            return "{\"claims\":[{\"textVi\":\"Stack lấy ra phần tử vào trước tiên (FIFO)\","
                    + "\"textEn\":\"A stack keeps objects so that the first object inserted is the first one removed\","
                    + "\"slideQuote\":\"A stack keeps objects so that the last object inserted is the first one removed\"}]}";
        }
        return "{\"claims\":[{\"textVi\":\"Hàng đợi có enqueue và dequeue\",\"textEn\":\"The structure supports enqueue dequeue operations\","
                + "\"slideQuote\":\"không có trong slide\"}]}";
    }

    record Block(int claim, String textEn, List<long[]> chunkIds, List<String> where, List<String> texts) {}

    static List<Block> blocks(String user) {
        List<Block> out = new ArrayList<>();
        Matcher c = CLAIM.matcher(user);
        List<int[]> starts = new ArrayList<>();
        List<String> en = new ArrayList<>();
        while (c.find()) {
            starts.add(new int[]{Integer.parseInt(c.group(1)), c.start()});
            en.add(c.group(2));
        }
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1)[1] : user.length();
            String part = user.substring(starts.get(i)[1], end);
            Matcher m = CHUNK.matcher(part);
            List<long[]> ids = new ArrayList<>();
            List<String> where = new ArrayList<>();
            List<String> texts = new ArrayList<>();
            while (m.find()) {
                ids.add(new long[]{Long.parseLong(m.group(1))});
                where.add(m.group(2));
                texts.add(m.group(3));
            }
            out.add(new Block(starts.get(i)[0], en.get(i), ids, where, texts));
        }
        return out;
    }

    /** Chấm: khẳng định FIFO → CONFLICT trích câu thật ở 6.1; Kubernetes → NOT_FOUND; còn lại → CONSISTENT trích 6 từ đầu đoạn 1. */
    static String judge(ChatRequest req, boolean fabricate) {
        StringBuilder sb = new StringBuilder("{\"verdicts\":[");
        List<Block> bs = blocks(FakeChatModel.userText(req));
        for (int i = 0; i < bs.size(); i++) {
            Block b = bs.get(i);
            if (i > 0) sb.append(',');
            if (b.textEn().contains("first object inserted")) {
                int k = b.where().indexOf("6.1, tr. 226");
                long id = k >= 0 ? b.chunkIds().get(k)[0] : b.chunkIds().get(0)[0];
                String q = fabricate ? "pop returns minus one on an empty stack" : QUOTE_61;
                sb.append("{\"claim\":").append(b.claim()).append(",\"label\":\"CONFLICT\",\"chunkId\":").append(id)
                        .append(",\"bookQuote\":\"").append(q).append("\",\"explanationVi\":\"Sách nói LIFO, slide nói FIFO.\"}");
            } else if (b.textEn().contains("autoscaler")) {
                sb.append("{\"claim\":").append(b.claim()).append(",\"label\":\"NOT_FOUND\",\"chunkId\":null,\"bookQuote\":null,"
                        + "\"explanationVi\":\"Sách không nói về Kubernetes.\"}");
            } else {
                String words = String.join(" ", List.of(b.texts().get(0).split("\\s+")).subList(0, 6));
                sb.append("{\"claim\":").append(b.claim()).append(",\"label\":\"CONSISTENT\",\"chunkId\":").append(b.chunkIds().get(0)[0])
                        .append(",\"bookQuote\":\"").append(words.replace("\"", "")).append("\",\"explanationVi\":\"Khớp.\"}");
            }
        }
        return sb.append("]}").toString();
    }

    static Function<ChatRequest, String> fake(boolean fabricate) {
        return req -> FakeChatModel.systemText(req).contains("discrepancy-extract") ? extract(req) : judge(req, fabricate);
    }

    // ---------- tiện ích ----------

    /** Mỗi test bắt đầu với cache rỗng (cache dùng chung DB giữa các test cùng Spring context). */
    @org.junit.jupiter.api.BeforeEach
    void clearCache() {
        jdbc.update("delete from llm_cache");
    }

    long[] course(String name) throws Exception {
        long[] c = courseWithDocument(name, FixturePdfFactory.goodrichLike());
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", c[0]).file(file).param("role", "SECONDARY")).andReturn());
        awaitJobEnd(up.get("jobId").asLong());
        return new long[]{c[0], c[1], up.get("documentId").asLong()};
    }

    JsonNode run(long deck) throws Exception {
        MvcResult r = mvc.perform(post("/api/documents/{id}/discrepancies", deck)).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(202);
        return awaitJobEnd(body(r).get("jobId").asLong());
    }

    JsonNode list(long deck, String query) throws Exception {
        return body(mvc.perform(get("/api/documents/{id}/discrepancies" + (query == null ? "" : "?" + query), deck)).andReturn());
    }

    static JsonNode item(JsonNode res, int slide) {
        for (JsonNode i : res.get("items")) if (i.get("slideNumber").asInt() == slide) return i;
        throw new AssertionError("không có slide " + slide + ": " + res);
    }

    int chatCalls() { return fakeChat.calls() + fakeFallback.calls(); }

    // ---------- scenario ----------

    @Test
    @DisplayName("S-08-1: ước lượng = 2 × 3 slide nội dung = 6 lượt; rà xong → đã có sẵn 6, cần 0")
    void estimate() throws Exception {
        long[] c = course("Lệch ước lượng");
        fakeChat.respondWith(fake(false));
        mvc.perform(get("/api/documents/{id}/discrepancies/estimate", c[2])).andExpect(status().isOk())
                .andExpect(jsonPath("$.contentSlides").value(3)).andExpect(jsonPath("$.calls").value(6))
                .andExpect(jsonPath("$.cachedCalls").value(0)).andExpect(jsonPath("$.callsNeeded").value(6));
        assertThat(run(c[2]).get("status").asText()).isEqualTo("DONE");
        mvc.perform(get("/api/documents/{id}/discrepancies/estimate", c[2]))
                .andExpect(jsonPath("$.cachedCalls").value(6)).andExpect(jsonPath("$.callsNeeded").value(0));
    }

    @Test
    @DisplayName("S-08-1: slide tách ra 0 khẳng định thì không cần lượt chấm — rà xong ước lượng cần 0 lượt (kiểm thật phát hiện)")
    void estimateWithEmptySlide() throws Exception {
        long[] c = course("Lệch ước lượng rỗng");
        Function<ChatRequest, String> base = fake(false);
        fakeChat.respondWith(req -> FakeChatModel.systemText(req).contains("discrepancy-extract")
                && FakeChatModel.userText(req).contains("Kubernetes") ? "{\"claims\":[]}" : base.apply(req));
        run(c[2]);
        assertThat(chatCalls()).isEqualTo(5);
        mvc.perform(get("/api/documents/{id}/discrepancies/estimate", c[2]))
                .andExpect(jsonPath("$.cachedCalls").value(6)).andExpect(jsonPath("$.callsNeeded").value(0));
    }

    @Test
    @DisplayName("S-08-2 / S-08-8: rà lần 2 không gọi mô hình; yêu cầu chấm có ≤ 3 đoạn CHÍNH mỗi khẳng định, prompt có phiên bản; slide không nội dung không được gửi")
    void cacheAndContext() throws Exception {
        long[] c = course("Lệch cache");
        List<ChatRequest> judged = new ArrayList<>();
        fakeChat.respondWith(req -> {
            if (FakeChatModel.systemText(req).contains("discrepancy-judge")) judged.add(req);
            return fake(false).apply(req);
        });
        run(c[2]);
        assertThat(chatCalls()).isEqualTo(6);
        assertThat(judged).hasSize(3);
        for (ChatRequest r : judged) {
            String all = FakeChatModel.systemText(r) + FakeChatModel.userText(r);
            assertThat(all).contains("prompt: discrepancy-judge v2");
            for (Block b : blocks(FakeChatModel.userText(r))) {
                assertThat(b.chunkIds().size()).isBetween(1, 3);
                assertThat(b.where()).allSatisfy(w -> assertThat(w).matches(".+, tr\\. \\d+"));
            }
        }
        JsonNode first = list(c[2], "label=CONFLICT");
        run(c[2]);
        assertThat(chatCalls()).isEqualTo(6);
        assertThat(list(c[2], "label=CONFLICT").get("items").get(0).get("bookQuote").asText())
                .isEqualTo(first.get("items").get(0).get("bookQuote").asText());
    }

    @Test
    @DisplayName("S-08-3: Lệch sách có câu trích nguyên văn + mục + trang, trạng thái PENDING")
    void conflictWithQuote() throws Exception {
        long[] c = course("Lệch có trích");
        fakeChat.respondWith(fake(false));
        run(c[2]);
        JsonNode res = list(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("DONE");
        JsonNode s2 = item(res, 2);
        assertThat(s2.get("label").asText()).isEqualTo("CONFLICT");
        assertThat(s2.get("bookQuote").asText()).isEqualTo(QUOTE_61);
        assertThat(s2.get("section").asText()).isEqualTo("6.1");
        assertThat(s2.get("page").asInt()).isEqualTo(226);
        assertThat(s2.get("status").asText()).isEqualTo("PENDING");
        assertThat(s2.get("slideTitle").asText()).isEqualTo("What is a stack?");
        assertThat(s2.get("slideQuote").asText()).isEqualTo("A stack keeps objects so that the last object inserted is the first one removed");
        assertThat(item(res, 3).get("label").asText()).isEqualTo("NOT_FOUND");
        assertThat(item(res, 5).get("label").asText()).isEqualTo("CONSISTENT");
        assertThat(item(res, 5).get("slideQuote").isNull()).isTrue(); // slideQuote không nguyên văn → bỏ
        assertThat(res.get("counts").get("CONFLICT").asInt()).isEqualTo(1);
        assertThat(res.get("counts").get("NOT_FOUND").asInt()).isEqualTo(1);
        assertThat(res.get("counts").get("CONSISTENT").asInt()).isEqualTo(1);
        assertThat(res.get("counts").get("pending").asInt()).isEqualTo(2);
    }

    @Test
    @DisplayName("S-08-4: câu trích bịa → hạ NOT_FOUND, không câu trích, không trang")
    void fabricatedQuoteDowngraded() throws Exception {
        long[] c = course("Lệch trích bịa");
        fakeChat.respondWith(fake(true));
        run(c[2]);
        JsonNode s2 = item(list(c[2], null), 2);
        assertThat(s2.get("label").asText()).isEqualTo("NOT_FOUND");
        assertThat(s2.get("bookQuote").isNull()).isTrue();
        assertThat(s2.get("page").isNull()).isTrue();
    }

    @Test
    @DisplayName("S-08-6: xác nhận theo sách / bác bỏ lưu được và còn sau khi rà lại; trạng thái lạ → 400; id lạ → 404")
    void decisionsPersist() throws Exception {
        long[] c = course("Lệch quyết định");
        fakeChat.respondWith(fake(false));
        run(c[2]);
        JsonNode res = list(c[2], null);
        long conflict = item(res, 2).get("id").asLong();
        long nf = item(res, 3).get("id").asLong();
        mvc.perform(patch("/api/discrepancies/{id}", conflict).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "CONFIRMED", "follow", "BOOK"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED")).andExpect(jsonPath("$.follow").value("BOOK"));
        mvc.perform(patch("/api/discrepancies/{id}", nf).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("status", "REJECTED")))).andExpect(status().isOk())
                .andExpect(jsonPath("$.follow").doesNotExist());
        run(c[2]);
        JsonNode again = list(c[2], null);
        assertThat(item(again, 2).get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(item(again, 2).get("follow").asText()).isEqualTo("BOOK");
        assertThat(item(again, 3).get("status").asText()).isEqualTo("REJECTED");
        assertThat(again.get("counts").get("pending").asInt()).isZero();
        mvc.perform(patch("/api/discrepancies/{id}", conflict).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "MAYBE"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_STATUS"))
                .andExpect(jsonPath("$.message").value("Trạng thái không hợp lệ."));
        mvc.perform(patch("/api/discrepancies/{id}", 987654321L).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("status", "REJECTED"))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CLAIM_NOT_FOUND"));
    }

    @Test
    @DisplayName("S-08-7: lọc ?label=CONFLICT; counts là của cả bộ; nhãn lạ → 400 INVALID_LABEL")
    void filter() throws Exception {
        long[] c = course("Lệch lọc");
        fakeChat.respondWith(fake(false));
        run(c[2]);
        JsonNode res = list(c[2], "label=CONFLICT");
        assertThat(res.get("items")).hasSize(1);
        assertThat(res.get("counts").get("CONSISTENT").asInt()).isEqualTo(1);
        mvc.perform(get("/api/documents/{id}/discrepancies", c[2]).param("label", "XYZ"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_LABEL"));
    }

    @Test
    @DisplayName("S-08-E: chưa rà → NONE, items rỗng")
    void notRun() throws Exception {
        long[] c = course("Lệch chưa rà");
        JsonNode res = list(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("NONE");
        assertThat(res.get("items")).isEmpty();
        assertThat(res.get("counts").get("pending").asInt()).isZero();
    }

    @Test
    @DisplayName("S-08-X: CHÍNH chưa READY → 409 NO_DOCUMENT; tài liệu CHÍNH → 409 NOT_SECONDARY; đang chạy → 409 DISCREPANCY_RUNNING")
    void preconditions() throws Exception {
        long courseId = createCourse("Lệch thiếu sách");
        var file = new MockMultipartFile("file", "s.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn());
        awaitJobEnd(up.get("jobId").asLong());
        mvc.perform(post("/api/documents/{id}/discrepancies", up.get("documentId").asLong()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NO_DOCUMENT"))
                .andExpect(jsonPath("$.message").value("Môn chưa có giáo trình CHÍNH đã xử lý xong để rà soát."));
        long[] c = course("Lệch điều kiện");
        mvc.perform(post("/api/documents/{id}/discrepancies", c[1]))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_SECONDARY"));
        jdbc.update("insert into job(document_id, type, status, progress, stage) values (?, 'DISCREPANCY', 'RUNNING', 30, 'Rà soát')", c[2]);
        mvc.perform(post("/api/documents/{id}/discrepancies", c[2]))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DISCREPANCY_RUNNING"))
                .andExpect(jsonPath("$.message").value("Đang rà soát bộ slide này, bạn chờ chút nhé."));
        JsonNode res = list(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("RUNNING");
        assertThat(jdbc.queryForObject("select status from document where id = ?", String.class, c[2])).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-08-X: hết hạn mức → job FAILED với thông điệp hạn mức; GET báo FAILED + lý do")
    void quota() throws Exception {
        long[] c = course("Lệch hạn mức");
        fakeChat.failWith(new RateLimitException("429"));
        fakeFallback.failWith(new RateLimitException("429"));
        JsonNode job = run(c[2]);
        assertThat(job.get("status").asText()).isEqualTo("FAILED");
        assertThat(job.get("error").asText()).isEqualTo("Hết hạn mức Gemini. Phần đã rà được giữ lại — bạn bấm Rà soát lại sau để làm tiếp.");
        JsonNode res = list(c[2], null);
        assertThat(res.get("status").asText()).isEqualTo("FAILED");
        assertThat(res.get("error").asText()).startsWith("Hết hạn mức Gemini.");
    }

    @Test
    @DisplayName("S-08-X: 429 hai lần rồi thông → chờ-thử-lại, job vẫn DONE đủ 3 khẳng định")
    void transientQuotaRetried() throws Exception {
        long[] c = course("Lệch hạn mức tạm");
        java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();
        Function<ChatRequest, String> ok = fake(false);
        fakeChat.respondWith(req -> {
            if (n.incrementAndGet() <= 2) throw new RateLimitException("429");
            return ok.apply(req);
        });
        fakeFallback.failWith(new RateLimitException("429"));
        assertThat(run(c[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(list(c[2], null).get("items")).hasSize(3);
    }

    @Test
    @DisplayName("S-08-B: > 3 khẳng định giữ 3; JSON hỏng ở một slide không làm hỏng job; khẳng định rỗng bị bỏ")
    void bounds() throws Exception {
        long[] c = course("Lệch biên");
        fakeChat.respondWith(req -> {
            String sys = FakeChatModel.systemText(req);
            String user = FakeChatModel.userText(req);
            if (sys.contains("discrepancy-extract")) {
                if (user.contains("Kubernetes")) return "không phải JSON {";
                if (user.contains("What is a stack?")) {
                    StringBuilder sb = new StringBuilder("{\"claims\":[");
                    for (int i = 1; i <= 5; i++) sb.append(i > 1 ? "," : "").append("{\"textVi\":\"k").append(i)
                            .append("\",\"textEn\":\"stack claim number ").append(i).append("\",\"slideQuote\":null}");
                    return sb.append(",{\"textVi\":\"\",\"textEn\":\"\"}]}").toString();
                }
                return "{\"claims\":[]}";
            }
            return judge(req, false);
        });
        assertThat(run(c[2]).get("status").asText()).isEqualTo("DONE");
        JsonNode res = list(c[2], null);
        assertThat(res.get("items")).hasSize(3);
        assertThat(res.get("items")).allSatisfy(i -> assertThat(i.get("slideNumber").asInt()).isEqualTo(2));
    }
}
