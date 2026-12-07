package vn.ontap.ingest;

import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.ModelNotFoundException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.exception.TimeoutException;
import vn.ontap.ai.AiNotConfiguredException;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phân loại lỗi Gemini (S-24-9, 10, 11, 14). LangChain4j bọc lỗi HTTP: {@code RateLimitException(HttpException(429, body))};
 * body là JSON lỗi của Gemini có {@code quotaId} và {@code RetryInfo.retryDelay}.
 */
public final class GeminiErrors {
    private GeminiErrors() {}

    public enum Kind { RATE_LIMIT, DAILY_QUOTA, TRANSIENT, BAD_REQUEST, AUTH, NOT_CONFIGURED, OTHER }

    /** @param retryDelayMs thời gian chờ Gemini đề nghị (RetryInfo / "Please retry in" / Retry-After), null nếu không có */
    public record Classified(Kind kind, Long retryDelayMs, String summary) {}

    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"");
    private static final Pattern PLEASE_RETRY = Pattern.compile(
            "[Pp]lease retry in\\s+(?:(\\d+)h)?(?:(\\d+)m(?!s))?(?:(\\d+(?:\\.\\d+)?)s)?");
    private static final Pattern RETRY_AFTER = Pattern.compile("Retry-After:\\s*(\\d+)", Pattern.CASE_INSENSITIVE);

    public static Classified classify(Throwable e, long dailyRetryDelayThresholdMs) {
        StringBuilder messages = new StringBuilder();
        int status = -1;
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof AiNotConfiguredException) return new Classified(Kind.NOT_CONFIGURED, null, "chưa cấu hình khóa");
            if (t.getMessage() != null) messages.append(t.getMessage()).append('\n');
            if (status < 0) status = statusOf(t);
        }
        String msg = messages.toString();
        if (status == 401 || status == 403) status = msg.contains("401") || msg.contains("UNAUTHENTICATED") ? 401 : status;
        Long delay = retryDelayMs(msg);
        Kind kind = switch (status) {
            case 429 -> msg.contains("PerDay") || (delay != null && delay > dailyRetryDelayThresholdMs)
                    ? Kind.DAILY_QUOTA : Kind.RATE_LIMIT;
            case 408, 500, 502, 503, 504 -> Kind.TRANSIENT;
            case 401, 403, 404 -> Kind.AUTH;
            case -1 -> Kind.OTHER;
            default -> status >= 400 && status < 500 ? Kind.BAD_REQUEST : status >= 500 ? Kind.TRANSIENT : Kind.OTHER;
        };
        return new Classified(kind, delay, summary(status, msg));
    }

    private static int statusOf(Throwable t) {
        if (t instanceof RateLimitException) return 429;
        if (t instanceof AuthenticationException) return 403;
        if (t instanceof ModelNotFoundException) return 404;
        if (t instanceof InvalidRequestException) return 400;
        if (t instanceof InternalServerException) return 503;
        if (t instanceof TimeoutException || t instanceof java.net.http.HttpTimeoutException
                || t instanceof java.net.SocketTimeoutException) return 408;
        if (t instanceof HttpException h) return h.statusCode();
        return -1;
    }

    static Long retryDelayMs(String msg) {
        Matcher m = RETRY_DELAY.matcher(msg);
        if (m.find()) return Math.round(Double.parseDouble(m.group(1)) * 1000);
        m = PLEASE_RETRY.matcher(msg);
        while (m.find()) {
            if (m.group(1) == null && m.group(2) == null && m.group(3) == null) continue;
            double s = (m.group(1) == null ? 0 : Long.parseLong(m.group(1)) * 3600)
                    + (m.group(2) == null ? 0 : Long.parseLong(m.group(2)) * 60)
                    + (m.group(3) == null ? 0 : Double.parseDouble(m.group(3)));
            return Math.round(s * 1000);
        }
        m = RETRY_AFTER.matcher(msg);
        if (m.find()) return Long.parseLong(m.group(1)) * 1000;
        return null;
    }

    private static String summary(int status, String msg) {
        String first = msg.strip().lines().map(String::strip).filter(l -> !l.isEmpty() && !l.equals("{"))
                .findFirst().orElse("");
        String s = (status > 0 ? status + " " : "") + first;
        return s.length() > 300 ? s.substring(0, 300) : s;
    }
}
