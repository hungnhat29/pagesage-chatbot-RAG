package vn.ontap.ingest;

public class PdfUnreadableException extends RuntimeException {
    public PdfUnreadableException(Throwable cause) { super("Không đọc được PDF", cause); }
}
