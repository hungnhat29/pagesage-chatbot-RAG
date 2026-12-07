package vn.ontap.ingest;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Phần đầu/cuối sách không tạo chỉ mục vector (R-25-5, S-25-15): mục KHÔNG có số mục, tiêu đề khớp danh sách dưới đây,
 * và mọi mục con của chúng. Phụ lục, bài tập và mọi mục có số đều được giữ. Đoạn của các mục này vẫn đọc và tìm theo từ
 * khóa được.
 */
public final class FrontBackMatter {

    /** Khớp nguyên tiêu đề (không phân biệt hoa thường). */
    private static final Set<String> EXACT = Set.of("cover", "title page", "copyright", "dedication", "foreword",
            "contents", "table of contents", "index", "bibliography", "references");

    /** Khớp phần đầu tiêu đề. */
    private static final List<String> PREFIXES = List.of("preface", "acknowledg", "about the author");

    private FrontBackMatter() {}

    public static boolean isSkippable(String number, String title) {
        if (number != null && !number.isBlank()) return false;
        if (title == null) return false;
        String t = title.strip().toLowerCase(Locale.ROOT);
        if (EXACT.contains(t)) return true;
        return PREFIXES.stream().anyMatch(t::startsWith);
    }

    /** Chỉ số (trong danh sách phẳng) của các mục bị bỏ, gồm cả mục con của mục bị bỏ. */
    public static Set<Integer> skippedIndexes(List<ParsedSection> sections) {
        Set<Integer> out = new HashSet<>();
        for (int i = 0; i < sections.size(); i++) {
            ParsedSection s = sections.get(i);
            // mục cha luôn đứng trước mục con trong danh sách phẳng
            if (isSkippable(s.number(), s.title()) || (s.parentIndex() >= 0 && out.contains(s.parentIndex()))) out.add(i);
        }
        return out;
    }
}
