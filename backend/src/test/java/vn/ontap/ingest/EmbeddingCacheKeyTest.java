package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

class EmbeddingCacheKeyTest {

    static String sha256Hex(String s) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("S-24-22: key = hex(sha256(utf8(\"gemini-embedding-001|768|NONE|\" + text)))")
    void formula() throws Exception {
        String text = "Ngăn xếp: stack push pop";
        assertThat(EmbeddingCacheKey.of("gemini-embedding-001", 768, EmbeddingCacheKey.NO_TASK_TYPE, text))
                .isEqualTo(sha256Hex("gemini-embedding-001|768|NONE|" + text))
                .hasSize(64);
    }

    @Test
    @DisplayName("S-24-23: đổi model hoặc số chiều hoặc task type → khóa khác (cache tự trượt)")
    void slidesOnModelOrDimChange() {
        String base = EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", "stack push pop");
        String otherModel = EmbeddingCacheKey.of("gemini-embedding-002", 768, "NONE", "stack push pop");
        String otherDim = EmbeddingCacheKey.of("gemini-embedding-001", 1536, "NONE", "stack push pop");
        String otherTask = EmbeddingCacheKey.of("gemini-embedding-001", 768, "RETRIEVAL_DOCUMENT", "stack push pop");
        assertThat(java.util.Set.of(base, otherModel, otherDim, otherTask)).hasSize(4);
    }
}
