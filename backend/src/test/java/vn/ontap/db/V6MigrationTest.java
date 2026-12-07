package vn.ontap.db;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import vn.ontap.ingest.EmbeddingCacheKey;
import vn.ontap.support.IntegrationTest;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** S-24-2: V6 chạy được trên DB đã có dữ liệu (như dump demo S3), đoạn cũ → DONE, vector chuẩn hóa, cache được điền. */
class V6MigrationTest extends IntegrationTest {

    static final String SIGNATURE = "pdf-1|chunk-1|gemini-embedding-001|768|l2";

    @Autowired DataSource dataSource;

    @Test
    @DisplayName("S-24-2: migrate V5 → V6 trên DB có dữ liệu: DONE/PENDING, ‖v‖=1, cosine giữ nguyên, index_signature, embedding_cache")
    void migratesExistingData() {
        DataSource db = freshDatabase("v6mig_" + System.nanoTime());
        flyway(db, "5").migrate();
        JdbcTemplate j = new JdbcTemplate(db);
        long course = j.queryForObject("insert into course(name) values ('Môn cũ') returning id", Long.class);
        long doc = j.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status, page_count)
                values (?, 'MAIN', 'book.pdf', 10, 'READY', 3) returning id""", Long.class, course);
        long sec = j.queryForObject("""
                insert into section(document_id, ord, number, title, level, pdf_page, printed_page)
                values (?, 0, '1', '1 Intro', 1, 1, 1) returning id""", Long.class, doc);
        // 3 đoạn có vector độ dài 3 (chưa chuẩn hóa), 1 đoạn chưa có vector
        String[] vectors = {vec(3, 0, 0), vec(1, 2, 2), vec(0, 3, 0)};
        String[] texts = {"stack push pop", "queue enqueue dequeue", "tree root leaf"};
        for (int i = 0; i < 3; i++) {
            j.update("""
                    insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, embedding, tsv)
                    values (?, ?, ?, ?, 1, 1, 3, ?::vector, to_tsvector('english', ?))""",
                    doc, sec, i, texts[i], vectors[i], texts[i]);
        }
        j.update("""
                insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv)
                values (?, ?, 3, 'no vector yet', 1, 1, 3, to_tsvector('english', 'no vector yet'))""", doc, sec);
        Map<String, Double> cosBefore = cosines(j, doc);

        flyway(db, null).migrate();

        assertThat(j.queryForList("select embed_status from chunk where document_id=? order by ord", String.class, doc))
                .containsExactly("DONE", "DONE", "DONE", "PENDING");
        for (Double norm : j.queryForList("""
                select sqrt((select sum(x*x) from unnest(embedding::real[]) x)) from chunk
                where document_id=? and embedding is not null""", Double.class, doc)) {
            assertThat(norm).isCloseTo(1.0, within(1e-6));
        }
        Map<String, Double> cosAfter = cosines(j, doc);
        cosBefore.forEach((pair, c) -> assertThat(cosAfter.get(pair)).as(pair).isCloseTo(c, within(1e-6)));
        assertThat(j.queryForObject("select status from document where id=?", String.class, doc)).isEqualTo("READY");
        assertThat(j.queryForObject("select index_signature from document where id=?", String.class, doc)).isEqualTo(SIGNATURE);

        List<String> keys = j.queryForList("select key from embedding_cache order by key", String.class);
        assertThat(keys).containsExactlyInAnyOrder(
                EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", texts[0]),
                EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", texts[1]),
                EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", texts[2]));
        assertThat(j.queryForObject("select count(*) from embedding_cache where model='gemini-embedding-001' and dim=768 and task_type='NONE'",
                Integer.class)).isEqualTo(3);
        // trạng thái mới được CHECK chấp nhận
        j.update("update document set status='PARTIAL' where id=?", doc);
        long job = j.queryForObject("insert into job(document_id, status) values (?, 'PAUSED') returning id", Long.class, doc);
        assertThat(j.queryForObject("select api_calls from job where id=?", Integer.class, job)).isZero();
    }

    private static Map<String, Double> cosines(JdbcTemplate j, long doc) {
        Map<String, Double> out = new java.util.TreeMap<>();
        j.query("""
                select a.ord, b.ord, 1 - (a.embedding <=> b.embedding) from chunk a join chunk b
                on a.document_id=b.document_id and a.ord < b.ord
                where a.document_id=? and a.embedding is not null and b.embedding is not null""",
                rs -> { out.put(rs.getInt(1) + "-" + rs.getInt(2), rs.getDouble(3)); }, doc);
        assertThat(out).hasSize(3);
        return out;
    }

    private static String vec(float a, float b, float c) {
        float[] v = new float[768];
        v[0] = a;
        v[1] = b;
        v[2] = c;
        return vn.ontap.ingest.IndexRepository.vectorLiteral(v);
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
