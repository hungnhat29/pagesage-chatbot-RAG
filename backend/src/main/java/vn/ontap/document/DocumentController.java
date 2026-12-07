package vn.ontap.document;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** US-01: tải giáo trình (S-01-1..3, 6) và mục lục 3 cấp (S-01-7, 9, 11). */
@RestController
public class DocumentController {

    /** {@code indexState}: DONE | PARTIAL | PENDING | NONE, gộp cả mục con (S-24-31). */
    public record TocSection(long id, String number, String title, int level, int pdfPage, int printedPage,
                             String indexState, List<TocSection> children) {}

    public record Toc(long documentId, String role, String warning, List<TocSection> sections) {}

    private final DocumentService service;
    private final DocumentRepository documents;
    private final JdbcTemplate jdbc;
    private final CoverageService coverage;

    public DocumentController(DocumentService service, DocumentRepository documents, JdbcTemplate jdbc,
                              CoverageService coverage) {
        this.service = service;
        this.documents = documents;
        this.jdbc = jdbc;
        this.coverage = coverage;
    }

    @PostMapping(path = "/api/courses/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public DocumentService.UploadResult upload(@PathVariable long id,
                                               @RequestPart("file") MultipartFile file,
                                               @RequestParam(defaultValue = "MAIN") String role,
                                               @RequestParam(defaultValue = "false") boolean replace) {
        return service.upload(id, file, role, replace);
    }

    @GetMapping("/api/documents/{id}/toc")
    public Toc toc(@PathVariable long id) {
        var doc = documents.findById(id)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        record Row(long id, Long parentId, String number, String title, int level, int pdfPage, int printedPage) {}
        List<Row> rows = jdbc.query("""
                select id, parent_id, number, title, level, pdf_page, printed_page
                from section where document_id = ? order by ord""", (rs, i) -> new Row(
                rs.getLong("id"), (Long) rs.getObject("parent_id"), rs.getString("number"), rs.getString("title"),
                rs.getInt("level"), rs.getInt("pdf_page"), rs.getInt("printed_page")), id);

        Map<Long, CoverageService.SectionCount> counts = coverage.sectionCounts(id);
        Map<Long, List<TocSection>> children = new LinkedHashMap<>();
        for (Row r : rows) children.put(r.id(), new ArrayList<>());
        List<TocSection> roots = new ArrayList<>();
        for (Row r : rows) {
            String state = counts.getOrDefault(r.id(), new CoverageService.SectionCount(0, 0)).state();
            TocSection node = new TocSection(r.id(), r.number(), r.title(), r.level(), r.pdfPage(), r.printedPage(),
                    state, children.get(r.id()));
            if (r.parentId() == null || !children.containsKey(r.parentId())) roots.add(node);
            else children.get(r.parentId()).add(node);
        }
        return new Toc(doc.id(), doc.role(), doc.warning(), roots);
    }

    /** Độ phủ chỉ mục + tính năng dùng được (S-24-30). */
    @GetMapping("/api/documents/{id}/coverage")
    public CoverageService.Coverage coverage(@PathVariable long id) {
        return coverage.coverage(id);
    }
}
