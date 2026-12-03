package vn.ontap.qa;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChunkContractTest extends IntegrationTest {

    @Test
    @DisplayName("S-11-4: GET /api/chunks/{id} trả đoạn gốc + mục 6.1 Stacks + trang 226 + role MAIN")
    void openSourceChunk() throws Exception {
        long[] ids = courseWithDocument("Môn đoạn gốc", FixturePdfFactory.goodrichLike());
        Long chunkId = jdbc.queryForObject("""
                select c.id from chunk c join section s on s.id=c.section_id
                where c.document_id=? and s.number='6.1' order by c.ord limit 1""", Long.class, ids[1]);
        mvc.perform(get("/api/chunks/{id}", chunkId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(chunkId))
                .andExpect(jsonPath("$.section").value("6.1"))
                .andExpect(jsonPath("$.sectionTitle").value("Stacks"))
                .andExpect(jsonPath("$.page").value(226))
                .andExpect(jsonPath("$.role").value("MAIN"))
                .andExpect(jsonPath("$.text").value(org.hamcrest.Matchers.containsString("last in first out behaviour")));
    }

    @Test
    @DisplayName("S-11-4: đoạn không tồn tại → 404 CHUNK_NOT_FOUND")
    void notFound() throws Exception {
        mvc.perform(get("/api/chunks/{id}", 999_999_999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHUNK_NOT_FOUND"));
    }
}
