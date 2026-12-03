package vn.ontap.support;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Embedding giả, tất định: túi từ băm vào {@code dim} chiều rồi chuẩn hóa.
 * Hai văn bản giống hệt nhau có cosine = 1, nên test điều khiển được thứ hạng tìm kiếm.
 */
public class FakeEmbeddingModel implements EmbeddingModel {

    private final int dim;
    private final java.util.concurrent.atomic.AtomicInteger failuresLeft = new java.util.concurrent.atomic.AtomicInteger();
    private volatile java.util.function.Supplier<RuntimeException> failure = () -> new IllegalStateException("fake");

    public FakeEmbeddingModel(int dim) { this.dim = dim; }

    /** {@code embedAll} ném lỗi ở {@code n} lần gọi kế tiếp rồi chạy bình thường. */
    public void failNext(int n, java.util.function.Supplier<RuntimeException> error) {
        failure = error;
        failuresLeft.set(n);
    }

    public void reset() { failuresLeft.set(0); }

    public float[] vector(String text) {
        float[] v = new float[dim];
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.isBlank()) continue;
            v[Math.floorMod(w.hashCode(), dim)] += 1f;
        }
        double norm = 0;
        for (float x : v) norm += x * x;
        if (norm == 0) { v[0] = 1f; return v; }
        float n = (float) Math.sqrt(norm);
        for (int i = 0; i < dim; i++) v[i] /= n;
        return v;
    }

    @Override
    public Response<List<Embedding>> embedAll(List<TextSegment> segments) {
        if (failuresLeft.getAndUpdate(v -> Math.max(0, v - 1)) > 0) throw failure.get();
        List<Embedding> out = new ArrayList<>(segments.size());
        for (TextSegment s : segments) out.add(Embedding.from(vector(s.text())));
        return Response.from(out);
    }

    @Override
    public Response<Embedding> embed(String text) {
        return Response.from(Embedding.from(vector(text)));
    }

    @Override
    public Response<Embedding> embed(TextSegment segment) {
        return embed(segment.text());
    }

    @Override
    public int dimension() { return dim; }
}
