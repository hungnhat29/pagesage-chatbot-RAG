package vn.ontap.ingest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Khóa cache theo đoạn: hex(sha256(utf8(model|dim|task_type|text))) (S-24-22, S-24-23). */
public final class EmbeddingCacheKey {
    private EmbeddingCacheKey() {}

    /** Hiện chưa đặt task type cho gemini-embedding-001 (giữ nguyên vector cũ). */
    public static final String NO_TASK_TYPE = "NONE";

    public static String of(String model, int dim, String taskType, String text) {
        return sha256Hex(model + "|" + dim + "|" + taskType + "|" + text);
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String sha256Hex(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
