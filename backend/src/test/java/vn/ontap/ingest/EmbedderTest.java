package vn.ontap.ingest;

import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.ai.AiNotConfiguredException;
import vn.ontap.support.FakeClock;
import vn.ontap.support.FakeEmbeddingModel;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** Embedder với đồng hồ giả: thử lại, tạm dừng, cổng hạn mức, chuẩn hóa (US-24). */
class EmbedderTest {

    static final Instant T0 = Instant.parse("2026-12-07T03:03:03Z");

    static EmbeddingProperties props() {
        return new EmbeddingProperties(100, 27_000, 90, 2_000, 60_000, 0.2, 8, 300, 900_000,
                "America/Los_Angeles", "Asia/Ho_Chi_Minh", 10, 60_000);
    }

    FakeClock clock;
    FakeEmbeddingModel model;
    QuotaGate gate;
    Embedder embedder;
    List<String> events;
    Embedder.Listener listener;

    @BeforeEach
    void setUp() {
        clock = new FakeClock(T0);
        model = new FakeEmbeddingModel(768);
        gate = new QuotaGate();
        embedder = new Embedder(model, props(), clock, gate, new Random(1));
        events = new ArrayList<>();
        listener = new Embedder.Listener() {
            @Override public void apiCall() { events.add("call"); }
            @Override public void waiting(WaitReason reason, long seconds) { events.add(reason + ":" + seconds); }
        };
    }

    List<float[]> embed(String... texts) throws InterruptedException {
        return embedder.embedAll(List.of(texts), List.of(texts).stream().map(t -> t.split(" ").length).toList(), listener);
    }

    @Test
    @DisplayName("S-24-9: 429 theo phút có retryDelay 34s → chờ max(backoff, 34 s) = 34 s rồi thử lại thành công")
    void honoursRetryDelay() throws Exception {
        String body = GeminiErrorsTest.fixture("gemini-429-minute.json");
        model.failNext(1, () -> new RateLimitException(body));
        List<float[]> v = embed("stack push pop");
        assertThat(v).hasSize(1);
        assertThat(clock.sleeps()).containsExactly(34_000L);
        assertThat(events).containsExactly("call", "RATE_LIMIT:34", "call");
    }

    @Test
    @DisplayName("S-24-12: 503 liên tục 180 s (đồng hồ ảo) → không ném lỗi; ≤ 10 lần lỗi; mọi lần chờ là OVERLOADED; không lần chờ nào > 60 s")
    void survivesThreeMinutesOf503() throws Exception {
        Instant until = T0.plusSeconds(180);
        model.script(texts -> clock.now().isBefore(until) ? new InternalServerException("503 UNAVAILABLE") : null);
        List<float[]> v = embed("queue enqueue");
        assertThat(v).hasSize(1);
        assertThat(clock.now()).isAfterOrEqualTo(until);
        long failures = model.calls() - 1;
        assertThat(failures).isBetween(1L, 10L);
        assertThat(clock.sleeps()).allSatisfy(ms -> assertThat(ms).isLessThanOrEqualTo(60_000L));
        assertThat(events.stream().filter(e -> !e.equals("call"))).allMatch(e -> e.startsWith("OVERLOADED:"));
    }

    @Test
    @DisplayName("S-24-13: 5xx liên tục > 15 phút → EmbeddingPausedException(OVERLOADED, now + 15 phút)")
    void pausesAfterFifteenMinutesOverload() {
        model.script(texts -> new InternalServerException("503 UNAVAILABLE"));
        assertThatThrownBy(() -> embed("tree"))
                .isInstanceOfSatisfying(EmbeddingPausedException.class, p -> {
                    assertThat(p.reason()).isEqualTo(WaitReason.OVERLOADED);
                    assertThat(p.resumeAt()).isEqualTo(clock.now().plusSeconds(900));
                });
        assertThat(clock.now()).isAfterOrEqualTo(T0.plusSeconds(900));
    }

    @Test
    @DisplayName("S-24-14: 429 PerDay (JSON thật, retryDelay 17815s) → 1 lời gọi, không backoff, PAUSED DAILY_QUOTA tới 08:00:58Z, cổng đóng")
    void dailyQuotaPausesImmediately() {
        String body = GeminiErrorsTest.fixture("gemini-429-daily.json");
        model.script(texts -> new RateLimitException(body));
        assertThatThrownBy(() -> embed("graph"))
                .isInstanceOfSatisfying(EmbeddingPausedException.class, p -> {
                    assertThat(p.reason()).isEqualTo(WaitReason.DAILY_QUOTA);
                    assertThat(p.resumeAt()).isEqualTo(Instant.parse("2026-12-07T08:00:58Z"));
                });
        assertThat(model.calls()).isEqualTo(1);
        assertThat(clock.sleeps()).isEmpty();
        assertThat(gate.blockedUntil(clock.now())).contains(Instant.parse("2026-12-07T08:00:58Z"));
    }

