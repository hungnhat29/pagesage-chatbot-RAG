package vn.ontap.studypath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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

    /**
     * @param toc            mục lục, sắp theo {@code ord}
     * @param conflicts      khẳng định CONFLICT của bộ (REJECTED bị bỏ)
     * @param done           id tiểu mục đã tick của môn
     */
    public static Path build(List<Section> toc, List<SlideTop> slides, List<Claim> conflicts, Set<Long> done,
                             Predicate<String> inReadingList, boolean readingListEmpty) {
        Map<Long, List<Integer>> slidesBySection = new HashMap<>();
        List<Integer> notInBook = new ArrayList<>();
        Map<Integer, Long> sectionOfSlide = new HashMap<>();
        for (SlideTop s : slides) {
            if (!s.content()) continue;
            if (s.notInBook() || s.sectionId() == null) {
                notInBook.add(s.slide());
                continue;
            }
            slidesBySection.computeIfAbsent(s.sectionId(), k -> new ArrayList<>()).add(s.slide());
            sectionOfSlide.put(s.slide(), s.sectionId());
        }
        Collections.sort(notInBook);
        Map<Long, List<ConflictView>> flags = flags(conflicts, sectionOfSlide);

        List<Item> items = new ArrayList<>();
        List<Item> outside = new ArrayList<>();
        for (int i = 0; i < toc.size(); i++) {
            Section sec = toc.get(i);
            List<Integer> nums = slidesBySection.get(sec.id());
            if (nums == null) continue;
            Collections.sort(nums);
            int start = sec.printedPage();
            int end = i + 1 < toc.size() ? Math.max(start, toc.get(i + 1).printedPage() - 1) : start;
            Item item = new Item(sec.id(), sec.number(), sec.title(), start, end, List.copyOf(nums),
                    flags.getOrDefault(sec.id(), List.of()), done.contains(sec.id()));
            boolean inList = readingListEmpty || (sec.number() != null && inReadingList.test(sec.number()));
            (inList ? items : outside).add(item);
        }
        return new Path(items, outside, notInBook);
    }

    /** Một cờ cho mỗi slide: PENDING nếu còn khẳng định chưa xác nhận, không thì CONFIRMED với follow của khẳng định đầu. */
    private static Map<Long, List<ConflictView>> flags(List<Claim> conflicts, Map<Integer, Long> sectionOfSlide) {
        Map<Integer, List<Claim>> bySlide = new TreeMap<>();
        for (Claim c : conflicts) {
            if ("REJECTED".equals(c.status()) || !sectionOfSlide.containsKey(c.slide())) continue;
            bySlide.computeIfAbsent(c.slide(), k -> new ArrayList<>()).add(c);
        }
        Map<Long, List<ConflictView>> out = new HashMap<>();
        bySlide.forEach((slide, list) -> {
            list.sort(Comparator.comparingInt(Claim::ord));
            ConflictView v = list.stream().anyMatch(c -> "PENDING".equals(c.status()))
                    ? new ConflictView(slide, "PENDING", null)
                    : new ConflictView(slide, "CONFIRMED", list.get(0).follow());
            out.computeIfAbsent(sectionOfSlide.get(slide), k -> new ArrayList<>()).add(v);
        });
        return out;
    }
}
