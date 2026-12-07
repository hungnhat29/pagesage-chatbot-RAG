package vn.ontap.db;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.ontap.support.IntegrationTest;

import javax.sql.DataSource;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** US-25 plan "Dữ liệu": V7 chạy được trên DB V6 có dữ liệu — SKIPPED, embed_priority, embed_model, cờ thiếu chỉ mục. */
class V7MigrationTest extends IntegrationTest {

    static final String SIGNATURE = "pdf-1|chunk-1|gemini-embedding-001|768|l2";

    @Autowired DataSource dataSource;

    @Test
    @DisplayName("V7: đoạn có vector → embed_model = model chính, chưa có → NULL; SKIPPED hợp lệ, trạng thái lạ bị CHECK chặn; embed_priority 0; index_pending/index_partial false")
    void migratesV6Data() {
        DataSource db = freshDatabase("v7mig_" + System.nanoTime());
        flyway(db, "6").migrate();
        JdbcTemplate j = new JdbcTemplate(db);
        long course = j.queryForObject("insert into course(name) values ('Môn V6') returning id", Long.class);
        long doc = j.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status, page_count)
                values (?, 'MAIN', 'book.pdf', 10, 'PARTIAL', 3) returning id""", Long.class, course);
        long sec = j.queryForObject("""
                insert into section(document_id, ord, number, title, level, pdf_page, printed_page)
                values (?, 0, '1', '1 Intro', 1, 1, 1) returning id""", Long.class, doc);
        float[] v = new float[768];
        v[0] = 1f;
        j.update("""
                insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, embedding, tsv, embed_status)
                values (?, ?, 0, 'stack push', 1, 1, 2, ?::vector, to_tsvector('english', 'stack push'), 'DONE')""",
                doc, sec, vn.ontap.ingest.IndexRepository.vectorLiteral(v));
        j.update("""
                insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv, embed_status)
                values (?, ?, 1, 'queue', 1, 1, 1, to_tsvector('english', 'queue'), 'PENDING')""", doc, sec);

        flyway(db, null).migrate();

        assertThat(j.queryForList("select coalesce(embed_model, '-') from chunk where document_id=? order by ord", String.class, doc))
                .containsExactly("gemini-embedding-001", "-");
        assertThat(j.queryForList("select embed_priority from chunk where document_id=? order by ord", Integer.class, doc))
                .containsExactly(0, 0);
        j.update("update chunk set embed_status='SKIPPED' where document_id=? and ord=1", doc);
        assertThatThrownBy(() -> j.update("update chunk set embed_status='WHATEVER' where document_id=? and ord=1", doc))
                .hasMessageContaining("chunk_embed_status_check");
        assertThat(j.queryForObject("""
                select count(*) from information_schema.columns
                where (table_name='alignment_slide' and column_name in ('index_pending','index_coverage'))
                   or (table_name='claim' and column_name in ('index_partial','index_coverage'))""", Integer.class))
                .isEqualTo(4);
        assertThat(j.queryForObject("select column_default from information_schema.columns where table_name='claim' and column_name='index_partial'",
                String.class)).isEqualTo("false");
        assertThat(j.queryForObject("select column_default from information_schema.columns where table_name='alignment_slide' and column_name='index_pending'",
                String.class)).isEqualTo("false");
    }

    private static Flyway flyway(DataSource db, String target) {
        var cfg = Flyway.configure().dataSource(db).locations("classpath:db/migration")
                .placeholders(Map.of("embedding_model", "gemini-embedding-001", "embedding_dim", "768",
                        "index_signature", SIGNATURE));
        if (target != null) cfg.target(target);
        return cfg.load();
    }

    private DataSource freshDatabase(String name) {
        HikariDataSource main = (HikariDataSource) dataSource;
        jdbc.execute("create database " + name);
        String url = main.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + name + "$1");
        return new DriverManagerDataSource(url, main.getUsername(), main.getPassword());
    }
}