    @Test
    @DisplayName("S-24-15: 429 trơn liên tiếp 8 lần → 7 lần chờ 2,4,8,16,32,60,60 s (±20 %) rồi PAUSED DAILY_QUOTA tới 00:00 Pacific + 60 s")
    void eightPlain429IsDaily() {
        model.script(texts -> new RateLimitException("429 RESOURCE_EXHAUSTED"));
        assertThatThrownBy(() -> embed("heap"))
                .isInstanceOfSatisfying(EmbeddingPausedException.class, p -> {
                    assertThat(p.reason()).isEqualTo(WaitReason.DAILY_QUOTA);
                    assertThat(p.resumeAt()).isEqualTo(Instant.parse("2026-12-07T08:01:00Z"));
                });
        assertThat(model.calls()).isEqualTo(8);
        long[] nominal = {2_000, 4_000, 8_000, 16_000, 32_000, 60_000, 60_000};
        List<Long> sleeps = clock.sleeps();
        assertThat(sleeps).hasSize(7);
        for (int i = 0; i < 7; i++) {
            assertThat((double) sleeps.get(i)).isCloseTo(nominal[i], within(nominal[i] * 0.2 + 1));
        }
        assertThat(events.stream().filter(e -> !e.equals("call"))).hasSize(7).allMatch(e -> e.startsWith("RATE_LIMIT:"));
    }

    @Test
    @DisplayName("S-24-16: cổng hạn mức ngày đang đóng → ném PAUSED ngay, 0 lời gọi")
    void closedGateMakesNoCall() {
        gate.close(T0.plusSeconds(3_600));
        assertThatThrownBy(() -> embed("hash table"))
                .isInstanceOfSatisfying(EmbeddingPausedException.class, p -> {
                    assertThat(p.reason()).isEqualTo(WaitReason.DAILY_QUOTA);
                    assertThat(p.resumeAt()).isEqualTo(T0.plusSeconds(3_600));
                });
        assertThat(model.calls()).isZero();
        assertThat(events).isEmpty();
    }

    @Test
    @DisplayName("S-24-17: cổng mở lại khi đồng hồ qua giờ chặn")
    void gateOpensAfterTime() throws Exception {
        gate.close(T0.plusSeconds(60));
        clock.advance(61_000);
        assertThat(embed("linked list")).hasSize(1);
    }

    @Test
    @DisplayName("S-24-10/11: 400 và 401/403, chưa cấu hình khóa → ném ngay, đúng 1 lời gọi, không chờ")
    void nonRetriableThrowImmediately() {
        model.script(texts -> new InvalidRequestException("400 INVALID_ARGUMENT"));
        assertThatThrownBy(() -> embed("a")).isInstanceOf(InvalidRequestException.class);
        model.script(texts -> new AuthenticationException("403 PERMISSION_DENIED"));
        assertThatThrownBy(() -> embed("b")).isInstanceOf(AuthenticationException.class);
        model.script(texts -> new AiNotConfiguredException());
        assertThatThrownBy(() -> embed("c")).isInstanceOf(AiNotConfiguredException.class);
        assertThat(model.calls()).isEqualTo(3);
        assertThat(clock.sleeps()).isEmpty();
    }

    @Test
    @DisplayName("S-24-25: vector ‖v‖=3 → trả về ‖v‖=1 ± 1e-5; vector toàn 0 → null")
    void normalises() throws Exception {
        model.scale(3f);
        List<float[]> v = embed("binary search tree", "ZERO_VECTOR here");
        double norm = 0;
        for (float x : v.get(0)) norm += x * x;
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, within(1e-5));
        assertThat(v.get(1)).isNull();
    }

    @Test
    @DisplayName("S-24-8: bộ đếm backoff về 0 sau một lần thành công")
    void backoffResetsAfterSuccess() throws Exception {
        model.failNext(2, () -> new InternalServerException("503"));
        embed("x");
        model.failNext(1, () -> new InternalServerException("503"));
        embed("y");
        List<Long> s = clock.sleeps();
        assertThat(s).hasSize(3);
        assertThat((double) s.get(2)).isCloseTo(2_000, within(401.0));
    }
}
