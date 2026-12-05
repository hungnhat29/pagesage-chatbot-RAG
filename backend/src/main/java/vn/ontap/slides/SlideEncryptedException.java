package vn.ontap.slides;

/** Tệp slide có mật khẩu (S-02-5). */
public class SlideEncryptedException extends RuntimeException {
    public SlideEncryptedException(String message, Throwable cause) { super(message, cause); }
}
