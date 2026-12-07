package vn.ontap.ingest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import vn.ontap.course.ReadingList;
import vn.ontap.course.ReadingListRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Thứ tự embed (R-25-4): đoạn PENDING thuộc mục trong danh sách đọc của môn (gồm cả mục con, theo
 * {@link ReadingList#contains}) có {@code embed_priority = 1}, còn lại 0. Gọi sau khi lưu đoạn, sau khi sao chép chỉ mục và
 * khi danh sách đọc đổi; worker nhận lô kế tiếp theo giá trị mới (S-25-13). Không ưu tiên theo kết quả đối chiếu.
 */
@Component
public class EmbeddingPriority {

    private final JdbcTemplate jdbc;
    private final ReadingListRepository lists;

    public EmbeddingPriority(JdbcTemplate jdbc, ReadingListRepository lists) {
        this.jdbc = jdbc;
        this.lists = lists;
    }

    /** Tính lại cho giáo trình CHÍNH {@code documentId} theo danh sách đọc của môn chứa nó. */
    public void recompute(long documentId) {
        Long courseId = jdbc.query("select course_id from document where id = ? and role = 'MAIN'",
                (rs, i) -> rs.getLong(1), documentId).stream().findFirst().orElse(null);
        if (courseId == null) return;
        ReadingList list = lists.find(courseId);
        record Sec(long id, Long parentId, String number) {}
        List<Sec> sections = jdbc.query("select id, parent_id, number from section where document_id = ? order by ord, id",
                (rs, i) -> new Sec(rs.getLong(1), (Long) rs.getObject(2), rs.getString(3)), documentId);
        Set<Long> chosen = new HashSet<>();
        if (!list.isEmpty()) {
            for (Sec s : sections) {
                if (list.contains(s.number()) || (s.parentId() != null && chosen.contains(s.parentId()))) chosen.add(s.id());
            }
        }
        List<Long> ids = new ArrayList<>(chosen);
        jdbc.update("""
                update chunk set embed_priority = case when section_id = any(?) then 1 else 0 end
                where document_id = ? and embed_status = 'PENDING'""", ps -> {
            ps.setArray(1, ps.getConnection().createArrayOf("bigint", ids.toArray()));
            ps.setLong(2, documentId);
        });
    }

    /** Danh sách đọc của môn đổi → tính lại cho giáo trình CHÍNH của môn (nếu có). */
    public void recomputeCourse(long courseId) {
        for (Long doc : jdbc.queryForList("select id from document where course_id = ? and role = 'MAIN'", Long.class, courseId)) {
            recompute(doc);
        }
    }
}
