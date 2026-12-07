package vn.ontap.ingest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Hàng đợi embedding theo từng đoạn, lưu trong Postgres (R-24-1, R-24-2). Nhận việc bằng
 * {@code FOR UPDATE SKIP LOCKED} + hạn giữ ({@code embed_lease_until}): hai worker không bao giờ nhận cùng một đoạn (S-24-5),
 * đoạn của worker đã chết được nhận lại khi hết hạn giữ (S-24-6).
 */
@Repository
public class EmbeddingQueue {

    public record Claimed(long id, int ord, String text, int wordCount, int priority) {}

    /** {@code total} = đoạn đủ điều kiện (không tính SKIPPED, R-25-5). */
    public record Counts(int total, int done, int failed, int skipped) {
        public int pending() { return total - done - failed; }
    }

    private final JdbcTemplate jdbc;
    private final int leaseMinutes;

    public EmbeddingQueue(JdbcTemplate jdbc, EmbeddingProperties props) {
        this.jdbc = jdbc;
        this.leaseMinutes = props.leaseMinutes() > 0 ? props.leaseMinutes() : 10;
    }

    /**
     * Nhận tối đa {@code limit} đoạn PENDING chưa bị giữ (hoặc hết hạn giữ): đoạn thuộc danh sách đọc trước
     * ({@code embed_priority}), sau đó theo {@code ord} (R-25-4).
     */
    public List<Claimed> claim(long documentId, int limit) {
        List<Claimed> out = new ArrayList<>(jdbc.query("""
                update chunk set embed_lease_until = now() + make_interval(mins => ?)
                where id in (select id from chunk
                             where document_id = ? and embed_status = 'PENDING'
                               and (embed_lease_until is null or embed_lease_until < now())
                             order by embed_priority desc, ord limit ? for update skip locked)
                returning id, ord, text, token_count, embed_priority""",
                (rs, i) -> new Claimed(rs.getLong("id"), rs.getInt("ord"), rs.getString("text"), rs.getInt("token_count"),
                        rs.getInt("embed_priority")),
                leaseMinutes, documentId, limit));
        out.sort(Comparator.comparingInt(Claimed::priority).reversed().thenComparingInt(Claimed::ord));
        return out;
    }

    /**
     * Ghi vector + DONE + model đã dùng; {@code countAttempt=false} khi lấy từ cache (không gọi Gemini). Chỉ ghi đoạn còn
     * PENDING: đoạn bị bỏ lại (SKIPPED) trong lúc worker đang giữ lô không bị ghi đè (S-25-16c).
     */
    public void markDone(List<Long> ids, List<float[]> vectors, boolean countAttempt, String model) {
        List<Object[]> args = new ArrayList<>(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            args.add(new Object[]{IndexRepository.vectorLiteral(vectors.get(i)), countAttempt ? 1 : 0, model, ids.get(i)});
        }
        jdbc.batchUpdate("""
                update chunk set embedding = ?::vector, embed_status = 'DONE', embed_attempts = embed_attempts + ?,
                                 embed_model = ?, embed_error = null, embed_lease_until = null
                where id = ? and embed_status = 'PENDING'""", args);
    }

    public void markFailed(List<Long> ids, String error) {
        jdbc.update("""
                update chunk set embed_status = 'FAILED', embed_attempts = embed_attempts + 1, embed_error = ?,
                                 embed_lease_until = null
                where id = any(?) and embed_status = 'PENDING'""", ps -> {
            ps.setString(1, error);
            ps.setArray(2, ids(ps.getConnection(), ids));
        });
    }

    /** Một lần gọi đã kết thúc mà đoạn vẫn PENDING (lô bị chia nhỏ, hoặc tạm dừng). */
    public void countAttempt(List<Long> ids) {
        jdbc.update("update chunk set embed_attempts = embed_attempts + 1 where id = any(?)",
                ps -> ps.setArray(1, ids(ps.getConnection(), ids)));
    }

    /** Thả các đoạn còn PENDING để lần chạy sau nhận lại ngay. */
    public void release(List<Long> ids) {
        if (ids.isEmpty()) return;
        jdbc.update("update chunk set embed_lease_until = null where id = any(?) and embed_status = 'PENDING'",
                ps -> ps.setArray(1, ids(ps.getConnection(), ids)));
    }

