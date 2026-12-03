package vn.ontap.ingest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc mục lục IN của sách (trang "Contents") dạng {@code 6.1.1 The Stack Abstract Data Type . . . . 227}
 * và bổ sung mục cấp 3 khi bookmark của PDF chỉ có 2 cấp (S-01-13 — sách Goodrich thật như vậy).
 */
public final class PrintedTocParser {

    /** Một dòng mục lục in: số mục (có ít nhất một dấu chấm), tiêu đề không kèm số, trang in. */
    public record Entry(String number, String title, int printedPage) {
        public int depth() { return number.split("\\.").length; }
    }

    static final int SCAN_PAGES = 40;
    private static final int MIN_LINES_PER_PAGE = 3;
    private static final Pattern LINE = Pattern.compile("^(\\d+(?:\\.\\d+)+)\\s+(.+?)(?:\\s*\\.){2,}\\s*(\\d{1,4})$");

    private PrintedTocParser() {}

    /** Quét tối đa {@value #SCAN_PAGES} trang đầu; chỉ nhận trang có ≥ 3 dòng đúng dạng mục lục. */
    public static List<Entry> parse(List<String> pageTexts) {
        List<Entry> out = new ArrayList<>();
        for (int p = 0; p < Math.min(SCAN_PAGES, pageTexts.size()); p++) {
            List<Entry> page = new ArrayList<>();
            for (String raw : pageTexts.get(p).split("\\R")) {
                Matcher m = LINE.matcher(raw.strip());
                if (m.matches()) page.add(new Entry(m.group(1), m.group(2).strip(), Integer.parseInt(m.group(3))));
            }
            if (page.size() >= MIN_LINES_PER_PAGE) out.addAll(page);
        }
        return out;
    }

    /**
     * Chèn mục cấp 3 (x.y.z) từ mục lục in dưới mục cha cấp 2 (x.y) có trong bookmark, theo thứ tự mục lục in.
     * Trang PDF = trang đầu tiên (không trước trang của mục cha) có trang in bằng trang trong mục lục.
     */
    static List<ParsedSection> addLevelThree(List<ParsedSection> sections, List<Entry> toc, int[] printed) {
        Map<String, Integer> parentByNumber = new HashMap<>();
        for (int i = 0; i < sections.size(); i++) {
            ParsedSection s = sections.get(i);
            if (s.level() == 2 && s.number() != null) parentByNumber.putIfAbsent(s.number(), i);
        }
        Map<Integer, List<Entry>> children = new HashMap<>();
        for (Entry e : toc) {
            if (e.depth() != 3) continue;
            Integer parent = parentByNumber.get(e.number().substring(0, e.number().lastIndexOf('.')));
            if (parent != null) children.computeIfAbsent(parent, k -> new ArrayList<>()).add(e);
        }
        if (children.isEmpty()) return sections;

        List<ParsedSection> out = new ArrayList<>();
        int[] newIndex = new int[sections.size()];
        for (int i = 0; i < sections.size(); i++) {
            ParsedSection s = sections.get(i);
            newIndex[i] = out.size();
            int parent = s.parentIndex() < 0 ? -1 : newIndex[s.parentIndex()];
            out.add(new ParsedSection(s.number(), s.title(), s.level(), s.pdfPage(), s.printedPage(), parent));
            for (Entry e : children.getOrDefault(i, List.of())) {
                int pdf = firstPdfPage(printed, e.printedPage(), s.pdfPage());
                if (pdf < 0) continue;
                out.add(new ParsedSection(e.number(), e.number() + " " + e.title(), 3, pdf, e.printedPage(), newIndex[i]));
            }
        }
        return out;
    }

    private static int firstPdfPage(int[] printed, int target, int fromPdfPage) {
        for (int p = Math.max(1, fromPdfPage); p <= printed.length; p++) {
            if (printed[p - 1] == target) return p;
        }
        return -1;
    }
}
