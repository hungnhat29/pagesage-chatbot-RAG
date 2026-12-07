package vn.ontap.ingest;

import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiProperties;
import vn.ontap.common.AppClock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Model embedding chính và dự phòng (US-25 R-25-9). Model dự phòng chỉ dùng khi đặt
 * {@code app.ai.embedding-fallback-model} (GEMINI_EMBEDDING_FALLBACK_MODEL) và có bean {@code fallbackEmbeddingModel}.
 * Mỗi model có {@link Embedder} riêng (giới hạn token/phút và cổng hạn mức ngày riêng).
 */
@Component
public class EmbeddingModels {

    /** Một model embedding: tên lưu vào {@code chunk.embed_model}, model để embed câu hỏi, embedder để embed lô đoạn. */
    public record Model(String name, EmbeddingModel model, Embedder embedder, boolean primary) {
        /** Khóa cổng hạn mức: model chính dùng khóa mặc định của {@link QuotaGate}. */
        public String gateKey() { return primary ? null : name; }
    }

    private final Model primary;
    private final Model fallback;

    public EmbeddingModels(AiProperties ai, EmbeddingModel primaryModel, Embedder primaryEmbedder,
                           @Value("${app.ai.embedding-fallback-model:}") String fallbackName,
                           @Qualifier("fallbackEmbeddingModel") ObjectProvider<EmbeddingModel> fallbackModel,
                           EmbeddingProperties props, AppClock clock, QuotaGate gate) {
        this.primary = new Model(ai.embeddingModel(), primaryModel, primaryEmbedder, true);
        EmbeddingModel fb = fallbackName == null || fallbackName.isBlank() ? null : fallbackModel.getIfAvailable();
        this.fallback = fb == null ? null
                : new Model(fallbackName.strip(), fb, new Embedder(fb, props, clock, gate, new Random(), fallbackName.strip()), false);
    }

    public Model primary() { return primary; }

    public Optional<Model> fallback() { return Optional.ofNullable(fallback); }

    /** Model theo tên lưu trong {@code chunk.embed_model}; rỗng nếu không còn cấu hình. */
    public Optional<Model> byName(String name) {
        if (primary.name().equals(name)) return Optional.of(primary);
        if (fallback != null && fallback.name().equals(name)) return Optional.of(fallback);
        return Optional.empty();
    }

    public List<Model> all() {
        List<Model> out = new ArrayList<>(List.of(primary));
        if (fallback != null) out.add(fallback);
        return out;
    }
}
