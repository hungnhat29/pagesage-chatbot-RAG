package vn.ontap.ingest;

import dev.langchain4j.model.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.ontap.common.AppClock;

import java.util.List;
import java.util.Random;

/** STUB (US-24, đang đỏ). */
@Component
public class Embedder {

    public interface Listener {
        default void apiCall() {}

        default void waiting(WaitReason reason, long seconds) {}
    }

    public static final Listener SILENT = new Listener() {};

    @Autowired
    public Embedder(EmbeddingModel model, EmbeddingProperties props, AppClock clock, QuotaGate gate) {
        this(model, props, clock, gate, new Random());
    }

    public Embedder(EmbeddingModel model, EmbeddingProperties props, AppClock clock, QuotaGate gate, Random random) {}

    public List<float[]> embedAll(List<String> texts, List<Integer> wordCounts, Listener listener) throws InterruptedException {
        throw new UnsupportedOperationException();
    }
}
