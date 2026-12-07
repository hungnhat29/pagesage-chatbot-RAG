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

    /** Top-k đoạn của {@code documentId} gần nhất với embedding đã lưu của slide {@code slideId}. */
    public List<VectorHit> vectorTopKForSlide(long documentId, long slideId, int k) {
        return tx.execute(status -> {
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query("""
                    with q as (select embedding from chunk where slide_id = ? and embedding is not null limit 1)
                    select c.id, c.section_id, s.number, 1 - (c.embedding <=> q.embedding) as sim
                    from chunk c join section s on s.id = c.section_id, q
                    where c.document_id = ? and c.embedding is not null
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

    /** Top-k đoạn của các tài liệu {@code documentIds} gần nhất với vector {@code query}. */
    public List<ChunkSim> vectorTopK(List<Long> documentIds, float[] query, int k) {
        if (documentIds.isEmpty()) return List.of();
        Long[] ids = documentIds.toArray(Long[]::new);
        return tx.execute(status -> {
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query(con -> {
                var ps = con.prepareStatement("""
                        select c.id, 1 - (c.embedding <=> ?::vector) as sim from chunk c
                        where c.document_id = any(?) and c.embedding is not null
                        order by c.embedding <=> ?::vector limit ?""");
                String v = vn.ontap.ingest.IndexRepository.vectorLiteral(query);
                ps.setString(1, v);
                ps.setArray(2, con.createArrayOf("bigint", ids));
                ps.setString(3, v);
                ps.setInt(4, k);
                return ps;
            }, (rs, i) -> new ChunkSim(rs.getLong("id"), rs.getDouble("sim")));
        });
    }

    /** US-25 (khung): lọc theo model — chưa có hành vi. */
    public List<ChunkSim> vectorTopK(List<Long> documentIds, String model, float[] query, int k) {
        return vectorTopK(documentIds, query, k);
    }

    /** Top-k đoạn của các tài liệu theo từ khóa (OR từ gốc tiếng Anh, chuẩn hóa độ dài) — US-12. */
    public List<Long> keywordTopK(List<Long> documentIds, String text, int k) {
        if (documentIds.isEmpty() || text == null || text.isBlank()) return List.of();
        Long[] ids = documentIds.toArray(Long[]::new);
        return jdbc.query(con -> {
            var ps = con.prepareStatement("""
                    with q as (
                      select string_agg(quote_literal(l), ' | ')::tsquery as query
                      from unnest(tsvector_to_array(to_tsvector('english', ?))) l)
                    select c.id from chunk c, q
                    where q.query is not null and c.document_id = any(?) and c.tsv @@ q.query
                    order by ts_rank_cd(c.tsv, q.query, 2) desc, c.id limit ?""");
            ps.setString(1, text);
            ps.setArray(2, con.createArrayOf("bigint", ids));
            ps.setInt(3, k);
            return ps;
        }, (rs, i) -> rs.getLong(1));
    }
}
