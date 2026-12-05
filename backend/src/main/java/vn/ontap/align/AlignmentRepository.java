package vn.ontap.align;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ontap.align.HybridRanker.SectionScore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lưu/đọc kết quả đối chiếu theo chế độ (US-06). */
@Repository
public class AlignmentRepository {

    public static final String HYBRID = "hybrid";
    public static final String KEYWORD = "keyword";

    public record Suggestion(int rank, long sectionId, String number, String title, int printedPage, double score) {}

    public record SlideResult(long slideId, int number, String title, boolean content, boolean notInBook,
                              List<Suggestion> suggestions) {}

    private final JdbcTemplate jdbc;

    public AlignmentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void clear(long documentId, String mode) {
        jdbc.update("delete from alignment where mode = ? and slide_id in (select id from slide_unit where document_id = ?)", mode, documentId);
        jdbc.update("delete from alignment_slide where mode = ? and slide_id in (select id from slide_unit where document_id = ?)", mode, documentId);
    }

    public void saveSlide(long slideId, String mode, boolean content, Double maxSimilarity, boolean notInBook) {
        jdbc.update("""
                insert into alignment_slide(slide_id, mode, content, max_similarity, not_in_book) values (?, ?, ?, ?, ?)
                on conflict (slide_id, mode) do update set content = excluded.content,
                  max_similarity = excluded.max_similarity, not_in_book = excluded.not_in_book""",
                slideId, mode, content, maxSimilarity, notInBook);
    }

    public void saveSuggestions(long slideId, String mode, List<SectionScore> top) {
        for (int i = 0; i < top.size(); i++) {
            jdbc.update("insert into alignment(slide_id, mode, section_id, rank, score) values (?, ?, ?, ?, ?)",
                    slideId, mode, top.get(i).sectionId(), i + 1, top.get(i).score());
        }
    }

    /** Mọi slide của bộ theo số thứ tự, kèm cờ và gợi ý (theo hạng) của chế độ đã cho. */
    public List<SlideResult> load(long documentId, String mode) {
        record Row(long slideId, int number, String title, boolean content, boolean notInBook) {}
        List<Row> rows = jdbc.query("""
                select s.id, s.number, s.title, a.content, a.not_in_book
                from slide_unit s join alignment_slide a on a.slide_id = s.id and a.mode = ?
                where s.document_id = ? order by s.number""",
                (rs, i) -> new Row(rs.getLong("id"), rs.getInt("number"), rs.getString("title"),
                        rs.getBoolean("content"), rs.getBoolean("not_in_book")), mode, documentId);
        Map<Long, List<Suggestion>> sugg = new LinkedHashMap<>();
        jdbc.query("""
                select a.slide_id, a.rank, a.section_id, sec.number, sec.title, sec.printed_page, a.score
                from alignment a join slide_unit s on s.id = a.slide_id join section sec on sec.id = a.section_id
                where s.document_id = ? and a.mode = ? order by a.slide_id, a.rank""",
                rs -> {
                    sugg.computeIfAbsent(rs.getLong("slide_id"), k -> new ArrayList<>()).add(new Suggestion(
                            rs.getInt("rank"), rs.getLong("section_id"), rs.getString("number"), rs.getString("title"),
                            rs.getInt("printed_page"), rs.getDouble("score")));
                }, documentId, mode);
        List<SlideResult> out = new ArrayList<>(rows.size());
        for (Row r : rows) {
            out.add(new SlideResult(r.slideId(), r.number(), r.title(), r.content(), r.notInBook(),
                    sugg.getOrDefault(r.slideId(), List.of())));
        }
        return out;
    }
}
