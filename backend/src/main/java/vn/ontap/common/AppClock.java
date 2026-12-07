package vn.ontap.common;

import java.time.Instant;

/** Đồng hồ + hàm ngủ tiêm được (US-24): test dùng FakeClock để chờ backoff/hạn mức không mất thời gian thật. */
public interface AppClock {
    Instant now();

    void sleep(long ms) throws InterruptedException;

    default long nowMs() { return now().toEpochMilli(); }
}
