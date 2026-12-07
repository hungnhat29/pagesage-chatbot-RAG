package vn.ontap.ai;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.Capability;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.listener.ChatModelListener;
import dev.langchain4j.model.chat.listener.ChatModelResponseContext;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.output.TokenUsage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

/**
 * Mô hình Gemini dùng chung (S-00-6). Tên mô hình, khóa, retry, timeout lấy từ {@link AiProperties}.
 * Thiếu khóa → mô hình "chưa cấu hình" ném {@link AiNotConfiguredException} (S-00-X), backend vẫn khởi động.
 * Test dùng {@code app.ai.provider=fake} và bean giả trong src/test.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.ai", name = "provider", havingValue = "gemini", matchIfMissing = true)
public class AiConfig {

    private static final Logger log = LoggerFactory.getLogger(AiConfig.class);

    @Bean
    @org.springframework.context.annotation.Primary
    public ChatModel chatModel(AiProperties p) {
        if (!p.hasKey()) {
            log.warn("GEMINI_API_KEY trống: hỏi đáp sẽ trả AI_NOT_CONFIGURED");
            return new UnconfiguredChatModel();
        }
        // có dự phòng → mô hình chính không tự thử lại, lỗi là chuyển ngay sang dự phòng (S-11-6)
        return hasFallback(p)
                ? gemini(p, p.chatModel(), 0, p.chatTimeoutSeconds())
                : gemini(p, p.chatModel(), p.maxRetries(), p.timeoutSeconds());
    }

    @Bean
    @org.springframework.context.annotation.Primary
    public EmbeddingModel embeddingModel(AiProperties p) {
        if (!p.hasKey()) {
            log.warn("GEMINI_API_KEY trống: xử lý giáo trình sẽ lỗi ở bước tạo chỉ mục");
            return new UnconfiguredEmbeddingModel(p.embeddingDim());
        }
        return geminiEmbedding(p, p.embeddingModel());
    }

    /**
     * US-25 R-25-9: model embedding dự phòng (mặc định {@code gemini-embedding-2}, free tier, 768 chiều — đã kiểm bằng
     * ListModels + embedContent ngày 2026-12-07). Chỉ dùng khi model chính hết hạn mức ngày; đặt
     * GEMINI_EMBEDDING_FALLBACK_MODEL rỗng để tắt.
     */
    @Bean("fallbackEmbeddingModel")
    @org.springframework.boot.autoconfigure.condition.ConditionalOnExpression("!'${app.ai.embedding-fallback-model:}'.isBlank()")
    public EmbeddingModel fallbackEmbeddingModel(AiProperties p,
            @org.springframework.beans.factory.annotation.Value("${app.ai.embedding-fallback-model}") String name) {
        if (!p.hasKey()) return new UnconfiguredEmbeddingModel(p.embeddingDim());
        return geminiEmbedding(p, name.strip());
    }

    private static EmbeddingModel geminiEmbedding(AiProperties p, String modelName) {
        return GoogleAiEmbeddingModel.builder()
                .apiKey(p.apiKey())
                .modelName(modelName)
                .outputDimensionality(p.embeddingDim())
                .timeout(Duration.ofSeconds(p.timeoutSeconds()))
                // US-24: Embedder tự thử lại (backoff + RetryInfo + PAUSED). LangChain4j thử lại thêm thì một lô
                // hỏng thành tới 24 lời gọi (log 2026-12-07) và đốt hạn mức ngày.
                .maxRetries(0)
                .build();
    }

    /** S-11-6: mô hình dự phòng, chỉ có khi có khóa và đặt GEMINI_CHAT_FALLBACK_MODEL. */
    @Bean("fallbackChatModel")
    @org.springframework.boot.autoconfigure.condition.ConditionalOnExpression(
            "'${app.ai.api-key:}' != '' && '${app.ai.chat-fallback-model:}' != ''")
    public ChatModel fallbackChatModel(AiProperties p) {
        return gemini(p, p.chatFallbackModel(), p.maxRetries(), p.timeoutSeconds());
    }

    /**
     * US-12: mô hình viết lại câu hỏi Việt → Anh. Dùng mô hình dự phòng (nhẹ, rẻ) nếu có, ngược lại mô hình chính.
     * Không tự thử lại, timeout ngắn: viết lại lỗi thì QaService dùng câu gốc.
     */
    @Bean("rewriteChatModel")
    public ChatModel rewriteChatModel(AiProperties p) {
        if (!p.hasKey()) return new UnconfiguredChatModel();
        return gemini(p, hasFallback(p) ? p.chatFallbackModel() : p.chatModel(), 0, p.chatTimeoutSeconds());
    }

    public static boolean hasFallback(AiProperties p) {
        return p.hasKey() && p.chatFallbackModel() != null && !p.chatFallbackModel().isBlank();
    }

    private static ChatModel gemini(AiProperties p, String model, int retries, int timeoutSeconds) {
        return GoogleAiGeminiChatModel.builder()
                .apiKey(p.apiKey())
                .modelName(model)
                .temperature(0.2)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(retries)
                .supportedCapabilities(Capability.RESPONSE_FORMAT_JSON_SCHEMA)
                .listeners(List.of(new TokenLoggingListener()))
                .build();
    }

    /** Ghi số token mỗi lời gọi (skill langchain4j-gemini: "log token mỗi lời gọi"). */
    static final class TokenLoggingListener implements ChatModelListener {
        @Override
        public void onResponse(ChatModelResponseContext ctx) {
            TokenUsage u = ctx.chatResponse().tokenUsage();
            if (u != null) {
                log.info("gemini chat model={} inputTokens={} outputTokens={} totalTokens={}",
                        ctx.chatResponse().modelName(), u.inputTokenCount(), u.outputTokenCount(), u.totalTokenCount());
            }
        }
    }

    static final class UnconfiguredChatModel implements ChatModel {
        @Override
        public ChatResponse doChat(ChatRequest request) { throw new AiNotConfiguredException(); }
    }

    static final class UnconfiguredEmbeddingModel implements EmbeddingModel {
        private final int dim;

        UnconfiguredEmbeddingModel(int dim) { this.dim = dim; }

        @Override
        public Response<List<Embedding>> embedAll(List<TextSegment> segments) { throw new AiNotConfiguredException(); }

        @Override
        public Response<Embedding> embed(String text) { throw new AiNotConfiguredException(); }

        @Override
        public Response<Embedding> embed(TextSegment segment) { throw new AiNotConfiguredException(); }

        @Override
        public int dimension() { return dim; }
    }
}
