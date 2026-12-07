package vn.ontap.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Tài liệu MAIN có từ trước V6 (dump demo) chưa có {@code content_sha256}. Lúc khởi động, tính lại từ tệp nếu tệp còn,
 * để tải lại cuốn sách đó trúng cache cấp file (S-24-20). Chạy lại nhiều lần vẫn cho cùng kết quả.
 */
@Component
public class DocumentHashBackfill {

    private static final Logger log = LoggerFactory.getLogger(DocumentHashBackfill.class);

    private final JdbcTemplate jdbc;

    public DocumentHashBackfill(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @EventListener(ApplicationReadyEvent.class)
    public void run() {
        record Row(long id, String path) {}
        var rows = jdbc.query("""
                select id, storage_path from document
                where role = 'MAIN' and content_sha256 is null and storage_path is not null""",
                (rs, i) -> new Row(rs.getLong(1), rs.getString(2)));
        int filled = 0;
        for (Row r : rows) {
            Path file = Path.of(r.path());
            if (!Files.isRegularFile(file)) continue;
            try {
                jdbc.update("update document set content_sha256 = ? where id = ? and content_sha256 is null", sha256(file), r.id());
                filled++;
            } catch (IOException e) {
                log.warn("Không đọc được {} để tính SHA-256: {}", file, e.toString());
            }
        }
        if (filled > 0) log.info("Đã tính content_sha256 cho {} tài liệu cũ", filled);
    }

    static String sha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest)) {
                in.transferTo(java.io.OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
