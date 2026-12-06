package vn.ontap.discrepancy;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Kiểm câu trích (US-08 R-08-2, S-08-4): nhãn CONFLICT/CONSISTENT chỉ giữ khi câu trích sách nằm nguyên văn trong
 * đoạn đã gửi cho mô hình; ngược lại hạ thành NOT_FOUND và bỏ câu trích.
 */
public final class QuoteCheck {

    public static final int MIN_QUOTE_CHARS = 12;
    private static final Set<String> LABELS = Set.of("CONSISTENT", "CONFLICT", "NOT_FOUND");

    /** Nhãn của một khẳng định do mô hình trả (đã hoặc chưa kiểm). */
    public record Verdict(String label, Long chunkId, String bookQuote, String explanation) {}

    private QuoteCheck() {}

    /** Chữ thường; nháy cong → thẳng; gạch dài → gạch; nối từ bị ngắt dòng "inter- face" → "interface"; gộp khoảng trắng. */
    static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT)
                .replace('’', '\'').replace('‘', '\'').replace('“', '"').replace('”', '"')
                .replace('–', '-').replace('—', '-').replace(' ', ' ')
                .replaceAll("(\\p{L})- (\\p{L})", "$1$2")
                .replaceAll("\\s+", " ")
                .strip();
    }

    public static boolean contains(String haystack, String quote) {
        String q = normalize(quote);
        return q.length() >= MIN_QUOTE_CHARS && normalize(haystack).contains(q);
    }

    /** @param sent đoạn đã gửi cho khẳng định này: id → chữ. */
    public static Verdict apply(Verdict v, Map<Long, String> sent) {
        String label = v.label() == null ? "" : v.label().strip().toUpperCase(Locale.ROOT);
        if (!LABELS.contains(label) || "NOT_FOUND".equals(label)) return new Verdict("NOT_FOUND", null, null, v.explanation());
        String text = v.chunkId() == null ? null : sent.get(v.chunkId());
        if (text == null || !contains(text, v.bookQuote())) return new Verdict("NOT_FOUND", null, null, v.explanation());
        return new Verdict(label, v.chunkId(), v.bookQuote().strip(), v.explanation());
    }
}
