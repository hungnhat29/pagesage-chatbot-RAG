package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.ontap.support.FixturePdfFactory;
import vn.ontap.support.FixturePdfFactory.ExpectedSection;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfOutlineParserTest {

    @TempDir Path tmp;
    private final PdfOutlineParser parser = new PdfOutlineParser();

    private ParsedDocument parse(byte[] bytes) throws Exception {
        Path f = tmp.resolve("f.pdf");
        Files.write(f, bytes);
        return parser.parse(f, p -> {});
    }

    @Test
    @DisplayName("S-01-7: 20 mục kiểu Goodrich khớp tiêu đề và trang in ở ≥ 19/20")
    void goodrichTwentySections() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        List<ExpectedSection> expected = FixturePdfFactory.GOODRICH.subList(0, 20);
        List<String> misses = new ArrayList<>();
        for (ExpectedSection e : expected) {
            boolean hit = doc.sections().stream().anyMatch(s ->
                    s.title().equals(e.title()) && s.printedPage() == e.printedPage()
                            && e.number().equals(s.number()));
            if (!hit) misses.add(e.number() + " " + e.title());
        }
        assertThat(expected.size() - misses.size()).as("khớp, trượt: %s", misses).isGreaterThanOrEqualTo(19);
    }

    @Test
    @DisplayName("S-01-7: mục 6.1 Stacks ở trang in 226, trang PDF 244, cấp 2, cha là chương 6")
    void stacksSection() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        ParsedSection s61 = doc.sections().stream().filter(s -> "6.1".equals(s.number())).findFirst().orElseThrow();
        assertThat(s61.printedPage()).isEqualTo(226);
        assertThat(s61.pdfPage()).isEqualTo(244);
        assertThat(s61.level()).isEqualTo(2);
        assertThat(doc.sections().get(s61.parentIndex()).number()).isEqualTo("6");
        assertThat(doc.warning()).isNull();
        assertThat(doc.pageCount()).isEqualTo(FixturePdfFactory.OFFSET + FixturePdfFactory.BODY_PAGES);
    }

    @Test
    @DisplayName("S-01-13: bookmark chỉ 2 cấp → bổ sung mục cấp 3 từ trang Contents, đúng cha, đúng trang in/PDF")
    void supplementsLevelThreeFromPrintedContents() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichTwoLevelOutlineWithContents());
        assertThat(doc.sections()).anyMatch(s -> s.level() == 3);
        for (ExpectedSection e : FixturePdfFactory.GOODRICH) {
            ParsedSection s = doc.sections().stream().filter(x -> e.number().equals(x.number())).findFirst()
                    .orElseThrow(() -> new AssertionError("thiếu mục " + e.number()));
            assertThat(s.level()).as(e.number()).isEqualTo(e.level());
            assertThat(s.printedPage()).as(e.number()).isEqualTo(e.printedPage());
            assertThat(s.pdfPage()).as(e.number()).isEqualTo(e.pdfPage());
            if (e.level() == 3) {
                assertThat(s.title()).isEqualTo(e.title());
                String parentNumber = e.number().substring(0, e.number().lastIndexOf('.'));
                assertThat(doc.sections().get(s.parentIndex()).number()).isEqualTo(parentNumber);
            }
        }
        // thứ tự: 6.1 → 6.1.1 … 6.1.5 → 6.2
        List<String> order = doc.sections().stream().map(ParsedSection::number).filter(n -> n != null && n.startsWith("6.1")).toList();
        assertThat(order).containsExactly("6.1", "6.1.1", "6.1.2", "6.1.3", "6.1.4", "6.1.5");
        // chunker vẫn tìm được ranh giới tiêu đề cấp 3
        ChunkDraft intro = new Chunker().chunk(doc).stream().filter(c -> c.text().contains("last in first out behaviour"))
                .findFirst().orElseThrow();
        assertThat(doc.sections().get(intro.sectionIndex()).number()).isEqualTo("6.1");
    }

    @Test
    @DisplayName("S-01-13: bookmark đã có cấp 3 thì không bổ sung từ mục lục in")
    void noSupplementWhenOutlineHasThreeLevels() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        assertThat(doc.sections()).hasSize(FixturePdfFactory.GOODRICH.size());
    }

    @Test
    @DisplayName("S-01-B: bookmark sâu hơn 3 cấp bị gộp vào mục cấp 3 chứa nó")
    void deeperThanThreeLevelsIsMerged() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        assertThat(doc.sections()).allMatch(s -> s.level() >= 1 && s.level() <= 3);
        assertThat(doc.sections()).noneMatch(s -> s.title().equals(FixturePdfFactory.LEVEL4.title()));
        assertThat(doc.sections()).hasSize(FixturePdfFactory.GOODRICH.size());
    }

    @Test
    @DisplayName("S-01-9: sách không bookmark → mỗi phần 10 trang + cảnh báo")
    void noBookmarks() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.noBookmarks(25));
        assertThat(doc.sections()).extracting(ParsedSection::title)
                .containsExactly("Trang 1–10", "Trang 11–20", "Trang 21–25");
        assertThat(doc.sections()).allMatch(s -> s.level() == 1 && s.number() == null);
        assertThat(doc.sections()).extracting(ParsedSection::pdfPage).containsExactly(1, 11, 21);
        assertThat(doc.warning()).isEqualTo(
                "Giáo trình không có mục lục (bookmark). Hệ thống chia theo trang, mỗi phần 10 trang.");
    }

    @Test
    @DisplayName("S-01-5: tệp bắt đầu bằng %PDF- nhưng hỏng → PdfUnreadableException")
    void brokenPdf() {
        assertThatThrownBy(() -> parse(FixturePdfFactory.broken())).isInstanceOf(PdfUnreadableException.class);
    }

    @Test
    @DisplayName("S-01-4: tiến độ đọc PDF báo tăng dần tới 100%")
    void progressIsMonotonic() throws Exception {
        Path f = tmp.resolve("p.pdf");
        Files.write(f, FixturePdfFactory.noBookmarks(25));
        List<Integer> seen = new ArrayList<>();
        parser.parse(f, seen::add);
        assertThat(seen).isNotEmpty().isSorted();
        assertThat(seen.get(seen.size() - 1)).isEqualTo(100);
    }
}
