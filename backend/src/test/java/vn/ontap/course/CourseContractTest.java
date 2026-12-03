package vn.ontap.course;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.ontap.support.IntegrationTest;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseContractTest extends IntegrationTest {

    private org.springframework.test.web.servlet.ResultActions create(String name) throws Exception {
        return mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("name", name))));
    }

    @Test
    @DisplayName("S-01-1: tạo môn 'CTDL&GT Java' → 201, xem lại được, chưa có giáo trình")
    void createAndGet() throws Exception {
        String body = create("CTDL&GT Java")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("CTDL&GT Java"))
                .andExpect(jsonPath("$.createdAt").isString())
                .andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("id").asLong();
        mvc.perform(get("/api/courses/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("CTDL&GT Java"))
                .andExpect(jsonPath("$.mainDocument").isEmpty());
        mvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].name").value("CTDL&GT Java"));
    }

    @Test
    @DisplayName("S-01-E: tên môn rỗng → 400 COURSE_NAME_REQUIRED")
    void emptyName() throws Exception {
        create("   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COURSE_NAME_REQUIRED"))
                .andExpect(jsonPath("$.message").value("Tên môn học không được để trống."));
    }

    @Test
    @DisplayName("S-01-B: tên môn 201 ký tự → 400 COURSE_NAME_TOO_LONG; 200 ký tự → 201")
    void nameLength() throws Exception {
        create("a".repeat(201))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COURSE_NAME_TOO_LONG"))
                .andExpect(jsonPath("$.message").value("Tên môn học tối đa 200 ký tự."));
        create("a".repeat(200)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("S-01-X: môn không tồn tại → 404 COURSE_NOT_FOUND")
    void notFound() throws Exception {
        mvc.perform(get("/api/courses/{id}", 999_999_999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Không tìm thấy môn học."));
    }
}
