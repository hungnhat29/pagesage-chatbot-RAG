package vn.ontap.qa;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;

/** US-11: hỏi đáp (S-11-1..3, E/X/B) và mở đoạn gốc (S-11-4). */
@RestController
public class QaController {

    public record Ask(String question) {}

    private final QaService service;
    private final ChunkRepository chunks;

    public QaController(QaService service, ChunkRepository chunks) {
        this.service = service;
        this.chunks = chunks;
    }

    @PostMapping("/api/courses/{id}/qa")
    public QaService.QaResult ask(@PathVariable long id, @RequestBody Ask req) {
        return service.ask(id, req == null ? null : req.question());
    }

    @GetMapping("/api/chunks/{id}")
    public ChunkRepository.ChunkMeta chunk(@PathVariable long id) {
        return chunks.findById(id)
                .orElseThrow(() -> ApiException.notFound("CHUNK_NOT_FOUND", Messages.CHUNK_NOT_FOUND));
    }
}
