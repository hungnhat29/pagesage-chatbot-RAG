package vn.ontap.slides;

import java.util.Arrays;
import java.util.Locale;

/** Định dạng slide nhận được (S-02-4): chữ ký đầu tệp phải khớp đuôi tệp. */
public enum SlideFormat {
    PDF, PPT, PPTX;

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};
    private static final byte[] OLE_MAGIC = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};

    /** Số byte đầu cần đọc để nhận dạng. */
    public static final int HEADER_BYTES = OLE_MAGIC.length;

    /**
     * @return định dạng, hoặc {@code null} nếu không phải slide hỗ trợ.
     * .pptx có mật khẩu được Office lưu thành vỏ OLE2 nên nhận là {@link #PPT} (POI sẽ báo có mật khẩu).
     */
    public static SlideFormat detect(String filename, byte[] header) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (header == null) return null;
        if (name.endsWith(".pdf") && startsWith(header, PDF_MAGIC)) return PDF;
        if (name.endsWith(".pptx") && startsWith(header, ZIP_MAGIC)) return PPTX;
        if ((name.endsWith(".ppt") || name.endsWith(".pptx")) && startsWith(header, OLE_MAGIC)) return PPT;
        return null;
    }

    public String extension() {
        return name().toLowerCase(Locale.ROOT);
    }

    static SlideFormat sniff(byte[] header) {
        if (startsWith(header, PDF_MAGIC)) return PDF;
        if (startsWith(header, ZIP_MAGIC)) return PPTX;
        if (startsWith(header, OLE_MAGIC)) return PPT;
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }
}
