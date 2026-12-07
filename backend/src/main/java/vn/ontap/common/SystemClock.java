package vn.ontap.common;

import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class SystemClock implements AppClock {
    @Override public Instant now() { return Instant.now(); }

    @Override public void sleep(long ms) throws InterruptedException { if (ms > 0) Thread.sleep(ms); }
}
