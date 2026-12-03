package vn.ontap.ai;

/** Ném khi backend chạy không có GEMINI_API_KEY mà có lời gọi AI. */
public class AiNotConfiguredException extends RuntimeException {
    public AiNotConfiguredException() { super("GEMINI_API_KEY chưa được cấu hình"); }
}
