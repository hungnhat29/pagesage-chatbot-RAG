package vn.ontap.ingest;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode;
import org.apache.pdfbox.text.PDFTextStripper;
import vn.ontap.common.Messages;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc PDF bằng PDFBox: chữ từng trang, mục lục (bookmark) tối đa 3 cấp, trang in (S-01-7..9).
 * Không có bookmark → chia mỗi phần 10 trang và gắn cảnh báo.
 */
public class PdfOutlineParser {

    static final int MAX_LEVEL = 3;
    static final int PAGES_PER_PART = 10;
    private static final Pattern NUMBER = Pattern.compile("^(?:Chapter\\s+)?(\\d+(?:\\.\\d+)*)(?=[\\s:.]|$)",
            Pattern.CASE_INSENSITIVE);

    private final PrintedPageResolver printedPageResolver = new PrintedPageResolver();

    /**
     * @param progress nhận % (0..100) của bước đọc chữ, tăng dần.
     * @throws PdfUnreadableException nếu tệp hỏng hoặc có mật khẩu.
     */
    public ParsedDocument parse(Path file, IntConsumer progress) {
        try (PDDocument doc = Loader.loadPDF(file.toFile())) {
            int n = doc.getNumberOfPages();
            List<String> texts = new ArrayList<>(n);
            PDFTextStripper stripper = new PDFTextStripper();
            int lastReported = -1;
            for (int p = 1; p <= n; p++) {
                stripper.setStartPage(p);
                stripper.setEndPage(p);
                texts.add(stripper.getText(doc));
                int pct = p * 100 / n;
                if (pct != lastReported) {
                    progress.accept(pct);
                    lastReported = pct;
                }
            }
            if (lastReported != 100) progress.accept(100);

            int[] printed = printedPageResolver.resolve(doc, texts);
            List<ParsedSection> sections = new ArrayList<>();
            PDDocumentOutline outline = doc.getDocumentCatalog().getDocumentOutline();
            if (outline != null) walk(outline, 1, -1, doc, printed, sections);
            if (!sections.isEmpty() && sections.stream().noneMatch(s -> s.level() == MAX_LEVEL)) {
                sections = PrintedTocParser.addLevelThree(sections, PrintedTocParser.parse(texts), printed);
            }
            String warning = null;
            if (sections.isEmpty()) {
                sections = splitByPages(n, printed);
                warning = Messages.NO_BOOKMARK_WARNING;
            }
            return new ParsedDocument(n, List.copyOf(sections), List.copyOf(texts), printed, warning);
        } catch (IOException | RuntimeException e) {
            throw new PdfUnreadableException(e);
        }
    }

    private void walk(PDOutlineNode node, int level, int parentIndex, PDDocument doc, int[] printed,
                      List<ParsedSection> out) throws IOException {
        if (level > MAX_LEVEL) return; // mục sâu hơn 3 cấp: chữ của nó thuộc mục cấp 3 chứa nó
        for (PDOutlineItem item : node.children()) {
            String title = item.getTitle() == null ? "" : item.getTitle().replaceAll("\\s+", " ").trim();
            PDPage page = item.findDestinationPage(doc);
            int idx = page == null ? -1 : doc.getPages().indexOf(page);
            if (title.isEmpty() || idx < 0) {
                walk(item, level + 1, parentIndex, doc, printed, out);
                continue;
            }
            int pdfPage = idx + 1;
            out.add(new ParsedSection(number(title), title, level, pdfPage, printed[idx], parentIndex));
            walk(item, level + 1, out.size() - 1, doc, printed, out);
        }
    }

    static String number(String title) {
        Matcher m = NUMBER.matcher(title);
        return m.find() ? m.group(1) : null;
    }

    private static List<ParsedSection> splitByPages(int n, int[] printed) {
        List<ParsedSection> parts = new ArrayList<>();
        for (int start = 1; start <= n; start += PAGES_PER_PART) {
            int end = Math.min(n, start + PAGES_PER_PART - 1);
            String title = start == end ? "Trang " + start : "Trang " + start + "–" + end;
            parts.add(new ParsedSection(null, title, 1, start, printed[start - 1], -1));
        }
        return parts;
    }
}
