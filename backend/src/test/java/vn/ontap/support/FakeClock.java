package vn.ontap.support;

import vn.ontap.common.AppClock;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Đồng hồ giả (US-24): {@code sleep} chỉ cộng thời gian ảo và ghi lại, không chờ thật. */
public class FakeClock implements AppClock {
    private final AtomicLong millis;
    private final List<Long> sleeps = new ArrayList<>();

    public FakeClock(Instant start) { this.millis = new AtomicLong(start.toEpochMilli()); }

    @Override public Instant now() { return Instant.ofEpochMilli(millis.get()); }

    @Override
    public void sleep(long ms) {
        if (ms <= 0) return;
        synchronized (sleeps) { sleeps.add(ms); }
        millis.addAndGet(ms);
    }

    public void set(Instant t) { millis.set(t.toEpochMilli()); }

    public void advance(long ms) { millis.addAndGet(ms); }

    public List<Long> sleeps() { synchronized (sleeps) { return List.copyOf(sleeps); } }

    public void reset(Instant t) {
        set(t);
        synchronized (sleeps) { sleeps.clear(); }
    }
}
