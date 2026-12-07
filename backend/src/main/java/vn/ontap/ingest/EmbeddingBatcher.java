package vn.ontap.ingest;

import java.util.List;
import java.util.function.ToIntFunction;

/** Cắt lô embedding: ≤ maxItems đoạn, ≤ TPM token, ≤ RPM đoạn (S-24-24). */
public final class EmbeddingBatcher {
    private EmbeddingBatcher() {}

    public static <T> List<List<T>> split(List<T> items, ToIntFunction<T> tokens, int maxItems, int tokensPerMinute,
                                          int requestsPerMinute) {
        throw new UnsupportedOperationException();
    }
}
