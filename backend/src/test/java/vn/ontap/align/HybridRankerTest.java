package vn.ontap.align;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.align.HybridRanker.Hit;
import vn.ontap.align.HybridRanker.SectionScore;

import java.util.List;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HybridRankerTest {

    // đoạn a thuộc 6.2, b thuộc 6.1, c thuộc 3.3, d thuộc 6.1 (cùng mục với b)
    static final Hit A = new Hit(1, 62, "6.2");
    static final Hit B = new Hit(2, 61, "6.1");
    static final Hit C = new Hit(3, 33, "3.3");
    static final Hit D = new Hit(4, 61, "6.1");
    static final Predicate<String> NONE = n -> false;

    @Test
    @DisplayName("S-06-5: RRF k=60 — 6.1 và 6.2 bằng điểm → số mục nhỏ hơn đứng trước; 3.3 hạng 3")
    void rrfTieBreak() {
        List<SectionScore> top = HybridRanker.rank(List.of(A, B, C), List.of(B, A), NONE, 0.005, 60, 3);
        assertThat(top).extracting(SectionScore::number).containsExactly("6.1", "6.2", "3.3");
        assertThat(top.get(0).score()).isCloseTo(1.0 / 62 + 1.0 / 61, within(1e-12));
        assertThat(top.get(2).score()).isCloseTo(1.0 / 63, within(1e-12));
    }

    @Test
    @DisplayName("S-06-5: mục trong danh sách đọc được cộng boost 0,005 → 6.2 lên hạng 1")
    void readingListBoost() {
        List<SectionScore> top = HybridRanker.rank(List.of(A, B, C), List.of(B, A), "6.2"::equals, 0.005, 60, 3);
        assertThat(top).extracting(SectionScore::number).containsExactly("6.2", "6.1", "3.3");
    }

    @Test
    @DisplayName("S-06-2: điểm mục = điểm lớn nhất trong các đoạn của mục; top-3 khác mục nhau")
    void sectionMaxAndDistinct() {
        // vector: d (6.1) hạng 1, a hạng 2, b (6.1) hạng 3, c hạng 4
        List<SectionScore> top = HybridRanker.rank(List.of(D, A, B, C), List.of(), NONE, 0.005, 60, 3);
        assertThat(top).extracting(SectionScore::number).containsExactly("6.1", "6.2", "3.3");
        assertThat(top.get(0).score()).isCloseTo(1.0 / 61, within(1e-12));
    }

    @Test
    @DisplayName("S-06-2: ít ứng viên hơn 3 mục → trả đúng số mục có; không ứng viên → rỗng")
    void fewerThanTop() {
        assertThat(HybridRanker.rank(List.of(B), List.of(), NONE, 0.005, 60, 3)).hasSize(1);
        assertThat(HybridRanker.rank(List.of(), List.of(), NONE, 0.005, 60, 3)).isEmpty();
    }

    @Test
    @DisplayName("S-06-5: so số mục theo từng thành phần số (6.10 sau 6.9); mục không đánh số xếp sau")
    void numericCompare() {
        assertThat(HybridRanker.compareNumbers("6.9", "6.10")).isNegative();
        assertThat(HybridRanker.compareNumbers("6", "6.1")).isNegative();
        assertThat(HybridRanker.compareNumbers(null, "1")).isPositive();
        assertThat(HybridRanker.compareNumbers("Trang 1–10", "1")).isPositive();
    }

    @Test
    @DisplayName("S-06-4: nhãn — không có trong sách / chưa có danh sách / trong / ngoài danh sách; slide không nội dung → null")
    void labels() {
        assertThat(ScopeLabel.of(true, true, "6.1", NONE, false)).isEqualTo(ScopeLabel.NOT_IN_BOOK);
        assertThat(ScopeLabel.of(true, false, "6.1", NONE, true)).isEqualTo(ScopeLabel.IN_BOOK);
        assertThat(ScopeLabel.of(true, false, "6.1", "6.1"::equals, false)).isEqualTo(ScopeLabel.IN_LIST);
        assertThat(ScopeLabel.of(true, false, "6.1", NONE, false)).isEqualTo(ScopeLabel.OUT_OF_LIST);
        assertThat(ScopeLabel.of(false, false, null, NONE, false)).isNull();
    }
}
