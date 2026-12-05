package vn.ontap.support;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.hslf.usermodel.HSLFSlide;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextBox;
import org.apache.poi.sl.usermodel.PictureData;
import org.apache.poi.xslf.usermodel.SlideLayout;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFPictureData;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFSlideLayout;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTextShape;

import java.awt.Rectangle;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * Sinh slide fixture nhỏ ngay trong test (không commit slide thật của giảng viên) — US-02.
 *
 * <ul>
 *   <li>{@link #pptx()} 5 slide: 1 "Stacks" (tiêu đề), 2 "Stack ADT" + 3 dòng, 3 bảng 2×2, 4 chỉ có hình, 5 "Applications".</li>
 *   <li>{@link #ppt()} 4 slide (HSLF).</li>
 *   <li>{@link #pdf()} 3 trang.</li>
 * </ul>
 */
public final class FixtureSlideFactory {

    public static final List<String> SLIDE2_LINES = List.of("push(e): insert e", "pop(): remove top", "top(): read top");

    /** PNG 1×1 trong suốt. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    private FixtureSlideFactory() {}

    public static byte[] pptx() {
        try (XMLSlideShow ppt = new XMLSlideShow(); var out = new ByteArrayOutputStream()) {
            var master = ppt.getSlideMasters().get(0);
            XSLFSlideLayout titleOnly = master.getLayout(SlideLayout.TITLE_ONLY);
            XSLFSlideLayout titleContent = master.getLayout(SlideLayout.TITLE_AND_CONTENT);
            XSLFSlideLayout blank = master.getLayout(SlideLayout.BLANK);

            titleSlide(ppt, titleOnly, "Stacks");

            XSLFSlide s2 = ppt.createSlide(titleContent);
            s2.getPlaceholder(0).setText("Stack ADT");
            XSLFTextShape body = s2.getPlaceholder(1);
            body.clearText();
            for (String line : SLIDE2_LINES) body.addNewTextParagraph().addNewTextRun().setText(line);

            XSLFSlide s3 = ppt.createSlide(titleOnly);
            s3.getPlaceholder(0).setText("Complexity");
            XSLFTable table = s3.createTable();
            table.setAnchor(new Rectangle(50, 120, 400, 100));
            String[][] cells = {{"Method", "Time"}, {"push", "O(1)"}};
            for (String[] row : cells) {
                XSLFTableRow r = table.addRow();
                for (String c : row) r.addCell().setText(c);
            }

            XSLFSlide s4 = ppt.createSlide(blank);
            XSLFPictureData pic = ppt.addPicture(PNG, PictureData.PictureType.PNG);
            s4.createPicture(pic).setAnchor(new Rectangle(100, 100, 200, 200));

            XSLFSlide s5 = ppt.createSlide(titleContent);
            s5.getPlaceholder(0).setText("Applications");
            XSLFTextShape b5 = s5.getPlaceholder(1);
            b5.clearText();
            b5.addNewTextParagraph().addNewTextRun().setText("Undo in text editors");
            b5.addNewTextParagraph().addNewTextRun().setText("Matching parentheses");

            ppt.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void titleSlide(XMLSlideShow ppt, XSLFSlideLayout layout, String title) {
        ppt.createSlide(layout).getPlaceholder(0).setText(title);
    }

    public static byte[] ppt() {
        try (HSLFSlideShow ppt = new HSLFSlideShow(); var out = new ByteArrayOutputStream()) {
            String[][] slides = {
                    {"Stacks", null},
                    {"Stack ADT", "push(e): insert e\rpop(): remove top"},
                    {"Array-based Stack", "Uses an array of capacity N"},
                    {"Summary", "LIFO principle"},
            };
            for (String[] s : slides) {
                HSLFSlide slide = ppt.createSlide();
                slide.addTitle().setText(s[0]);
                if (s[1] != null) {
                    HSLFTextBox box = slide.createTextBox();
                    box.setAnchor(new Rectangle(50, 150, 500, 200));
                    box.setText(s[1]);
                }
            }
            ppt.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static byte[] pdf() {
        return pdfPages(List.of(
                List.of("Queues", "First-in first-out"),
                List.of("Queue ADT", "enqueue(e): add at rear", "dequeue(): remove front"),
                List.of("Circular array", "avail = (f + sz) % N")), null);
    }

    /** PDF có mật khẩu mở "secret" (S-02-5). */
    public static byte[] lockedPdf() {
        return pdfPages(List.of(List.of("Secret", "hidden")), "secret");
    }

    /** Đầu tệp ZIP hợp lệ nhưng cắt cụt (S-02-5). */
    public static byte[] brokenPptx() {
        byte[] full = pptx();
        return Arrays.copyOf(full, 200);
    }

    /**
     * .pptx 2 slide mô phỏng slide thật của giảng viên: mỗi slide có chân trang "Data Structures and Algorithms in Java"
     * và ô số trang; slide 2 không có ô tiêu đề (chỉ có hộp chữ) — S-02-3.
     */
    public static byte[] pptxWithFooter() {
        try (XMLSlideShow ppt = new XMLSlideShow(); var out = new ByteArrayOutputStream()) {
            var master = ppt.getSlideMasters().get(0);
            XSLFSlide s1 = ppt.createSlide(master.getLayout(SlideLayout.TITLE_AND_CONTENT));
            s1.getPlaceholder(0).setText("What is a stack?");
            XSLFTextShape body = s1.getPlaceholder(1);
            body.clearText();
            body.addNewTextParagraph().addNewTextRun().setText("A stack is a LIFO structure");
            footer(s1, "1");
            XSLFSlide s2 = ppt.createSlide(master.getLayout(SlideLayout.BLANK));
            var star = s2.createTextBox(); // trường số trang kiểu cũ không gắn placeholder, hiện thành "*"
            star.setAnchor(new Rectangle(600, 10, 40, 20));
            star.setText("*");
            var box = s2.createTextBox();
            box.setAnchor(new Rectangle(50, 50, 500, 200));
            box.clearText();
            box.addNewTextParagraph().addNewTextRun().setText("Tree Terminology");
            box.addNewTextParagraph().addNewTextRun().setText("Root, parent, child");
            footer(s2, "2");
            ppt.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void footer(XSLFSlide slide, String number) {
        var f = slide.createTextBox();
        f.setPlaceholder(org.apache.poi.sl.usermodel.Placeholder.FOOTER);
        f.setText("Data Structures and Algorithms in Java");
        var n = slide.createTextBox();
        n.setPlaceholder(org.apache.poi.sl.usermodel.Placeholder.SLIDE_NUMBER);
        n.setText(number);
    }

    /**
     * Bộ 5 slide để đối chiếu với {@link FixturePdfFactory#goodrichLike()} (US-06):
     * 1 chỉ tiêu đề "Stacks" (không nội dung), 2 "What is a stack?" + {@link FixturePdfFactory#STACK_INTRO} (→ 6.1),
     * 3 Kubernetes (→ không có trong sách), 4 chỉ có hình, 5 "Queues" + đúng chữ thân mục 6.2 của sách giả.
     */
    public static byte[] alignmentDeck() {
        try (XMLSlideShow ppt = new XMLSlideShow(); var out = new ByteArrayOutputStream()) {
            var master = ppt.getSlideMasters().get(0);
            XSLFSlideLayout titleOnly = master.getLayout(SlideLayout.TITLE_ONLY);
            XSLFSlideLayout titleContent = master.getLayout(SlideLayout.TITLE_AND_CONTENT);
            titleSlide(ppt, titleOnly, "Stacks");
            bodySlide(ppt, titleContent, "What is a stack?", FixturePdfFactory.STACK_INTRO);
            bodySlide(ppt, titleContent, "Kubernetes", "Horizontal pod autoscaler scales replicas from cluster metrics");
            ppt.createSlide(master.getLayout(SlideLayout.BLANK))
                    .createPicture(ppt.addPicture(PNG, PictureData.PictureType.PNG)).setAnchor(new Rectangle(100, 100, 200, 200));
            bodySlide(ppt, titleContent, "Queues", FixturePdfFactory.body("6.2 Queues", 60).get(0));
            ppt.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void bodySlide(XMLSlideShow ppt, XSLFSlideLayout layout, String title, String text) {
        XSLFSlide s = ppt.createSlide(layout);
        s.getPlaceholder(0).setText(title);
        XSLFTextShape body = s.getPlaceholder(1);
        body.clearText();
        body.addNewTextParagraph().addNewTextRun().setText(text);
    }

    /** .pptx hợp lệ nhưng không có slide nào (S-02-B). */
    public static byte[] emptyPptx() {
        try (XMLSlideShow ppt = new XMLSlideShow(); var out = new ByteArrayOutputStream()) {
            ppt.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static byte[] pdfPages(List<List<String>> pages, String password) {
        try (PDDocument doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (List<String> lines : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (var cs = new PDPageContentStream(doc, page)) {
                    float y = 700;
                    for (String line : lines) {
                        cs.beginText();
                        cs.setFont(font, 14);
                        cs.newLineAtOffset(72, y);
                        cs.showText(line);
                        cs.endText();
                        y -= 24;
                    }
                }
            }
            if (password != null) {
                var policy = new StandardProtectionPolicy("owner-" + password, password, new AccessPermission());
                policy.setEncryptionKeyLength(128);
                doc.protect(policy);
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
