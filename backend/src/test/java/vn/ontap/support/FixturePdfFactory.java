package vn.ontap.support;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDPageLabelRange;
import org.apache.pdfbox.pdmodel.common.PDPageLabels;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Sinh PDF fixture nhỏ ngay trong test (không commit giáo trình thật).
 *
 * <p>Fixture "kiểu Goodrich": 18 trang đầu (La Mã) + thân sách, trang in = trang PDF − 18.
 * Cấu trúc chương 6–7 theo sách Goodrich; CHỈ giá trị "6.1 Stacks → tr. 226" và offset 18 có nguồn
 * (docs/sprints/sprint-1/IMPL_PLAN.md). Các trang khác là TỔNG HỢP — xem .dev-memory/QUESTIONS.md Q-1.
 */
public final class FixturePdfFactory {

    public static final int OFFSET = 18;
    public static final int BODY_PAGES = 270;

    /** Mục kỳ vọng: số mục, tiêu đề (đúng như bookmark), cấp, trang in. */
    public record ExpectedSection(String number, String title, int level, int printedPage) {
        public int pdfPage() { return printedPage + OFFSET; }
    }

    /** Mục cấp 4 để kiểm "bookmark sâu hơn 3 cấp bị gộp" — không nằm trong danh sách 20 mục. */
    public static final ExpectedSection LEVEL4 =
            new ExpectedSection(null, "Analyzing the Array-Based Stack Implementation", 4, 232);

    public static final List<ExpectedSection> GOODRICH = List.of(
            new ExpectedSection("6", "Chapter 6 Stacks, Queues, and Deques", 1, 225),
            new ExpectedSection("6.1", "6.1 Stacks", 2, 226),
            new ExpectedSection("6.1.1", "6.1.1 The Stack Abstract Data Type", 3, 227),
            new ExpectedSection("6.1.2", "6.1.2 A Simple Array-Based Stack Implementation", 3, 230),
            new ExpectedSection("6.1.3", "6.1.3 Implementing a Stack with a Singly Linked List", 3, 233),
            new ExpectedSection("6.1.4", "6.1.4 Reversing an Array Using a Stack", 3, 234),
            new ExpectedSection("6.1.5", "6.1.5 Matching Parentheses and HTML Tags", 3, 235),
            new ExpectedSection("6.2", "6.2 Queues", 2, 238),
            new ExpectedSection("6.2.1", "6.2.1 The Queue Abstract Data Type", 3, 239),
            new ExpectedSection("6.2.2", "6.2.2 Array-Based Queue Implementation", 3, 241),
            new ExpectedSection("6.2.3", "6.2.3 Implementing a Queue with a Singly Linked List", 3, 245),
            new ExpectedSection("6.2.4", "6.2.4 A Circular Queue", 3, 246),
            new ExpectedSection("6.3", "6.3 Double-Ended Queues", 2, 248),
            new ExpectedSection("6.3.1", "6.3.1 The Deque Abstract Data Type", 3, 249),
            new ExpectedSection("6.3.2", "6.3.2 Implementing a Deque", 3, 250),
            new ExpectedSection("6.3.3", "6.3.3 Deques in the Java Collections Framework", 3, 251),
            new ExpectedSection("6.4", "6.4 Exercises", 2, 252),
            new ExpectedSection("7", "Chapter 7 List and Iterator ADTs", 1, 257),
            new ExpectedSection("7.1", "7.1 The List ADT", 2, 258),
            new ExpectedSection("7.2", "7.2 Array Lists", 2, 260),
            new ExpectedSection("7.2.1", "7.2.1 Dynamic Arrays", 3, 263));

    /** Đoạn mở đầu ngắn của mục 6.1 (một mình trên trang in 226). */
    public static final String STACK_INTRO =
            "A stack keeps objects so that the last object inserted is the first one removed. "
          + "This last in first out behaviour appears in browser history and in undo features of text editors.";

    private FixturePdfFactory() {}

    public static byte[] goodrichLike() { return goodrichLike(true, true); }

    public static byte[] goodrichLike(boolean pageLabels, boolean footers) {
        return build(pageLabels, footers, 4, false);
    }

    /**
     * Giống sách Goodrich thật: bookmark chỉ 2 cấp (không có x.y.z), trang PDF 12 là "Contents" in
     * dạng "6.1.1 The Stack Abstract Data Type . . . . 227" (S-01-13).
     */
    public static byte[] goodrichTwoLevelOutlineWithContents() {
        return build(true, true, 2, true);
    }

    /** Dòng mục lục in của một mục: chương không có dấu chấm dẫn, mục con có. */
    public static String contentsLine(ExpectedSection s) {
        String bare = s.title().replaceFirst("^(Chapter\s+)?" + java.util.regex.Pattern.quote(s.number()) + "\s+", "");
        return s.level() == 1 ? s.number() + " " + bare + " " + s.printedPage()
                : s.number() + " " + bare + " . . . . . . . . . . " + s.printedPage();
    }

