package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmbeddingBatcherTest {

    /** Phần tử = số từ của đoạn; token ước lượng = từ × 1,4 (S-01-14). */
    static List<List<Integer>> split(List<Integer> words, int max, int tpm, int rpm) {
        return EmbeddingBatcher.split(words, EmbeddingRateLimiter::estimateTokens, max, tpm, rpm);
    }

    @Test
    @DisplayName("S-24-24 (a): 864 đoạn × 400 từ (560 token), TPM 27 000 → 18 lô × 48 đoạn")
    void tokenBudget() {
        var batches = split(Collections.nCopies(864, 400), 100, 27_000, 90);
        assertThat(batches).hasSize(18).allSatisfy(b -> assertThat(b).hasSize(48));
    }

    @Test
    @DisplayName("S-24-24 (b): 200 đoạn × 50 từ (70 token) → lô 90 đoạn (bị RPM chặn)")
    void requestBudget() {
        var batches = split(Collections.nCopies(200, 50), 100, 27_000, 90);
        assertThat(batches).extracting(List::size).containsExactly(90, 90, 20);
    }

    @Test
    @DisplayName("S-24-24 (c): hạn mức rất lớn → lô tối đa 100 đoạn: 100, 100, 50")
    void maxItems() {
        var batches = split(Collections.nCopies(250, 50), 100, 100_000_000, 100_000_000);
        assertThat(batches).extracting(List::size).containsExactly(100, 100, 50);
    }

    @Test
    @DisplayName("S-24-24: một đoạn lớn hơn cả TPM vẫn thành một lô riêng, giữ thứ tự")
    void oversizedChunkAlone() {
        var batches = split(List.of(10, 30_000, 10), 100, 27_000, 90);
        assertThat(batches).containsExactly(List.of(10), List.of(30_000), List.of(10));
    }

    @Test
    @DisplayName("S-24-E: danh sách rỗng → không có lô")
    void empty() {
        assertThat(split(List.of(), 100, 27_000, 90)).isEmpty();
    }
}
