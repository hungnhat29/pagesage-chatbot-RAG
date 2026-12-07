package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import dev.langchain4j.exception.RateLimitException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.ontap.document.DocumentHashBackfill;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** S-24-20..22: cache cấp file (SHA-256 nội dung PDF) và cấp đoạn (embedding_cache). */
class IndexCacheContractTest extends IntegrationTest {

    @Autowired IndexReuse reuse;
    @Autowired DocumentHashBackfill backfill;

    long[] upload(byte[] pdf, String name) throws Exception {
        long courseId = createCourse("Môn cache " + tag());
        JsonNode up = body(upload(courseId, pdf(name, pdf), false));
        return new long[]{courseId, up.get("documentId").asLong(), up.get("jobId").asLong()};
    }

    List<String> sectionsOf(long doc) {
        return jdbc.queryForList("select coalesce(number,'') || '|' || title || '|' || printed_page from section where document_id=? order by ord",
                String.class, doc);
    }

    List<String> vectorsOf(long doc) {
        return jdbc.queryForList("select embedding::text from chunk where document_id=? order by ord", String.class, doc);
    }

    @Test
    @DisplayName("S-24-20: tải lại đúng bytes vào môn khác → DONE \"Dùng lại chỉ mục có sẵn\", apiCalls 0, 0 lời gọi, cùng mục lục/đoạn/vector, id mới; xóa môn nguồn không ảnh hưởng")
    void sameFileReusesIndex() throws Exception {
        byte[] bytes = FixturePdfFactory.uniqueBook(tag(), 25);
        long[] a = upload(bytes, "a.pdf");
        assertThat(awaitJobEnd(a[2]).get("status").asText()).isEqualTo("DONE");
        int calls = fakeEmbedding.calls();

        long t = System.currentTimeMillis();
        long[] b = upload(bytes, "ten-khac.pdf");
        JsonNode end = awaitJobEnd(b[2]);
        long ms = System.currentTimeMillis() - t;

        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("stage").asText()).isEqualTo("Dùng lại chỉ mục có sẵn");
        assertThat(end.get("apiCalls").asInt()).isZero();
        assertThat(fakeEmbedding.calls()).isEqualTo(calls);
        assertThat(ms).isLessThanOrEqualTo(5_000);
        assertThat(jdbc.queryForObject("select status from document where id=?", String.class, b[1])).isEqualTo("READY");
        assertThat(jdbc.queryForObject("select content_sha256 from document where id=?", String.class, b[1]))
                .isEqualTo(EmbeddingCacheKey.sha256Hex(bytes));
        assertThat(sectionsOf(b[1])).isEqualTo(sectionsOf(a[1]));
        assertThat(vectorsOf(b[1])).hasSize(5).isEqualTo(vectorsOf(a[1]));
        List<Long> idsA = jdbc.queryForList("select id from chunk where document_id=?", Long.class, a[1]);
        List<Long> idsB = jdbc.queryForList("select id from chunk where document_id=?", Long.class, b[1]);
        assertThat(idsB).doesNotContainAnyElementsOf(idsA);

