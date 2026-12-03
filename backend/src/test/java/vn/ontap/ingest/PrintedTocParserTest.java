package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PrintedTocParserTest {

    @Test
    @DisplayName("S-01-13: đọc dòng mục lục in có dấu chấm dẫn; bỏ dòng chương, header trang và rác")
    void parsesDottedLeaderLines() {
        String page = """
                xii Contents
                6 Stacks, Queues, and Deques 225
                6.1 Stacks . . . . . . . . . . . . . . . . . . . . . . . . . . . . 226
                6.1.1 The Stack Abstract Data Type . . . . . . . . . . . . . . 227
                6.1.5 Matching Parentheses and HTML Tags . . . . . . . . . . . 235
                10.1.1 The Map ADT . . . . . . . . . . . . . . . . . . . . . . . 403
                Some paragraph text that ends with 2015
                """;
        List<PrintedTocParser.Entry> entries = PrintedTocParser.parse(List.of(page));
        assertThat(entries).extracting(PrintedTocParser.Entry::number)
                .containsExactly("6.1", "6.1.1", "6.1.5", "10.1.1");
        PrintedTocParser.Entry e = entries.get(1);
        assertThat(e.title()).isEqualTo("The Stack Abstract Data Type");
        assertThat(e.printedPage()).isEqualTo(227);
        assertThat(e.depth()).isEqualTo(3);
    }

    @Test
    @DisplayName("S-01-13: trang không phải mục lục → không có dòng nào")
    void ignoresBodyPages() {
        assertThat(PrintedTocParser.parse(List.of("A stack is a collection of objects.\n226"))).isEmpty();
    }
}
