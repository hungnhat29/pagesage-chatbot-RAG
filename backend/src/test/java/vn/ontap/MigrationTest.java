package vn.ontap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.support.IntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MigrationTest extends IntegrationTest {

    @Test
    @DisplayName("S-00-2: Flyway tạo bảng, cột vector(768), HNSW và GIN, extension vector")
    void schemaCreated() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema='public'", String.class);
        assertThat(tables).contains("course", "document", "job", "section", "chunk");

        String type = jdbc.queryForObject("""
                select format_type(a.atttypid, a.atttypmod) from pg_attribute a
                join pg_class c on c.oid = a.attrelid where c.relname='chunk' and a.attname='embedding'""", String.class);
        assertThat(type).isEqualTo("vector(768)");

        List<String> indexes = jdbc.queryForList("select indexdef from pg_indexes where tablename='chunk'", String.class);
        assertThat(indexes).anyMatch(d -> d.contains("USING hnsw") && d.contains("embedding") && d.contains("vector_cosine_ops"));
        assertThat(indexes).anyMatch(d -> d.contains("USING gin") && d.contains("tsv"));

        Integer ext = jdbc.queryForObject("select count(*) from pg_extension where extname='vector'", Integer.class);
        assertThat(ext).isEqualTo(1);
    }

    @Test
    @DisplayName("S-01-6: DB chặn hai giáo trình MAIN trong cùng một môn (unique index một phần)")
    void oneMainPerCourseIndex() {
        List<String> indexes = jdbc.queryForList("select indexdef from pg_indexes where tablename='document'", String.class);
        assertThat(indexes).anyMatch(d -> d.contains("UNIQUE") && d.contains("course_id") && d.contains("MAIN"));
    }
}
