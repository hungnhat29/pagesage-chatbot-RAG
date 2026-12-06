package vn.ontap.studypath;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixtureSlideFactory;
import vn.ontap.support.IntegrationTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-14: API lộ trình ôn (S-14-1, 2, 3, E, X, B). Bộ alignmentDeck (embedding giả): slide 2 → 6.1, 3 không có trong sách, 5 → 7.2. */
class StudyPathContractTest extends IntegrationTest {

    /** {courseId, mainDocId, deckId} — bộ slide đã đối chiếu xong, danh sách đọc "6.1". */
    long[] aligned(String name) throws Exception {
        long[] c = courseWithDocument(name, FixturePdfFactory.goodrichLike());
        long deck = uploadDeck(c[0]);
        align(deck);
        putReadingList(c[0], "6.1");
        return new long[]{c[0], c[1], deck};
    }

    long uploadDeck(long courseId) throws Exception {
        var file = new MockMultipartFile("file", "2A-Stacks.pptx", "application/octet-stream", FixtureSlideFactory.alignmentDeck());
        JsonNode up = body(mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(file).param("role", "SECONDARY")).andReturn());
        assertThat(awaitJobEnd(up.get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
        return up.get("documentId").asLong();
    }

    void align(long deck) throws Exception {
        MvcResult r = mvc.perform(post("/api/documents/{id}/alignments", deck)).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(202);
        assertThat(awaitJobEnd(body(r).get("jobId").asLong()).get("status").asText()).isEqualTo("DONE");
    }

    void putReadingList(long courseId, String text) throws Exception {
        mvc.perform(put("/api/courses/{id}/reading-list", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text)))).andExpect(status().isOk());
    }

    JsonNode path(long courseId, long deck) throws Exception {
        MvcResult r = mvc.perform(get("/api/courses/{id}/study-path", courseId).param("deck", Long.toString(deck))).andReturn();
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(200);
        return body(r);
    }

    MvcResult tick(long courseId, long sectionId, String body) throws Exception {
        return mvc.perform(patch("/api/courses/{id}/study-path/{sid}", courseId, sectionId)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    long sectionId(long mainDoc, String number) {
        return jdbc.queryForObject("select id from section where document_id = ? and number = ?", Long.class, mainDoc, number);
    }

    void claim(long deck, int slide, int ord, String label, String status, String follow) {
        jdbc.update("""
                insert into claim(slide_id, ord, text_vi, text_en, label, status, follow, prompt_version)
                select id, ?, 'vi', 'en', ?, ?, ?, 'test' from slide_unit where document_id = ? and number = ?""",
                ord, label, status, follow, deck, slide);
    }

    static List<String> numbers(JsonNode arr) {
        List<String> out = new ArrayList<>();
        arr.forEach(i -> out.add(i.get("number").asText()));
        return out;
    }

    static List<Integer> ints(JsonNode arr) {
        List<Integer> out = new ArrayList<>();
        arr.forEach(i -> out.add(i.asInt()));
        return out;
    }

    @Test
    @DisplayName("S-14-1: lộ trình từ đối chiếu — 6.1 tr. 226–226 slide [2] trong phần đọc, 7.2 tr. 260–262 slide [5] ngoài, notInBook [3]; không gọi mô hình; gọi lại giống hệt")
    void buildsFromAlignment() throws Exception {
        long[] c = aligned("Lộ trình 1");
        fakeEmbedding.failNext(1000, () -> new IllegalStateException("lộ trình không được gọi embedding"));
        JsonNode p = path(c[0], c[2]);
        fakeEmbedding.reset();

        assertThat(p.get("courseId").asLong()).isEqualTo(c[0]);
        assertThat(p.get("documentId").asLong()).isEqualTo(c[2]);
        assertThat(p.get("filename").asText()).isEqualTo("2A-Stacks.pptx");
        assertThat(p.get("status").asText()).isEqualTo("DONE");
        assertThat(p.get("readingList").asText()).isEqualTo("6.1");
        assertThat(numbers(p.get("items"))).containsExactly("6.1");
        JsonNode s61 = p.get("items").get(0);
        assertThat(s61.get("sectionId").asLong()).isEqualTo(sectionId(c[1], "6.1"));
        assertThat(s61.get("title").asText()).isEqualTo("6.1 Stacks");
        assertThat(s61.get("pageStart").asInt()).isEqualTo(226);
        assertThat(s61.get("pageEnd").asInt()).isEqualTo(226);
        assertThat(ints(s61.get("slides"))).containsExactly(2);
        assertThat(s61.get("conflicts")).isEmpty();
        assertThat(s61.get("done").asBoolean()).isFalse();
        assertThat(numbers(p.get("outside"))).containsExactly("7.2");
        assertThat(p.get("outside").get(0).get("title").asText()).isEqualTo("7.2 Array Lists");
        assertThat(p.get("outside").get(0).get("pageStart").asInt()).isEqualTo(260);
        assertThat(p.get("outside").get(0).get("pageEnd").asInt()).isEqualTo(262);
        assertThat(ints(p.get("outside").get(0).get("slides"))).containsExactly(5);
        assertThat(ints(p.get("notInBook"))).containsExactly(3);
        assertThat(fakeChat.calls() + fakeFallback.calls() + fakeRewrite.calls()).isZero();
        assertThat(path(c[0], c[2])).isEqualTo(p);
    }

    @Test
    @DisplayName("S-14-2: cờ lệch theo slide — PENDING ở slide 2, REJECTED ở slide 5 bị bỏ, CONSISTENT bỏ; CONFIRMED/BOOK giữ follow; danh sách đọc trống → mọi dòng trong items")
    void conflictsAndEmptyList() throws Exception {
        long[] c = aligned("Lộ trình 2");
        claim(c[2], 2, 1, "CONFLICT", "PENDING", null);
        claim(c[2], 2, 2, "CONSISTENT", "PENDING", null);
        claim(c[2], 5, 1, "CONFLICT", "REJECTED", null);
        JsonNode p = path(c[0], c[2]);
        JsonNode flags = p.get("items").get(0).get("conflicts");
        assertThat(flags).hasSize(1);
        assertThat(flags.get(0).get("slide").asInt()).isEqualTo(2);
        assertThat(flags.get(0).get("status").asText()).isEqualTo("PENDING");
        assertThat(flags.get(0).get("follow").isNull()).isTrue();
        assertThat(p.get("outside").get(0).get("conflicts")).isEmpty();

        jdbc.update("update claim set status = 'CONFIRMED', follow = 'BOOK' where label = 'CONFLICT' and status = 'PENDING' "
                + "and slide_id in (select id from slide_unit where document_id = ?)", c[2]);
        JsonNode f = path(c[0], c[2]).get("items").get(0).get("conflicts").get(0);
        assertThat(f.get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(f.get("follow").asText()).isEqualTo("BOOK");

        putReadingList(c[0], "");
        JsonNode all = path(c[0], c[2]);
        assertThat(numbers(all.get("items"))).containsExactly("6.1", "7.2");
        assertThat(all.get("outside")).isEmpty();
    }

    @Test
    @DisplayName("S-14-3: PATCH done=true lưu theo môn + tiểu mục; GET lại còn; bộ slide thứ hai cùng mục cũng done; done=false bỏ tick")
    void tickPersists() throws Exception {
        long[] c = aligned("Lộ trình 3");
        long s61 = sectionId(c[1], "6.1");
        MvcResult r = tick(c[0], s61, "{\"done\":true}");
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString()).isEqualTo(200);
        assertThat(body(r).get("sectionId").asLong()).isEqualTo(s61);
        assertThat(body(r).get("done").asBoolean()).isTrue();

        JsonNode p = path(c[0], c[2]);
        assertThat(p.get("items").get(0).get("done").asBoolean()).isTrue();
        assertThat(p.get("outside").get(0).get("done").asBoolean()).isFalse();

        long deck2 = uploadDeck(c[0]);
        align(deck2);
        assertThat(path(c[0], deck2).get("items").get(0).get("done").asBoolean()).isTrue();

        assertThat(tick(c[0], s61, "{\"done\":false}").getResponse().getStatus()).isEqualTo(200);
        assertThat(path(c[0], c[2]).get("items").get(0).get("done").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("S-14-E / S-14-L: bộ slide chưa đối chiếu → status NONE, items/outside/notInBook rỗng")
    void notAlignedYet() throws Exception {
        long[] c = courseWithDocument("Lộ trình E", FixturePdfFactory.goodrichLike());
        long deck = uploadDeck(c[0]);
        JsonNode p = path(c[0], deck);
        assertThat(p.get("status").asText()).isEqualTo("NONE");
        assertThat(p.get("items")).isEmpty();
        assertThat(p.get("outside")).isEmpty();
        assertThat(p.get("notInBook")).isEmpty();
    }

    @Test
    @DisplayName("S-14-X: thiếu deck → 400 DECK_REQUIRED; deck của môn khác/không tồn tại → 404 DOCUMENT_NOT_FOUND; deck là CHÍNH → 409 NOT_SECONDARY; môn không tồn tại → 404 COURSE_NOT_FOUND")
    void getErrors() throws Exception {
        long[] c = aligned("Lộ trình X");
        long other = createCourse("Môn khác");
        mvc.perform(get("/api/courses/{id}/study-path", c[0]))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DECK_REQUIRED"));
        mvc.perform(get("/api/courses/{id}/study-path", other).param("deck", Long.toString(c[2])))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
        mvc.perform(get("/api/courses/{id}/study-path", c[0]).param("deck", "999999"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("DOCUMENT_NOT_FOUND"));
        mvc.perform(get("/api/courses/{id}/study-path", c[0]).param("deck", Long.toString(c[1])))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NOT_SECONDARY"));
        mvc.perform(get("/api/courses/{id}/study-path", 999999).param("deck", Long.toString(c[2])))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }

    @Test
    @DisplayName("S-14-X: PATCH mục không thuộc giáo trình của môn → 404 SECTION_NOT_FOUND; thiếu done → 400 INVALID_DONE; môn không tồn tại → 404 COURSE_NOT_FOUND")
    void patchErrors() throws Exception {
        long[] a = aligned("Lộ trình P1");
        long[] b = courseWithDocument("Lộ trình P2", FixturePdfFactory.goodrichLike());
        long foreign = sectionId(b[1], "6.1");
        MvcResult r = tick(a[0], foreign, "{\"done\":true}");
        assertThat(r.getResponse().getStatus()).isEqualTo(404);
        assertThat(body(r).get("code").asText()).isEqualTo("SECTION_NOT_FOUND");
        r = tick(a[0], sectionId(a[1], "6.1"), "{}");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(body(r).get("code").asText()).isEqualTo("INVALID_DONE");
        r = tick(999999, foreign, "{\"done\":true}");
        assertThat(r.getResponse().getStatus()).isEqualTo(404);
        assertThat(body(r).get("code").asText()).isEqualTo("COURSE_NOT_FOUND");
    }
}
