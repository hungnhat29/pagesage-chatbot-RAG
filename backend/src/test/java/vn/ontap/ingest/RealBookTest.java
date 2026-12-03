package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm trên SÁCH THẬT (R-01-4, S-01-13). Không commit sách: test tự bỏ qua nếu không có tệp.
 * Đường dẫn: -Drealbook=<pdf> hoặc mặc định docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf.
 * Đáp án lấy ĐỘC LẬP từ trang Contents in của sách bằng regex riêng của test (không dùng parser sản phẩm).
 */
@EnabledIf("bookExists")
class RealBookTest {

    static Path book() {
        String p = System.getProperty("realbook", "../docs/demo/Data Structures and Algorithms in Java, 6th Edition.pdf");
        return Path.of(p);
    }

    static boolean bookExists() { return Files.isRegularFile(book()); }

    record Truth(String number, String title, int printed) {}

    private static final Pattern LINE = Pattern.compile("^(\\d+(?:\\.\\d+)*)\\s+(.+?)(?:\\s*\\.){2,}\\s*(\\d{1,4})$|^(\\d+)\\s+([A-Z].*?)\\s+(\\d{1,4})$");

    static List<Truth> printedContents(ParsedDocument d) {
        List<Truth> out = new ArrayList<>();
        for (int p = 1; p <= Math.min(30, d.pageCount()); p++) {
            String text = d.pageTexts().get(p - 1);
            if (!text.contains("Contents")) continue;
            for (String raw : text.split("\\R")) {
                Matcher m = LINE.matcher(raw.strip());
                if (!m.matches()) continue;
                if (m.group(1) != null) out.add(new Truth(m.group(1), m.group(2).strip(), Integer.parseInt(m.group(3))));
                else out.add(new Truth(m.group(4), m.group(5).strip(), Integer.parseInt(m.group(6))));
            }
        }
        return out;
    }

    static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replaceFirst("^chapter\\s+\\d+:?\\s*", "").replaceFirst("^\\d+(\\.\\d+)*\\s+", "")
                .replaceAll("[^a-z0-9]+", " ").strip();
    }

    @Test
    @DisplayName("S-01-7/S-01-13 (sách thật): ≥ 19/20 mục cấp 1–2 lấy mẫu từ Contents khớp; có cấp 3; ≥ 95% cấp 3 nằm đúng trang")
    void goodrichRealBook() {
        long t0 = System.currentTimeMillis();
        ParsedDocument d = new PdfOutlineParser().parse(book(), p -> {});
        long ms = System.currentTimeMillis() - t0;
        System.out.printf("REALBOOK pages=%d sections=%d parseMs=%d%n", d.pageCount(), d.sections().size(), ms);

        List<Truth> truth = printedContents(d);
        assertThat(truth).as("đọc được mục lục in").hasSizeGreaterThan(200);

        // 1) 20 mục cấp 1–2 ngẫu nhiên (seed cố định) — so số mục + trang in + tiêu đề
        List<Truth> top = truth.stream().filter(t -> t.number().chars().filter(c -> c == '.').count() <= 1).toList();
        List<Truth> sample = new ArrayList<>(top);
        java.util.Collections.shuffle(sample, new Random(20261208));
        sample = sample.subList(0, 20);
        List<String> misses = new ArrayList<>();
        for (Truth t : sample) {
            boolean hit = d.sections().stream().anyMatch(s -> t.number().equals(s.number()) && s.printedPage() == t.printed()
                    && norm(s.title()).equals(norm(t.title())));
            if (!hit) misses.add(t.toString());
        }
        System.out.println("REALBOOK top-level misses=" + misses);
        assertThat(20 - misses.size()).as("khớp; trượt: %s", misses).isGreaterThanOrEqualTo(19);

        // 2) mục 6.1 theo IMPL_PLAN
        ParsedSection s61 = d.sections().stream().filter(s -> "6.1".equals(s.number())).findFirst().orElseThrow();
        assertThat(s61.printedPage()).isEqualTo(226);

        // 3) cấp 3 bổ sung: tiêu đề phải xuất hiện trên trang PDF tính ra
        List<ParsedSection> l3 = d.sections().stream().filter(s -> s.level() == 3).toList();
        assertThat(l3).as("có mục cấp 3").hasSizeGreaterThan(200);
        List<String> wrongPage = new ArrayList<>();
        for (ParsedSection s : l3) {
            String page = norm(d.pageTexts().get(s.pdfPage() - 1).replaceAll("\\s+", " "));
            if (!page.contains(norm(s.title()))) wrongPage.add(s.number() + "@" + s.pdfPage());
        }
        double ok = 1.0 - (double) wrongPage.size() / l3.size();
        System.out.printf("REALBOOK level3=%d onPage=%.3f wrong=%s%n", l3.size(), ok, wrongPage.subList(0, Math.min(15, wrongPage.size())));
        assertThat(ok).isGreaterThanOrEqualTo(0.95);

        // 4) chia đoạn trên sách thật
        List<ChunkDraft> chunks = new Chunker().chunk(d);
        assertThat(chunks).allMatch(c -> c.wordCount() <= Chunker.MAX_WORDS);
        System.out.printf("REALBOOK chunks=%d%n", chunks.size());
    }
}
