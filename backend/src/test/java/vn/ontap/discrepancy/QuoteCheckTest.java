package vn.ontap.discrepancy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteCheckTest {

    static final String CHUNK = "6.1 Stacks A stack keeps objects so that the last object inserted is the first one removed. "
            + "Java’s java.util.Stack class remains only for historic reasons, and its inter- face is not consistent.";

    @Test
    @DisplayName("S-08-4: câu trích có nguyên văn trong đoạn (sau chuẩn hóa hoa/thường, khoảng trắng, nháy, gạch nối dòng) → hợp lệ")
    void verbatimAfterNormalize() {
        assertThat(QuoteCheck.contains(CHUNK, "the LAST object  inserted is the first one removed")).isTrue();
        assertThat(QuoteCheck.contains(CHUNK, "Java's java.util.Stack class remains only for historic reasons")).isTrue();
        assertThat(QuoteCheck.contains(CHUNK, "its interface is not consistent")).isTrue();
    }

    @Test
    @DisplayName("S-08-4: câu trích bịa, rỗng hoặc quá ngắn (< 12 ký tự) → không hợp lệ")
    void rejectsFabricated() {
        assertThat(QuoteCheck.contains(CHUNK, "pop() throws StackEmptyException when empty")).isFalse();
        assertThat(QuoteCheck.contains(CHUNK, "")).isFalse();
        assertThat(QuoteCheck.contains(CHUNK, null)).isFalse();
        assertThat(QuoteCheck.contains(CHUNK, "stack")).isFalse();
    }

    @Test
    @DisplayName("S-08-4: CONFLICT/CONSISTENT có câu trích không có thật hoặc chunkId ngoài đoạn đã gửi → hạ NOT_FOUND, bỏ câu trích")
    void downgrade() {
        Map<Long, String> sent = Map.of(12L, CHUNK);
        var ok = QuoteCheck.apply(new QuoteCheck.Verdict("CONFLICT", 12L, "the last object inserted is the first one removed", "x"), sent);
        assertThat(ok.label()).isEqualTo("CONFLICT");
        assertThat(ok.chunkId()).isEqualTo(12L);

        var fake = QuoteCheck.apply(new QuoteCheck.Verdict("CONFLICT", 12L, "pop returns -1 on empty stack", "x"), sent);
        assertThat(fake.label()).isEqualTo("NOT_FOUND");
        assertThat(fake.bookQuote()).isNull();
        assertThat(fake.chunkId()).isNull();

        var outside = QuoteCheck.apply(new QuoteCheck.Verdict("CONSISTENT", 999L, "the last object inserted is the first one removed", "x"), sent);
        assertThat(outside.label()).isEqualTo("NOT_FOUND");

        var nf = QuoteCheck.apply(new QuoteCheck.Verdict("NOT_FOUND", null, null, "x"), sent);
        assertThat(nf.label()).isEqualTo("NOT_FOUND");
    }

    @Test
    @DisplayName("S-08-B: nhãn lạ từ mô hình → NOT_FOUND")
    void unknownLabel() {
        assertThat(QuoteCheck.apply(new QuoteCheck.Verdict("MAYBE", 12L, "the last object inserted", "x"), Map.of(12L, CHUNK)).label())
                .isEqualTo("NOT_FOUND");
    }
}
