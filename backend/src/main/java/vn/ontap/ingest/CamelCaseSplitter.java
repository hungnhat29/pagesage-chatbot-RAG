package vn.ontap.ingest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tách tên camelCase/PascalCase thành từ thường để đưa vào tsvector (S-01-10):
 * "ArrayStack" → "array stack", "HTMLParser" → "html parser". Chỉ trả phần từ mới (chữ gốc giữ nguyên).
 */
public final class CamelCaseSplitter {

    private static final Pattern CAMEL = Pattern.compile("\\b[A-Za-z]*(?:[a-z][A-Z]|[A-Z][A-Z][a-z])[A-Za-z]*\\b");
    private static final String BOUNDARY = "(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])";

    private CamelCaseSplitter() {}

    public static String expand(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = CAMEL.matcher(text);
        while (m.find()) {
            for (String part : m.group().split(BOUNDARY)) out.add(part.toLowerCase(Locale.ROOT));
        }
        return String.join(" ", out);
    }
}
