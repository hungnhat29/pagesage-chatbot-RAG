package vn.ontap.ingest;

import java.util.List;
import java.util.Set;

/** US-25 R-25-5: phần đầu/cuối sách không tạo chỉ mục (khung — chưa có hành vi). */
public final class FrontBackMatter {
    private FrontBackMatter() {}

    public static boolean isSkippable(String number, String title) { return false; }

    public static Set<Integer> skippedIndexes(List<ParsedSection> sections) { return Set.of(); }
}
