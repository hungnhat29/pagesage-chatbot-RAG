package vn.ontap.slides;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.sl.usermodel.GroupShape;
import org.apache.poi.sl.usermodel.PictureShape;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.Shape;
import org.apache.poi.sl.usermodel.SimpleShape;
import org.apache.poi.sl.usermodel.Slide;
import org.apache.poi.sl.usermodel.SlideShow;
import org.apache.poi.sl.usermodel.SlideShowFactory;
import org.apache.poi.sl.usermodel.TableCell;
import org.apache.poi.sl.usermodel.TableShape;
import org.apache.poi.sl.usermodel.TextParagraph;
import org.apache.poi.sl.usermodel.TextRun;
import org.apache.poi.sl.usermodel.TextShape;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Trích chữ từ slide .ppt (HSLF), .pptx (XSLF) và .pdf (mỗi trang một slide) — US-02 (S-02-1..3, 5).
 * Thứ tự dòng theo thứ tự shape trên slide; bảng thành "ô | ô" mỗi hàng; nhóm shape được duyệt đệ quy.
 */
public class SlideExtractor {

    public List<SlideText> extract(Path file) {
        SlideFormat format = SlideFormat.sniff(header(file));
        if (format == null) throw new SlideUnreadableException("Không nhận dạng được định dạng slide", null);
        return format == SlideFormat.PDF ? pdf(file) : office(file);
    }

    private static byte[] header(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            return in.readNBytes(SlideFormat.HEADER_BYTES);
        } catch (IOException e) {
            throw new SlideUnreadableException("Không đọc được tệp", e);
        }
    }

    // ---------- .ppt / .pptx ----------

    private List<SlideText> office(Path file) {
        try (SlideShow<?, ?> show = SlideShowFactory.create(file.toFile(), null, true)) {
            List<SlideText> result = new ArrayList<>();
            int number = 1;
            for (Slide<?, ?> slide : show.getSlides()) {
                result.add(read(slide, number++));
            }
            return result;
        } catch (EncryptedDocumentException e) {
            throw new SlideEncryptedException("Slide có mật khẩu", e);
        } catch (SlideEncryptedException | SlideUnreadableException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            if (isEncrypted(e)) throw new SlideEncryptedException("Slide có mật khẩu", e);
            throw new SlideUnreadableException("Không đọc được slide", e);
        }
    }

    private static boolean isEncrypted(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof EncryptedDocumentException) return true;
        }
        return false;
    }

    /** Ô lặp trên mọi slide (chân trang, số trang, ngày) — bỏ để không làm nhiễu tìm kiếm (S-02-3). */
    private static final Set<Placeholder> NOISE = Set.of(Placeholder.FOOTER, Placeholder.SLIDE_NUMBER,
            Placeholder.DATETIME, Placeholder.HEADER);

    private static final class Acc {
        String title;
        final List<String> lines = new ArrayList<>();
        boolean image;
    }

    private SlideText read(Slide<?, ?> slide, int number) {
        Acc acc = new Acc();
        for (Shape<?, ?> shape : slide.getShapes()) visit(shape, acc);
        if (acc.title == null) {
            String t = slide.getTitle();
            if (t != null && !t.isBlank()) {
                acc.title = clean(t);
                acc.lines.remove(acc.title);
            }
        }
        if (acc.title == null && !acc.lines.isEmpty()) acc.title = acc.lines.remove(0); // slide không có ô tiêu đề
        return new SlideText(number, acc.title == null ? "" : acc.title, String.join("\n", acc.lines), acc.image);
    }

    private void visit(Shape<?, ?> shape, Acc acc) {
        if (isNoise(shape)) return;
        if (shape instanceof GroupShape<?, ?> group) {
            for (Object child : group) visit((Shape<?, ?>) child, acc);
        } else if (shape instanceof TableShape<?, ?> table) {
            for (int r = 0; r < table.getNumberOfRows(); r++) {
                List<String> cells = new ArrayList<>();
                for (int c = 0; c < table.getNumberOfColumns(); c++) {
                    TableCell<?, ?> cell = table.getCell(r, c);
                    String text = cell == null || cell.getText() == null ? "" : clean(cell.getText());
                    if (hasWord(text)) cells.add(text);
                }
                if (!cells.isEmpty()) acc.lines.add(String.join(" | ", cells));
            }
        } else if (shape instanceof PictureShape<?, ?>) {
            acc.image = true;
        } else if (shape instanceof TextShape<?, ?> text) {
            List<String> lines = lines(text);
            if (lines.isEmpty()) return;
            TextShape.TextPlaceholder ph = placeholder(text);
            boolean isTitle = ph == TextShape.TextPlaceholder.TITLE || ph == TextShape.TextPlaceholder.CENTER_TITLE;
            if (isTitle && acc.title == null) acc.title = String.join(" ", lines);
            else acc.lines.addAll(lines);
        }
    }

    private static boolean isNoise(Shape<?, ?> shape) {
        if (!(shape instanceof SimpleShape<?, ?> simple)) return false;
        try {
            Placeholder ph = simple.getPlaceholder();
            return ph != null && NOISE.contains(ph);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static TextShape.TextPlaceholder placeholder(TextShape<?, ?> text) {
        try {
            return text.getTextPlaceholder();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<String> lines(TextShape<?, ?> shape) {
        List<String> out = new ArrayList<>();
        for (TextParagraph<?, ?, ?> p : shape.getTextParagraphs()) {
            StringBuilder sb = new StringBuilder();
            for (TextRun run : p.getTextRuns()) {
                String raw = run.getRawText();
                if (raw != null) sb.append(raw);
            }
            for (String line : sb.toString().split("[\\r\\n\\u000b]")) {
                String c = clean(line);
                if (hasWord(c)) out.add(c);
            }
        }
        return out;
    }

    /** Dòng chỉ có ký hiệu (vd "*" của trường số trang) không phải nội dung. */
    private static boolean hasWord(String s) {
        return s.codePoints().anyMatch(Character::isLetterOrDigit);
    }

    private static String clean(String s) {
        return s.replace(' ', ' ').replaceAll("[\\t ]+", " ").strip();
    }

    // ---------- .pdf ----------

    private List<SlideText> pdf(Path file) {
        try (PDDocument doc = Loader.loadPDF(file.toFile())) {
            List<SlideText> result = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            for (int i = 1; i <= doc.getNumberOfPages(); i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                List<String> lines = stripper.getText(doc).lines().map(SlideExtractor::clean).filter(SlideExtractor::hasWord).toList();
                String title = lines.isEmpty() ? "" : lines.get(0);
                String body = lines.size() <= 1 ? "" : String.join("\n", lines.subList(1, lines.size()));
                result.add(new SlideText(i, title, body, hasImage(doc.getPage(i - 1))));
            }
            return result;
        } catch (InvalidPasswordException e) {
            throw new SlideEncryptedException("PDF có mật khẩu", e);
        } catch (IOException | RuntimeException e) {
            throw new SlideUnreadableException("Không đọc được PDF", e);
        }
    }

    private static boolean hasImage(PDPage page) {
        PDResources res = page.getResources();
        if (res == null) return false;
        for (COSName name : res.getXObjectNames()) {
            if (res.isImageXObject(name)) return true;
        }
        return false;
    }
}
