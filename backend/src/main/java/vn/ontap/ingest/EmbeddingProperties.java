package vn.ontap.ingest;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

/** Cấu hình embedding (US-24 plan.md, application.yml {@code app.embedding}). */
@ConfigurationProperties(prefix = "app.embedding")
public record EmbeddingProperties(int batchSize, int tokensPerMinute, int requestsPerMinute,
                                  long backoffInitialMs, long backoffMaxMs, double backoffJitter,
                                  int dailyQuotaAfter429, long dailyQuotaRetryDelayS, long overloadPauseAfterMs,
                                  String quotaResetZone, String displayZone, int leaseMinutes, long resumeMarginMs) {

    public ZoneId resetZone() { return ZoneId.of(quotaResetZone); }

    public ZoneId vnZone() { return ZoneId.of(displayZone); }
}
