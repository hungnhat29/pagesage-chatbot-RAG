package vn.ontap.ai;

import dev.langchain4j.exception.RateLimitException;
import org.springframework.http.HttpStatus;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;

/** Ánh xạ lỗi của mô hình sang lỗi API (S-11-X) và thông điệp job (S-01-5). */
public final class AiErrors {

    private AiErrors() {}

    public static boolean isRateLimit(Throwable e) { return has(e, RateLimitException.class); }

    public static boolean isNotConfigured(Throwable e) { return has(e, AiNotConfiguredException.class); }

    public static ApiException toApi(RuntimeException e) {
        if (e instanceof ApiException api) return api;
        if (isRateLimit(e)) return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "QUOTA_EXCEEDED", Messages.QUOTA_EXCEEDED);
        if (isNotConfigured(e)) {
            return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_NOT_CONFIGURED", Messages.AI_NOT_CONFIGURED);
        }
        return new ApiException(HttpStatus.BAD_GATEWAY, "AI_ERROR", Messages.AI_ERROR);
    }

    public static String ingestMessage(RuntimeException e) {
        if (isRateLimit(e)) return Messages.EMBEDDING_QUOTA;
        if (isNotConfigured(e)) return Messages.AI_NOT_CONFIGURED + " Hãy đặt GEMINI_API_KEY rồi bấm Chạy lại.";
        return Messages.INGEST_FAILED;
    }

    private static boolean has(Throwable e, Class<? extends Throwable> type) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (type.isInstance(t)) return true;
        }
        return false;
    }
}
