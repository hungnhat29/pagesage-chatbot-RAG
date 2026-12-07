package vn.ontap.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Cắt lô embedding: ≤ maxItems đoạn, ≤ TPM token, ≤ RPM đoạn (S-24-24). Đoạn đơn lẻ lớn hơn cả TPM vẫn thành
 * một lô riêng (bộ giới hạn cho chạy khi cửa sổ trống) để không treo.
 */
public final class EmbeddingBatcher {
    private EmbeddingBatcher() {}

    public static <T> List<List<T>> split(List<T> items, ToIntFunction<T> tokens, int maxItems, int tokensPerMinute,
                                          int requestsPerMinute) {
        int cap = Math.max(1, Math.min(maxItems, requestsPerMinute));
        List<List<T>> out = new ArrayList<>();
        List<T> current = new ArrayList<>();
        long used = 0;
        for (T item : items) {
            int t = tokens.applyAsInt(item);
            if (!current.isEmpty() && (current.size() >= cap || used + t > tokensPerMinute)) {
                out.add(current);
                current = new ArrayList<>();
                used = 0;
            }
            current.add(item);
            used += t;
        }
        if (!current.isEmpty()) out.add(current);
        return out;
    }
}
