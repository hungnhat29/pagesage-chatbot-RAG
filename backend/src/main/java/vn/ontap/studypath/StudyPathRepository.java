package vn.ontap.studypath;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.ontap.studypath.StudyPathService.Claim;
import vn.ontap.studypath.StudyPathService.Section;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** US-14: mục lục, khẳng định CONFLICT của bộ slide và tiến độ "Đã ôn" theo môn. */
@Repository
public class StudyPathRepository {

    private final JdbcTemplate jdbc;

    public StudyPathRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Section> toc(long mainDocumentId) {
        return jdbc.query("""
                select id, ord, number, title, level, printed_page from section
                where document_id = ? order by ord""",
                (rs, i) -> new Section(rs.getLong("id"), rs.getInt("ord"), rs.getString("number"), rs.getString("title"),
                        rs.getInt("level"), rs.getInt("printed_page")), mainDocumentId);
    }

    public List<Claim> conflicts(long deckId) {
        return jdbc.query("""
                select s.number, c.ord, c.status, c.follow from claim c join slide_unit s on s.id = c.slide_id
                where s.document_id = ? and c.label = 'CONFLICT'""",
                (rs, i) -> new Claim(rs.getInt("number"), rs.getInt("ord"), rs.getString("status"), rs.getString("follow")),
                deckId);
    }

    public Set<Long> done(long courseId) {
        return new HashSet<>(jdbc.queryForList(
                "select section_id from study_progress where course_id = ? and done", Long.class, courseId));
    }

    /** Tiểu mục có thuộc giáo trình CHÍNH của môn không. */
    public boolean sectionInCourse(long courseId, long sectionId) {
        Boolean ok = jdbc.queryForObject("""
                select exists(select 1 from section s join document d on d.id = s.document_id
                              where s.id = ? and d.course_id = ? and d.role = 'MAIN')""", Boolean.class, sectionId, courseId);
        return Boolean.TRUE.equals(ok);
    }

    public void setDone(long courseId, long sectionId, boolean done) {
        jdbc.update("""
                insert into study_progress(course_id, section_id, done) values (?, ?, ?)
                on conflict (course_id, section_id) do update set done = excluded.done, updated_at = now()""",
                courseId, sectionId, done);
    }
}
