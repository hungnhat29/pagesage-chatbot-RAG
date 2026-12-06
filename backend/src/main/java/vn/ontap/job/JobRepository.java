package vn.ontap.job;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Bảng job: trạng thái + tiến độ lưu trong DB để tải lại trang vẫn đúng (R-01-2). */
@Repository
public class JobRepository {

    public record JobView(long id, long documentId, String status, int progress, String stage, String error) {}

    private static final RowMapper<JobView> MAPPER = (rs, i) -> new JobView(rs.getLong("id"), rs.getLong("document_id"),
            rs.getString("status"), rs.getInt("progress"), rs.getString("stage"), rs.getString("error"));

    private final JdbcTemplate jdbc;

    public JobRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static final String INGEST = "INGEST";
    public static final String INGEST_SLIDES = "INGEST_SLIDES";
    public static final String ALIGN = "ALIGN";
    public static final String ALIGN_KEYWORD = "ALIGN_KEYWORD";
    public static final String DISCREPANCY = "DISCREPANCY";

    public static boolean isIngest(String type) {
        return INGEST.equals(type) || INGEST_SLIDES.equals(type);
    }

    /** Job mới nhất của một loại cho tài liệu (US-06: trạng thái đối chiếu theo chế độ). */
    public Optional<JobView> latest(long documentId, String type) {
        return jdbc.query("""
                select id, document_id, status, progress, stage, error from job
                where document_id = ? and type = ? order by id desc limit 1""", MAPPER, documentId, type)
                .stream().findFirst();
    }

    public long insert(long documentId) {
        return insert(documentId, INGEST);
    }

    public long insert(long documentId, String type) {
        return jdbc.queryForObject("""
                insert into job(document_id, type, status, progress, stage)
                values (?, ?, 'PENDING', 0, 'Chờ xử lý') returning id""", Long.class, documentId, type);
    }

    public String type(long id) {
        return jdbc.query("select type from job where id = ?", (rs, i) -> rs.getString(1), id).stream().findFirst().orElse(INGEST);
    }

    public Optional<JobView> findById(long id) {
        return jdbc.query("select id, document_id, status, progress, stage, error from job where id = ?", MAPPER, id)
                .stream().findFirst();
    }

    public void start(long id) {
        jdbc.update("update job set status='RUNNING', progress=0, stage='Đọc PDF', error=null, updated_at=now() where id=?", id);
    }

    /** Tiến độ chỉ tăng (GREATEST) để client không thấy lùi khi các bước báo lệch nhau. */
    public void progress(long id, int progress, String stage) {
        jdbc.update("update job set progress=greatest(progress, ?), stage=?, updated_at=now() where id=? and status='RUNNING'",
                Math.min(100, Math.max(0, progress)), stage, id);
    }

    public void done(long id) {
        jdbc.update("update job set status='DONE', progress=100, stage='Xong', error=null, updated_at=now() where id=?", id);
    }

    public void fail(long id, String error) {
        jdbc.update("update job set status='FAILED', stage='Lỗi', error=?, updated_at=now() where id=?", error, id);
    }

    public void resetForRetry(long id) {
        jdbc.update("update job set status='PENDING', progress=0, stage='Chờ xử lý', error=null, updated_at=now() where id=?", id);
    }

    /** Job còn dở khi máy chủ khởi động lại → FAILED để người dùng bấm Chạy lại (thay cho tiếp tục job). */
    public int failInterrupted(String error) {
        jdbc.update("""
                update document set status='FAILED' where id in
                (select document_id from job where status in ('PENDING','RUNNING') and type in ('INGEST','INGEST_SLIDES'))""");
        return jdbc.update("""
                update job set status='FAILED', stage='Lỗi', error=?, updated_at=now()
                where status in ('PENDING','RUNNING')""", error);
    }
}
