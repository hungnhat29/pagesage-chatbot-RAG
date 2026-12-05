package vn.ontap.align;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Xếp hạng mục sách cho một slide (US-06, S-06-5): RRF trên hai danh sách đoạn (vector, từ khóa),
 * điểm mục = điểm lớn nhất của các đoạn trong mục, cộng {@code boost} nếu mục thuộc danh sách đọc.
 * Bằng điểm → số mục nhỏ hơn (so từng thành phần số) đứng trước.
 */
public final class HybridRanker {

    /** Một đoạn ứng viên: id đoạn, id mục chứa đoạn, số mục (có thể null). */
    public record Hit(long chunkId, long sectionId, String sectionNumber) {}

    public record SectionScore(long sectionId, String number, double score) {}

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)*");

    private HybridRanker() {}

    public static List<SectionScore> rank(List<Hit> vector, List<Hit> keyword, Predicate<String> inReadingList,
                                          double boost, int rrfK, int top) {
        Map<Long, Double> chunkScore = new LinkedHashMap<>();
        Map<Long, Hit> chunks = new LinkedHashMap<>();
        for (List<Hit> list : List.of(vector, keyword)) {
            for (int i = 0; i < list.size(); i++) {
                Hit h = list.get(i);
                chunks.putIfAbsent(h.chunkId(), h);
                chunkScore.merge(h.chunkId(), 1.0 / (rrfK + i + 1), Double::sum);
            }
        }
        Map<Long, SectionScore> sections = new LinkedHashMap<>();
        for (var e : chunkScore.entrySet()) {
            Hit h = chunks.get(e.getKey());
            sections.merge(h.sectionId(), new SectionScore(h.sectionId(), h.sectionNumber(), e.getValue()),
                    (a, b) -> a.score() >= b.score() ? a : b);
        }
        List<SectionScore> scored = new ArrayList<>();
        for (SectionScore s : sections.values()) {
            double bonus = s.number() != null && inReadingList.test(s.number()) ? boost : 0;
            scored.add(new SectionScore(s.sectionId(), s.number(), s.score() + bonus));
        }
        scored.sort(Comparator.comparingDouble(SectionScore::score).reversed()
                .thenComparing(SectionScore::number, HybridRanker::compareNumbers));
        return List.copyOf(scored.subList(0, Math.min(top, scored.size())));
    }

    /** So "6.9" < "6.10" < "7"; giá trị không phải số mục (null, "Trang 1–10") xếp sau. */
    static int compareNumbers(String a, String b) {
        boolean na = a != null && NUMBER.matcher(a).matches();
        boolean nb = b != null && NUMBER.matcher(b).matches();
        if (!na || !nb) return na == nb ? 0 : (na ? -1 : 1);
        String[] pa = a.split("\\."), pb = b.split("\\.");
        for (int i = 0; i < Math.min(pa.length, pb.length); i++) {
            int c = Integer.compare(Integer.parseInt(pa[i]), Integer.parseInt(pb[i]));
            if (c != 0) return c;
        }
        return Integer.compare(pa.length, pb.length);
    }
}
