package vn.ontap.course;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.ontap.support.IntegrationTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReadingListContractTest extends IntegrationTest {

    private org.springframework.test.web.servlet.ResultActions putList(long courseId, String text) throws Exception {
        return mvc.perform(put("/api/courses/{id}/reading-list", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text))));
    }

    @Test
    @DisplayName("S-02-6: PUT '6.1; 3.1–3.4' rồi GET → còn nguyên chuỗi + 2 mục")
    void saveAndReload() throws Exception {
        long courseId = createCourse("Môn danh sách đọc");
        putList(courseId, "6.1; 3.1–3.4").andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("6.1; 3.1–3.4"))
                .andExpect(jsonPath("$.items[1].from").value("3.1"))
                .andExpect(jsonPath("$.items[1].to").value("3.4"));
        JsonNode got = body(mvc.perform(get("/api/courses/{id}/reading-list", courseId)).andReturn());
        assertThat(got.get("text").asText()).isEqualTo("6.1; 3.1–3.4");
        assertThat(got.get("items")).hasSize(2);
        assertThat(got.get("items").get(0).get("from").asText()).isEqualTo("6.1");
    }

    @Test
    @DisplayName("S-02-E: chưa có danh sách → {text:'', items:[]}; PUT rỗng → xóa")
    void emptyList() throws Exception {
        long courseId = createCourse("Môn chưa có danh sách");
        mvc.perform(get("/api/courses/{id}/reading-list", courseId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("")).andExpect(jsonPath("$.items").isEmpty());
        putList(courseId, "6.1").andExpect(status().isOk());
        putList(courseId, "").andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/courses/{id}/reading-list", courseId)).andExpect(jsonPath("$.text").value(""));
    }

    @Test
    @DisplayName("S-02-X: sai định dạng → 400 READING_LIST_INVALID, danh sách cũ giữ nguyên")
    void invalid() throws Exception {
        long courseId = createCourse("Môn danh sách sai");
        putList(courseId, "6.1").andExpect(status().isOk());
        putList(courseId, "chương sáu").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("READING_LIST_INVALID"))
                .andExpect(jsonPath("$.message").value("Danh sách đọc chưa đúng định dạng. Ví dụ: 6.1; 3.1–3.4"));
        mvc.perform(get("/api/courses/{id}/reading-list", courseId)).andExpect(jsonPath("$.text").value("6.1"));
    }

    @Test
    @DisplayName("S-02-B: khoảng ngược và quá 500 ký tự → 400; môn không có → 404")
    void bounds() throws Exception {
        long courseId = createCourse("Môn biên danh sách");
        putList(courseId, "3.4–3.1").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("READING_LIST_INVALID"));
        putList(courseId, "6.1; ".repeat(101)).andExpect(status().isBadRequest());
        putList(987654321L, "6.1").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }
}