        jdbc.update("delete from course where id=?", a[0]);
        assertThat(vectorsOf(b[1])).hasSize(5).doesNotContainNull();
        assertThat(sectionsOf(b[1])).hasSize(3);
    }

    @Test
    @DisplayName("S-24-21: nguồn PARTIAL → sao chép 8 vector có sẵn, chỉ embed 4 đoạn còn lại (vào cache), READY; nguồn đang RUNNING không được dùng")
    void partialSourceReused() throws Exception {
        fakeClock.set(Instant.parse("2026-12-07T03:03:03Z"));
        String daily = GeminiErrorsTest.fixture("gemini-429-daily.json");
        fakeEmbedding.script(t -> fakeEmbedding.calls() >= 3 ? new RateLimitException(daily) : null);
        byte[] bytes = FixturePdfFactory.uniqueBook(tag(), 60);
        long[] a = upload(bytes, "a.pdf");
        assertThat(awaitJobStatus(a[2], "PAUSED", "DONE", "FAILED").get("status").asText()).isEqualTo("PAUSED");

        fakeEmbedding.reset();
        quotaGate.open();
        long[] b = upload(bytes, "b.pdf");
        assertThat(awaitJobEnd(b[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(fakeEmbedding.received()).hasSize(4);
        assertThat(jdbc.queryForObject("select status from document where id=?", String.class, b[1])).isEqualTo("READY");
        Integer cached = jdbc.queryForObject("""
                select count(*) from embedding_cache where key in (
                  select encode(sha256(convert_to('gemini-embedding-001|768|NONE|' || text, 'UTF8')), 'hex')
                  from chunk where document_id=? and ord >= 8)""", Integer.class, b[1]);
        assertThat(cached).isEqualTo(4);

        // nguồn đang RUNNING không được chọn
        fakeEmbedding.block();
        try {
            byte[] other = FixturePdfFactory.uniqueBook(tag(), 25);
            long[] c = upload(other, "c.pdf");
            org.awaitility.Awaitility.await().until(() -> job(c[2]).get("status").asText().equals("RUNNING")
                    && job(c[2]).get("totalChunks").asInt() == 5);
            String sha = EmbeddingCacheKey.sha256Hex(other);
            String sig = jdbc.queryForObject("select index_signature from document where id=?", String.class, c[1]);
            assertThat(reuse.findDonor(sha, sig, -1L)).isEmpty();
        } finally {
            fakeEmbedding.release();
        }
    }

    @Test
    @DisplayName("S-24-22: hai PDF khác nhau có 3 đoạn giống hệt → nạp Y chỉ gửi đoạn chưa có trong cache; mỗi văn bản mới 1 dòng cache đúng khóa")
    void chunkCacheSharedAcrossDocuments() throws Exception {
        String shared = tag();
        List<String> sharedPages = new ArrayList<>();
        for (int i = 1; i <= 15; i++) sharedPages.add(FixturePdfFactory.uniquePage(shared, i, null));
        List<String> x = new ArrayList<>(sharedPages);
        List<String> y = new ArrayList<>(sharedPages);
        String tx = tag();
        String ty = tag();
        for (int i = 16; i <= 30; i++) {
            x.add(FixturePdfFactory.uniquePage(tx, i, null));
            y.add(FixturePdfFactory.uniquePage(ty, i, null));
        }
        long[] dx = upload(FixturePdfFactory.pages(x), "x.pdf");
        assertThat(awaitJobEnd(dx[2]).get("status").asText()).isEqualTo("DONE");
        fakeEmbedding.reset();

        long[] dy = upload(FixturePdfFactory.pages(y), "y.pdf");
        assertThat(awaitJobEnd(dy[2]).get("status").asText()).isEqualTo("DONE");
        List<String> yTexts = jdbc.queryForList("select text from chunk where document_id=? order by ord", String.class, dy[1]);
        List<String> xTexts = jdbc.queryForList("select text from chunk where document_id=? order by ord", String.class, dx[1]);
        assertThat(yTexts).hasSize(6);
        assertThat(yTexts.subList(0, 3)).isEqualTo(xTexts.subList(0, 3));
        assertThat(fakeEmbedding.received()).containsExactlyElementsOf(yTexts.subList(3, 6));
        for (String text : yTexts.subList(3, 6)) {
            String key = EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", text);
            assertThat(jdbc.queryForObject(
                    "select count(*) from embedding_cache where key=? and model='gemini-embedding-001' and dim=768 and task_type='NONE'",
                    Integer.class, key)).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("S-24-20 (dump cũ): DocumentHashBackfill tính content_sha256 cho tài liệu MAIN cũ còn tệp")
    void backfillsHashOfOldDocuments() throws Exception {
        byte[] bytes = FixturePdfFactory.uniqueBook(tag(), 5);
        Path file = Files.createTempFile("old-doc", ".pdf");
        Files.write(file, bytes);
        long course = createCourse("Môn cũ " + tag());
        long doc = jdbc.queryForObject("""
                insert into document(course_id, role, filename, storage_path, size_bytes, status)
                values (?, 'MAIN', 'old.pdf', ?, ?, 'READY') returning id""", Long.class, course, file.toString(), bytes.length);
        backfill.run();
        assertThat(jdbc.queryForObject("select content_sha256 from document where id=?", String.class, doc))
                .isEqualTo(EmbeddingCacheKey.sha256Hex(bytes));
        Files.deleteIfExists(file);
    }

}
