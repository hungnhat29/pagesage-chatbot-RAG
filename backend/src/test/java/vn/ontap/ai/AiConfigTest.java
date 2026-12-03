package vn.ontap.ai;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiConfigTest {

    private static AiProperties props(String key) {
        return new AiProperties("gemini", key, "gemini-test-chat", "gemini-test-fallback", "gemini-test-embed", 768, 3, 30, 25);
    }

    @Test
    @DisplayName("S-00-6: có khóa → tạo mô hình Gemini với tên mô hình lấy từ cấu hình")
    void geminiModelsFromConfig() {
        AiConfig config = new AiConfig();
        ChatModel chat = config.chatModel(props("fake-key"));
        EmbeddingModel embed = config.embeddingModel(props("fake-key"));
        assertThat(chat).isInstanceOf(GoogleAiGeminiChatModel.class);
        assertThat(chat.defaultRequestParameters().modelName()).isEqualTo("gemini-test-chat");
        assertThat(embed).isInstanceOf(GoogleAiEmbeddingModel.class);
    }

    @Test
    @DisplayName("S-00-X: thiếu GEMINI_API_KEY → backend vẫn chạy, lời gọi AI ném AiNotConfiguredException")
    void missingKey() {
        AiConfig config = new AiConfig();
        ChatModel chat = config.chatModel(props(""));
        EmbeddingModel embed = config.embeddingModel(props(null));
        assertThatThrownBy(() -> chat.chat("xin chào")).isInstanceOf(AiNotConfiguredException.class);
        assertThatThrownBy(() -> embed.embed("x")).isInstanceOf(AiNotConfiguredException.class);
        assertThat(embed.dimension()).isEqualTo(768);
    }

    @Test
    @DisplayName("S-11-6: có khóa + GEMINI_CHAT_FALLBACK_MODEL → tạo mô hình dự phòng đúng tên; không cấu hình thì không có")
    void fallbackModel() {
        AiConfig config = new AiConfig();
        ChatModel fb = config.fallbackChatModel(props("fake-key"));
        assertThat(fb).isInstanceOf(GoogleAiGeminiChatModel.class);
        assertThat(fb.defaultRequestParameters().modelName()).isEqualTo("gemini-test-fallback");
        assertThat(AiConfig.hasFallback(new AiProperties("gemini", "k", "a", "", "e", 768, 3, 30, 25))).isFalse();
        assertThat(AiConfig.hasFallback(props(""))).isFalse();
    }

    @Test
    @DisplayName("S-00-6: application.yml đọc tên mô hình từ biến môi trường")
    void modelNamesFromEnv() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/application.yml")) {
            String yml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(yml).contains("${GEMINI_CHAT_MODEL", "${GEMINI_CHAT_FALLBACK_MODEL", "${GEMINI_EMBEDDING_MODEL", "${GEMINI_API_KEY");
        }
    }
}
