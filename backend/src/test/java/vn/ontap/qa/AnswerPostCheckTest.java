package vn.ontap.qa;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.common.Messages;
import vn.ontap.qa.ChunkRepository.ChunkMeta;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerPostCheckTest {

    static final ChunkMeta C1 = new ChunkMeta(11, "A stack is LIFO.", "6.1", "Stacks", 226, "MAIN");
    static final ChunkMeta S5 = new ChunkMeta(55, "pop throws StackEmptyException", "2A-Stacks", "Stack Exceptions", 5, "SECONDARY");

    @Test
    @DisplayName("S-12-3: câu có trích dẫn không hợp lệ bị bỏ cả câu; câu không có dấu giữ nguyên")
    void dropsSentenceWithOnlyInvalidCitation() {
        var raw = new AnswerWithCitations("Stack là LIFO [#11]. Queue là FIFO [#999999]. Tóm lại nên ôn kỹ.", List.of(11L, 999999L));
        var r = QaService.resolve(raw, List.of(C1));
        assertThat(r.answer()).isEqualTo("Stack là LIFO [6.1, tr. 226]. Tóm lại nên ôn kỹ.");
        assertThat(r.citations()).extracting(QaService.Citation::chunkId).containsExactly(11L);
    }

    @Test
    @DisplayName("S-12-3: câu có cả dấu hợp lệ và không hợp lệ → giữ câu, bỏ dấu không hợp lệ; tách câu cả theo xuống dòng")
    void keepsSentenceWithAtLeastOneValid() {
        var raw = new AnswerWithCitations("Stack là LIFO [#11] [#42]\nDòng thứ hai [#42]\nKết luận.", List.of(11L, 42L));
        var r = QaService.resolve(raw, List.of(C1));
        assertThat(r.answer()).isEqualTo("Stack là LIFO [6.1, tr. 226]\nKết luận.");
    }

    @Test
    @DisplayName("S-12-3: dấu gộp nhiều ID [#a, #b] (mô hình thật hay viết) → giữ ID hợp lệ, bỏ ID lạ, không lộ '[#'")
    void multiIdMarkers() {
        var raw = new AnswerWithCitations(
                "Stack là LIFO [#11, #42]. Cả hai nguồn [#11, #55]. Bịa [#998, #999]. Hết.", List.of(11L, 42L, 55L));
        var r = QaService.resolve(raw, List.of(C1, S5));
        assertThat(r.answer()).isEqualTo("Stack là LIFO [6.1, tr. 226]. Cả hai nguồn [6.1, tr. 226] [2A-Stacks, slide 5]. Hết.");
        assertThat(r.answer()).doesNotContain("[#");
        assertThat(r.citations()).extracting(QaService.Citation::chunkId).containsExactly(11L, 55L);
    }

    @Test
    @DisplayName("S-12-4: trích dẫn đoạn slide → nhãn [2A-Stacks, slide 5], vai trò SECONDARY")
    void secondaryLabel() {
        var raw = new AnswerWithCitations("Sách: pop() trả null [#11]. Slide nói khác: pop() ném ngoại lệ [#55].", List.of(11L, 55L));
        var r = QaService.resolve(raw, List.of(C1, S5));
        assertThat(r.answer()).isEqualTo("Sách: pop() trả null [6.1, tr. 226]. Slide nói khác: pop() ném ngoại lệ [2A-Stacks, slide 5].");
        var s = r.citations().get(1);
        assertThat(s.role()).isEqualTo("SECONDARY");
        assertThat(s.section()).isEqualTo("2A-Stacks");
        assertThat(s.page()).isEqualTo(5);
        assertThat(s.label()).isEqualTo("[2A-Stacks, slide 5]");
    }

    @Test
    @DisplayName("S-12-B: mọi câu đều có trích dẫn không hợp lệ → câu từ chối chuẩn, citations rỗng")
    void allInvalidBecomesNotFound() {
        var raw = new AnswerWithCitations("Queue là FIFO [#999999]. Deque hai đầu [#888].", List.of(999999L, 888L));
        var r = QaService.resolve(raw, List.of(C1));
        assertThat(r.answer()).isEqualTo(Messages.NOT_FOUND_IN_DOCS);
        assertThat(r.citations()).isEmpty();
    }

    @Test
    @DisplayName("S-12-6: mô hình báo 'Mình không thấy…' với chunkIds rỗng → chuẩn hóa thành câu từ chối")
    void normalizesModelRefusal() {
        var raw = new AnswerWithCitations("Mình không thấy nội dung này trong tài liệu.", List.of());
        var r = QaService.resolve(raw, List.of(C1));
        assertThat(r.answer()).isEqualTo(Messages.NOT_FOUND_IN_DOCS);
        assertThat(r.citations()).isEmpty();
    }

    @Test
    @DisplayName("S-11-B (giữ nguyên): câu trả lời không có dấu nào → giữ chữ, citations rỗng")
    void noMarkersKept() {
        var r = QaService.resolve(new AnswerWithCitations("Stack là cấu trúc LIFO.", List.of()), List.of(C1));
        assertThat(r.answer()).isEqualTo("Stack là cấu trúc LIFO.");
        assertThat(r.citations()).isEmpty();
    }
}
