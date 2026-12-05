package vn.ontap.slides;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.ontap.support.FixtureSlideFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlideExtractorTest {

    @TempDir Path dir;
    private final SlideExtractor extractor = new SlideExtractor();

    private Path write(String name, byte[] bytes) throws IOException {
        Path p = dir.resolve(name);
        Files.write(p, bytes);
        return p;
    }

    @Test
    @DisplayName("S-02-1: .pptx 5 slide → 5 SlideText đánh số 1..5")
    void pptxCount() throws Exception {
        List<SlideText> slides = extractor.extract(write("sample-stacks.pptx", FixtureSlideFactory.pptx()));
        assertThat(slides).extracting(SlideText::number).containsExactly(1, 2, 3, 4, 5);
        assertThat(slides.get(0).title()).isEqualTo("Stacks");
    }

    @Test
    @DisplayName("S-02-3: slide 2 giữ đủ 3 dòng theo thứ tự; bảng giữ ô; slide chỉ có hình → hasImage, text rỗng")
    void pptxTextLines() throws Exception {
        List<SlideText> slides = extractor.extract(write("sample-stacks.pptx", FixtureSlideFactory.pptx()));
        SlideText s2 = slides.get(1);
        assertThat(s2.title()).isEqualTo("Stack ADT");
        assertThat(s2.text().lines().toList()).containsExactlyElementsOf(FixtureSlideFactory.SLIDE2_LINES);

        SlideText s3 = slides.get(2);
        assertThat(s3.title()).isEqualTo("Complexity");
        assertThat(s3.text()).contains("Method").contains("Time").contains("push").contains("O(1)");

        SlideText s4 = slides.get(3);
        assertThat(s4.hasImage()).isTrue();
        assertThat(s4.text()).isEmpty();
        assertThat(slides.get(1).hasImage()).isFalse();
    }

    @Test
    @DisplayName("S-02-3: bỏ chân trang/số trang lặp trên mọi slide; slide không có ô tiêu đề lấy dòng đầu làm tiêu đề")
    void footerAndMissingTitle() throws Exception {
        List<SlideText> slides = extractor.extract(write("real-like.pptx", FixtureSlideFactory.pptxWithFooter()));
        assertThat(slides.get(0).title()).isEqualTo("What is a stack?");
        assertThat(slides.get(0).text()).isEqualTo("A stack is a LIFO structure");
        assertThat(slides.get(1).title()).isEqualTo("Tree Terminology");
        assertThat(slides.get(1).text()).isEqualTo("Root, parent, child");
        assertThat(slides).allSatisfy(s -> assertThat(s.fullText()).doesNotContain("Data Structures and Algorithms in Java"));
    }

    @Test
    @DisplayName("S-02-2: .ppt 4 slide (HSLF) → đúng số slide, tiêu đề và các dòng")
    void pptLegacy() throws Exception {
        List<SlideText> slides = extractor.extract(write("sample-stacks.ppt", FixtureSlideFactory.ppt()));
        assertThat(slides).hasSize(4);
        assertThat(slides.get(1).title()).isEqualTo("Stack ADT");
        assertThat(slides.get(1).text().lines().toList()).containsExactly("push(e): insert e", "pop(): remove top");
    }

    @Test
    @DisplayName("S-02-2: .pdf 3 trang → 3 slide; dòng đầu là tiêu đề")
    void pdfPagesAreSlides() throws Exception {
        List<SlideText> slides = extractor.extract(write("sample-slides.pdf", FixtureSlideFactory.pdf()));
        assertThat(slides).hasSize(3);
        assertThat(slides.get(1).title()).isEqualTo("Queue ADT");
        assertThat(slides.get(1).text().lines().toList()).containsExactly("enqueue(e): add at rear", "dequeue(): remove front");
    }

    @Test
    @DisplayName("S-02-5: .pptx cắt cụt → SlideUnreadableException")
    void brokenPptx() throws Exception {
        Path p = write("broken.pptx", FixtureSlideFactory.brokenPptx());
        assertThatThrownBy(() -> extractor.extract(p)).isInstanceOf(SlideUnreadableException.class);
    }

    @Test
    @DisplayName("S-02-5: PDF có mật khẩu → SlideEncryptedException")
    void lockedPdf() throws Exception {
        Path p = write("locked.pdf", FixtureSlideFactory.lockedPdf());
        assertThatThrownBy(() -> extractor.extract(p)).isInstanceOf(SlideEncryptedException.class);
    }

    @Test
    @DisplayName("S-02-B: .pptx không có slide → danh sách rỗng")
    void emptyDeck() throws Exception {
        assertThat(extractor.extract(write("empty.pptx", FixtureSlideFactory.emptyPptx()))).isEmpty();
    }

    @Test
    @DisplayName("S-02-4: nhận dạng định dạng theo chữ ký + đuôi tệp")
    void detectFormat() {
        byte[] pdf = "%PDF-1.7".getBytes();
        byte[] zip = {'P', 'K', 3, 4, 0};
        byte[] ole = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
        assertThat(SlideFormat.detect("a.pdf", pdf)).isEqualTo(SlideFormat.PDF);
        assertThat(SlideFormat.detect("a.PPTX", zip)).isEqualTo(SlideFormat.PPTX);
        assertThat(SlideFormat.detect("a.ppt", ole)).isEqualTo(SlideFormat.PPT);
        assertThat(SlideFormat.detect("a.pptx", ole)).isEqualTo(SlideFormat.PPT); // .pptx có mật khẩu là OLE2
        assertThat(SlideFormat.detect("notes.docx", zip)).isNull();
        assertThat(SlideFormat.detect("a.pptx", pdf)).isNull();
        assertThat(SlideFormat.detect("a.ppt", new byte[0])).isNull();
    }
}
