package vn.ontap.ingest;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.IntegrationTest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-25 R-25-4: hàng đợi embedding nhận trước đoạn thuộc danh sách đọc, sau đó theo ord. Fixture frontBackBook, lô 4. */
class EmbedPriorityContractTest extends IntegrationTest {

    record Up(long courseId, long documentId, long jobId) {}

    Up start(long courseId, byte[] pdf) throws Exception {
        JsonNode up = body(upload(courseId, pdf("book.pdf", pdf), false));
        return new Up(courseId, up.get("documentId").asLong(), up.get("jobId").asLong());
    }

    void readingList(long courseId, String text) throws Exception {
        mvc.perform(put("/api/courses/{id}/reading-list", courseId).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("text", text)))).andExpect(status().isOk());
    }

    /** Tiêu đề mục của các văn bản fake đã nhận, theo thứ tự nhận. */
    List<String> receivedTitles(long documentId) {
        Map<String, String> titleByText = new HashMap<>();
        jdbc.query("select c.text, s.title from chunk c join section s on s.id = c.section_id where c.document_id = ?",
                rs -> { titleByText.put(rs.getString(1), rs.getString(2)); }, documentId);
        return fakeEmbedding.received().stream().filter(titleByText::containsKey).map(titleByText::get).toList();
    }

    @Test
    @DisplayName("S-25-12: danh sách đọc \"2.1; 3\" → lô 1 = [2.1, 3.1, 3.2, 1.1], lô 2 = [1.2, 2.2, Appendix A]; không gửi đoạn SKIPPED")
    void readingListFirst() throws Exception {
        long course = createCourse("Môn ưu tiên " + tag());
        readingList(course, "2.1; 3");
        Up up = start(course, FixturePdfFactory.frontBackBook(tag()));
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
        assertThat(receivedTitles(up.documentId())).containsExactly(
                "2.1 Stacks", "3.1 Queues", "3.2 Exercises", "1.1 Arrays",
                "1.2 Lists", "2.2 Deques", "Appendix A Java Review");
        assertThat(fakeEmbedding.calls()).isEqualTo(2);
    }

    @Test
    @DisplayName("S-25-13: đổi danh sách đọc thành \"3.2\" khi đang bị chặn ở lô 1 → lô 2 bắt đầu bằng 3.2, rồi 3.1, Appendix A")
    void readingListChangedWhileEmbedding() throws Exception {
        CountDownLatch inFirst = new CountDownLatch(1);
        CountDownLatch go = new CountDownLatch(1);
        fakeEmbedding.script(texts -> {
            if (fakeEmbedding.calls() == 1) {
                inFirst.countDown();
                await(go);
            }
            return null;
        });
        long course = createCourse("Môn đổi ưu tiên " + tag());
        Up up = start(course, FixturePdfFactory.frontBackBook(tag()));
        await(inFirst);
        readingList(course, "3.2");
        go.countDown();
        assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
        assertThat(receivedTitles(up.documentId())).containsExactly(
                "1.1 Arrays", "1.2 Lists", "2.1 Stacks", "2.2 Deques",
                "3.2 Exercises", "3.1 Queues", "Appendix A Java Review");
    }

    @Test
    @DisplayName("S-25-14 + S-25-B: danh sách đọc rỗng, hoặc chỉ có mục không tồn tại (\"99.1\") → theo thứ tự trang như US-24")
    void pageOrderWhenNoReadingList() throws Exception {
        for (String list : new String[]{"", "99.1"}) {
            fakeEmbedding.reset();
            long course = createCourse("Môn thứ tự trang " + tag());
            if (!list.isEmpty()) readingList(course, list);
            Up up = start(course, FixturePdfFactory.frontBackBook(tag()));
            assertThat(awaitJobEnd(up.jobId()).get("status").asText()).isEqualTo("DONE");
            assertThat(receivedTitles(up.documentId())).as(list).containsExactly(
                    "1.1 Arrays", "1.2 Lists", "2.1 Stacks", "2.2 Deques", "3.1 Queues", "3.2 Exercises",
                    "Appendix A Java Review");
        }
    }

    static void await(CountDownLatch l) {
        try {
            if (!l.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("latch");
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
