package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import vn.ontap.align.SearchRepository;
import vn.ontap.ingest.IndexRepository;
import vn.ontap.support.FakeChatModel;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-25 S-25-24: giáo trình có đoạn của hai model — mỗi nhánh vector chỉ so với đoạn cùng model, câu hỏi được embed bằng
 * cả hai model, ghi chú chỉ mục dự phòng.
 */
@TestPropertySource(properties = "app.ai.embedding-fallback-model=test-fallback")
class QaFallbackSearchContractTest extends IntegrationTest {

    static final String QUERY = "What is a stack? " + FixturePdfFactory.STACK_INTRO;

    @Autowired SearchRepository search;

    record Book(long courseId, long documentId, List<Long> s61) {}

    /** goodrichLike READY, rồi các đoạn mục 6.1 (gồm 6.1.x) chuyển sang vector của model dự phòng. */
    Book mixedBook() throws Exception {
        long[] c = courseWithDocument("QA hai model " + tag(), FixturePdfFactory.goodrichLike());
        List<Long> s61 = jdbc.queryForList("""
                select c.id from chunk c join section s on s.id = c.section_id
                where c.document_id = ? and (s.number = '6.1' or s.number like '6.1.%') order by c.ord""", Long.class, c[1]);
        for (long id : s61) {
            String text = jdbc.queryForObject("select text from chunk where id = ?", String.class, id);
            jdbc.update("update chunk set embedding = ?::vector, embed_model = 'test-fallback' where id = ?",
                    IndexRepository.vectorLiteral(fakeEmbeddingFallback.vector(text)), id);
        }
        jdbc.update("update document set status = 'PARTIAL' where id = ?", c[1]);
        return new Book(c[0], c[1], s61);
    }

    @Test
    @DisplayName("S-25-24: câu hỏi embed bằng cả hai model (mỗi model 1 lời gọi); nhánh vector không so chéo; ngữ cảnh có đoạn 6.1 dự phòng; indexNote dự phòng")
    void searchesEachModelSeparately() throws Exception {
        Book b = mixedBook();
        fakeRewrite.respondWith(req -> QUERY);
        fakeChat.respondWith(req -> {
            List<Long> ids = QaPartialIndexContractTest.contextIds(FakeChatModel.userText(req));
            long id = ids.stream().filter(b.s61()::contains).findFirst().orElse(ids.get(0));
            return "{\"answer\":\"Stack là LIFO [#" + id + "].\",\"chunkIds\":[" + id + "]}";
        });
        JsonNode res = body(mvc.perform(post("/api/courses/{id}/qa", b.courseId()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("question", "Stack là gì?")))).andExpect(status().isOk()).andReturn());
        assertThat(fakeEmbedding.queryCalls()).isEqualTo(1);
        assertThat(fakeEmbeddingFallback.queryCalls()).isEqualTo(1);
        assertThat(res.get("indexNote").asText())
                .isEqualTo("Một phần chỉ mục đang dùng model dự phòng — kết quả có thể chưa đầy đủ");
        assertThat(res.get("citations").get(0).get("section").asText()).matches("6\\.1(\\..+)?");
        List<Long> ctx = QaPartialIndexContractTest.contextIds(FakeChatModel.userText(fakeChat.lastRequest()));
        assertThat(ctx).anyMatch(b.s61()::contains);

        float[] qFallback = fakeEmbeddingFallback.vector(QUERY);
        List<SearchRepository.ChunkSim> fb = search.vectorTopK(List.of(b.documentId()), "test-fallback", qFallback, 50);
        assertThat(fb).isNotEmpty().allMatch(h -> b.s61().contains(h.chunkId()));
        List<SearchRepository.ChunkSim> pr = search.vectorTopK(List.of(b.documentId()), "gemini-embedding-001",
                fakeEmbedding.vector(QUERY), 50);
        assertThat(pr).isNotEmpty().noneMatch(h -> b.s61().contains(h.chunkId()));
    }

    @Test
    @DisplayName("S-25-24: đối chiếu — vector slide chỉ so với đoạn sách cùng embed_model")
    void slideComparesSameModelOnly() throws Exception {
        Book b = mixedBook();
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", b.courseId()).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        long deck = up.get("documentId").asLong();
        long slide2 = jdbc.queryForObject("select id from slide_unit where document_id = ? and number = 2", Long.class, deck);
        // slide 2 dùng model chính → không bao giờ gặp đoạn 6.1 (dự phòng)
        assertThat(search.vectorTopKForSlide(b.documentId(), slide2, 50)).isNotEmpty()
                .noneMatch(h -> b.s61().contains(h.hit().chunkId()));
        // slide 2 chuyển sang dự phòng → chỉ gặp đoạn 6.1
        String text = jdbc.queryForObject("select text from chunk where slide_id = ?", String.class, slide2);
        jdbc.update("update chunk set embedding = ?::vector, embed_model = 'test-fallback' where slide_id = ?",
                IndexRepository.vectorLiteral(fakeEmbeddingFallback.vector(text)), slide2);
        assertThat(search.vectorTopKForSlide(b.documentId(), slide2, 50)).isNotEmpty()
                .allMatch(h -> b.s61().contains(h.hit().chunkId()));
    }
}
