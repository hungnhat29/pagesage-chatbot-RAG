package vn.ontap.document;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** US-25 S-25-16: phần đầu/cuối sách không tạo chỉ mục. */
@RestController
public class EmbedSkipController {

    public record SetSkip(boolean skipped) {}

    private final EmbedSkipService service;

    public EmbedSkipController(EmbedSkipService service) { this.service = service; }

    @GetMapping("/api/documents/{id}/embed-skips")
    public List<EmbedSkipService.EmbedSkip> list(@PathVariable long id) {
        return service.list(id);
    }

    @PatchMapping("/api/documents/{id}/embed-skips/{sectionId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EmbedSkipService.EmbedSkip set(@PathVariable long id, @PathVariable long sectionId, @RequestBody SetSkip req) {
        return service.set(id, sectionId, req != null && req.skipped());
    }
}
