package vn.ontap.slides;

/** Chữ trích từ một slide (US-02): tiêu đề riêng, phần thân mỗi dòng một dòng theo thứ tự trên slide. */
public record SlideText(int number, String title, String text, boolean hasImage) {
    /** Tiêu đề + thân, dùng để tạo đoạn tìm kiếm. */
    public String fullText() {
        String t = title == null ? "" : title.strip();
        String b = text == null ? "" : text.strip();
        return (t + "\n" + b).strip();
    }
}
