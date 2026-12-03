package vn.ontap.ingest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chia chữ của từng mục thành đoạn ≤ 400 từ (từ ≈ token, S-01-10). Ranh giới mục = vị trí tiêu đề mục
 * trên trang bắt đầu của nó (không thấy tiêu đề → đầu trang). Mục dài được chia đều nên mọi đoạn trừ đoạn
 * cuối (và cả đoạn cuối khi mục > 400 từ) đều ≥ 200 từ. Chữ trước mục đầu tiên (bìa, lời nói đầu) bị bỏ.
 */
public class Chunker {

    public static final int MAX_WORDS = 400;
    private static final Pattern WORD = Pattern.compile("\\S+");

    public List<ChunkDraft> chunk(ParsedDocument doc) {
        List<ParsedSection> sections = doc.sections();
        if (sections.isEmpty()) return List.of();

        StringBuilder full = new StringBuilder();
        int[] pageStart = new int[doc.pageCount() + 1];
        for (int p = 0; p < doc.pageCount(); p++) {
            pageStart[p] = full.length();
            full.append(doc.pageTexts().get(p)).append('\n');
        }
        pageStart[doc.pageCount()] = full.length();

        int[] pos = new int[sections.size()];
        int prev = 0;
        for (int i = 0; i < sections.size(); i++) {
            ParsedSection s = sections.get(i);
            int base = pageStart[s.pdfPage() - 1];
            String pageText = doc.pageTexts().get(s.pdfPage() - 1);
            int idx = findTitle(pageText, s.title(), Math.max(0, prev - base));
            int p = Math.max(prev, idx >= 0 ? base + idx : base);
            pos[i] = p;
            prev = p;
        }

        List<ChunkDraft> out = new ArrayList<>();
        int ord = 0;
        for (int i = 0; i < sections.size(); i++) {
            int end = i + 1 < sections.size() ? pos[i + 1] : full.length();
            List<int[]> words = new ArrayList<>(); // [start, end] trong full
            Matcher m = WORD.matcher(full).region(pos[i], end);
            while (m.find()) words.add(new int[]{m.start(), m.end()});
            if (words.isEmpty()) continue;
            int k = (words.size() + MAX_WORDS - 1) / MAX_WORDS;
            int size = (words.size() + k - 1) / k;
            for (int from = 0; from < words.size(); from += size) {
                List<int[]> part = words.subList(from, Math.min(words.size(), from + size));
                StringBuilder text = new StringBuilder();
                for (int[] w : part) {
                    if (!text.isEmpty()) text.append(' ');
                    text.append(full, w[0], w[1]);
                }
                int pdfPage = pageOf(pageStart, part.get(0)[0]);
                out.add(new ChunkDraft(i, ord++, text.toString(), pdfPage, doc.printedPage(pdfPage), part.size()));
            }
        }
        return out;
    }

    private static int findTitle(String pageText, String title, int from) {
        if (from > pageText.length()) return -1;
        String[] words = title.trim().split("\\s+");
        StringBuilder rx = new StringBuilder();
        for (String w : words) {
            if (!rx.isEmpty()) rx.append("\\s+");
            rx.append(Pattern.quote(w));
        }
        Matcher m = Pattern.compile(rx.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(pageText);
        return m.find(from) ? m.start() : -1;
    }

    /** Trang PDF (1-based) chứa vị trí {@code offset}. */
    private static int pageOf(int[] pageStart, int offset) {
        int i = Arrays.binarySearch(pageStart, 0, pageStart.length - 1, offset);
        if (i < 0) i = -i - 2;
        // các trang rỗng có cùng điểm bắt đầu: lấy trang cuối cùng có điểm bắt đầu ≤ offset
        while (i + 1 < pageStart.length - 1 && pageStart[i + 1] <= offset) i++;
        return i + 1;
    }
}
