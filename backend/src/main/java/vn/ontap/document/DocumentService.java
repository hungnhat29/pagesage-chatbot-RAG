package vn.ontap.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.course.CourseController;
import vn.ontap.course.CourseRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.slides.SlideFormat;
import vn.ontap.job.JobService;
import vn.ontap.ingest.IndexSignature;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;

/** US-01: nhận giáo trình CHÍNH (S-01-1, 2, 3, 6). */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    public record UploadResult(long documentId, long jobId) {}

    private final CourseRepository courses;
    private final DocumentRepository documents;
    private final JobRepository jobs;
    private final JobService jobService;
    private final TransactionTemplate tx;
    private final IndexSignature signature;
    private final Path storageDir;
    private final long maxBytes;

    public DocumentService(CourseRepository courses, DocumentRepository documents, JobRepository jobs,
                           JobService jobService, TransactionTemplate tx, IndexSignature signature,
                           @Value("${app.storage.dir}") String storageDir,
                           @Value("${app.upload.max-bytes}") long maxBytes) {
        this.courses = courses;
        this.documents = documents;
        this.jobs = jobs;
        this.jobService = jobService;
        this.tx = tx;
        this.signature = signature;
        this.storageDir = Path.of(storageDir).toAbsolutePath();
        this.maxBytes = maxBytes;
    }

    public UploadResult upload(long courseId, MultipartFile file, String role, boolean replace) {
        if (!courses.exists(courseId)) throw CourseController.notFound();
        if (!"MAIN".equals(role) && !"SECONDARY".equals(role)) {
            throw ApiException.badRequest("INVALID_ROLE", Messages.INVALID_ROLE);
        }
        if (file == null) throw ApiException.badRequest("FILE_REQUIRED", Messages.FILE_REQUIRED);
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", Messages.FILE_TOO_LARGE);
        }
        if ("SECONDARY".equals(role)) return uploadSlides(courseId, file);
        if (!isPdf(file)) throw ApiException.badRequest("INVALID_FORMAT", Messages.INVALID_FORMAT);

        var existing = documents.findMain(courseId);
        if (existing.isPresent() && !replace) throw ApiException.conflict("MAIN_EXISTS", Messages.MAIN_EXISTS);

        String filename = safeName(file.getOriginalFilename());
        UploadResult result;
        try {
            result = tx.execute(status -> {
                existing.ifPresent(old -> documents.delete(old.id()));
                long docId = documents.insert(courseId, role, filename, file.getSize());
                Path target = storageDir.resolve("doc-" + docId + ".pdf");
                String sha256 = store(file, target);
                documents.setStoragePath(docId, target.toString());
                documents.setContent(docId, sha256, signature.value());
                long jobId = jobs.insert(docId);
                return new UploadResult(docId, jobId);
            });
        } catch (DuplicateKeyException e) {
            throw ApiException.conflict("MAIN_EXISTS", Messages.MAIN_EXISTS);
        }
        existing.ifPresent(old -> deleteQuietly(old.storagePath()));
        jobService.submit(result.jobId());
        return result;
    }

    /** US-02: slide .ppt/.pptx/.pdf làm nguồn PHỤ — nhiều bộ mỗi môn, không đụng giáo trình CHÍNH (S-02-1, 2, 4). */
    private UploadResult uploadSlides(long courseId, MultipartFile file) {
        String filename = safeName(file.getOriginalFilename());
        SlideFormat format = SlideFormat.detect(filename, header(file, SlideFormat.HEADER_BYTES));
        if (format == null) throw ApiException.badRequest("INVALID_SLIDE_FORMAT", Messages.INVALID_SLIDE_FORMAT);
        UploadResult result = tx.execute(status -> {
            long docId = documents.insert(courseId, "SECONDARY", filename, file.getSize());
            Path target = storageDir.resolve("doc-" + docId + "." + format.extension());
            store(file, target);
            documents.setStoragePath(docId, target.toString());
            long jobId = jobs.insert(docId, JobRepository.INGEST_SLIDES);
            return new UploadResult(docId, jobId);
        });
        jobService.submit(result.jobId());
        return result;
    }

    private static byte[] header(MultipartFile file, int n) {
        try (InputStream in = file.getInputStream()) {
            return in.readNBytes(n);
        } catch (IOException e) {
            return new byte[0];
        }
    }

    private static boolean isPdf(MultipartFile file) {
        try (InputStream in = file.getInputStream()) {
            return Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC);
        } catch (IOException e) {
            return false;
        }
    }

    private static String safeName(String original) {
        // Chỉ giữ phần sau dấu / hoặc \ cuối cùng; không dùng Path.of (ném lỗi với ký tự lạ trên Windows)
        String base = original == null ? "" : original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        String name = base.isBlank() ? "giao-trinh.pdf" : base.replace("\u0000", "");
        return name.length() > 512 ? name.substring(0, 512) : name;
    }

    /** Ghi tệp và tính SHA-256 trong cùng một lượt đọc (R-24-5a, S-24-26). @return hex SHA-256 */
    private String store(MultipartFile file, Path target) {
        try {
            Files.createDirectories(storageDir);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(file.getInputStream(), digest)) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void deleteQuietly(String path) {
        if (path == null) return;
        try {
            Files.deleteIfExists(Path.of(path));
        } catch (IOException e) {
            log.warn("Không xóa được tệp cũ {}", path, e);
        }
    }
}
