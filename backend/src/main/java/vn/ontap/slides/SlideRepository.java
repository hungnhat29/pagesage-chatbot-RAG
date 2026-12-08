package vn.ontap.slides;

import vn.ontap.common.Messages;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ontap.ingest.CamelCaseSplitter;
import vn.ontap.ingest.IndexRepository;

import java.util.ArrayList;
import java.util.List;

/** Bảng slide_unit và đoạn tìm kiếm của slide (US-02). */
@Repository
public class SlideRepository {

    public record SlideRow(long id, int number, String title, String text, boolean hasImage) {}

    private final JdbcTemplate jdbc;

    public SlideRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Xóa slide cũ (đoạn đi theo nhờ ON DELETE CASCADE) — dùng khi chạy lại job. */
    public void clear(long documentId) {
        jdbc.update("delete from chunk where document_id = ?", documentId);
        jdbc.update("delete from slide_unit where document_id = ?", documentId);
    }

    public List<Long> insertSlides(long documentId, List<SlideText> slides) {
        List<Long> ids = new ArrayList<>(slides.size());
        for (SlideText s : slides) {
            ids.add(jdbc.queryForObject("""
                    insert into slide_unit(document_id, number, title, text, has_image)
                    values (?, ?, ?, ?, ?) returning id""", Long.class,
                    documentId, s.number(), s.title(), s.text(), s.hasImage()));
        }
        return ids;
    }

    public List<Long> slideIds(long documentId) {
        return jdbc.queryForList("select id from slide_unit where document_id=? order by number", Long.class, documentId);
    }

    public boolean hasChunk(long documentId, long slideId) {
        Boolean exists = jdbc.queryForObject("select exists(select 1 from chunk where document_id=? and slide_id=? and embed_status='DONE')",
                Boolean.class, documentId, slideId);
        return Boolean.TRUE.equals(exists);
    }

    public void deleteFailedChunk(long documentId, long slideId) {
        jdbc.update("delete from chunk where document_id=? and slide_id=? and embed_status='FAILED'", documentId, slideId);
    }

    /** Một đoạn cho mỗi slide có chữ; {@code page} = {@code pdf_page} = số slide. */
    /** {@code vector == null} (vector rỗng, S-24-25) → đoạn FAILED, vẫn tìm được theo từ khóa. */
    public void insertChunk(long documentId, long slideId, SlideText slide, int wordCount, float[] vector) {
        String text = slide.fullText();
        jdbc.update("""
                insert into chunk(document_id, slide_id, ord, text, kind, page, pdf_page, token_count, embedding, tsv,
                                  embed_status, embed_attempts, embed_error)
                values (?, ?, ?, ?, 'SLIDE', ?, ?, ?, ?::vector, to_tsvector('english', ?), ?, 1, ?)""",
                documentId, slideId, slide.number(), text, slide.number(), slide.number(), wordCount,
                vector == null ? null : IndexRepository.vectorLiteral(vector), text + " " + CamelCaseSplitter.expand(text),
                vector == null ? "FAILED" : "DONE", vector == null ? Messages.EMPTY_VECTOR : null);
    }

    public List<SlideRow> list(long documentId) {
        return jdbc.query("select id, number, title, text, has_image from slide_unit where document_id = ? order by number",
                (rs, i) -> new SlideRow(rs.getLong("id"), rs.getInt("number"), rs.getString("title"),
                        rs.getString("text"), rs.getBoolean("has_image")), documentId);
    }
}
