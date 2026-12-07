package vn.ontap.align;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ontap.align.HybridRanker.Hit;

import java.util.List;

/**
 * Hai nguồn ứng viên trên các đoạn của MỘT tài liệu (giáo trình CHÍNH): vector (cosine, pgvector HNSW)
 * và từ khóa (tsvector tiếng Anh, truy vấn OR các từ gốc). Dùng chung cho đối chiếu (US-06) và hỏi đáp (US-12).
 */
@Repository
public class SearchRepository {

    /** Đoạn kèm độ tương đồng cosine (1 = giống hệt). */
    public record VectorHit(Hit hit, double similarity) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public SearchRepository(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    /**
     * Top-k đoạn của {@code documentId} gần nhất với embedding đã lưu của slide {@code slideId}. US-25 R-25-9: chỉ so với
     * đoạn sách có cùng {@code embed_model} với vector của slide (không so chéo hai không gian vector).
     */
    public List<VectorHit> vectorTopKForSlide(long documentId, long slideId, int k) {
        return tx.execute(status -> {
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query("""
                    with q as (select embedding, embed_model from chunk where slide_id = ? and embedding is not null limit 1)
                    select c.id, c.section_id, s.number, 1 - (c.embedding <=> q.embedding) as sim
                    from chunk c join section s on s.id = c.section_id, q
                    where c.document_id = ? and c.embedding is not null and c.embed_model = q.embed_model
                    order by c.embedding <=> q.embedding limit ?""",
                    (rs, i) -> new VectorHit(new Hit(rs.getLong("id"), rs.getLong("section_id"), rs.getString("number")),
                            rs.getDouble("sim")),
                    slideId, documentId, k);
        });
    }

    /**
     * Top-k đoạn theo {@code ts_rank_cd} chuẩn hóa theo độ dài đoạn (cờ 2 — đoạn nối dài lặp từ chung không lấn
     * đoạn ngắn khớp đậm đặc), truy vấn OR mọi từ gốc tiếng Anh của {@code text}
     * (dùng thẳng lexeme của to_tsvector nên khớp đúng cách lưu {@code chunk.tsv}).
     */
    public List<Hit> keywordTopK(long documentId, String text, int k) {
        return jdbc.query("""
                with q as (
                  select string_agg(quote_literal(l), ' | ')::tsquery as query
                  from unnest(tsvector_to_array(to_tsvector('english', ?))) l)
                select c.id, c.section_id, s.number
                from chunk c join section s on s.id = c.section_id, q
                where q.query is not null and c.document_id = ? and c.tsv @@ q.query
                order by ts_rank_cd(c.tsv, q.query, 2) desc, c.id limit ?""",
                (rs, i) -> new Hit(rs.getLong("id"), rs.getLong("section_id"), rs.getString("number")),
                text, documentId, k);
    }

    /** Đoạn + cosine, không cần mục (dùng được cho cả đoạn slide) — US-12. */
    public record ChunkSim(long chunkId, double similarity) {}

    /**
     * Top-k đoạn của các tài liệu {@code documentIds} gần nhất với vector {@code query} — chỉ trên đoạn có vector của
     * đúng {@code model} đã tạo {@code query} (US-25 R-25-9).
     */
    public List<ChunkSim> vectorTopK(List<Long> documentIds, String model, float[] query, int k) {
        return vectorTopK(documentIds, null, model, query, k);
    }

    /** Như trên, chỉ trên đoạn thuộc {@code sectionIds} (null = mọi mục) — US-25 R-25-11. */
    public List<ChunkSim> vectorTopK(List<Long> documentIds, List<Long> sectionIds, String model, float[] query, int k) {
        if (documentIds.isEmpty()) return List.of();
        Long[] ids = documentIds.toArray(Long[]::new);
        return tx.execute(status -> {
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query(con -> {
                var ps = con.prepareStatement("""
                        select c.id, 1 - (c.embedding <=> ?::vector) as sim from chunk c
                        where c.document_id = any(?) and c.embedding is not null and c.embed_model = ?
                          and (?::bigint[] is null or c.section_id = any(?::bigint[]))
                        order by c.embedding <=> ?::vector limit ?""");
                String v = vn.ontap.ingest.IndexRepository.vectorLiteral(query);
                var sections = sectionIds == null ? null : con.createArrayOf("bigint", sectionIds.toArray(Long[]::new));
                ps.setString(1, v);
                ps.setArray(2, con.createArrayOf("bigint", ids));
                ps.setString(3, model);
                ps.setArray(4, sections);
                ps.setArray(5, sections);
                ps.setString(6, v);
                ps.setInt(7, k);
                return ps;
            }, (rs, i) -> new ChunkSim(rs.getLong("id"), rs.getDouble("sim")));
        });
    }

    /** Model embedding của vector slide (US-25); null nếu slide chưa có vector. */
    public String slideModel(long slideId) {
        return jdbc.query("select embed_model from chunk where slide_id = ? and embedding is not null limit 1",
                (rs, i) -> rs.getString(1), slideId).stream().findFirst().orElse(null);
    }

    /** Model embedding có vector trong các tài liệu (US-25: để embed truy vấn bằng đúng các model đó). */
    public List<String> modelsIn(List<Long> documentIds) {
        if (documentIds.isEmpty()) return List.of();
        return jdbc.query(con -> {
            var ps = con.prepareStatement("""
                    select distinct embed_model from chunk
                    where document_id = any(?) and embedding is not null and embed_model is not null order by embed_model""");
            ps.setArray(1, con.createArrayOf("bigint", documentIds.toArray(Long[]::new)));
            return ps;
        }, (rs, i) -> rs.getString(1));
    }

    /** Top-k đoạn của các tài liệu theo từ khóa (OR từ gốc tiếng Anh, chuẩn hóa độ dài) — US-12. */
    public List<Long> keywordTopK(List<Long> documentIds, String text, int k) {
        return keywordTopK(documentIds, null, text, k);
    }

    /** Như trên, chỉ trên đoạn thuộc {@code sectionIds} (null = mọi mục) — US-25 R-25-11. */
    public List<Long> keywordTopK(List<Long> documentIds, List<Long> sectionIds, String text, int k) {
        if (documentIds.isEmpty() || text == null || text.isBlank()) return List.of();
        Long[] ids = documentIds.toArray(Long[]::new);
        return jdbc.query(con -> {
            var ps = con.prepareStatement("""
                    with q as (
                      select string_agg(quote_literal(l), ' | ')::tsquery as query
                      from unnest(tsvector_to_array(to_tsvector('english', ?))) l)
                    select c.id from chunk c, q
                    where q.query is not null and c.document_id = any(?) and c.tsv @@ q.query
                      and (?::bigint[] is null or c.section_id = any(?::bigint[]))
                    order by ts_rank_cd(c.tsv, q.query, 2) desc, c.id limit ?""");
            var sections = sectionIds == null ? null : con.createArrayOf("bigint", sectionIds.toArray(Long[]::new));
            ps.setString(1, text);
            ps.setArray(2, con.createArrayOf("bigint", ids));
            ps.setArray(3, sections);
            ps.setArray(4, sections);
            ps.setInt(5, k);
            return ps;
        }, (rs, i) -> rs.getLong(1));
    }
}
