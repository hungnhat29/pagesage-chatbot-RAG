package vn.ontap.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class DocumentRepository {

    public record DocumentRow(long id, long courseId, String role, String filename, String storagePath,
                              String status, Integer pageCount, String warning, String contentSha256,
                              String indexSignature) {}

    /** Dạng trả về trong {@code Course.mainDocument} (plan US-01). */
    public record DocumentSummary(long id, String filename, String role, String status, Integer pageCount,
                                  String warning, Long jobId) {}

    private final JdbcTemplate jdbc;

    public DocumentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public long insert(long courseId, String role, String filename, long sizeBytes) {
        return jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status)
                values (?, ?, ?, ?, 'PROCESSING') returning id""", Long.class, courseId, role, filename, sizeBytes);
    }

    public void setStoragePath(long id, String path) {
        jdbc.update("update document set storage_path = ? where id = ?", path, id);
    }

    /** Mã băm nội dung + chữ ký chỉ mục, khóa cache cấp file (R-24-5a). */
    public void setContent(long id, String sha256, String indexSignature) {
        jdbc.update("update document set content_sha256 = ?, index_signature = ? where id = ?", sha256, indexSignature, id);
    }

    /** Đã đọc PDF + lưu đoạn PENDING: số trang, cảnh báo; trạng thái giữ PROCESSING tới khi tạo chỉ mục xong (S-24-1). */
    public void setParsed(long id, int pageCount, String warning) {
        jdbc.update("update document set page_count = ?, warning = ? where id = ?", pageCount, warning, id);
    }

    public Optional<DocumentRow> findById(long id) {
        return jdbc.query("""
                select id, course_id, role, filename, storage_path, status, page_count, warning, content_sha256, index_signature
                from document where id = ?""", (rs, i) -> new DocumentRow(
                rs.getLong("id"), rs.getLong("course_id"), rs.getString("role"), rs.getString("filename"),
                rs.getString("storage_path"), rs.getString("status"), (Integer) rs.getObject("page_count"),
                rs.getString("warning"), rs.getString("content_sha256"), rs.getString("index_signature")), id)
                .stream().findFirst();
    }

    public Optional<DocumentRow> findMain(long courseId) {
        return jdbc.query("select id from document where course_id = ? and role = 'MAIN'",
                (rs, i) -> rs.getLong(1), courseId).stream().findFirst().flatMap(this::findById);
    }

    public Optional<DocumentSummary> findMainSummary(long courseId) {
        return jdbc.query("""
                select d.id, d.filename, d.role, d.status, d.page_count, d.warning,
                       (select j.id from job j where j.document_id = d.id order by j.id desc limit 1) as job_id
                from document d where d.course_id = ? and d.role = 'MAIN'""", (rs, i) -> new DocumentSummary(
                rs.getLong("id"), rs.getString("filename"), rs.getString("role"), rs.getString("status"),
                (Integer) rs.getObject("page_count"), rs.getString("warning"), (Long) rs.getObject("job_id")),
                courseId).stream().findFirst();
    }

    /** Tài liệu PHỤ của môn theo thứ tự tải (US-02). */
    public List<DocumentSummary> findSecondarySummaries(long courseId) {
        return jdbc.query("""
                select d.id, d.filename, d.role, d.status, d.page_count, d.warning,
                       (select j.id from job j where j.document_id = d.id order by j.id desc limit 1) as job_id
                from document d where d.course_id = ? and d.role = 'SECONDARY'
                order by d.created_at, d.id""", (rs, i) -> new DocumentSummary(
                rs.getLong("id"), rs.getString("filename"), rs.getString("role"), rs.getString("status"),
                (Integer) rs.getObject("page_count"), rs.getString("warning"), (Long) rs.getObject("job_id")),
                courseId);
    }

    public void delete(long id) {
        jdbc.update("delete from document where id = ?", id);
    }

    public void setStatus(long id, String status) {
        jdbc.update("update document set status = ? where id = ?", status, id);
    }

    public void markReady(long id, int pageCount, String warning) {
        jdbc.update("update document set status = 'READY', page_count = ?, warning = ? where id = ?", pageCount, warning, id);
    }
}
