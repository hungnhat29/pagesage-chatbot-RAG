package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** S-25-15 (luật): phần đầu/cuối sách nhận diện theo số mục + tiêu đề outline. */
class FrontBackMatterTest {

    @ParameterizedTest(name = "S-25-15: bỏ qua ({0}, \"{1}\")")
    @CsvSource(nullValues = "-", value = {
            "-, Preface to the Sixth Edition", "-, Contents", "-, Table of Contents", "-, Index", "-, Bibliography",
            "-, References", "-, Cover", "-, Title Page", "-, Copyright", "-, Acknowledgments", "-, About the Authors",
            "-, Foreword", "-, Dedication", "-, '  index  '", "-, PREFACE"})
    void skippable(String number, String title) {
        assertThat(FrontBackMatter.isSkippable(number, title)).isTrue();
    }

    @ParameterizedTest(name = "S-25-15: giữ ({0}, \"{1}\")")
    @CsvSource(nullValues = "-", value = {
            "-, Appendix A Java Review", "-, Phụ lục A", "3.2, Exercises", "-, Exercises", "15, References and Further Reading",
            "-, Chapter Notes", "-, Indexing Basics", "1, Index Structures", "-, Problems", "-, Projects", "-, -", "6.1, Contents"})
    void notSkippable(String number, String title) {
        assertThat(FrontBackMatter.isSkippable(number, title)).isFalse();
    }

    @Test
    @DisplayName("S-25-15: mục con của mục bị bỏ cũng bị bỏ (\"Prerequisites\" dưới \"Preface to the Sixth Edition\")")
    void childrenOfSkippedSections() {
        List<ParsedSection> sections = List.of(
                section(null, "Preface to the Sixth Edition", -1),
                section(null, "Prerequisites", 0),
                section("1", "Java Primer", -1),
                section("1.1", "Getting Started", 2),
                section(null, "Index", -1));
        assertThat(FrontBackMatter.skippedIndexes(sections)).isEqualTo(Set.of(0, 1, 4));
    }

    private static ParsedSection section(String number, String title, int parent) {
        return new ParsedSection(number, title, parent < 0 ? 1 : 2, 1, 1, parent);
    }
}
