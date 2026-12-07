package vn.ontap.ingest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Cache cấp file (R-24-5a, S-24-20, 21): tài liệu mới có cùng SHA-256 nội dung + cùng chữ ký chỉ mục với một tài liệu
 * READY/PARTIAL (không có job RUNNING) thì sao chép mục lục, đoạn, vector của nó thay vì đọc PDF và gọi Gemini.
 * Bản sao độc lập (id mới) nên xóa môn nguồn không ảnh hưởng.
 */
@Component
public class IndexReuse {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final EmbeddingPriority priority;

    public IndexReuse(JdbcTemplate jdbc, TransactionTemplate tx, EmbeddingPriority priority) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.priority = priority;
    }

    public Optional<Long> findDonor(String sha256, String signature, long excludeDocumentId) {
        if (sha256 == null || signature == null) return Optional.empty();
        return jdbc.query("""
                select d.id from document d
                where d.content_sha256 = ? and d.index_signature = ? and d.id <> ? and d.role = 'MAIN'
                  and d.status in ('READY', 'PARTIAL')
                  and exists (select 1 from chunk c where c.document_id = d.id)
                  and not exists (select 1 from job j where j.document_id = d.id and j.status = 'RUNNING')
                order by (d.status = 'READY') desc,
                         (select count(*) from chunk c where c.document_id = d.id and c.embed_status = 'DONE') desc, d.id
                limit 1""", (rs, i) -> rs.getLong(1), sha256, signature, excludeDocumentId).stream().findFirst();
    }

    /** @return true nếu đã sao chép từ một tài liệu nguồn */
    public boolean tryCopy(long documentId, String sha256, String signature) {
        Optional<Long> donor = findDonor(sha256, signature, documentId);
        if (donor.isEmpty()) return false;
        long from = donor.get();
        tx.executeWithoutResult(status -> copy(from, documentId));
        // S-25-B: thứ tự embed phần còn thiếu theo danh sách đọc của môn ĐÍCH
        priority.recompute(documentId);
        return true;
    }

    private void copy(long from, long to) {
        jdbc.update("delete from chunk where document_id = ?", to);
        jdbc.update("delete from section where document_id = ?", to);
        record Sec(long id, Long parentId, int ord, String number, String title, int level, int pdfPage, int printedPage) {}
        List<Sec> sections = jdbc.query("""
                select id, parent_id, ord, number, title, level, pdf_page, printed_page from section
                where document_id = ? order by ord, id""", (rs, i) -> new Sec(rs.getLong("id"), (Long) rs.getObject("parent_id"),
                rs.getInt("ord"), rs.getString("number"), rs.getString("title"), rs.getInt("level"), rs.getInt("pdf_page"),
                rs.getInt("printed_page")), from);
        java.util.Map<Long, Long> map = new java.util.HashMap<>();
        for (Sec s : sections) {
            Long parent = s.parentId() == null ? null : map.get(s.parentId());
            map.put(s.id(), jdbc.queryForObject("""
                    insert into section(document_id, parent_id, ord, number, title, level, pdf_page, printed_page)
                    values (?, ?, ?, ?, ?, ?, ?, ?) returning id""", Long.class,
                    to, parent, s.ord(), s.number(), s.title(), s.level(), s.pdfPage(), s.printedPage()));
        }
        List<Long> oldIds = new ArrayList<>(map.keySet());
        List<Long> newIds = oldIds.stream().map(map::get).toList();
        jdbc.update("""
                insert into chunk(document_id, section_id, ord, text, kind, page, pdf_page, token_count, embedding, tsv,
                                  embed_status, embed_attempts, embed_model)
                select ?, m.new_id, c.ord, c.text, c.kind, c.page, c.pdf_page, c.token_count, c.embedding, c.tsv,
                       case when c.embed_status in ('DONE', 'SKIPPED') then c.embed_status else 'PENDING' end, 0,
                       case when c.embed_status = 'DONE' then c.embed_model end
                from chunk c join unnest(?::bigint[], ?::bigint[]) as m(old_id, new_id) on m.old_id = c.section_id
                where c.document_id = ?""", ps -> {
            ps.setLong(1, to);
            ps.setArray(2, ps.getConnection().createArrayOf("bigint", oldIds.toArray()));
            ps.setArray(3, ps.getConnection().createArrayOf("bigint", newIds.toArray()));
            ps.setLong(4, from);
        });
        jdbc.update("""
                update document t set page_count = s.page_count, warning = s.warning
                from document s where s.id = ? and t.id = ?""", from, to);
    }
}
