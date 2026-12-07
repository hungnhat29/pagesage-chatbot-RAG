package vn.ontap.job;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.ontap.common.Messages;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Bảng job: trạng thái + tiến độ lưu trong DB để tải lại trang vẫn đúng (R-01-2, R-24-8). */
@Repository
public class JobRepository {

    /**
     * Hợp đồng {@code Job} (plan US-24): đếm đoạn theo {@code embed_status} của tài liệu, lý do chờ, giờ chạy tiếp, số lời gọi.
     */
    public record JobView(long id, long documentId, String status, int progress, String stage, String error,
                          int embeddedChunks, int totalChunks, int failedChunks, String waitReason, Instant resumeAt,
                          int apiCalls, int skippedChunks) {}

    private static final String SELECT = """
            select j.id, j.document_id, j.status, j.progress, j.stage, j.error, j.wait_reason, j.resume_at, j.api_calls,
                   c.total, c.done, c.failed, c.skipped
            from job j
            cross join lateral (select count(*) filter (where embed_status <> 'SKIPPED') total,
                                       count(*) filter (where embed_status = 'DONE') done,
                                       count(*) filter (where embed_status = 'FAILED') failed,
                                       count(*) filter (where embed_status = 'SKIPPED') skipped
                                from chunk where document_id = j.document_id) c
            """;

    private static final RowMapper<JobView> MAPPER = (rs, i) -> {
        Timestamp resumeAt = rs.getTimestamp("resume_at");
        return new JobView(rs.getLong("id"), rs.getLong("document_id"), rs.getString("status"), rs.getInt("progress"),
                rs.getString("stage"), rs.getString("error"), rs.getInt("done"), rs.getInt("total"), rs.getInt("failed"),
                rs.getString("wait_reason"), resumeAt == null ? null : resumeAt.toInstant(), rs.getInt("api_calls"),
                rs.getInt("skipped"));
    };

    private final JdbcTemplate jdbc;

    public JobRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static final String INGEST = "INGEST";
    public static final String INGEST_SLIDES = "INGEST_SLIDES";
    public static final String ALIGN = "ALIGN";
    public static final String ALIGN_KEYWORD = "ALIGN_KEYWORD";
    public static final String DISCREPANCY = "DISCREPANCY";
    /** US-25 R-25-9: làm lại đoạn dự phòng bằng model chính. */
    public static final String REEMBED = "REEMBED";

    public static boolean isIngest(String type) {
        return INGEST.equals(type) || INGEST_SLIDES.equals(type);
    }

    /** Job mới nhất của một loại cho tài liệu (US-06: trạng thái đối chiếu theo chế độ). */
    public Optional<JobView> latest(long documentId, String type) {
        return jdbc.query(SELECT + " where j.document_id = ? and j.type = ? order by j.id desc limit 1", MAPPER, documentId, type)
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
        return jdbc.query(SELECT + " where j.id = ?", MAPPER, id).stream().findFirst();
    }

    public void start(long id) {
        jdbc.update("update job set status='RUNNING', progress=0, stage='Đọc PDF', error=null, updated_at=now() where id=?", id);
    }

    /**
     * Bắt đầu job INGEST. {@code resuming}: tài liệu đã có đoạn → giữ tiến độ (không lùi), bỏ bước đọc PDF (S-24-3, 4).
     * Mỗi lần chạy đếm lại {@code api_calls} từ 0.
     */
    public void start(long id, boolean resuming) {
        if (!resuming) {
            start(id);
        }
        jdbc.update("""
                update job set status='RUNNING', error=null, wait_reason=null, resume_at=null, api_calls=0,
                               heartbeat_at=now(), updated_at=now()
                where id=?""", id);
    }

    /** Tiến độ chỉ tăng (GREATEST) để client không thấy lùi khi các bước báo lệch nhau. */
    public void progress(long id, int progress, String stage) {
        jdbc.update("update job set progress=greatest(progress, ?), stage=?, wait_reason=null, updated_at=now() where id=? and status='RUNNING'",
                Math.min(100, Math.max(0, progress)), stage, id);
    }

