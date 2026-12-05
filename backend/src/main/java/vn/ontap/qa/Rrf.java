package vn.ontap.qa;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reciprocal Rank Fusion theo đoạn (US-12): điểm = Σ 1/(k + hạng); bằng điểm → xuất hiện trước đứng trước. */
public final class Rrf {
    private Rrf() {}

    public static List<Long> fuse(List<List<Long>> rankings, int k, int limit) {
        Map<Long, Double> score = new LinkedHashMap<>();
        for (List<Long> list : rankings) {
            for (int i = 0; i < list.size(); i++) score.merge(list.get(i), 1.0 / (k + i + 1), Double::sum);
        }
        List<Map.Entry<Long, Double>> entries = new ArrayList<>(score.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return entries.stream().limit(limit).map(Map.Entry::getKey).toList();
    }
}
