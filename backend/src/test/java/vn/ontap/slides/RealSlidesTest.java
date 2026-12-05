package vn.ontap.slides;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm cục bộ trên slide thật của giảng viên (docs/demo/1_CSD201.zip — KHÔNG commit, bản quyền).
 * Tự bỏ qua khi máy không có tệp (CI). Bổ sung cho fixture tổng hợp (bài học L-007).
 */
class RealSlidesTest {

    static final Path ZIP = Path.of("..", "docs", "demo", "1_CSD201.zip");

    @TempDir Path dir;

    @ParameterizedTest
    @ValueSource(strings = {"2A-Stacks.ppt", "1-ListDataStructures.ppt", "2B-Queues.ppt", "4A-Trees1.ppt"})
    @DisplayName("S-02-1/S-02-2 (thật): bộ .ppt thật đọc được, có tiêu đề và chữ ở phần lớn slide")
    void realDeck(String name) throws Exception {
        Assumptions.assumeTrue(Files.exists(ZIP), "thiếu " + ZIP);
        Path file = dir.resolve(name);
        try (ZipFile zip = new ZipFile(ZIP.toFile())) {
            var entry = zip.getEntry(name);
            Assumptions.assumeTrue(entry != null, "zip không có " + name);
            try (InputStream in = zip.getInputStream(entry)) {
                Files.copy(in, file);
            }
        }
        List<SlideText> slides = new SlideExtractor().extract(file);
        long withText = slides.stream().filter(s -> !s.fullText().isBlank()).count();
        long withTitle = slides.stream().filter(s -> !s.title().isBlank()).count();
        System.out.printf("%s: %d slide, %d có chữ, %d có tiêu đề%n", name, slides.size(), withText, withTitle);
        slides.stream().limit(3).forEach(s -> System.out.printf("  #%d %s | %s%n", s.number(), s.title(),
                s.text().replace('\n', '/').substring(0, Math.min(80, s.text().length()))));
        assertThat(slides).hasSizeGreaterThanOrEqualTo(10);
        assertThat(withText).isGreaterThanOrEqualTo(slides.size() * 8L / 10);
        assertThat(withTitle).isGreaterThanOrEqualTo(slides.size() * 7L / 10);
    }
}
