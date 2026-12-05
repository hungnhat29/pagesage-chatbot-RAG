package vn.ontap.align;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContentRuleTest {

    @Test
    @DisplayName("S-06-2: slide nội dung = phần thân (không tính tiêu đề) có ≥ 4 từ — slide bìa thật không phải nội dung")
    void bodyWordsOnly() {
        assertThat(AlignmentPipeline.isContent("2. Stack and Queue", "Part 1: Stack", 4)).isFalse();
        assertThat(AlignmentPipeline.isContent("1. List Data Structure", "", 4)).isFalse();
        assertThat(AlignmentPipeline.isContent("Implementing a stack using ArrayList and LinkedList classes", "", 4)).isFalse();
        assertThat(AlignmentPipeline.isContent("Stacks", "A stack keeps objects LIFO", 4)).isTrue();
        assertThat(AlignmentPipeline.isContent("", "push pop top size", 4)).isTrue();
    }
}
