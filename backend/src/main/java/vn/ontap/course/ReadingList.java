package vn.ontap.course;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Danh sách đọc do giảng viên giao, ví dụ "6.1; 3.1–3.4" (US-02: S-02-6, S-02-7, S-02-B).
 * Một mục = một số mục hoặc một khoảng; mục con của mục trong danh sách cũng thuộc danh sách.
 */
public record ReadingList(String text, List<Item> items) {

    public static final int MAX_CHARS = 500;
    private static final String NUM = "\\d+(?:\\.\\d+)*";
    private static final Pattern ITEM = Pattern.compile("(" + NUM + ")(?:\\s*[-–—]\\s*(" + NUM + "))?");
    private static final Pattern SECTION = Pattern.compile(NUM);

    public record Item(String from, String to) {}

    public static ReadingList empty() {
        return new ReadingList("", List.of());
    }

    /** @throws IllegalArgumentException khi sai định dạng, khoảng ngược hoặc quá 500 ký tự. */
    public static ReadingList parse(String raw) {
        String text = raw == null ? "" : raw.strip();
        if (text.length() > MAX_CHARS) throw new IllegalArgumentException("quá dài");
        List<Item> items = new ArrayList<>();
        for (String part : text.split("[;,]")) {
            String p = part.strip();
            if (p.isEmpty()) continue;
            Matcher m = ITEM.matcher(p);
            if (!m.matches()) throw new IllegalArgumentException("sai định dạng: " + p);
            String from = m.group(1);
            String to = m.group(2) == null ? from : m.group(2);
            if (compare(parts(from), parts(to)) > 0) throw new IllegalArgumentException("khoảng ngược: " + p);
            items.add(new Item(from, to));
        }
        return new ReadingList(text, List.copyOf(items));
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** Mục {@code number} thuộc danh sách nếu phần đầu của nó (cắt theo độ dài from/to) nằm trong [from, to]. */
    public boolean contains(String number) {
        if (number == null || !SECTION.matcher(number).matches()) return false;
        int[] n = parts(number);
        for (Item it : items) {
            int[] from = parts(it.from());
            int[] to = parts(it.to());
            if (n.length < from.length) continue; // mục cha (vd "6") rộng hơn mục được giao ("6.1")
            if (compare(prefix(n, from.length), from) >= 0 && compare(prefix(n, to.length), to) <= 0) return true;
        }
        return false;
    }

    private static int[] parts(String number) {
        return Arrays.stream(number.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    private static int[] prefix(int[] a, int len) {
        return Arrays.copyOf(a, Math.min(a.length, len));
    }

    private static int compare(int[] a, int[] b) {
        return Arrays.compare(a, b);
    }
}
