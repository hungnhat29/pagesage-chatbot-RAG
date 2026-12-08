package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.ontap.support.FixturePdfFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class ChunkerTest {

    @TempDir Path tmp;

    private ParsedDocument parse(byte[] bytes) throws Exception {
        Path f = tmp.resolve("f.pdf");
        Files.write(f, bytes);
        return new PdfOutlineParser().parse(f, p -> {});
    }

    @Test
    @DisplayName("S-01-10: mỗi đoạn ≤ 750 từ; đoạn < 200 từ chỉ là phần cuối của section")
    void chunkSizes() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        List<ChunkDraft> chunks = new Chunker().chunk(doc);
        assertThat(chunks).isNotEmpty();
        assertThat(chunks).allMatch(c -> c.wordCount() <= Chunker.MAX_WORDS && c.wordCount() > 0);
        Map<Integer, List<ChunkDraft>> bySection = chunks.stream().collect(Collectors.groupingBy(ChunkDraft::sectionIndex));
        bySection.values().forEach(list -> {
            for (int i = 0; i < list.size() - 1; i++) assertThat(list.get(i).wordCount()).isGreaterThanOrEqualTo(200);
        });
        // có ít nhất một section dài bị chia thành nhiều đoạn
        assertThat(bySection.values()).anyMatch(l -> l.size() > 1);
    }

    @Test
    @DisplayName("S-01-10: đoạn mở đầu của 6.1 thuộc section 6.1 và có trang in 226")
    void sectionAndPageOfStackIntro() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.goodrichLike());
        List<ChunkDraft> chunks = new Chunker().chunk(doc);
        ChunkDraft intro = chunks.stream().filter(c -> c.text().contains("last in first out behaviour")).findFirst().orElseThrow();
        assertThat(doc.sections().get(intro.sectionIndex()).number()).isEqualTo("6.1");
        assertThat(intro.printedPage()).isEqualTo(226);
        assertThat(intro.pdfPage()).isEqualTo(244);
        assertThat(intro.text()).doesNotContain("6.1.1 The Stack Abstract Data Type");
    }

    @Test
    @DisplayName("S-01-9: sách không bookmark vẫn có đoạn để hỏi đáp")
    void noBookmarkStillChunks() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.noBookmarks(25));
        List<ChunkDraft> chunks = new Chunker().chunk(doc);
        assertThat(chunks).isNotEmpty();
        assertThat(chunks).extracting(ChunkDraft::sectionIndex).contains(0, 1, 2);
    }

    @Test
    @DisplayName("S-11-E: PDF không chữ → 0 đoạn")
    void blankPdfHasNoChunks() throws Exception {
        ParsedDocument doc = parse(FixturePdfFactory.blankPages(3));
        assertThat(new Chunker().chunk(doc)).isEmpty();
    }
}
