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

    /**
     * R-24-1: đoạn được lưu trước khi có vector — {@code embedding NULL}, {@code tsv} có sẵn, {@code PENDING}.
     * R-25-5: đoạn của mục phần đầu/cuối sách ({@code skippedSections}, chỉ số trong danh sách mục) là {@code SKIPPED}.
     */
    public void insertChunks(long documentId, List<Long> sectionIds, List<ChunkDraft> chunks,
                             java.util.Set<Integer> skippedSections) {
        List<Object[]> args = new ArrayList<>(chunks.size());
        for (ChunkDraft c : chunks) {
            String text = clean(c.text());
            args.add(new Object[]{documentId, sectionIds.get(c.sectionIndex()), c.ord(), text, c.printedPage(),
                    c.pdfPage(), c.wordCount(), text + " " + CamelCaseSplitter.expand(text),
                    skippedSections.contains(c.sectionIndex()) ? "SKIPPED" : "PENDING"});
        }
        jdbc.batchUpdate("""
                insert into chunk(document_id, section_id, ord, text, kind, page, pdf_page, token_count, tsv, embed_status)
                values (?, ?, ?, ?, 'TEXT', ?, ?, ?, to_tsvector('english', ?), ?)""", args);
    }

    public boolean hasChunks(long documentId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from chunk where document_id = ?)",
                Boolean.class, documentId));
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
