package vn.ontap.course;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Bảng reading_list: lưu chuỗi người dùng nhập + các mục đã phân tích (US-02). */
@Repository
public class ReadingListRepository {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public ReadingListRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public ReadingList find(long courseId) {
        return jdbc.query("select text, items from reading_list where course_id = ?", (rs, i) -> {
            try {
                List<ReadingList.Item> items = json.readValue(rs.getString("items"), new TypeReference<>() {});
                return new ReadingList(rs.getString("text"), items);
            } catch (JsonProcessingException e) {
                return ReadingList.parse(rs.getString("text"));
            }
        }, courseId).stream().findFirst().orElse(ReadingList.empty());
    }

    public void save(long courseId, ReadingList list) {
        if (list.isEmpty()) {
            jdbc.update("delete from reading_list where course_id = ?", courseId);
            return;
        }
        try {
            jdbc.update("""
                    insert into reading_list(course_id, text, items, updated_at) values (?, ?, ?::jsonb, now())
                    on conflict (course_id) do update set text = excluded.text, items = excluded.items, updated_at = now()""",
                    courseId, list.text(), json.writeValueAsString(list.items()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
