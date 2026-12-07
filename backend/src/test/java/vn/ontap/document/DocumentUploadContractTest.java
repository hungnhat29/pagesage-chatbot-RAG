package vn.ontap.document;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DocumentUploadContractTest extends IntegrationTest {

    static final long LIMIT = 104_857_600L;

    /** Tệp giả có kích thước khai báo tùy ý (không cấp phát 100 MB trong test). */
    static MockMultipartFile sized(byte[] content, long declaredSize) {
        return new MockMultipartFile("file", "big.pdf", "application/pdf", content) {
            @Override public long getSize() { return declaredSize; }
        };
    }

    @Test
    @DisplayName("S-01-1: tải PDF hợp lệ → 202 {documentId, jobId}; môn có mainDocument đang xử lý")
    void uploadValidPdf() throws Exception {
        long courseId = createCourse("CTDL&GT Java");
        MvcResult r = upload(courseId, pdf("sample-goodrich-like.pdf", FixturePdfFactory.noBookmarks(3)), false);
        assertThat(r.getResponse().getStatus()).isEqualTo(202);
        JsonNode up = body(r);
        long docId = up.get("documentId").asLong();
        long jobId = up.get("jobId").asLong();

        JsonNode course = body(mvc.perform(get("/api/courses/{id}", courseId)).andReturn());
        JsonNode main = course.get("mainDocument");
        assertThat(main.get("id").asLong()).isEqualTo(docId);
        assertThat(main.get("jobId").asLong()).isEqualTo(jobId);
        assertThat(main.get("filename").asText()).isEqualTo("sample-goodrich-like.pdf");
        assertThat(main.get("role").asText()).isEqualTo("MAIN");
        assertThat(main.get("status").asText()).isIn("PROCESSING", "READY");
        awaitJobEnd(jobId);
    }

    @Test
    @DisplayName("S-01-2: tệp .docx → 400 INVALID_FORMAT với thông điệp tiếng Việt")
    void wrongFormat() throws Exception {
        long courseId = createCourse("Môn sai định dạng");
        MockMultipartFile docx = new MockMultipartFile("file", "notes.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "PK\u0003\u0004 word".getBytes(StandardCharsets.ISO_8859_1));
        mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(docx).param("role", "MAIN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FORMAT"))
                .andExpect(jsonPath("$.message").value("Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf."));
        mvc.perform(get("/api/courses/{id}", courseId)).andExpect(jsonPath("$.mainDocument").isEmpty());
    }

    @Test
    @DisplayName("S-01-3: 100 MB + 1 byte → 413 FILE_TOO_LARGE; đúng 100 MB → 202")
    void sizeLimit() throws Exception {
        long courseId = createCourse("Môn giới hạn kích thước");
        byte[] small = FixturePdfFactory.noBookmarks(1);
        mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(sized(small, LIMIT + 1)).param("role", "MAIN"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"))
                .andExpect(jsonPath("$.message").value("Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại."));
        MvcResult ok = mvc.perform(multipart("/api/courses/{id}/documents", courseId).file(sized(small, LIMIT)).param("role", "MAIN"))
                .andExpect(status().isAccepted()).andReturn();
        awaitJobEnd(body(ok).get("jobId").asLong());
    }

    @Test
    @DisplayName("S-01-6: MAIN thứ hai → 409 MAIN_EXISTS; replace=true → 202 và tài liệu cũ bị xóa")
    void oneMainPerCourse() throws Exception {
        long courseId = createCourse("Môn thay thế");
        JsonNode first = body(upload(courseId, pdf("a.pdf", FixturePdfFactory.noBookmarks(3)), false));
        long firstDoc = first.get("documentId").asLong();
        awaitJobEnd(first.get("jobId").asLong());

        MvcResult conflict = upload(courseId, pdf("b.pdf", FixturePdfFactory.noBookmarks(4)), false);
        assertThat(conflict.getResponse().getStatus()).isEqualTo(409);
        assertThat(body(conflict).get("code").asText()).isEqualTo("MAIN_EXISTS");
        assertThat(body(conflict).get("message").asText())
                .isEqualTo("Môn này đã có giáo trình CHÍNH. Bạn có muốn thay thế không?");
        mvc.perform(get("/api/courses/{id}", courseId)).andExpect(jsonPath("$.mainDocument.id").value(firstDoc));

        MvcResult replaced = upload(courseId, pdf("b.pdf", FixturePdfFactory.noBookmarks(4)), true);
        assertThat(replaced.getResponse().getStatus()).isEqualTo(202);
        long newDoc = body(replaced).get("documentId").asLong();
        awaitJobEnd(body(replaced).get("jobId").asLong());

        mvc.perform(get("/api/courses/{id}", courseId))
                .andExpect(jsonPath("$.mainDocument.id").value(newDoc))
                .andExpect(jsonPath("$.mainDocument.filename").value("b.pdf"));
        mvc.perform(get("/api/documents/{id}/toc", firstDoc)).andExpect(status().isNotFound());
        Integer leftovers = jdbc.queryForObject("select count(*) from chunk where document_id = ?", Integer.class, firstDoc);
        assertThat(leftovers).isZero();
    }

    @Test
    @DisplayName("S-01-B: tên tệp có đường dẫn/ký tự lạ (C:\\fakepath\\sách:1?.pdf) → vẫn nhận, chỉ giữ tên cuối")
    void oddFilename() throws Exception {
        long courseId = createCourse("Môn tên tệp lạ");
        MvcResult r = upload(courseId, pdf("C:\\fakepath\\sách:1?.pdf", FixturePdfFactory.noBookmarks(1)), false);
        assertThat(r.getResponse().getStatus()).isEqualTo(202);
        awaitJobEnd(body(r).get("jobId").asLong());
        mvc.perform(get("/api/courses/{id}", courseId)).andExpect(jsonPath("$.mainDocument.filename").value("sách:1?.pdf"));
    }

    @Test
    @DisplayName("S-01-X: tải vào môn không tồn tại → 404; role khác MAIN → 400 INVALID_ROLE")
    void badCourseOrRole() throws Exception {
        mvc.perform(multipart("/api/courses/{id}/documents", 999_999_999L)
                        .file(pdf("a.pdf", FixturePdfFactory.noBookmarks(1))).param("role", "MAIN"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
        long courseId = createCourse("Môn sai vai trò");
        mvc.perform(multipart("/api/courses/{id}/documents", courseId)
                        .file(pdf("a.pdf", FixturePdfFactory.noBookmarks(1))).param("role", "OTHER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ROLE"));
    }

    @Test
    @DisplayName("S-24-26: tải lên trả 202 ngay (embedding còn bị chặn), lưu content_sha256 = SHA-256(bytes), tài liệu PROCESSING")
    void uploadReturnsImmediatelyWithHash() throws Exception {
        byte[] bytes = FixturePdfFactory.uniqueBook(tag(), 5);
        fakeEmbedding.block();
        try {
            long courseId = createCourse("Môn 202 ngay");
            long t = System.currentTimeMillis();
            MvcResult r = upload(courseId, pdf("book.pdf", bytes), false);
            long ms = System.currentTimeMillis() - t;
            assertThat(r.getResponse().getStatus()).isEqualTo(202);
            assertThat(ms).isLessThanOrEqualTo(2_000);
            long docId = body(r).get("documentId").asLong();
            assertThat(jdbc.queryForObject("select content_sha256 from document where id=?", String.class, docId))
                    .isEqualTo(vn.ontap.ingest.EmbeddingCacheKey.sha256Hex(bytes));
            // US-24 v4 (theo US-25 R-25-1): PDF 5 trang có thể đã đọc xong (PARTIAL) trước khi test kịp đọc DB
            assertThat(jdbc.queryForObject("select status from document where id=?", String.class, docId)).isIn("PROCESSING", "PARTIAL");
        } finally {
            fakeEmbedding.release();
        }
    }
}
