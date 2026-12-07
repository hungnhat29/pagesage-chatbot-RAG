package vn.ontap.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/** S-24-4: backend khởi động lại khi đang tạo chỉ mục → job INGEST chạy tiếp; loại job khác vẫn FAILED. */
class StartupResumeContractTest extends IntegrationTest {

    @Autowired JobService jobService;

    long[] readyBook(int pages) throws Exception {
        return courseWithDocument("Môn khởi động lại " + tag(), FixturePdfFactory.uniqueBook(tag(), pages));
    }

    long otherJob(long courseId, String type) {
        long deck = jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status) values (?, 'SECONDARY', 'deck.pptx', 1, 'READY')
                returning id""", Long.class, courseId);
        return jdbc.queryForObject("insert into job(document_id, type, status, progress, stage) values (?, ?, 'RUNNING', 10, 'x') returning id",
                Long.class, deck, type);
    }

    @Test
    @DisplayName("S-24-4: INGEST RUNNING có 10 đoạn DONE → chỉ N − 10 đoạn được embed, READY; ALIGN và INGEST_SLIDES vẫn FAILED \"Máy chủ khởi động lại…\"")
    void resumesIngestOnly() throws Exception {
        long[] ids = readyBook(60);
        long doc = ids[1];
        jdbc.update("update chunk set embed_status='PENDING', embedding=null where document_id=? and ord >= 10", doc);
        jdbc.update("delete from embedding_cache");
        jdbc.update("update document set status='PROCESSING' where id=?", doc);
        jdbc.update("update job set status='RUNNING', progress=50, stage='Đã tạo chỉ mục 10/12 đoạn' where id=?", ids[2]);
        long align = otherJob(ids[0], "ALIGN");
        long slides = otherJob(ids[0], "INGEST_SLIDES");
        fakeEmbedding.reset();

        jobService.recoverOnStartup();

        JsonNode end = awaitJobEnd(ids[2]);
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(fakeEmbedding.received()).hasSize(2);
        assertThat(jdbc.queryForObject("select status from document where id=?", String.class, doc)).isEqualTo("READY");
        for (long other : new long[]{align, slides}) {
            assertThat(job(other).get("status").asText()).isEqualTo("FAILED");
            assertThat(job(other).get("error").asText()).isEqualTo("Máy chủ khởi động lại khi đang xử lý. Hãy bấm Chạy lại.");
        }
    }

    @Test
    @DisplayName("S-24-4: INGEST bị dừng trước khi lưu đoạn → chạy lại từ đầu, không trùng section")
    void restartsFromParseWhenNoChunks() throws Exception {
        long[] ids = readyBook(25);
        jdbc.update("delete from chunk where document_id=?", ids[1]);
        jdbc.update("update job set status='RUNNING', progress=20, stage='Đọc PDF' where id=?", ids[2]);
        jdbc.update("update document set status='PROCESSING' where id=?", ids[1]);

        jobService.recoverOnStartup();

        assertThat(awaitJobEnd(ids[2]).get("status").asText()).isEqualTo("DONE");
        assertThat(jdbc.queryForObject("select count(*) from section where document_id=?", Integer.class, ids[1])).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from chunk where document_id=? and embed_status='DONE'", Integer.class, ids[1]))
                .isEqualTo(5);
    }
}
