package vn.ontap.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.ingest.EmbeddingPriority;
import vn.ontap.ingest.FrontBackMatter;
import vn.ontap.job.JobService;

import java.util.List;

/**
 * Phần đầu/cuối sách không tạo chỉ mục (R-25-5, S-25-16): xem danh sách, bật lại (đoạn → PENDING, job INGEST chạy tiếp)
 * và bỏ lại (đoạn chưa DONE → SKIPPED; đoạn đã DONE giữ vector).
 */
@Service
public class EmbedSkipService {

    public record EmbedSkip(long sectionId, String title, int printedPage, int chunks, boolean skipped) {}

    /** Mục + toàn bộ mục con của nó. */
    private static final String SUBTREE = """
            with recursive t(id) as (select ?::bigint union all select s.id from section s join t on s.parent_id = t.id)
            """;

    private final JdbcTemplate jdbc;
    private final DocumentRepository documents;
    private final EmbeddingPriority priority;
    private final JobService jobs;
    private final TransactionTemplate tx;

    public EmbedSkipService(JdbcTemplate jdbc, DocumentRepository documents, EmbeddingPriority priority, JobService jobs,
                            TransactionTemplate tx) {
        this.jdbc = jdbc;
        this.documents = documents;
        this.priority = priority;
        this.jobs = jobs;
        this.tx = tx;
    }

    public List<EmbedSkip> list(long documentId) {
        requireDocument(documentId);
        record Sec(long id, String number, String title) {}
        return jdbc.query("select id, number, title from section where document_id = ? order by ord, id",
                        (rs, i) -> new Sec(rs.getLong(1), rs.getString(2), rs.getString(3)), documentId).stream()
                .filter(s -> FrontBackMatter.isSkippable(s.number(), s.title()))
                .map(s -> view(s.id()))
                .filter(v -> v.chunks() > 0)
                .toList();
    }

    public EmbedSkip set(long documentId, long sectionId, boolean skipped) {
        var doc = requireDocument(documentId);
        record Sec(String number, String title) {}
        Sec sec = jdbc.query("select number, title from section where id = ? and document_id = ?",
                        (rs, i) -> new Sec(rs.getString(1), rs.getString(2)), sectionId, documentId).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", Messages.SECTION_NOT_FOUND));
        if (!FrontBackMatter.isSkippable(sec.number(), sec.title()) && !view(sectionId).skipped()) {
            throw ApiException.conflict("NOT_SKIPPABLE", Messages.NOT_SKIPPABLE);
        }
        if (skipped) {
            jdbc.update(SUBTREE + """
                    update chunk set embed_status = 'SKIPPED', embed_lease_until = null, embed_error = null
                    where section_id in (select id from t) and embed_status in ('PENDING', 'FAILED')""", sectionId);
        } else {
            int changed = tx.execute(status -> {
                int n = jdbc.update(SUBTREE + """
                        update chunk set embed_status = 'PENDING', embed_lease_until = null
                        where section_id in (select id from t) and embed_status = 'SKIPPED'""", sectionId);
                if (n > 0 && "READY".equals(documents.findById(documentId).map(DocumentRepository.DocumentRow::status)
                        .orElse(null))) {
                    documents.setStatus(documentId, "PARTIAL");
                }
                return n;
            });
            if (changed > 0) {
                priority.recompute(documentId);
                jobs.reindex(doc.id());
            }
        }
        return view(sectionId);
    }

    private EmbedSkip view(long sectionId) {
        return jdbc.queryForObject(SUBTREE + """
                select s.id, s.title, s.printed_page,
                       (select count(*) from chunk c where c.section_id in (select id from t)) chunks,
                       exists (select 1 from chunk c where c.section_id in (select id from t)
                               and c.embed_status = 'SKIPPED') skipped
                from section s where s.id = ?""", (rs, i) -> new EmbedSkip(rs.getLong("id"), rs.getString("title"),
                rs.getInt("printed_page"), rs.getInt("chunks"), rs.getBoolean("skipped")), sectionId, sectionId);
    }

    private DocumentRepository.DocumentRow requireDocument(long documentId) {
        return documents.findById(documentId)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
    }
}
