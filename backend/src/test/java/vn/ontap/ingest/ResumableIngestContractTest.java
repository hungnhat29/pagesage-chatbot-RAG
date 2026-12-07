package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.ontap.job.ResumeScheduler;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-24: nạp bền, chạy tiếp được. Fixture {@code uniqueBook(tag, 60)} = 6 mục × 2 đoạn = 12 đoạn; lô 4 (application-test.yml)
 * → lô 1 = ord 0–3, lô 2 = ord 4–7, lô 3 = ord 8–11.
 */
class ResumableIngestContractTest extends IntegrationTest {

    static final Instant T0 = Instant.parse("2026-12-07T03:03:03Z");

    @Autowired ResumeScheduler resumeScheduler;

    record Up(long courseId, long documentId, long jobId) {}

    Up start(byte[] pdf) throws Exception {
        long courseId = createCourse("Môn " + tag());
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdf), false));
        return new Up(courseId, up.get("documentId").asLong(), up.get("jobId").asLong());
    }

    List<String> statuses(long doc) {
        return jdbc.queryForList("select embed_status from chunk where document_id=? order by ord", String.class, doc);
    }

    List<Integer> attempts(long doc) {
        return jdbc.queryForList("select embed_attempts from chunk where document_id=? order by ord", Integer.class, doc);
    }

    String docStatus(long doc) {
        return jdbc.queryForObject("select status from document where id=?", String.class, doc);
    }

    static void waitFor(CountDownLatch l) {
        try {
            if (!l.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("latch");
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("S-24-1: đoạn được lưu PENDING (embedding NULL, tsv có sẵn) trước khi gọi embedding; mục lục mở được; xong → DONE, attempts 1")
    void chunksSavedBeforeEmbedding() throws Exception {
        fakeEmbedding.block();
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 25));
        try {
            await().atMost(Duration.ofSeconds(30)).until(() -> job(up.jobId()).path("totalChunks").asInt() == 5);
            assertThat(statuses(up.documentId())).hasSize(5).containsOnly("PENDING");
            assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embedding is null and tsv is not null",
                    Integer.class, up.documentId())).isEqualTo(5);
            assertThat(attempts(up.documentId())).containsOnly(0);
            mvc.perform(get("/api/documents/{id}/toc", up.documentId())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.sections.length()").value(3));
        } finally {
            fakeEmbedding.release();
        }
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(statuses(up.documentId())).containsOnly("DONE");
        assertThat(attempts(up.documentId())).containsOnly(1);
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embedding is null", Integer.class,
                up.documentId())).isZero();
        assertThat(docStatus(up.documentId())).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-27: job trả embeddedChunks/totalChunks/failedChunks/waitReason/resumeAt/apiCalls; progress = 40 + 60·x/N; stage \"Đã tạo chỉ mục x/N đoạn\"")
    void extendedJobContract() throws Exception {
        CountDownLatch second = new CountDownLatch(1);
        CountDownLatch inSecond = new CountDownLatch(1);
        fakeEmbedding.script(texts -> {
            if (fakeEmbedding.calls() == 2) {
                inSecond.countDown();
                waitFor(second);
            }
            return null;
        });
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        waitFor(inSecond);
        JsonNode mid = job(up.jobId());
        second.countDown();
        assertThat(mid.get("status").asText()).isEqualTo("RUNNING");
        assertThat(mid.get("embeddedChunks").asInt()).isEqualTo(4);
        assertThat(mid.get("totalChunks").asInt()).isEqualTo(12);
        assertThat(mid.get("failedChunks").asInt()).isZero();
        assertThat(mid.get("progress").asInt()).isEqualTo(60);
        assertThat(mid.get("stage").asText()).isEqualTo("Đã tạo chỉ mục 4/12 đoạn");
        assertThat(mid.get("apiCalls").asInt()).isEqualTo(2);
        assertThat(mid.get("waitReason").isNull()).isTrue();
        assertThat(mid.get("resumeAt").isNull()).isTrue();

        List<Integer> embedded = new ArrayList<>();
        final JsonNode[] last = new JsonNode[1];
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(10)).until(() -> {
            last[0] = job(up.jobId());
            embedded.add(last[0].get("embeddedChunks").asInt());
            return last[0].get("status").asText().equals("DONE");
        });
        assertThat(embedded).isSorted();
        assertThat(last[0].get("embeddedChunks").asInt()).isEqualTo(12);
        assertThat(last[0].get("apiCalls").asInt()).isEqualTo(3);
        assertThat(last[0].get("progress").asInt()).isEqualTo(100);
        mvc.perform(get("/api/courses/{id}", up.courseId())).andExpect(jsonPath("$.mainDocument.status").value("READY"));
    }

    @Test
    @DisplayName("S-24-10: 400 cho lô chứa \"POISON\" → chia lô thành từng đoạn; đúng đoạn đó FAILED (attempts 2, lỗi \"400…\"); job DONE, tài liệu PARTIAL")
    void badRequestFailsOnlyThatChunk() throws Exception {
        fakeEmbedding.script(texts -> texts.stream().anyMatch(t -> t.contains("POISON"))
                ? new InvalidRequestException("400 INVALID_ARGUMENT: bad content") : null);
        // trang 11 → đoạn ord 2 (mục 2, nửa đầu)
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60, Map.of(11, "POISON")));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("failedChunks").asInt()).isEqualTo(1);
        assertThat(end.get("stage").asText()).isEqualTo("Xong — 1 đoạn chưa tạo được chỉ mục");
        List<String> st = statuses(up.documentId());
        assertThat(st.get(2)).isEqualTo("FAILED");
        assertThat(st.stream().filter("DONE"::equals).count()).isEqualTo(11);
        assertThat(attempts(up.documentId()).subList(0, 4)).containsExactly(2, 2, 2, 2);
        assertThat(jdbc.queryForObject("select embed_error from chunk where document_id=? and ord=2", String.class, up.documentId()))
                .startsWith("400");
        assertThat(docStatus(up.documentId())).isEqualTo("PARTIAL");
        // 1 lời gọi lô hỏng + 4 lời gọi từng đoạn + lô 2 + lô 3
        assertThat(fakeEmbedding.calls()).isEqualTo(7);
    }

    @Test
    @DisplayName("S-24-11: 403 ở lô 2 → đoạn lô 2 FAILED \"403…\", lô 3 PENDING chưa gọi; job FAILED với thông điệp khóa; tài liệu PARTIAL (v4); không thử lại lô 2")
    void authStopsJob() throws Exception {
        fakeEmbedding.script(texts -> fakeEmbedding.calls() == 2 ? new AuthenticationException("403 PERMISSION_DENIED") : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("FAILED");
        assertThat(end.get("error").asText())
                .isEqualTo("Gemini từ chối khóa API (401/403). Hãy kiểm tra GEMINI_API_KEY rồi bấm Chạy lại.");
        assertThat(statuses(up.documentId())).containsExactly(
                "DONE", "DONE", "DONE", "DONE", "FAILED", "FAILED", "FAILED", "FAILED",
                "PENDING", "PENDING", "PENDING", "PENDING");
        assertThat(jdbc.queryForObject("select embed_error from chunk where document_id=? and ord=4", String.class, up.documentId()))
                .startsWith("403");
        // US-24 v4 (theo US-25 R-25-1): job hỏng sau khi đã lưu đoạn → tài liệu vẫn dùng được (PARTIAL), không FAILED
        assertThat(docStatus(up.documentId())).isEqualTo("PARTIAL");
        assertThat(fakeEmbedding.calls()).isEqualTo(2);
    }

    @Test
    @DisplayName("S-24-3: lô 3 gặp 401 → FAILED; Chạy lại chỉ embed N − 8 đoạn còn thiếu, không đọc lại PDF, attempts 8 đoạn đầu giữ 1")
    void retryEmbedsOnlyMissing() throws Exception {
        fakeEmbedding.script(texts -> fakeEmbedding.calls() == 3 ? new AuthenticationException("401 UNAUTHENTICATED") : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("FAILED");
        List<Long> sectionIds = jdbc.queryForList("select id from section where document_id=? order by ord", Long.class, up.documentId());
        List<Long> chunkIds = jdbc.queryForList("select id from chunk where document_id=? order by ord", Long.class, up.documentId());
        List<String> firstEight = jdbc.queryForList("select text from chunk where document_id=? and ord < 8 order by ord",
                String.class, up.documentId());

        fakeEmbedding.reset();
        mvc.perform(post("/api/jobs/{id}/retry", up.jobId())).andExpect(status().isAccepted());
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");

        assertThat(fakeEmbedding.received()).hasSize(4).doesNotContainAnyElementsOf(firstEight);
        assertThat(jdbc.queryForList("select id from section where document_id=? order by ord", Long.class, up.documentId()))
                .isEqualTo(sectionIds);
        assertThat(jdbc.queryForList("select id from chunk where document_id=? order by ord", Long.class, up.documentId()))
                .isEqualTo(chunkIds);
        assertThat(attempts(up.documentId()).subList(0, 8)).containsOnly(1);
        assertThat(docStatus(up.documentId())).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-12: 503 liên tục 180 s (đồng hồ ảo) từ lô 2 → job không FAILED, waitReason OVERLOADED khi chờ, cuối cùng DONE + READY")
    void survivesSustained503() throws Exception {
        final Instant[] until = new Instant[1];
        List<String> seen = new ArrayList<>();
        final long[] jobId = new long[1];
        fakeEmbedding.script(texts -> {
            int call = fakeEmbedding.calls();
            if (call < 2) return null;
            if (until[0] == null) until[0] = fakeClock.now().plusSeconds(180);
            // chỉ ghi khi đang trong cửa sổ lỗi (job đang chờ thử lại), không ghi ở lời gọi lô 3 sau khi đã hết chờ
            if (call >= 3 && jobId[0] > 0 && fakeClock.now().isBefore(until[0])) {
                seen.add(jdbc.queryForObject("select wait_reason || '|' || stage from job where id=?", String.class, jobId[0]));
            }
            return fakeClock.now().isBefore(until[0]) ? new InternalServerException("503 UNAVAILABLE") : null;
        });
        long courseId = createCourse("Môn 503");
        JsonNode upJson = body(upload(courseId, pdf("book.pdf", FixturePdfFactory.uniqueBook(tag(), 60)), false));
        jobId[0] = upJson.get("jobId").asLong();
        JsonNode end = awaitJobEnd(jobId[0]);
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(docStatus(upJson.get("documentId").asLong())).isEqualTo("READY");
        long failures = fakeEmbedding.calls() - 3;
        assertThat(failures).isBetween(1L, 10L);
        assertThat(end.get("apiCalls").asInt()).isEqualTo(fakeEmbedding.calls());
        assertThat(seen).isNotEmpty().allSatisfy(s ->
                assertThat(s).matches("OVERLOADED\\|Gemini đang quá tải \\(503\\) — thử lại sau \\d+ giây"));
        System.out.printf("SO-DO S-24-12: 503 liên tục 180 s → DONE, apiCalls=%d (lỗi %d)%n", end.get("apiCalls").asInt(), failures);
    }

    @Test
    @DisplayName("S-24-13: 503 vô hạn → sau 15 phút ảo job PAUSED (OVERLOADED, resumeAt = now + 15 phút), tài liệu PARTIAL, error null")
    void sustainedOverloadPauses() throws Exception {
        fakeEmbedding.script(texts -> fakeEmbedding.calls() >= 2 ? new InternalServerException("503 UNAVAILABLE") : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        JsonNode end = awaitJobStatus(up.jobId(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("OVERLOADED");
        assertThat(end.get("error").isNull()).isTrue();
        Instant resumeAt = Instant.parse(end.get("resumeAt").asText());
        assertThat(Duration.between(fakeClock.now(), resumeAt).toSeconds()).isBetween(899L, 900L);
        assertThat(docStatus(up.documentId())).isEqualTo("PARTIAL");
    }

    /** Đưa tài liệu tới PAUSED vì hạn mức ngày ở lô 3 (đồng hồ T0, JSON 429 thật). */
    Up pausedByDailyQuota() throws Exception {
        fakeClock.set(T0);
        String body = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(texts -> fakeEmbedding.calls() >= 3 ? new RateLimitException(body) : null);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 60));
        assertThat(awaitJobStatus(up.jobId(), "PAUSED", "FAILED", "DONE").get("status").asText()).isEqualTo("PAUSED");
        return up;
    }

    @Test
    @DisplayName("S-24-14: 429 hạn mức ngày ở lô 3 → 1 lời gọi, PAUSED DAILY_QUOTA tới 08:00:58Z, PARTIAL, 8 DONE giữ nguyên, phần còn lại PENDING attempts ≤ 1")
    void dailyQuotaPauses() throws Exception {
        Up up = pausedByDailyQuota();
        JsonNode j = job(up.jobId());
        assertThat(j.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(j.get("resumeAt").asText()).isEqualTo("2026-12-07T08:00:58Z");
        assertThat(j.get("error").isNull()).isTrue();
        assertThat(j.get("stage").asText()).isEqualTo("Hết hạn mức ngày của Gemini — tự chạy tiếp lúc 15:01 07/12 (giờ Việt Nam)");
        assertThat(j.get("embeddedChunks").asInt()).isEqualTo(8);
        assertThat(fakeEmbedding.calls()).isEqualTo(3);
        assertThat(fakeClock.sleeps()).isEmpty();
        assertThat(docStatus(up.documentId())).isEqualTo("PARTIAL");
        List<String> st = statuses(up.documentId());
        assertThat(st.subList(0, 8)).containsOnly("DONE");
        assertThat(st.subList(8, 12)).containsOnly("PENDING");
        assertThat(attempts(up.documentId()).subList(8, 12)).allSatisfy(a -> assertThat(a).isLessThanOrEqualTo(1));
    }

    @Test
    @DisplayName("S-24-15: 429 trơn liên tiếp 8 lần → PAUSED DAILY_QUOTA tới 00:00 Pacific + 60 s = 2026-12-07T08:01:00Z")
    void eightPlain429Pause() throws Exception {
        fakeClock.set(T0);
        fakeEmbedding.failNext(1000, () -> new RateLimitException("429 RESOURCE_EXHAUSTED"));
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 25));
        JsonNode end = awaitJobStatus(up.jobId(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(end.get("resumeAt").asText()).isEqualTo("2026-12-07T08:01:00Z");
        assertThat(fakeEmbedding.calls()).isEqualTo(8);
    }

    @Test
    @DisplayName("S-24-16: cổng hạn mức đang đóng → tài liệu B đọc PDF, lưu đoạn rồi PAUSED cùng resumeAt, 0 lời gọi; mục lục B mở được")
    void sharedGateNoExtraCalls() throws Exception {
        pausedByDailyQuota();
        int callsBefore = fakeEmbedding.calls();
        Up b = start(FixturePdfFactory.uniqueBook(tag(), 25));
        JsonNode end = awaitJobStatus(b.jobId(), "PAUSED", "FAILED", "DONE");
        assertThat(end.get("status").asText()).isEqualTo("PAUSED");
        assertThat(end.get("waitReason").asText()).isEqualTo("DAILY_QUOTA");
        assertThat(end.get("resumeAt").asText()).isEqualTo("2026-12-07T08:00:58Z");
        assertThat(end.get("apiCalls").asInt()).isZero();
        assertThat(end.get("totalChunks").asInt()).isEqualTo(5);
        assertThat(fakeEmbedding.calls()).isEqualTo(callsBefore);
        mvc.perform(get("/api/documents/{id}/toc", b.documentId())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("S-24-17: ResumeScheduler.tick() trước giờ → không làm gì; qua giờ → PENDING → RUNNING → DONE, chỉ embed 4 đoạn còn thiếu")
    void schedulerResumes() throws Exception {
        Up up = pausedByDailyQuota();
        // cô lập: DB dùng chung giữa các test — job PAUSED do test khác để lại cũng sẽ được tick() chạy tiếp
        jdbc.update("update job set status='FAILED', wait_reason=null, resume_at=null where status='PAUSED' and id<>?", up.jobId());
        fakeEmbedding.reset();
        resumeScheduler.tick();
        assertThat(job(up.jobId()).get("status").asText()).isEqualTo("PAUSED");
        fakeClock.set(Instant.parse("2026-12-07T08:01:00Z"));
        resumeScheduler.tick();
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("waitReason").isNull()).isTrue();
        assertThat(end.get("resumeAt").isNull()).isTrue();
        assertThat(fakeEmbedding.received()).hasSize(4);
        assertThat(docStatus(up.documentId())).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-25: vector ‖v‖=3 → lưu ‖v‖=1 ± 1e-5 ở chunk và embedding_cache; vector toàn 0 → đoạn FAILED \"vector rỗng\", không vào cache")
    void normalisedBeforeSaving() throws Exception {
        fakeEmbedding.scale(3f);
        Up up = start(FixturePdfFactory.uniqueBook(tag(), 20, Map.of(1, "ZERO_VECTOR")));
        awaitJobEnd(up.jobId());
        List<Double> norms = jdbc.queryForList("""
                select sqrt((select sum(x*x) from unnest(embedding::real[]) x)) from chunk
                where document_id=? and embedding is not null""", Double.class, up.documentId());
        assertThat(norms).hasSize(3).allSatisfy(n -> assertThat(n).isCloseTo(1.0, within(1e-5)));
        List<Double> cacheNorms = jdbc.queryForList("""
                select sqrt((select sum(x*x) from unnest(ec.embedding::real[]) x)) from embedding_cache ec
                where ec.key in (select encode(sha256(convert_to('gemini-embedding-001|768|NONE|' || text, 'UTF8')), 'hex')
                                 from chunk where document_id=?)""", Double.class, up.documentId());
        assertThat(cacheNorms).hasSize(3).allSatisfy(n -> assertThat(n).isCloseTo(1.0, within(1e-5)));
        assertThat(statuses(up.documentId()).get(0)).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("select embed_error from chunk where document_id=? and ord=0", String.class, up.documentId()))
                .isEqualTo("vector rỗng");
    }

    @Test
    @DisplayName("S-24-E: PDF không có chữ → 0 đoạn, job DONE, tài liệu READY, totalChunks 0, apiCalls 0")
    void emptyDocument() throws Exception {
        Up up = start(FixturePdfFactory.blankPages(3));
        JsonNode end = awaitJobEnd(up.jobId());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("totalChunks").asInt()).isZero();
        assertThat(end.get("apiCalls").asInt()).isZero();
        assertThat(docStatus(up.documentId())).isEqualTo("READY");
    }

    @Test
    @DisplayName("S-24-B: thay giáo trình khi worker đang giữ lô → worker dừng không lỗi, không còn job RUNNING mồ côi, giáo trình mới READY")
    void replacedWhileEmbedding() throws Exception {
        fakeEmbedding.block();
        Up old = start(FixturePdfFactory.uniqueBook(tag(), 60));
        await().atMost(Duration.ofSeconds(30)).until(() -> fakeEmbedding.calls() == 0
                && job(old.jobId()).path("totalChunks").asInt() == 12);
        JsonNode up2 = body(upload(old.courseId(), pdf("new.pdf", FixturePdfFactory.uniqueBook(tag(), 25)), true));
        fakeEmbedding.release();
        JsonNode end = awaitJobEnd(up2.get("jobId").asLong());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(docStatus(up2.get("documentId").asLong())).isEqualTo("READY");
        assertThat(jdbc.queryForObject("select count(*) from document where id=?", Integer.class, old.documentId())).isZero();
        // cô lập: chỉ xét job của môn này + job cũ (test khác chèn sẵn job RUNNING giả vào DB dùng chung)
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject("""
                select count(*) from job where status='RUNNING'
                  and (id = ? or document_id in (select id from document where course_id = ?))""",
                Integer.class, old.jobId(), old.courseId()) == 0);
    }
}
