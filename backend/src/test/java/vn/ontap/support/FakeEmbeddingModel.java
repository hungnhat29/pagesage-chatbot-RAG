package vn.ontap.support;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Embedding giả, tất định: túi từ băm vào {@code dim} chiều rồi chuẩn hóa.
 * Hai văn bản giống hệt nhau có cosine = 1, nên test điều khiển được thứ hạng tìm kiếm.
 * US-24: đếm lời gọi {@code embedAll}, ghi các văn bản đã nhận, kịch bản lỗi theo lô ({@link #script}),
 * nhân độ dài vector ({@link #scale}), chặn bằng latch ({@link #block}). Văn bản chứa {@code ZERO_VECTOR} → vector 0.
 */
public class FakeEmbeddingModel implements EmbeddingModel {

    private final int dim;
    private final AtomicInteger failuresLeft = new AtomicInteger();
    private volatile Supplier<RuntimeException> failure = () -> new IllegalStateException("fake");
    private final AtomicInteger calls = new AtomicInteger();
    private final List<String> received = new ArrayList<>();
    private volatile Function<List<String>, RuntimeException> script;
    private volatile float scale = 1f;
    private volatile CountDownLatch block;
    // US-25: embedding câu hỏi ({@code embed(String)}) — đếm riêng, vector và lỗi điều khiển được
    private final AtomicInteger queryCalls = new AtomicInteger();
    private volatile Function<String, float[]> queryVector;
    private volatile Supplier<RuntimeException> queryFailure;

    private final String salt;

    public FakeEmbeddingModel(int dim) { this(dim, ""); }

    /** US-25: {@code salt} khác nhau → vector khác nhau cho cùng văn bản (mô phỏng hai model embedding). */
    public FakeEmbeddingModel(int dim, String salt) {
        this.dim = dim;
        this.salt = salt;
    }

    /** {@code embedAll} ném lỗi ở {@code n} lần gọi kế tiếp rồi chạy bình thường. */
    public void failNext(int n, Supplier<RuntimeException> error) {
        failure = error;
        failuresLeft.set(n);
    }

    /** Mỗi lời gọi {@code embedAll}: hàm trả lỗi để ném (null = chạy bình thường). */
    public void script(Function<List<String>, RuntimeException> s) { script = s; }

    public void scale(float s) { scale = s; }

    /** Chặn {@code embedAll} tới khi gọi {@link #release()}. */
    public void block() { block = new CountDownLatch(1); }

    public void release() {
        CountDownLatch b = block;
        if (b != null) b.countDown();
        block = null;
    }

    public int calls() { return calls.get(); }

    /** Số lời gọi {@code embed(String)} (embedding câu hỏi/khẳng định), không tính {@code embedAll}. */
    public int queryCalls() { return queryCalls.get(); }

    /** Vector trả cho câu hỏi (null = túi từ như đoạn). */
    public void queryVector(Function<String, float[]> f) { queryVector = f; }

    /** Mọi lời gọi {@code embed(String)} ném lỗi này (null = bình thường). */
    public void failQueries(Supplier<RuntimeException> f) { queryFailure = f; }

    /** Vector có mọi thành phần ≤ 0: cosine ≤ 0 với mọi đoạn (vector túi từ không âm). */
    public float[] negativeVector() {
        float[] v = new float[dim];
        java.util.Arrays.fill(v, (float) (-1 / Math.sqrt(dim)));
        return v;
    }

    public List<String> received() { synchronized (received) { return List.copyOf(received); } }

    public void reset() {
        failuresLeft.set(0);
        release();
        script = null;
        scale = 1f;
        calls.set(0);
        queryCalls.set(0);
        queryVector = null;
        queryFailure = null;
        synchronized (received) { received.clear(); }
    }

    public float[] vector(String text) {
        float[] v = new float[dim];
        for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (w.isBlank()) continue;
            v[Math.floorMod((salt + w).hashCode(), dim)] += 1f;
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
        CountDownLatch b = block;
        if (b != null) {
            try {
                if (!b.await(60, TimeUnit.SECONDS)) throw new IllegalStateException("fake: latch không được mở");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        calls.incrementAndGet();
        List<String> texts = segments.stream().map(TextSegment::text).toList();
        Function<List<String>, RuntimeException> s = script;
        if (s != null) {
            RuntimeException e = s.apply(texts);
            if (e != null) throw e;
        }
        if (failuresLeft.getAndUpdate(v -> Math.max(0, v - 1)) > 0) throw failure.get();
        synchronized (received) { received.addAll(texts); }
        List<Embedding> out = new ArrayList<>(segments.size());
        for (String t : texts) {
            float[] v = t.contains("ZERO_VECTOR") ? new float[dim] : vector(t);
            if (scale != 1f) for (int i = 0; i < v.length; i++) v[i] *= scale;
            out.add(Embedding.from(v));
        }
        return Response.from(out);
    }

    @Override
    public Response<Embedding> embed(String text) {
        queryCalls.incrementAndGet();
        Supplier<RuntimeException> f = queryFailure;
        if (f != null) throw f.get();
        Function<String, float[]> qv = queryVector;
        return Response.from(Embedding.from(qv != null ? qv.apply(text) : vector(text)));
    }

    @Override
    public Response<Embedding> embed(TextSegment segment) {
        return embed(segment.text());
    }

    @Override
    public int dimension() { return dim; }
}
