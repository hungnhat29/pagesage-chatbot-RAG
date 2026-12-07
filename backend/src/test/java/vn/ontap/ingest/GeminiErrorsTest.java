package vn.ontap.ingest;

import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.exception.TimeoutException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.ai.AiNotConfiguredException;
import vn.ontap.ingest.GeminiErrors.Kind;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

public class GeminiErrorsTest {

    static final long THRESHOLD = 300_000;

    /** JSON 429 thật của Gemini (log backend 2026-12-07), bọc như LangChain4j: RateLimitException(HttpException(429, body)). */
    static RuntimeException real429(String fixture) {
        String body = fixture(fixture);
        return new RateLimitException(body, new HttpException(429, body));
    }

    public static String fixture(String name) {
        try (InputStream in = GeminiErrorsTest.class.getResourceAsStream("/llm-fixtures/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("S-24-14: 429 quotaId PerDay + retryDelay 17815s → DAILY_QUOTA, chờ 17 815 000 ms")
    void dailyQuotaFromRealJson() {
        var c = GeminiErrors.classify(real429("gemini-429-daily.json"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.DAILY_QUOTA);
        assertThat(c.retryDelayMs()).isEqualTo(17_815_000L);
    }

    @Test
    @DisplayName("S-24-9: 429 theo phút với retryDelay 34s → RATE_LIMIT, chờ 34 000 ms")
    void perMinuteRetryDelay() {
        var c = GeminiErrors.classify(real429("gemini-429-minute.json"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.RATE_LIMIT);
        assertThat(c.retryDelayMs()).isEqualTo(34_000L);
    }

    @Test
    @DisplayName("S-24-9: không có retryDelay nhưng có \"Please retry in 1m5.5s\" → 65 500 ms")
    void pleaseRetryIn() {
        var c = GeminiErrors.classify(new RateLimitException("429 RESOURCE_EXHAUSTED. Please retry in 1m5.5s."), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.RATE_LIMIT);
        assertThat(c.retryDelayMs()).isEqualTo(65_500L);
    }

    @Test
    @DisplayName("S-24-9: Retry-After: 12 → 12 000 ms")
    void retryAfterHeader() {
        var c = GeminiErrors.classify(new HttpException(503, "Service Unavailable\nRetry-After: 12"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.TRANSIENT);
        assertThat(c.retryDelayMs()).isEqualTo(12_000L);
    }

    @Test
    @DisplayName("S-24-14: retryDelay > 300 s dù không có quotaId PerDay → DAILY_QUOTA")
    void longRetryDelayIsDaily() {
        var c = GeminiErrors.classify(new RateLimitException("{\"retryDelay\": \"3600s\"}"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.DAILY_QUOTA);
        assertThat(c.retryDelayMs()).isEqualTo(3_600_000L);
    }

    @Test
    @DisplayName("S-24-15: 429 trơn (không quotaId, không retryDelay) → RATE_LIMIT, retryDelay null")
    void plain429() {
        var c = GeminiErrors.classify(new RateLimitException("429 RESOURCE_EXHAUSTED"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.RATE_LIMIT);
        assertThat(c.retryDelayMs()).isNull();
    }

    @Test
    @DisplayName("S-24-12: 503/500/502/504, InternalServerException, timeout → TRANSIENT")
    void transientErrors() {
        assertThat(GeminiErrors.classify(new InternalServerException("503 UNAVAILABLE"), THRESHOLD).kind()).isEqualTo(Kind.TRANSIENT);
        for (int code : new int[]{408, 500, 502, 503, 504}) {
            assertThat(GeminiErrors.classify(new HttpException(code, "x"), THRESHOLD).kind()).as("%d", code).isEqualTo(Kind.TRANSIENT);
        }
        assertThat(GeminiErrors.classify(new TimeoutException("read timed out"), THRESHOLD).kind()).isEqualTo(Kind.TRANSIENT);
        assertThat(GeminiErrors.classify(new RuntimeException(new java.net.http.HttpTimeoutException("t")), THRESHOLD).kind())
                .isEqualTo(Kind.TRANSIENT);
    }

    @Test
    @DisplayName("S-24-10: 400 / InvalidRequestException → BAD_REQUEST, tóm tắt bắt đầu bằng \"400\"")
    void badRequest() {
        var c = GeminiErrors.classify(new InvalidRequestException("Request payload size exceeds the limit"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.BAD_REQUEST);
        assertThat(c.summary()).startsWith("400");
        assertThat(GeminiErrors.classify(new HttpException(400, "bad"), THRESHOLD).kind()).isEqualTo(Kind.BAD_REQUEST);
    }

    @Test
    @DisplayName("S-24-11: 401/403 / AuthenticationException → AUTH, tóm tắt bắt đầu bằng \"403\" hoặc \"401\"")
    void auth() {
        var c = GeminiErrors.classify(new AuthenticationException("403 PERMISSION_DENIED"), THRESHOLD);
        assertThat(c.kind()).isEqualTo(Kind.AUTH);
        assertThat(c.summary()).startsWith("403");
        assertThat(GeminiErrors.classify(new HttpException(401, "unauth"), THRESHOLD).summary()).startsWith("401");
        assertThat(GeminiErrors.classify(new HttpException(403, "denied"), THRESHOLD).kind()).isEqualTo(Kind.AUTH);
    }

    @Test
    @DisplayName("S-24-11: chưa cấu hình khóa → NOT_CONFIGURED; lỗi lạ → OTHER")
    void notConfiguredAndOther() {
        assertThat(GeminiErrors.classify(new AiNotConfiguredException(), THRESHOLD).kind()).isEqualTo(Kind.NOT_CONFIGURED);
        assertThat(GeminiErrors.classify(new IllegalStateException("boom"), THRESHOLD).kind()).isEqualTo(Kind.OTHER);
    }
}
