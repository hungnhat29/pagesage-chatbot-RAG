package vn.ontap.ingest;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cổng hạn mức ngày dùng chung (S-24-16): đóng tới giờ reset để job khác không đốt thêm lời gọi. US-25 R-25-9: hạn mức
 * ngày của Gemini tính theo từng model, nên mỗi model có cổng riêng. Khóa {@code null}/rỗng = model chính.
 */
@Component
public class QuotaGate {
    private static final String PRIMARY = "";

    private final Map<String, Instant> blockedUntil = new ConcurrentHashMap<>();

    public Optional<Instant> blockedUntil(Instant now) { return blockedUntil(PRIMARY, now); }

    public Optional<Instant> blockedUntil(String model, Instant now) {
        Instant until = blockedUntil.get(key(model));
        return until != null && now.isBefore(until) ? Optional.of(until) : Optional.empty();
    }

    public void close(Instant until) { close(PRIMARY, until); }

    public void close(String model, Instant until) { blockedUntil.put(key(model), until); }

    /** "Chạy tiếp ngay" (S-24-18): cho thử lại một lần — mở mọi cổng. */
    public void open() { blockedUntil.clear(); }

    private static String key(String model) { return model == null ? PRIMARY : model; }
}
