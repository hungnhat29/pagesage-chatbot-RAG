package vn.ontap.studypath;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.studypath.StudyPathService.Claim;
import vn.ontap.studypath.StudyPathService.ConflictView;
import vn.ontap.studypath.StudyPathService.Item;
import vn.ontap.studypath.StudyPathService.Path;
import vn.ontap.studypath.StudyPathService.Section;
import vn.ontap.studypath.StudyPathService.SlideTop;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

/** US-14: gom lộ trình thuần từ mục lục + hạng 1 đối chiếu + khẳng định lệch (không mô hình). */
class StudyPathServiceTest {

    static final List<Section> TOC = List.of(
            new Section(10, 1, "6", "Chapter 6: Stacks, Queues, and Deques", 1, 225),
            new Section(11, 2, "6.1", "6.1 Stacks", 2, 226),
            new Section(12, 3, "6.1.1", "6.1.1 The Stack Abstract Data Type", 3, 227),
            new Section(13, 4, "6.1.2", "6.1.2 A Simple Array-Based Stack Implementation", 3, 230),
            new Section(14, 5, "6.1.3", "6.1.3 Implementing a Stack with a Singly Linked List", 3, 233),
            new Section(15, 6, "6.1.4", "6.1.4 Reversing an Array Using a Stack", 3, 233),
            new Section(20, 7, "6.2", "6.2 Queues", 2, 238),
            new Section(90, 8, "15.1.1", "15.1.1 Stacks in the Java Virtual Machine", 3, 688));

    static final List<SlideTop> SLIDES = List.of(
            new SlideTop(1, false, false, null),
            new SlideTop(2, true, false, 11L),
            new SlideTop(3, true, true, null),
            new SlideTop(4, true, false, 12L),
            new SlideTop(5, true, false, 12L),
            new SlideTop(7, true, false, 90L),
            new SlideTop(8, true, false, 13L),
            new SlideTop(10, true, false, 13L),
            new SlideTop(11, true, false, 14L),
            new SlideTop(12, true, false, 12L));

    static final Predicate<String> READING_6_1 = n -> n.equals("6.1") || n.startsWith("6.1.");

    static Item item(List<Item> items, String number) {
        return items.stream().filter(i -> i.number().equals(number)).findFirst()
                .orElseThrow(() -> new AssertionError("không có dòng " + number + ": " + items));
    }

    @Test
    @DisplayName("S-14-1: gom theo hạng 1, thứ tự mục lục, khoảng trang tới trước mục kế tiếp; trong/ngoài danh sách đọc; bỏ slide không nội dung")
    void groupsByTopSection() {
        Path p = StudyPathService.build(TOC, SLIDES, List.of(), Set.of(), READING_6_1, false);
        assertThat(p.items()).extracting(Item::number).containsExactly("6.1", "6.1.1", "6.1.2", "6.1.3");
        assertThat(p.outside()).extracting(Item::number).containsExactly("15.1.1");
        assertThat(p.notInBook()).containsExactly(3);

        Item s611 = item(p.items(), "6.1.1");
        assertThat(s611.sectionId()).isEqualTo(12);
        assertThat(s611.title()).isEqualTo("6.1.1 The Stack Abstract Data Type");
        assertThat(s611.pageStart()).isEqualTo(227);
        assertThat(s611.pageEnd()).isEqualTo(229);
        assertThat(s611.slides()).containsExactly(4, 5, 12);
        assertThat(item(p.items(), "6.1").pageEnd()).as("6.1 dừng trước 6.1.1 tr. 227").isEqualTo(226);
        assertThat(item(p.items(), "6.1.2").slides()).containsExactly(8, 10);
        assertThat(s611.done()).isFalse();
        assertThat(s611.conflicts()).isEmpty();
    }

    @Test
    @DisplayName("S-14-B: mục kế tiếp cùng trang → pageEnd = pageStart; mục cuối mục lục → pageEnd = pageStart")
    void pageEdges() {
        Path p = StudyPathService.build(TOC, SLIDES, List.of(), Set.of(), READING_6_1, false);
        Item s613 = item(p.items(), "6.1.3");
        assertThat(s613.pageStart()).isEqualTo(233);
        assertThat(s613.pageEnd()).isEqualTo(233);
        Item last = item(p.outside(), "15.1.1");
        assertThat(last.pageStart()).isEqualTo(688);
        assertThat(last.pageEnd()).isEqualTo(688);
    }

    @Test
    @DisplayName("S-14-2: cờ lệch theo slide — bỏ REJECTED, PENDING ưu tiên hơn CONFIRMED cùng slide, CONFIRMED giữ follow; sắp theo số slide")
    void conflictFlags() {
        List<Claim> claims = List.of(
                new Claim(12, 1, "CONFIRMED", "BOOK"),
                new Claim(5, 1, "CONFIRMED", "SLIDE"),
                new Claim(5, 2, "PENDING", null),
                new Claim(4, 1, "REJECTED", null),
                new Claim(10, 1, "CONFIRMED", "BOOK"),
                new Claim(10, 2, "CONFIRMED", "SLIDE"));
        Path p = StudyPathService.build(TOC, SLIDES, claims, Set.of(), READING_6_1, false);
        assertThat(item(p.items(), "6.1.1").conflicts()).containsExactly(
                new ConflictView(5, "PENDING", null), new ConflictView(12, "CONFIRMED", "BOOK"));
        assertThat(item(p.items(), "6.1.2").conflicts()).containsExactly(new ConflictView(10, "CONFIRMED", "BOOK"));
        assertThat(item(p.items(), "6.1").conflicts()).isEmpty();
    }

    @Test
    @DisplayName("S-14-2: danh sách đọc trống → mọi dòng trong items theo thứ tự mục lục, outside rỗng")
    void emptyReadingList() {
        Path p = StudyPathService.build(TOC, SLIDES, List.of(), Set.of(), n -> false, true);
        assertThat(p.items()).extracting(Item::number).containsExactly("6.1", "6.1.1", "6.1.2", "6.1.3", "15.1.1");
        assertThat(p.outside()).isEmpty();
    }

    @Test
    @DisplayName("S-14-3: tiểu mục đã tick → done = true, các dòng khác false")
    void doneFlags() {
        Path p = StudyPathService.build(TOC, SLIDES, List.of(), Set.of(11L, 90L), READING_6_1, false);
        assertThat(item(p.items(), "6.1").done()).isTrue();
        assertThat(item(p.outside(), "15.1.1").done()).isTrue();
        assertThat(item(p.items(), "6.1.1").done()).isFalse();
    }

    @Test
    @DisplayName("S-14-B: mọi slide nội dung không có trong sách → items, outside rỗng; notInBook đủ, theo số slide")
    void allNotInBook() {
        List<SlideTop> slides = List.of(new SlideTop(4, true, true, null), new SlideTop(2, true, true, null),
                new SlideTop(1, false, false, null));
        Path p = StudyPathService.build(TOC, slides, List.of(), Set.of(), READING_6_1, false);
        assertThat(p.items()).isEmpty();
        assertThat(p.outside()).isEmpty();
        assertThat(p.notInBook()).containsExactly(2, 4);
    }
}
