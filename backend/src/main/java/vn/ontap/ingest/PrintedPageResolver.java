package vn.ontap.ingest;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDPageLabels;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trang in của từng trang PDF (S-01-7, S-01-8), theo thứ tự ưu tiên:
 * 1) page label dạng số; 2) độ lệch suy từ số trang ở dòng đầu/cuối trang (giá trị xuất hiện nhiều nhất,
 * ít nhất 20% số trang và ≥ 3 trang); 3) bằng trang PDF.
 */
public class PrintedPageResolver {

    private static final Pattern ONLY = Pattern.compile("^(\\d{1,4})$");
    private static final Pattern LEADING = Pattern.compile("^(\\d{1,4})\\s+\\S.*$");
    private static final Pattern TRAILING = Pattern.compile("^.*\\S\\s+(\\d{1,4})$");

    public int[] resolve(PDDocument doc, List<String> pageTexts) {
        int n = doc.getNumberOfPages();
        String[] labels = labels(doc);
        OptionalInt offset = inferOffset(pageTexts);
        int[] printed = new int[n];
        for (int i = 0; i < n; i++) {
            int pdfPage = i + 1;
            Integer fromLabel = labels == null ? null : numeric(labels[i]);
            if (fromLabel != null) {
                printed[i] = fromLabel;
            } else if (offset.isPresent() && pdfPage - offset.getAsInt() >= 1) {
                printed[i] = pdfPage - offset.getAsInt();
            } else {
                printed[i] = pdfPage;
            }
        }
        return printed;
    }

    private static String[] labels(PDDocument doc) {
        try {
            PDPageLabels pl = doc.getDocumentCatalog().getPageLabels();
            return pl == null ? null : pl.getLabelsByPageIndices();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Integer numeric(String label) {
        if (label == null || !label.matches("\\d{1,5}")) return null;
        return Integer.parseInt(label);
    }

    static OptionalInt inferOffset(List<String> pageTexts) {
        Map<Integer, Integer> votes = new HashMap<>();
        for (int i = 0; i < pageTexts.size(); i++) {
            int pdfPage = i + 1;
            String[] lines = pageTexts.get(i).strip().split("\\R");
            if (lines.length == 0 || lines[0].isBlank()) continue;
            java.util.Set<Integer> offsets = new java.util.HashSet<>();
            for (String line : new String[]{lines[0].strip(), lines[lines.length - 1].strip()}) {
                Integer num = pageNumberIn(line);
                if (num != null && pdfPage - num >= 0) offsets.add(pdfPage - num);
            }
            for (int o : offsets) votes.merge(o, 1, Integer::sum);
        }
        int min = Math.max(3, (int) Math.ceil(pageTexts.size() * 0.2));
        return votes.entrySet().stream()
                .filter(e -> e.getValue() >= min)
                .max(Map.Entry.<Integer, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(e -> OptionalInt.of(e.getKey()))
                .orElse(OptionalInt.empty());
    }

    private static Integer pageNumberIn(String line) {
        if (line.length() > 120) return null;
        for (Pattern p : new Pattern[]{ONLY, LEADING, TRAILING}) {
            Matcher m = p.matcher(line);
            if (m.matches()) return Integer.parseInt(m.group(1));
        }
        return null;
    }
}
