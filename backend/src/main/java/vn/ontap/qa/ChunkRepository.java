package vn.ontap.qa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ontap.ingest.IndexRepository;

import java.util.List;
import java.util.Optional;

/** Đọc đoạn + metadata (mục, trang, vai trò) — nguồn duy nhất cho số trang trong trích dẫn. */
@Repository
public class ChunkRepository {

    /** Đoạn kèm metadata. {@code section} = số mục (hoặc tiêu đề nếu mục không đánh số). */
    public record ChunkMeta(long id, String text, String section, String sectionTitle, int page, String role) {
        public String label() { return "[" + section + ", tr. " + page + "]"; }
    }

    private static final String SELECT = """
            select c.id, c.text, c.page, s.number, s.title, d.role
            from chunk c join section s on s.id = c.section_id join document d on d.id = c.document_id
            """;

    private static final RowMapper<ChunkMeta> MAPPER = (rs, i) -> {
        String number = rs.getString("number");
        String title = rs.getString("title");
        return new ChunkMeta(rs.getLong("id"), rs.getString("text"), number != null ? number : title,
                stripNumber(title, number), rs.getInt("page"), rs.getString("role"));
    };

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public ChunkRepository(JdbcTemplate jdbc, TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.tx = tx;
    }

    public Optional<ChunkMeta> findById(long id) {
        return jdbc.query(SELECT + " where c.id = ?", MAPPER, id).stream().findFirst();
    }

    public int countByDocument(long documentId) {
        Integer n = jdbc.queryForObject("select count(*) from chunk where document_id = ? and embedding is not null",
                Integer.class, documentId);
        return n == null ? 0 : n;
    }

    /** Top-k theo khoảng cách cosine trong một tài liệu (S-11-3). */
    public List<ChunkMeta> topKByVector(long documentId, float[] query, int k) {
        return tx.execute(status -> {
            // pgvector ≥ 0.8: quét HNSW lặp để lọc theo tài liệu không làm hụt kết quả
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query(SELECT + " where c.document_id = ? and c.embedding is not null"
                            + " order by c.embedding <=> ?::vector limit ?",
                    MAPPER, documentId, IndexRepository.vectorLiteral(query), k);
        });
    }

    static String stripNumber(String title, String number) {
        if (title == null || number == null) return title;
        String t = title.replaceFirst("(?i)^chapter\\s+", "");
        if (t.startsWith(number)) t = t.substring(number.length()).replaceFirst("^[\\s:.\\-–]+", "");
        return t.isBlank() ? title : t;
    }
}
