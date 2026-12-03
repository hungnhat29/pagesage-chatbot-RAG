package vn.ontap.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CamelCaseSplitterTest {

    @Test
    @DisplayName("S-01-10: ArrayStack → array stack; HTMLParser → html parser; chữ thường giữ nguyên")
    void splits() {
        assertThat(CamelCaseSplitter.expand("An ArrayStack and LinkedPositionalList"))
                .isEqualTo("array stack linked positional list");
        assertThat(CamelCaseSplitter.expand("HTMLParser")).isEqualTo("html parser");
        assertThat(CamelCaseSplitter.expand("plain words only")).isEmpty();
    }
}
