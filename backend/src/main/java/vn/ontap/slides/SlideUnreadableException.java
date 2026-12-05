package vn.ontap.slides;

/** Tệp slide hỏng hoặc không đọc được (S-02-5). */
public class SlideUnreadableException extends RuntimeException {
    public SlideUnreadableException(String message, Throwable cause) { super(message, cause); }
}
