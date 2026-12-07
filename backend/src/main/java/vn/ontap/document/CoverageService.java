package vn.ontap.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Độ phủ chỉ mục của một tài liệu (R-24-10): phần đã xử lý được giữ lại tới đâu và dùng được tính năng nào (S-24-30);
 * trạng thái chỉ mục theo từng mục của mục lục (S-24-31).
 */
@Service
public class CoverageService {

    /** {@code totalChunks} = đoạn đủ điều kiện (không tính SKIPPED, R-25-5). */
    public record Coverage(long documentId, String status, int embeddedChunks, int totalChunks, int failedChunks,
                           Integer indexedThroughPrintedPage, Integer lastPrintedPage, int chaptersComplete,
                           int chaptersTotal, List<FeatureRules.Feature> features, int skippedChunks) {}

    /** Số đoạn DONE/tổng của một mục, gộp cả mục con. */
    public record SectionCount(int done, int total) {
        public String state() {
            if (total == 0) return "NONE";
            if (done == total) return "DONE";
            return done == 0 ? "PENDING" : "PARTIAL";
        }
    }

    private final JdbcTemplate jdbc;
    private final DocumentRepository documents;
    private final String primaryModel;

    public CoverageService(JdbcTemplate jdbc, DocumentRepository documents, vn.ontap.ai.AiProperties ai) {
        this.jdbc = jdbc;
        this.documents = documents;
        this.primaryModel = ai.embeddingModel();
    }

    public Coverage coverage(long documentId) {
        var doc = documents.findById(documentId)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        record Totals(int total, int done, int failed, int skipped, Integer firstGap, Integer lastPage) {}
        Totals t = jdbc.queryForObject("""
                select count(*) filter (where embed_status <> 'SKIPPED') total,
                       count(*) filter (where embed_status = 'DONE') done,
                       count(*) filter (where embed_status = 'FAILED') failed,
                       count(*) filter (where embed_status = 'SKIPPED') skipped,
                       min(ord) filter (where embed_status in ('PENDING', 'FAILED')) first_gap, max(page) last_page
                from chunk where document_id = ?""", (rs, i) -> new Totals(rs.getInt("total"), rs.getInt("done"),
                rs.getInt("failed"), rs.getInt("skipped"), (Integer) rs.getObject("first_gap"),
                (Integer) rs.getObject("last_page")), documentId);

        Integer through;
        if (t.total() == 0) through = null;
        else if (t.firstGap() == null) through = t.lastPage();
        else through = jdbc.query("""
                select page from chunk where document_id = ? and ord < ? order by ord desc limit 1""",
                (rs, i) -> (Integer) rs.getObject(1), documentId, t.firstGap()).stream().findFirst().orElse(null);

        Map<Long, SectionCount> counts = sectionCounts(documentId);
        List<Long> chapters = jdbc.queryForList(
                "select id from section where document_id = ? and parent_id is null", Long.class, documentId);
        int complete = (int) chapters.stream().map(id -> counts.getOrDefault(id, new SectionCount(0, 0)))
                .filter(c -> c.total() > 0 && c.done() == c.total()).count();

        return new Coverage(doc.id(), doc.status(), t.done(), t.total(), t.failed(), through, t.lastPage(), complete,
                chapters.size(), FeatureRules.evaluate(doc.status(), t.total() + t.skipped(),
                        FeatureRules.indexPercent(t.done(), t.total())), t.skipped());
    }

    /**
     * Trạng thái chỉ mục dùng khi tìm kiếm (US-25): độ phủ x % và số đoạn dự phòng. {@code partial} khi chưa đủ vector
     * hoặc còn đoạn dự phòng — kết quả tìm có thể chưa đầy đủ.
     */
    public record IndexState(int percent, int fallback) {
        public boolean partial() { return percent < 100 || fallback > 0; }

        public String note() {
            if (percent < 100) return String.format(vn.ontap.common.Messages.INDEX_NOTE, percent);
            return fallback > 0 ? vn.ontap.common.Messages.FALLBACK_NOTE : null;
        }
    }

    /** Tên model embedding chính — vector của model khác là vector dự phòng. */
    public String primaryModel() { return primaryModel; }

    public IndexState indexState(long documentId) {
        return jdbc.queryForObject("""
                select count(*) filter (where embed_status = 'DONE') done, count(*) filter (where embed_status <> 'SKIPPED') eligible,
                       count(*) filter (where embed_status = 'DONE' and embed_model <> ?) fallback
                from chunk where document_id = ?""", (rs, i) -> new IndexState(
                FeatureRules.indexPercent(rs.getInt(1), rs.getInt(2)), rs.getInt(3)), primaryModel, documentId);
    }

    /** Độ phủ vector x % của tài liệu (định nghĩa US-25: DONE / đủ điều kiện, không tính SKIPPED). */
    public int indexPercent(long documentId) {
        return jdbc.queryForObject("""
                select count(*) filter (where embed_status = 'DONE') done, count(*) filter (where embed_status <> 'SKIPPED') eligible
                from chunk where document_id = ?""", (rs, i) -> FeatureRules.indexPercent(rs.getInt(1), rs.getInt(2)), documentId);
    }

    /** Số đoạn DONE/tổng của từng mục, đã cộng dồn từ các mục con (S-24-31). */
    public Map<Long, SectionCount> sectionCounts(long documentId) {
        Map<Long, Long> parent = new HashMap<>();
        jdbc.query("select id, parent_id from section where document_id = ?",
                rs -> { parent.put(rs.getLong(1), (Long) rs.getObject(2)); }, documentId);
        Map<Long, int[]> acc = new HashMap<>();
        for (Long id : parent.keySet()) acc.put(id, new int[2]);
        jdbc.query("""
                select section_id, count(*) total, count(*) filter (where embed_status = 'DONE') done
                from chunk where document_id = ? and section_id is not null and embed_status <> 'SKIPPED'
                group by section_id""", rs -> {
            int total = rs.getInt("total");
            int done = rs.getInt("done");
            Long id = rs.getLong("section_id");
            // cộng vào mục và mọi mục tổ tiên; chặn vòng lặp nếu dữ liệu hỏng
            for (int depth = 0; id != null && acc.containsKey(id) && depth < 32; depth++) {
                int[] a = acc.get(id);
                a[0] += done;
                a[1] += total;
                id = parent.get(id);
            }
        }, documentId);
        Map<Long, SectionCount> out = new HashMap<>();
        acc.forEach((id, a) -> out.put(id, new SectionCount(a[0], a[1])));
        return out;
    }
}
