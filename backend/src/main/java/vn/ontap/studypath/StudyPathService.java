package vn.ontap.studypath;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** US-14: dựng lộ trình ôn của một bộ slide từ kết quả đã lưu — hàm thuần, không gọi mô hình (R-14-1). */
public final class StudyPathService {

    /** Một mục của mục lục giáo trình, theo thứ tự {@code ord}. */
    public record Section(long id, int ord, String number, String title, int level, int printedPage) {}

    /** Hạng 1 của một slide (null khi slide không nội dung hoặc không có trong sách). */
    public record SlideTop(int slide, boolean content, boolean notInBook, Long sectionId) {}

    /** Khẳng định CONFLICT của một slide (mọi trạng thái; REJECTED bị bỏ khi dựng). */
    public record Claim(int slide, int ord, String status, String follow) {}

    public record ConflictView(int slide, String status, String follow) {}

    public record Item(long sectionId, String number, String title, int pageStart, int pageEnd,
                       List<Integer> slides, List<ConflictView> conflicts, boolean done) {}

    public record Path(List<Item> items, List<Item> outside, List<Integer> notInBook) {}

    private StudyPathService() {}

    public static Path build(List<Section> toc, List<SlideTop> slides, List<Claim> conflicts, Set<Long> done,
                             Predicate<String> inReadingList, boolean readingListEmpty) {
        return new Path(List.of(), List.of(), List.of());
    }
}
