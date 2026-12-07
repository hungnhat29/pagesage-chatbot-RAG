package vn.ontap.discrepancy;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Bảng claim (US-08). */
@Repository
public class DiscrepancyRepository {

    public record Item(long id, int slideNumber, String slideTitle, String claim, String slideQuote, String label,
                       String bookQuote, Long chunkId, String section, String sectionTitle, Integer page,
                       String explanation, String status, String follow, boolean indexPartial) {}

    private static final String SELECT = """
            select cl.id, su.number as slide_number, su.title as slide_title, cl.text_vi, cl.slide_quote, cl.label,
                   cl.book_quote, cl.chunk_id, s.number as section, s.title as section_title, c.page, cl.explanation,
                   cl.status, cl.follow, cl.index_partial
            from claim cl join slide_unit su on su.id = cl.slide_id
            left join chunk c on c.id = cl.chunk_id left join section s on s.id = c.section_id
            """;

    private static final RowMapper<Item> MAPPER = (rs, i) -> new Item(rs.getLong("id"), rs.getInt("slide_number"),
            rs.getString("slide_title"), rs.getString("text_vi"), rs.getString("slide_quote"), rs.getString("label"),
            rs.getString("book_quote"), (Long) rs.getObject("chunk_id"), rs.getString("section"), rs.getString("section_title"),
            (Integer) rs.getObject("page"), rs.getString("explanation"), rs.getString("status"), rs.getString("follow"),
            rs.getBoolean("index_partial"));

    private final JdbcTemplate jdbc;

    public DiscrepancyRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Quyết định hiện có: "slideId\ntextEn" → {status, follow}. */
    public Map<String, String[]> decisions(long deckId) {
        Map<String, String[]> out = new HashMap<>();
        jdbc.query("""
                select cl.slide_id, cl.text_en, cl.status, cl.follow from claim cl join slide_unit su on su.id = cl.slide_id
                where su.document_id = ? and cl.status <> 'PENDING'""",
                rs -> { out.put(rs.getLong(1) + "\n" + rs.getString(2), new String[]{rs.getString(3), rs.getString(4)}); }, deckId);
        return out;
    }

    public void clear(long deckId) {
        jdbc.update("delete from claim where slide_id in (select id from slide_unit where document_id = ?)", deckId);
    }

    void insert(long slideId, int ord, DiscrepancyPipeline.Claim c, QuoteCheck.Verdict v, String promptVersion,
                String status, String follow, boolean indexPartial, int indexCoverage) {
        jdbc.update("""
                insert into claim(slide_id, ord, text_vi, text_en, slide_quote, label, chunk_id, book_quote, explanation,
                                  status, follow, prompt_version, index_partial, index_coverage)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                slideId, ord, c.textVi(), c.textEn(), c.slideQuote(), v.label(), v.chunkId(), v.bookQuote(), v.explanation(),
                status, follow, promptVersion, indexPartial, indexCoverage);
    }

    /** Độ phủ chỉ mục lúc rà soát (US-25); null = chưa có khẳng định hoặc rà trước US-25. */
    public Integer indexCoverage(long deckId) {
        return jdbc.queryForObject("""
                select min(cl.index_coverage) from claim cl join slide_unit su on su.id = cl.slide_id
                where su.document_id = ?""", Integer.class, deckId);
    }

    public List<Item> list(long deckId) {
        return jdbc.query(SELECT + " where su.document_id = ? order by su.number, cl.ord", MAPPER, deckId);
    }

    public Optional<Item> find(long id) {
        return jdbc.query(SELECT + " where cl.id = ?", MAPPER, id).stream().findFirst();
    }

    public boolean update(long id, String status, String follow) {
        return jdbc.update("update claim set status = ?, follow = ?, updated_at = now() where id = ?", status, follow, id) > 0;
    }

    /** Số slide đã có khẳng định chấm bằng đúng phiên bản prompt chấm hiện tại. */
    public boolean slideJudgedWith(long slideId, String version) {
        Integer n = jdbc.queryForObject("select count(*) from claim where slide_id = ? and prompt_version = ?", Integer.class,
                slideId, version);
        return n != null && n > 0;
    }
}
