package vn.ontap.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.support.IntegrationTest;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** S-24-30, S-24-31: độ phủ chỉ mục + tính năng dùng được; mục lục đánh dấu mục còn chờ. */
class CoverageContractTest extends IntegrationTest {

    /**
     * Sách 22 chương, 864 đoạn theo ord. Chương 1–5: ord 0–431 (DONE), ord 431 trang in 226. Chương 6 có mục con 6.1
     * chứa ord 432–480 (PENDING). Chương 7: ord 481–520, riêng ord 500 DONE. Chương 8–22: ord 521–863 (PENDING), trang
     * in lớn nhất 720. Chương 22 có mục con không có đoạn nào (NONE).
     */
    long book(String status) {
        long course = createCourseQuiet();
        long doc = jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status, page_count) values (?, 'MAIN', 'b.pdf', 1, ?, 740)
                returning id""", Long.class, course, status);
        Map<Integer, Long> chapter = new HashMap<>();
        for (int c = 1; c <= 22; c++) {
            chapter.put(c, jdbc.queryForObject("""
                    insert into section(document_id, ord, number, title, level, pdf_page, printed_page) values (?, ?, ?, ?, 1, ?, ?)
                    returning id""", Long.class, doc, c * 10, String.valueOf(c), c + " Chapter", c * 30, c * 30));
        }
        long s61 = jdbc.queryForObject("""
                insert into section(document_id, parent_id, ord, number, title, level, pdf_page, printed_page)
                values (?, ?, 61, '6.1', '6.1 Stacks', 2, 245, 227) returning id""", Long.class, doc, chapter.get(6));
        jdbc.update("""
                insert into section(document_id, parent_id, ord, number, title, level, pdf_page, printed_page)
                values (?, ?, 221, '22.9', '22.9 Empty', 2, 700, 700)""", doc, chapter.get(22));
        for (int ord = 0; ord < 864; ord++) {
            long sec;
            if (ord <= 431) sec = chapter.get(1 + ord * 5 / 432);
            else if (ord <= 480) sec = s61;
            else if (ord <= 520) sec = chapter.get(7);
            else sec = chapter.get(8 + (ord - 521) * 15 / 343);
            int page = ord <= 431 ? 1 + ord * 225 / 431 : 227 + (ord - 432) * (720 - 227) / (863 - 432);
            boolean done = ord <= 431 || ord == 500;
            jdbc.update("""
                    insert into chunk(document_id, section_id, ord, text, page, pdf_page, token_count, tsv, embed_status, embedding)
                    values (?, ?, ?, 'x', ?, ?, 1, to_tsvector('english', 'x'), ?, ?::vector)""",
                    doc, sec, ord, page, page, done ? "DONE" : "PENDING", done ? vec() : null);
        }
        return doc;
    }

    static String vec() {
        float[] v = new float[768];
        v[0] = 1;
        return vn.ontap.ingest.IndexRepository.vectorLiteral(v);
    }

    long createCourseQuiet() {
        return jdbc.queryForObject("insert into course(name) values (?) returning id", Long.class, "Môn độ phủ " + tag());
    }

    @Test
    @DisplayName("S-24-30: độ phủ PARTIAL — 433/864, liên tục tới tr. 226, 5/22 chương đầy đủ; 5 tính năng dùng được, 4 tính năng có ghi chú 50% (v4)")
    void coveragePartial() throws Exception {
        long doc = book("PARTIAL");
        JsonNode c = body(mvc.perform(get("/api/documents/{id}/coverage", doc)).andExpect(status().isOk()).andReturn());
        assertThat(c.get("documentId").asLong()).isEqualTo(doc);
        assertThat(c.get("status").asText()).isEqualTo("PARTIAL");
        assertThat(c.get("embeddedChunks").asInt()).isEqualTo(433);
        assertThat(c.get("totalChunks").asInt()).isEqualTo(864);
        assertThat(c.get("failedChunks").asInt()).isZero();
        assertThat(c.get("indexedThroughPrintedPage").asInt()).isEqualTo(226);
        assertThat(c.get("lastPrintedPage").asInt()).isEqualTo(720);
        assertThat(c.get("chaptersComplete").asInt()).isEqualTo(5);
        assertThat(c.get("chaptersTotal").asInt()).isEqualTo(22);
        JsonNode f = c.get("features");
        assertThat(f).hasSize(5);
        String[] keys = {"TOC", "QA", "ALIGN", "DISCREPANCY", "STUDY_PATH"};
        String[] labels = {"Mục lục và trang của từng tiểu mục", "Hỏi đáp có trích dẫn", "Đối chiếu slide ↔ sách",
                "Rà soát chỗ slide lệch sách", "Lộ trình ôn"};
        for (int i = 0; i < 5; i++) {
            assertThat(f.get(i).get("key").asText()).isEqualTo(keys[i]);
            assertThat(f.get(i).get("label").asText()).isEqualTo(labels[i]);
        }
        assertThat(f.get(0).get("available").asBoolean()).isTrue();
        assertThat(f.get(0).get("reason").isNull()).isTrue();
        // US-24 v4 (theo US-25 R-25-1): PARTIAL → cả 5 tính năng dùng được, 4 tính năng ngoài TOC có ghi chú độ phủ
        assertThat(f.get(0).get("note").isNull()).isTrue();
        for (int i = 1; i < 5; i++) {
            assertThat(f.get(i).get("available").asBoolean()).isTrue();
            assertThat(f.get(i).get("reason").isNull()).isTrue();
            assertThat(f.get(i).get("note").asText()).isEqualTo("Kết quả có thể chưa đầy đủ khi chỉ mục chưa xong (50%).");
        }
    }

    @Test
    @DisplayName("S-24-30: đoạn đầu chưa DONE → indexedThroughPrintedPage null; READY → cả 5 tính năng dùng được; 0 đoạn → TOC cũng chưa; 404")
    void coverageEdges() throws Exception {
        long doc = book("PARTIAL");
        jdbc.update("update chunk set embed_status='PENDING', embedding=null where document_id=? and ord=0", doc);
        mvc.perform(get("/api/documents/{id}/coverage", doc)).andExpect(jsonPath("$.indexedThroughPrintedPage").isEmpty());

        long ready = book("READY");
        jdbc.update("update chunk set embed_status='DONE' where document_id=?", ready);
        JsonNode r = body(mvc.perform(get("/api/documents/{id}/coverage", ready)).andReturn());
        for (JsonNode f : r.get("features")) {
            assertThat(f.get("available").asBoolean()).isTrue();
            assertThat(f.get("reason").isNull()).isTrue();
        }
        assertThat(r.get("indexedThroughPrintedPage").asInt()).isEqualTo(720);

        long course = createCourseQuiet();
        long empty = jdbc.queryForObject("""
                insert into document(course_id, role, filename, size_bytes, status) values (?, 'MAIN', 'x.pdf', 1, 'FAILED')
                returning id""", Long.class, course);
        JsonNode e = body(mvc.perform(get("/api/documents/{id}/coverage", empty)).andReturn());
        assertThat(e.get("totalChunks").asInt()).isZero();
        assertThat(e.get("features").get(0).get("available").asBoolean()).isFalse();

        mvc.perform(get("/api/documents/{id}/coverage", 999_999_999L)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("S-24-31: mục lục có indexState — chương 1–5 DONE, chương 6 PENDING (qua mục con 6.1), chương 7 PARTIAL, mục không đoạn NONE")
    void tocIndexState() throws Exception {
        long doc = book("PARTIAL");
        JsonNode toc = body(mvc.perform(get("/api/documents/{id}/toc", doc)).andExpect(status().isOk()).andReturn());
        JsonNode s = toc.get("sections");
        assertThat(s).hasSize(22);
        for (int i = 0; i < 5; i++) assertThat(s.get(i).get("indexState").asText()).isEqualTo("DONE");
        assertThat(s.get(5).get("indexState").asText()).isEqualTo("PENDING");
        assertThat(s.get(5).get("children").get(0).get("indexState").asText()).isEqualTo("PENDING");
        assertThat(s.get(6).get("indexState").asText()).isEqualTo("PARTIAL");
        assertThat(s.get(21).get("children").get(0).get("indexState").asText()).isEqualTo("NONE");
        assertThat(s.get(21).get("indexState").asText()).isEqualTo("PENDING");
    }
}
