package vn.ontap.course;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReadingListTest {

    @Test
    @DisplayName("S-02-6: '6.1; 3.1–3.4' → 2 mục: 6.1..6.1 và 3.1..3.4")
    void parsesSemicolonAndEnDash() {
        ReadingList rl = ReadingList.parse("6.1; 3.1–3.4");
        assertThat(rl.text()).isEqualTo("6.1; 3.1–3.4");
        assertThat(rl.items()).containsExactly(new ReadingList.Item("6.1", "6.1"), new ReadingList.Item("3.1", "3.4"));
    }

    @Test
    @DisplayName("S-02-6: chấp nhận gạch nối '-', dấu ',' và khoảng trắng thừa")
    void lenientSeparators() {
        ReadingList rl = ReadingList.parse("  6.1 ,3.1 - 3.4 ;; 15 ");
        assertThat(rl.items()).containsExactly(new ReadingList.Item("6.1", "6.1"),
                new ReadingList.Item("3.1", "3.4"), new ReadingList.Item("15", "15"));
    }

    @Test
    @DisplayName("S-02-E: chuỗi rỗng → danh sách rỗng")
    void emptyClears() {
        assertThat(ReadingList.parse("  ").items()).isEmpty();
        assertThat(ReadingList.parse(null).items()).isEmpty();
        assertThat(ReadingList.parse("").isEmpty()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"chương sáu", "6.1; abc", "3.4–3.1", "6..1", "–3.1"})
    @DisplayName("S-02-X / S-02-B: sai định dạng hoặc khoảng ngược → IllegalArgumentException")
    void rejectsInvalid(String text) {
        assertThatThrownBy(() -> ReadingList.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("S-02-B: dài hơn 500 ký tự → không hợp lệ")
    void rejectsTooLong() {
        String longText = "6.1; ".repeat(101);
        assertThatThrownBy(() -> ReadingList.parse(longText)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("S-02-7: mục con và mục trong khoảng thuộc danh sách; mục khác thì không")
    void contains() {
        ReadingList rl = ReadingList.parse("6.1; 3.1–3.4");
        for (String in : List.of("6.1", "6.1.2", "3.1", "3.3.1", "3.4", "3.4.2")) {
            assertThat(rl.contains(in)).as(in).isTrue();
        }
        for (String out : List.of("6.2", "3.5", "15.1.1", "36", "6", "3", "2.9")) {
            assertThat(rl.contains(out)).as(out).isFalse();
        }
        assertThat(rl.contains(null)).isFalse();
        assertThat(rl.contains("Trang 1–10")).isFalse();
    }
}
