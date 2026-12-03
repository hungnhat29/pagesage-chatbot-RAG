package vn.ontap.ingest;

import java.util.List;

/**
 * Kết quả đọc PDF: mục lục phẳng theo thứ tự, chữ từng trang (chỉ số 0 = trang PDF 1),
 * trang in của từng trang PDF, cảnh báo (null nếu không có).
 */
public record ParsedDocument(int pageCount, List<ParsedSection> sections, List<String> pageTexts,
                             int[] printedPages, String warning) {
    public int printedPage(int pdfPage) { return printedPages[pdfPage - 1]; }
}
