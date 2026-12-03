package vn.ontap.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Cấu hình AI. Tên mô hình lấy từ biến môi trường qua application.yml, không viết cứng trong code. */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String provider, String apiKey, String chatModel, String chatFallbackModel,
                           String embeddingModel, int embeddingDim, int maxRetries, int timeoutSeconds,
                           int chatTimeoutSeconds) {
    public boolean hasKey() { return apiKey != null && !apiKey.isBlank(); }
}