    /** Tạo chỉ mục: progress = 40 + 60·done/total, stage "Đã tạo chỉ mục x/N đoạn", hết chờ (S-24-27). */
    public void embeddingProgress(long id, int done, int total) {
        int pct = total == 0 ? 100 : 40 + 60 * done / total;
        jdbc.update("""
                update job set progress=greatest(progress, ?), stage=?, wait_reason=null, heartbeat_at=now(), updated_at=now()
                where id=? and status='RUNNING'""", Math.min(100, pct), String.format(Messages.STAGE_INDEXED, done, total), id);
    }

    /** Đang chờ thử lại 429/503 (vẫn RUNNING, S-24-12). */
    public void waiting(long id, String reason, String stage) {
        jdbc.update("""
                update job set wait_reason=?, stage=?, heartbeat_at=now(), updated_at=now()
                where id=? and status='RUNNING'""", reason, stage, id);
    }

    public void countApiCall(long id) {
        jdbc.update("update job set api_calls = api_calls + 1, heartbeat_at=now(), updated_at=now() where id=?", id);
    }

    public int apiCalls(long id) {
        return jdbc.query("select api_calls from job where id=?", (rs, i) -> rs.getInt(1), id).stream().findFirst().orElse(0);
    }

    public void done(long id) {
        done(id, Messages.STAGE_DONE);
    }

    public void done(long id, String stage) {
        jdbc.update("""
                update job set status='DONE', progress=100, stage=?, error=null, wait_reason=null, resume_at=null,
                               updated_at=now()
                where id=?""", stage, id);
    }

    /** Tạm dừng đến {@code resumeAt} (hết hạn mức ngày, quá tải kéo dài — S-24-13, 14). */
    public void pause(long id, String reason, Instant resumeAt, String stage) {
        jdbc.update("""
                update job set status='PAUSED', wait_reason=?, resume_at=?, stage=?, error=null, updated_at=now()
                where id=?""", reason, Timestamp.from(resumeAt), stage, id);
    }

    public void fail(long id, String error) {
        jdbc.update("""
                update job set status='FAILED', stage='Lỗi', error=?, wait_reason=null, resume_at=null, updated_at=now()
                where id=?""", error, id);
    }

    public void resetForRetry(long id) {
        jdbc.update("""
                update job set status='PENDING', progress=0, stage='Chờ xử lý', error=null, wait_reason=null, resume_at=null,
                               updated_at=now()
                where id=?""", id);
    }

    /** "Chạy tiếp ngay"/lịch chạy tiếp: về PENDING, giữ tiến độ (S-24-17, 18). */
    public void resetForResume(long id) {
        jdbc.update("""
                update job set status='PENDING', stage='Chờ xử lý', error=null, wait_reason=null, resume_at=null,
                               updated_at=now()
                where id=?""", id);
    }

    /** Job PAUSED đã tới giờ chạy tiếp; chuyển nguyên tử sang PENDING để hai lần tick không cùng nhận (S-24-17). */
    public List<Long> claimDuePaused(Instant now) {
        return jdbc.queryForList("""
                update job set status='PENDING', stage='Chờ xử lý', wait_reason=null, resume_at=null, updated_at=now()
                where status='PAUSED' and resume_at <= ? returning id""", Long.class, Timestamp.from(now));
    }

    /** Job INGEST còn dở lúc khởi động (S-24-4). */
    public List<Long> interruptedIngest() {
        return jdbc.queryForList("select id from job where type = ? and status in ('PENDING','RUNNING') order by id",
                Long.class, INGEST);
    }

    /** Job khác INGEST còn dở khi máy chủ khởi động lại → FAILED để người dùng bấm Chạy lại; INGEST chạy tiếp (S-24-4). */
    public int failInterrupted(String error) {
        jdbc.update("""
                update document set status='FAILED' where id in
                (select document_id from job where status in ('PENDING','RUNNING') and type = 'INGEST_SLIDES')""");
        return jdbc.update("""
                update job set status='FAILED', stage='Lỗi', error=?, updated_at=now()
                where status in ('PENDING','RUNNING') and type <> 'INGEST'""", error);
    }
}
