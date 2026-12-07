package vn.ontap.qa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ontap.ingest.IndexRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Đọc đoạn + metadata (mục/trang hoặc bộ slide/số slide, vai trò) — nguồn duy nhất cho nhãn trích dẫn. */
@Repository
public class ChunkRepository {

    /**
     * Đoạn kèm metadata. CHÍNH: {@code section} = số mục (hoặc tiêu đề nếu mục không đánh số), {@code page} = trang in.
     * PHỤ (US-12): {@code section} = tên bộ slide không đuôi, {@code sectionTitle} = tiêu đề slide, {@code page} = số slide.
     */
    public record ChunkMeta(long id, String text, String section, String sectionTitle, int page, String role) {
        public String label() {
            return "SECONDARY".equals(role) ? "[" + section + ", slide " + page + "]" : "[" + section + ", tr. " + page + "]";
        }

        /** Phần "(…)" trong ngữ cảnh gửi mô hình. */
        public String where() {
            return "SECONDARY".equals(role) ? section + ", slide " + page : section + ", tr. " + page;
        }
    }

    private static final String SELECT = """
            select c.id, c.text, c.page, s.number, s.title, d.role, d.filename, su.title as slide_title
            from chunk c join document d on d.id = c.document_id
            left join section s on s.id = c.section_id
            left join slide_unit su on su.id = c.slide_id
            """;

    private static final RowMapper<ChunkMeta> MAPPER = (rs, i) -> {
        String role = rs.getString("role");
        if ("SECONDARY".equals(role)) {
            return new ChunkMeta(rs.getLong("id"), rs.getString("text"), deckName(rs.getString("filename")),
                    rs.getString("slide_title"), rs.getInt("page"), role);
        }
        String number = rs.getString("number");
        String title = rs.getString("title");
        return new ChunkMeta(rs.getLong("id"), rs.getString("text"), number != null ? number : title,
                stripNumber(title, number), rs.getInt("page"), role);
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

    /** Đoạn theo đúng thứ tự {@code ids} (bỏ id không tồn tại). */
    public List<ChunkMeta> findByIds(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        String in = String.join(",", ids.stream().map(x -> "?").toList());
        Map<Long, ChunkMeta> byId = new LinkedHashMap<>();
        jdbc.query(SELECT + " where c.id in (" + in + ")", MAPPER, ids.toArray()).forEach(m -> byId.put(m.id(), m));
        List<ChunkMeta> out = new ArrayList<>(ids.size());
        for (Long id : ids) if (byId.containsKey(id)) out.add(byId.get(id));
        return out;
    }

    public int countByDocument(long documentId) {
        // US-25: đoạn chưa có vector vẫn tìm được theo từ khóa
        Integer n = jdbc.queryForObject("select count(*) from chunk where document_id = ?",
                Integer.class, documentId);
        return n == null ? 0 : n;
    }

    /** Top-k theo khoảng cách cosine trong một tài liệu (S-11-3). */
    public List<ChunkMeta> topKByVector(long documentId, float[] query, int k) {
        return tx.execute(status -> {
            jdbc.queryForObject("select set_config('hnsw.iterative_scan', 'relaxed_order', true)", String.class);
            return jdbc.query(SELECT + " where c.document_id = ? and c.embedding is not null"
                            + " order by c.embedding <=> ?::vector limit ?",
                    MAPPER, documentId, IndexRepository.vectorLiteral(query), k);
        });
    }

    /** "2A-Stacks.pptx" → "2A-Stacks". */
    static String deckName(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    static String stripNumber(String title, String number) {
        if (title == null || number == null) return title;
        String t = title.replaceFirst("(?i)^chapter\\s+", "");
        if (t.startsWith(number)) t = t.substring(number.length()).replaceFirst("^[\\s:.\\-–]+", "");
        return t.isBlank() ? title : t;
    }
}
