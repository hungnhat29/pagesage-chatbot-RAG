package vn.ontap.ingest;

/** Khóa cache theo đoạn: hex(sha256(model|dim|task_type|text)) (S-24-22, S-24-23). */
public final class EmbeddingCacheKey {
    private EmbeddingCacheKey() {}

    public static final String NO_TASK_TYPE = "NONE";

    public static String of(String model, int dim, String taskType, String text) { throw new UnsupportedOperationException(); }
}
