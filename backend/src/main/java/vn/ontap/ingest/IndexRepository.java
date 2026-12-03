package vn.ontap.ingest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/** Lưu mục lục và đoạn (vector pgvector + tsvector có tách camelCase). */
@Repository
public class IndexRepository {

    private final JdbcTemplate jdbc;

    public IndexRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void clear(long documentId) {
        jdbc.update("delete from chunk where document_id = ?", documentId);
        jdbc.update("delete from section where document_id = ?", documentId);
    }

    /** @return id DB của từng section, cùng thứ tự với danh sách vào. */
    public List<Long> insertSections(long documentId, List<ParsedSection> sections) {
        List<Long> ids = new ArrayList<>(sections.size());
        for (int i = 0; i < sections.size(); i++) {
            ParsedSection s = sections.get(i);
            Long parent = s.parentIndex() >= 0 ? ids.get(s.parentIndex()) : null;
            ids.add(jdbc.queryForObject("""
                    insert into section(document_id, parent_id, ord, number, title, level, pdf_page, printed_page)
                    values (?, ?, ?, ?, ?, ?, ?, ?) returning id""", Long.class,
                    documentId, parent, i, s.number(), clean(s.title()), s.level(), s.pdfPage(), s.printedPage()));
        }
        return ids;
    }

    public void insertChunks(long documentId, List<Long> sectionIds, List<ChunkDraft> chunks, List<float[]> vectors) {
        List<Object[]> args = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            ChunkDraft c = chunks.get(i);
            String text = clean(c.text());
            args.add(new Object[]{documentId, sectionIds.get(c.sectionIndex()), c.ord(), text, c.printedPage(),
                    c.pdfPage(), c.wordCount(), vectorLiteral(vectors.get(i)), text + " " + CamelCaseSplitter.expand(text)});
        }
        jdbc.batchUpdate("""
                insert into chunk(document_id, section_id, ord, text, kind, page, pdf_page, token_count, embedding, tsv)
                values (?, ?, ?, ?, 'TEXT', ?, ?, ?, ?::vector, to_tsvector('english', ?))""", args);
    }

    public static String vectorLiteral(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 10).append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }

    /** PostgreSQL không nhận ký tự NUL trong text. */
    private static String clean(String s) {
        return s == null ? null : s.replace("\u0000", "");
    }
}