    private static byte[] build(boolean pageLabels, boolean footers, int maxOutlineLevel, boolean contents) {
        List<ExpectedSection> all = new ArrayList<>(GOODRICH);
        all.add(4, LEVEL4); // sau 6.1.2 theo thứ tự trang
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int total = OFFSET + BODY_PAGES;
            List<PDPage> pages = new ArrayList<>();
            for (int pdfPage = 1; pdfPage <= total; pdfPage++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                pages.add(page);
                List<String> lines = new ArrayList<>();
                int printed = pdfPage - OFFSET;
                if (printed >= 225 && printed <= 265) {
                    boolean started = false;
                    for (ExpectedSection s : all) {
                        if (s.printedPage() == printed) {
                            started = true;
                            lines.add(s.title());
                            lines.addAll(wrap("6.1".equals(s.number()) ? List.of(STACK_INTRO) : body(s.title(), 60)));
                        }
                    }
                    if (!started) lines.addAll(wrap(body("continuation page " + printed, 150)));
                }
                if (contents && pdfPage == 12) {
                    lines.add("Contents");
                    for (ExpectedSection s : GOODRICH) lines.add(contentsLine(s));
                }
                String footer = !footers ? null : printed >= 1 ? Integer.toString(printed) : roman(pdfPage);
                write(doc, page, lines, footer);
            }
            if (pageLabels) {
                PDPageLabels labels = new PDPageLabels(doc);
                PDPageLabelRange front = new PDPageLabelRange();
                front.setStyle(PDPageLabelRange.STYLE_ROMAN_LOWER);
                labels.setLabelItem(0, front);
                PDPageLabelRange body = new PDPageLabelRange();
                body.setStyle(PDPageLabelRange.STYLE_DECIMAL);
                body.setStart(1);
                labels.setLabelItem(OFFSET, body);
                doc.getDocumentCatalog().setPageLabels(labels);
            }
            PDDocumentOutline outline = new PDDocumentOutline();
            doc.getDocumentCatalog().setDocumentOutline(outline);
            PDOutlineItem[] stack = new PDOutlineItem[5];
            for (ExpectedSection s : all) {
                if (s.level() > maxOutlineLevel) continue;
                PDOutlineItem item = new PDOutlineItem();
                item.setTitle(s.title());
                item.setDestination(pages.get(s.pdfPage() - 1));
                if (s.level() == 1) outline.addLast(item); else stack[s.level() - 1].addLast(item);
                stack[s.level()] = item;
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** PDF không bookmark: {@code n} trang, mỗi trang ~60 từ + số trang ở chân trang. */
    public static byte[] noBookmarks(int n) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 1; i <= n; i++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                write(doc, page, wrap(body("plain page " + i + " sorting algorithms", 60)), Integer.toString(i));
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * US-24: PDF không bookmark, {@code n} trang, mỗi trang đúng 60 từ có từ riêng {@code tag} → văn bản đoạn không trùng
     * với test khác (cache theo đoạn) và bytes không trùng (cache theo file). Mỗi 10 trang = 1 mục = 2 đoạn (5 trang/đoạn).
     * {@code inject}: số trang → từ chèn thêm thay cho một từ (vd "POISON", "ZERO_VECTOR").
     */
    public static byte[] uniqueBook(String tag, int n, java.util.Map<Integer, String> inject) {
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= n; i++) pages.add(uniquePage(tag, i, inject.get(i)));
        return pages(pages);
    }

    public static byte[] uniqueBook(String tag, int n) { return uniqueBook(tag, n, java.util.Map.of()); }

    /** Một trang 60 từ: {@code tag} + "p{i}" + 57 từ chủ đề (+ từ chèn thay từ cuối). */
    public static String uniquePage(String tag, int i, String injected) {
        List<String> w = new ArrayList<>(List.of(body(tag + i, 58).get(0).split(" ")));
        w.add(0, tag + "p" + i);
        w.add(0, tag);
        w = new ArrayList<>(w.subList(0, 60));
        if (injected != null) w.set(59, injected);
        return String.join(" ", w);
    }

    /** PDF không bookmark từ đúng các trang chữ đã cho (chân trang = số trang). */
    public static byte[] pages(List<String> pageTexts) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < pageTexts.size(); i++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                write(doc, page, wrap(pageTexts.get(i)), Integer.toString(i + 1));
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Mục lá của {@link #frontBackBook}: tiêu đề in trên trang, tiêu đề outline. Thứ tự = thứ tự trang (1 trang/mục). */
    public static final List<String> FRONT_BACK_LEAVES = List.of(
            "Preface", "Contents", "1.1 Arrays", "1.2 Lists", "2.1 Stacks", "2.2 Deques", "3.1 Queues", "3.2 Exercises",
            "Appendix A Java Review", "Bibliography", "Index");

    /**
     * US-25: sách có outline 2 cấp gồm phần đầu/cuối — Preface, Contents, Chapter 1 Basics (1.1, 1.2), Chapter 2 Stacks
     * (2.1, 2.2), Chapter 3 Queues (3.1, 3.2 Exercises), Appendix A Java Review, Bibliography, Index. Mỗi mục lá 1 trang
     * (tiêu đề + 40 từ có {@code tag}) → đúng 1 đoạn; tiêu đề chương không in nên chương không có đoạn riêng.
     */
    public static byte[] frontBackBook(String tag) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            List<PDPage> pages = new ArrayList<>();
            for (int i = 0; i < FRONT_BACK_LEAVES.size(); i++) {
                String title = FRONT_BACK_LEAVES.get(i);
                PDPage page = new PDPage();
                doc.addPage(page);
                pages.add(page);
                String text = title + " " + tag + " " + tag + "s" + i + " " + body(tag + title, 38).get(0);
                write(doc, page, wrap(List.of(title, text.substring(title.length() + 1))), Integer.toString(i + 1));
            }
            PDDocumentOutline outline = new PDDocumentOutline();
            doc.getDocumentCatalog().setDocumentOutline(outline);
            java.util.function.BiFunction<String, Integer, PDOutlineItem> item = (title, page) -> {
                PDOutlineItem it = new PDOutlineItem();
                it.setTitle(title);
                it.setDestination(pages.get(page));
                return it;
            };
            outline.addLast(item.apply("Preface", 0));
            outline.addLast(item.apply("Contents", 1));
            String[] chapters = {"Chapter 1 Basics", "Chapter 2 Stacks", "Chapter 3 Queues"};
            for (int c = 0; c < 3; c++) {
                PDOutlineItem ch = item.apply(chapters[c], 2 + 2 * c);
                ch.addLast(item.apply(FRONT_BACK_LEAVES.get(2 + 2 * c), 2 + 2 * c));
                ch.addLast(item.apply(FRONT_BACK_LEAVES.get(3 + 2 * c), 3 + 2 * c));
                outline.addLast(ch);
            }
            outline.addLast(item.apply("Appendix A Java Review", 8));
            outline.addLast(item.apply("Bibliography", 9));
            outline.addLast(item.apply("Index", 10));
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** US-25 (S-25-B): outline 1 cấp, mỗi tiêu đề 1 trang chữ có {@code tag} → đúng 1 đoạn/mục. */
    public static byte[] flatOutlineBook(String tag, List<String> titles) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDDocumentOutline outline = new PDDocumentOutline();
            doc.getDocumentCatalog().setDocumentOutline(outline);
            for (int i = 0; i < titles.size(); i++) {
                String title = titles.get(i);
                PDPage page = new PDPage();
                doc.addPage(page);
                String text = tag + " " + tag + "f" + i + " " + body(tag + title, 38).get(0);
                write(doc, page, wrap(List.of(title, text)), Integer.toString(i + 1));
                PDOutlineItem it = new PDOutlineItem();
                it.setTitle(title);
                it.setDestination(page);
                outline.addLast(it);
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** PDF không bookmark, không chữ (xử lý xong nhưng 0 đoạn). */
    public static byte[] blankPages(int n) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 0; i < n; i++) doc.addPage(new PDPage());
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Bắt đầu bằng %PDF- nhưng hỏng. */
    public static byte[] broken() {
        return "%PDF-1.7\nđây không phải PDF hợp lệ\n%%EOF".getBytes(StandardCharsets.UTF_8);
    }

    // ---- nội bộ ----

    private static final String[] WORDS = (
            "the structure stores elements and supports push pop enqueue dequeue operations "
          + "an ArrayStack keeps data in an array while a LinkedStack uses nodes each method runs in constant time "
          + "we analyze running time with big oh notation and amortized analysis for dynamic arrays "
          + "java interfaces describe the abstract data type and classes implement the behaviour").split(" ");

    static List<String> body(String seed, int words) {
        StringBuilder sb = new StringBuilder();
        int start = Math.floorMod(seed.hashCode(), WORDS.length);
        for (int i = 0; i < words; i++) sb.append(WORDS[(start + i) % WORDS.length]).append(' ');
        return List.of(sb.toString().trim());
    }

    private static List<String> wrap(String text) { return wrap(List.of(text)); }

    private static List<String> wrap(List<String> paragraphs) {
        List<String> lines = new ArrayList<>();
        for (String p : paragraphs) {
            String[] w = p.split(" ");
            for (int i = 0; i < w.length; i += 12) {
                lines.add(String.join(" ", java.util.Arrays.copyOfRange(w, i, Math.min(w.length, i + 12))));
            }
        }
        return lines;
    }

    private static void write(PDDocument doc, PDPage page, List<String> lines, String footer) throws IOException {
        PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            float y = 740;
            for (String line : lines) {
                cs.beginText();
                cs.setFont(font, 10);
                cs.newLineAtOffset(60, y);
                cs.showText(line);
                cs.endText();
                y -= 14;
            }
            if (footer != null) {
                cs.beginText();
                cs.setFont(font, 9);
                cs.newLineAtOffset(300, 30);
                cs.showText(footer);
                cs.endText();
            }
        }
    }

    private static String roman(int n) {
        String[] r = {"", "i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x",
                "xi", "xii", "xiii", "xiv", "xv", "xvi", "xvii", "xviii", "xix", "xx"};
        return n < r.length ? r[n] : Integer.toString(n);
    }
}
