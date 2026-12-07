package vn.ontap.ingest;

import java.util.Random;

/** Backoff mũ có jitter (S-24-8). */
public class BackoffPolicy {
    public BackoffPolicy(long initialMs, long maxMs, double jitter, Random random) {}

    public long nominalMs(int attempt) { throw new UnsupportedOperationException(); }

    public long delayMs(int attempt) { throw new UnsupportedOperationException(); }
}