    /** Các đoạn trong {@code ids} còn PENDING (sau khi một phần lô đã xong bằng model khác). */
    public List<Long> stillPending(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query(con -> {
            var ps = con.prepareStatement("select id from chunk where id = any(?) and embed_status = 'PENDING' order by id");
            ps.setArray(1, ids(con, ids));
            return ps;
        }, (rs, i) -> rs.getLong(1));
    }

    /**
     * US-25 R-25-9, job REEMBED: nhận đoạn DONE đang dùng model khác model chính (đoạn dự phòng), theo {@code ord}, bằng
     * SKIP LOCKED + hạn giữ như {@link #claim}. Đoạn đã lỗi khi làm lại ({@code embed_error}) không nhận lại.
     */
    public List<Claimed> claimUpgrade(long documentId, String primaryModel, int limit) {
        List<Claimed> out = new ArrayList<>(jdbc.query("""
                update chunk set embed_lease_until = now() + make_interval(mins => ?)
                where id in (select id from chunk
                             where document_id = ? and embed_status = 'DONE' and embed_model is not null
                               and embed_model <> ? and embed_error is null
                               and (embed_lease_until is null or embed_lease_until < now())
                             order by ord limit ? for update skip locked)
                returning id, ord, text, token_count, embed_priority""",
                (rs, i) -> new Claimed(rs.getLong("id"), rs.getInt("ord"), rs.getString("text"), rs.getInt("token_count"),
                        rs.getInt("embed_priority")),
                leaseMinutes, documentId, primaryModel, limit));
        out.sort(Comparator.comparingInt(Claimed::ord));
        return out;
    }

    /** Ghi vector mới của model chính cho đoạn dự phòng (vẫn DONE). */
    public void markUpgraded(List<Long> ids, List<float[]> vectors, boolean countAttempt, String model) {
        List<Object[]> args = new ArrayList<>(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            args.add(new Object[]{IndexRepository.vectorLiteral(vectors.get(i)), countAttempt ? 1 : 0, model, ids.get(i)});
        }
        jdbc.batchUpdate("""
                update chunk set embedding = ?::vector, embed_attempts = embed_attempts + ?, embed_model = ?,
                                 embed_error = null, embed_lease_until = null
                where id = ? and embed_status = 'DONE'""", args);
    }

    /** Làm lại lỗi (400, vector rỗng): giữ vector dự phòng, ghi lỗi để không nhận lại. */
    public void markUpgradeError(List<Long> ids, String error) {
        jdbc.update("update chunk set embed_error = ?, embed_lease_until = null where id = any(?)", ps -> {
            ps.setString(1, error);
            ps.setArray(2, ids(ps.getConnection(), ids));
        });
    }

    /** Thả hạn giữ bất kể trạng thái (job REEMBED). */
    public void releaseAll(List<Long> ids) {
        if (ids.isEmpty()) return;
        jdbc.update("update chunk set embed_lease_until = null where id = any(?)", ps -> ps.setArray(1, ids(ps.getConnection(), ids)));
    }

    /** Số đoạn DONE đang dùng model khác {@code primaryModel}. */
    public int fallbackCount(long documentId, String primaryModel) {
        Integer n = jdbc.queryForObject("""
                select count(*) from chunk where document_id = ? and embed_status = 'DONE'
                  and embed_model is not null and embed_model <> ?""", Integer.class, documentId, primaryModel);
        return n == null ? 0 : n;
    }

    /** "Chạy lại"/"Chạy tiếp ngay": đoạn FAILED được xếp lại hàng (giữ số lần thử). */
    public int requeueFailed(long documentId) {
        return jdbc.update("""
                update chunk set embed_status = 'PENDING', embed_error = null, embed_lease_until = null
                where document_id = ? and embed_status = 'FAILED'""", documentId);
    }

    public Counts counts(long documentId) {
        return jdbc.queryForObject("""
                select count(*) filter (where embed_status <> 'SKIPPED') total,
                       count(*) filter (where embed_status = 'DONE') done,
                       count(*) filter (where embed_status = 'FAILED') failed,
                       count(*) filter (where embed_status = 'SKIPPED') skipped
                from chunk where document_id = ?""",
                (rs, i) -> new Counts(rs.getInt("total"), rs.getInt("done"), rs.getInt("failed"), rs.getInt("skipped")),
                documentId);
    }

    private static Array ids(java.sql.Connection c, List<Long> ids) throws java.sql.SQLException {
        return c.createArrayOf("bigint", ids.toArray());
    }
}
