package vn.ontap.ingest;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ontap.support.FixturePdfFactory;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrintedPageResolverTest {

    private final PrintedPageResolver resolver = new PrintedPageResolver();

    private static List<String> texts(PDDocument doc) throws Exception {
        var stripper = new org.apache.pdfbox.text.PDFTextStripper();
        List<String> out = new ArrayList<>();
        for (int p = 1; p <= doc.getNumberOfPages(); p++) {
            stripper.setStartPage(p);
            stripper.setEndPage(p);
            out.add(stripper.getText(doc));
        }
        return out;
    }

    @Test
    @DisplayName("S-01-7: có page labels → trang in lấy từ nhãn số (PDF 244 → 226)")
    void fromPageLabels() throws Exception {
        try (PDDocument doc = Loader.loadPDF(FixturePdfFactory.goodrichLike(true, false))) {
            int[] printed = resolver.resolve(doc, texts(doc));
            assertThat(printed[244 - 1]).isEqualTo(226);
            assertThat(printed[19 - 1]).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("S-01-8: không page labels → suy offset 18 từ số ở chân trang")
    void inferOffsetFromFooters() throws Exception {
        try (PDDocument doc = Loader.loadPDF(FixturePdfFactory.goodrichLike(false, true))) {
            int[] printed = resolver.resolve(doc, texts(doc));
            assertThat(printed[244 - 1]).isEqualTo(226);
            assertThat(printed[100 - 1]).isEqualTo(82);
        }
    }

    @Test
    @DisplayName("S-01-8: không nhãn, không số trang → trang in = trang PDF")
    void fallbackToPdfPage() throws Exception {
        try (PDDocument doc = Loader.loadPDF(FixturePdfFactory.goodrichLike(false, false))) {
            int[] printed = resolver.resolve(doc, texts(doc));
            assertThat(printed[244 - 1]).isEqualTo(244);
        }
    }
}
