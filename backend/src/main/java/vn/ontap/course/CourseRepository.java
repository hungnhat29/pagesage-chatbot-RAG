package vn.ontap.course;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class CourseRepository {

    public record CourseRow(long id, String name, OffsetDateTime createdAt) {}

    private static final RowMapper<CourseRow> MAPPER = (rs, i) ->
            new CourseRow(rs.getLong("id"), rs.getString("name"), rs.getObject("created_at", OffsetDateTime.class));

    private final JdbcTemplate jdbc;

    public CourseRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public CourseRow insert(String name) {
        return jdbc.queryForObject("insert into course(name) values (?) returning id, name, created_at", MAPPER, name);
    }

    public Optional<CourseRow> findById(long id) {
        return jdbc.query("select id, name, created_at from course where id = ?", MAPPER, id).stream().findFirst();
    }

    public List<CourseRow> findAll() {
        return jdbc.query("select id, name, created_at from course order by created_at desc, id desc", MAPPER);
    }

    public boolean exists(long id) {
        Integer n = jdbc.queryForObject("select count(*) from course where id = ?", Integer.class, id);
        return n != null && n > 0;
    }
}
