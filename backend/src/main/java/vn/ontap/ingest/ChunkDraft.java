package vn.ontap.ingest;

/** Đoạn chưa lưu: thuộc section ở {@code sectionIndex}, trang nơi đoạn bắt đầu. */
public record ChunkDraft(int sectionIndex, int ord, String text, int pdfPage, int printedPage, int wordCount) {}
