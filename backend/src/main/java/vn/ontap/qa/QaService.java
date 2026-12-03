package vn.ontap.qa;

import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.course.CourseController;
import vn.ontap.course.CourseRepository;
import vn.ontap.document.DocumentRepository;
import vn.ontap.qa.ChunkRepository.ChunkMeta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hỏi đáp tối giản S1 (US-11): top-k vector trong giáo trình CHÍNH → AiService → trích dẫn lấy từ metadata.
 * Mô hình chỉ trả ID đoạn; ID ngoài các đoạn đã tìm bị loại (S-11-2). Không có đoạn → không gọi mô hình.
 */
@Service
public class QaService {

    private static final Logger log = LoggerFactory.getLogger(QaService.class);
    private static final Pattern MARKER = Pattern.compile("\\[#(\\d+)]");

    public record Citation(long chunkId, String section, int page, String role, String label) {}

    public record QaResult(String answer, List<Citation> citations) {}

    private final CourseRepository courses;
    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final EmbeddingModel embeddingModel;
    private final QaConfig.QaAssistants assistants;
    private final int topK;
    private final int maxChars;

    public QaService(CourseRepository courses, DocumentRepository documents, ChunkRepository chunks,
                     EmbeddingModel embeddingModel, QaConfig.QaAssistants assistants,
                     @Value("${app.qa.top-k}") int topK, @Value("${app.qa.max-question-chars}") int maxChars) {
        this.courses = courses;
        this.documents = documents;
        this.chunks = chunks;
        this.embeddingModel = embeddingModel;
        this.assistants = assistants;
        this.topK = topK;
        this.maxChars = maxChars;
    }

    public QaResult ask(long courseId, String rawQuestion) {
        String question = rawQuestion == null ? "" : rawQuestion.strip();
        if (question.isEmpty()) throw ApiException.badRequest("EMPTY_QUESTION", Messages.EMPTY_QUESTION);
        if (question.length() > maxChars) throw ApiException.badRequest("QUESTION_TOO_LONG", Messages.QUESTION_TOO_LONG);
        if (!courses.exists(courseId)) throw CourseController.notFound();
        var main = documents.findMain(courseId).filter(d -> "READY".equals(d.status()))
                .orElseThrow(() -> ApiException.conflict("NO_DOCUMENT", Messages.NO_DOCUMENT));

        if (chunks.countByDocument(main.id()) == 0) return new QaResult(Messages.NOT_FOUND_IN_DOCS, List.of());

        long started = System.currentTimeMillis();
        try {
            float[] q = embeddingModel.embed(question).content().vector();
            List<ChunkMeta> retrieved = chunks.topKByVector(main.id(), q, topK);
            if (retrieved.isEmpty()) return new QaResult(Messages.NOT_FOUND_IN_DOCS, List.of());

            AnswerWithCitations raw = answer(question, context(retrieved));
            QaResult result = resolve(raw, retrieved);
            log.info("qa course={} retrieved={} citations={} ms={}", courseId, retrieved.size(),
                    result.citations().size(), System.currentTimeMillis() - started);
            return result;
        } catch (RuntimeException e) {
            ApiException mapped = AiErrors.toApi(e);
            if ("AI_ERROR".equals(mapped.code())) log.warn("qa lỗi mô hình", e);
            throw mapped;
        }
    }

    /** S-11-6: mô hình chính lỗi → hỏi lại đúng một lần bằng mô hình dự phòng (nếu có). */
    private AnswerWithCitations answer(String question, String context) {
        try {
            return assistants.primary().answer(question, context);
        } catch (RuntimeException primaryError) {
            if (assistants.fallback() == null) throw primaryError;
            log.warn("qa mô hình chính lỗi ({}), chuyển sang mô hình dự phòng", primaryError.toString());
            return assistants.fallback().answer(question, context);
        }
    }

    static String context(List<ChunkMeta> retrieved) {
        StringBuilder sb = new StringBuilder();
        for (ChunkMeta c : retrieved) {
            sb.append("[#").append(c.id()).append("] [").append("MAIN".equals(c.role()) ? "CHÍNH" : "PHỤ").append("] (")
                    .append(c.section()).append(", tr. ").append(c.page()).append(") ")
                    .append(c.text()).append("\n\n");
        }
        return sb.toString().strip();
    }

    static QaResult resolve(AnswerWithCitations raw, List<ChunkMeta> retrieved) {
        Map<Long, ChunkMeta> allowed = new LinkedHashMap<>();
        for (ChunkMeta c : retrieved) allowed.put(c.id(), c);

        List<Citation> citations = new ArrayList<>();
        List<Long> ids = raw == null || raw.chunkIds() == null ? List.of() : raw.chunkIds();
        for (Long id : ids) {
            ChunkMeta c = id == null ? null : allowed.get(id);
            if (c != null && citations.stream().noneMatch(x -> x.chunkId() == c.id())) {
                citations.add(new Citation(c.id(), c.section(), c.page(), c.role(), c.label()));
            }
        }

        String answer = raw == null || raw.answer() == null ? "" : raw.answer();
        Matcher m = MARKER.matcher(answer);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            ChunkMeta c = allowed.get(Long.parseLong(m.group(1)));
            m.appendReplacement(sb, Matcher.quoteReplacement(c == null ? "" : c.label()));
        }
        m.appendTail(sb);
        String cleaned = sb.toString().replaceAll("[ \\t]{2,}", " ").replaceAll("\\s+([.,;:!?])", "$1").strip();
        return new QaResult(cleaned, citations);
    }
}
