package vn.ontap.ingest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Cache embedding theo đoạn, dùng chung mọi tài liệu (R-24-5b, S-24-22). Khóa = hex(sha256(model|dim|task_type|text))
 * nên đổi model/số chiều thì tự trượt (S-24-23). Vector lưu đã chuẩn hóa L2.
 */
@Repository
public class EmbeddingCache {

    private final JdbcTemplate jdbc;
    private final IndexSignature signature;

    public EmbeddingCache(JdbcTemplate jdbc, IndexSignature signature) {
        this.jdbc = jdbc;
        this.signature = signature;
    }

    /** @return văn bản → vector, chỉ cho văn bản có trong cache */
    public Map<String, float[]> lookup(Collection<String> texts) { return lookup(texts, signature.model()); }

    /** US-25: cache theo đúng model đã tạo vector (model dự phòng có khóa riêng). */
    public Map<String, float[]> lookup(Collection<String> texts, String model) {
        Map<String, String> byKey = new HashMap<>();
        for (String t : new LinkedHashSet<>(texts)) byKey.put(key(model, t), t);
        if (byKey.isEmpty()) return Map.of();
        Map<String, float[]> out = new HashMap<>();
        jdbc.query("select key, embedding::text from embedding_cache where key = any(?::char(64)[])",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("text", byKey.keySet().toArray())),
                rs -> { out.put(byKey.get(rs.getString(1).trim()), parse(rs.getString(2))); });
        return out;
    }

    public void store(List<String> texts, List<float[]> vectors) { store(texts, vectors, signature.model()); }

    public void store(List<String> texts, List<float[]> vectors, String model) {
        List<Object[]> args = new ArrayList<>();
        for (int i = 0; i < texts.size(); i++) {
            if (vectors.get(i) == null) continue;
            args.add(new Object[]{key(model, texts.get(i)), model, signature.dim(),
                    EmbeddingCacheKey.NO_TASK_TYPE, IndexRepository.vectorLiteral(vectors.get(i))});
        }
        if (args.isEmpty()) return;
        jdbc.batchUpdate("""
                insert into embedding_cache(key, model, dim, task_type, embedding) values (?, ?, ?, ?, ?::vector)
                on conflict (key) do nothing""", args);
    }

    private String key(String model, String text) {
        return EmbeddingCacheKey.of(model, signature.dim(), EmbeddingCacheKey.NO_TASK_TYPE, text);
    }

    static float[] parse(String literal) {
        String body = literal.substring(1, literal.length() - 1);
        if (body.isEmpty()) return new float[0];
        String[] parts = body.split(",");
        float[] v = new float[parts.length];
        for (int i = 0; i < parts.length; i++) v[i] = Float.parseFloat(parts[i]);
        return v;
    }
}
