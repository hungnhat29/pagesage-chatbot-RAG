package vn.ontap.ingest;

import org.springframework.stereotype.Component;
import vn.ontap.ai.AiProperties;

/**
 * Chữ ký chỉ mục (S-24-20, 23): phiên bản parser + chunker + model + số chiều + chuẩn hóa. Hai tài liệu cùng mã băm nội dung
 * chỉ dùng lại chỉ mục của nhau khi chữ ký trùng. Phải khớp placeholder {@code index_signature} trong application.yml.
 */
@Component
public class IndexSignature {
    public static final String PARSER_VERSION = "pdf-1";
    public static final String CHUNKER_VERSION = "chunk-1";

    private final AiProperties ai;

    public IndexSignature(AiProperties ai) { this.ai = ai; }

    public String value() {
        return PARSER_VERSION + "|" + CHUNKER_VERSION + "|" + ai.embeddingModel() + "|" + ai.embeddingDim() + "|l2";
    }

    public String cacheKey(String text) {
        return EmbeddingCacheKey.of(ai.embeddingModel(), ai.embeddingDim(), EmbeddingCacheKey.NO_TASK_TYPE, text);
    }

    public String model() { return ai.embeddingModel(); }

    public int dim() { return ai.embeddingDim(); }
}
