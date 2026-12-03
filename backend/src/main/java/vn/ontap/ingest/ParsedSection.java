package vn.ontap.ingest;

/** Một mục mục lục đã đọc. {@code parentIndex} = chỉ số mục cha trong danh sách phẳng, -1 nếu cấp 1. */
public record ParsedSection(String number, String title, int level, int pdfPage, int printedPage, int parentIndex) {}
