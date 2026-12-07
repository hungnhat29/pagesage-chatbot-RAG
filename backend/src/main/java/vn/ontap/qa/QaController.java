package vn.ontap.qa;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;

import java.util.ArrayList;
import java.util.List;

/** US-11: hỏi đáp (S-11-1..3, E/X/B) và mở đoạn gốc (S-11-4); US-25: {@code history} (R-25-10), {@code sectionId} (R-25-11). */
@RestController
public class QaController {

    private final QaService service;
    private final ChunkRepository chunks;

    public QaController(QaService service, ChunkRepository chunks) {
        this.service = service;
        this.chunks = chunks;
    }

    @PostMapping("/api/courses/{id}/qa")
    public QaService.QaResult ask(@PathVariable long id, @RequestBody JsonNode req) {
        JsonNode q = req == null ? null : req.get("question");
        JsonNode section = req == null ? null : req.get("sectionId");
        Long sectionId = section == null || section.isNull() ? null
                : section.canConvertToLong() ? Long.valueOf(section.asLong()) : null;
        return service.ask(id, q == null || q.isNull() ? null : q.asText(), history(req), sectionId);
    }

    /** {@code history}: mảng các {question, answer}; sai kiểu → 400 INVALID_HISTORY (S-25-25). */
    static List<QaService.Turn> history(JsonNode req) {
        JsonNode h = req == null ? null : req.get("history");
        if (h == null || h.isNull()) return List.of();
        if (!h.isArray()) throw invalidHistory();
        List<QaService.Turn> turns = new ArrayList<>();
        for (JsonNode t : h) {
            if (!t.isObject()) throw invalidHistory();
            turns.add(new QaService.Turn(text(t.get("question")), text(t.get("answer"))));
        }
        return turns;
    }

    private static String text(JsonNode n) {
        if (n == null || n.isNull()) return null;
        if (!n.isValueNode()) throw invalidHistory();
        return n.asText();
    }

    private static ApiException invalidHistory() {
        return ApiException.badRequest("INVALID_HISTORY", Messages.INVALID_HISTORY);
    }

    @GetMapping("/api/chunks/{id}")
    public ChunkRepository.ChunkMeta chunk(@PathVariable long id) {
        return chunks.findById(id)
                .orElseThrow(() -> ApiException.notFound("CHUNK_NOT_FOUND", Messages.CHUNK_NOT_FOUND));
    }
}
