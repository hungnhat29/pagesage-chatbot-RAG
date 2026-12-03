package vn.ontap.slides;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;

import java.util.List;

/** US-02: danh sách slide + chữ trích (S-02-1, S-02-3, S-02-X). */
@RestController
public class SlidesController {

    public record SlideView(int number, String title, String text, boolean hasImage) {}
    public record SlidesView(long documentId, String filename, String role, String status, List<SlideView> slides) {}

    private final DocumentRepository documents;
    private final SlideRepository slides;

    public SlidesController(DocumentRepository documents, SlideRepository slides) {
        this.documents = documents;
        this.slides = slides;
    }

    @GetMapping("/api/documents/{id}/slides")
    public SlidesView slides(@PathVariable long id) {
        var doc = documents.findById(id)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        if (!"SECONDARY".equals(doc.role())) throw ApiException.conflict("NOT_SECONDARY", Messages.NOT_SECONDARY);
        List<SlideView> list = slides.list(id).stream()
                .map(s -> new SlideView(s.number(), s.title(), s.text(), s.hasImage())).toList();
        return new SlidesView(doc.id(), doc.filename(), doc.role(), doc.status(), list);
    }
}
