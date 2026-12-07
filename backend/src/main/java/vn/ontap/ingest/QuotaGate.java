package vn.ontap.ingest;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

/** Cổng hạn mức ngày dùng chung (S-24-16): đóng tới giờ reset để job khác không đốt thêm lời gọi. */
@Component
public class QuotaGate {
    private volatile Instant blockedUntil;

    public Optional<Instant> blockedUntil(Instant now) {
        Instant until = blockedUntil;
        return until != null && now.isBefore(until) ? Optional.of(until) : Optional.empty();
    }

    public void close(Instant until) { blockedUntil = until; }

    /** US-25 (khung): cổng theo model — chưa có hành vi. */
    public Optional<Instant> blockedUntil(String model, Instant now) { return Optional.empty(); }

    /** "Chạy tiếp ngay" (S-24-18): cho thử lại một lần. */
    public void open() { blockedUntil = null; }
}
