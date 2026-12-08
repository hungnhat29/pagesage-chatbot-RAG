package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * S-24-23: đổi model embedding → chữ ký chỉ mục và khóa cache đổi → cả cache cấp file lẫn cấp đoạn tự trượt.
 * Context riêng với {@code app.ai.embedding-model=test-model-b}; bản "cũ" (gemini-embedding-001) được dựng bằng cách
 * ghi lại chữ ký + khóa cache của tài liệu đầu tiên theo model cũ.
 */
@TestPropertySource(properties = "app.ai.embedding-model=test-model-b")
class IndexSignatureChangeContractTest extends IntegrationTest {

    static final String OLD_SIGNATURE = "pdf-1|chunk-1|gemini-embedding-001|768|l2";

    @Test
    @DisplayName("S-24-23: nạp lại cùng PDF đã READY dưới model cũ → không dùng lại chỉ mục, không trúng cache đoạn, gọi embedding cho mọi đoạn")
    void modelChangeInvalidatesCaches() throws Exception {
        byte[] bytes = FixturePdfFactory.uniqueBook(tag(), 25);
        long[] first = courseWithDocument("Môn model cũ", bytes);
        assertThat(jdbc.queryForObject("select index_signature from document where id=?", String.class, first[1]))
                .isEqualTo("pdf-1|chunk-2|test-model-b|768|l2");
        // biến tài liệu đầu + cache của nó thành "đã nạp bằng gemini-embedding-001"
        jdbc.update("update document set index_signature=? where id=?", OLD_SIGNATURE, first[1]);
        List<String> texts = jdbc.queryForList("select text from chunk where document_id=?", String.class, first[1]);
        for (String t : texts) {
            jdbc.update("update embedding_cache set key=?, model='gemini-embedding-001' where key=?",
                    EmbeddingCacheKey.of("gemini-embedding-001", 768, "NONE", t), EmbeddingCacheKey.of("test-model-b", 768, "NONE", t));
        }
        fakeEmbedding.reset();

        long courseId = createCourse("Môn model mới");
        JsonNode up = body(upload(courseId, pdf("book.pdf", bytes), false));
        JsonNode end = awaitJobEnd(up.get("jobId").asLong());
        assertThat(end.get("status").asText()).isEqualTo("DONE");
        assertThat(end.get("stage").asText()).isNotEqualTo("Dùng lại chỉ mục có sẵn");
        assertThat(fakeEmbedding.received()).hasSize(5)
                .containsExactlyInAnyOrderElementsOf(texts.stream().map(t -> "title: none | text: " + t).toList());
    }
}
