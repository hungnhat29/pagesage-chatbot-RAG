package vn.ontap.ingest;

/** Phân loại lỗi Gemini (S-24-9, S-24-10, S-24-11, S-24-14). */
public final class GeminiErrors {
    private GeminiErrors() {}

    public enum Kind { RATE_LIMIT, DAILY_QUOTA, TRANSIENT, BAD_REQUEST, AUTH, NOT_CONFIGURED, OTHER }

    /** @param retryDelayMs thời gian chờ Gemini đề nghị (RetryInfo / "Please retry in" / Retry-After), null nếu không có */
    public record Classified(Kind kind, Long retryDelayMs, String summary) {}

    public static Classified classify(Throwable e, long dailyRetryDelayThresholdMs) { throw new UnsupportedOperationException(); }
}
