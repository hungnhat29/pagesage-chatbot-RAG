package vn.ontap.qa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.ontap.ai.AiErrors;
import vn.ontap.align.SearchRepository;
import vn.ontap.align.SearchRepository.ChunkSim;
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
 * Hỏi đáp tin được (US-11 + US-12): viết lại câu hỏi sang tiếng Anh → tìm kết hợp (vector + từ khóa, RRF)
 * 5 đoạn CHÍNH + tối đa 2 đoạn PHỤ → AiService → hậu kiểm trích dẫn theo câu. Mô hình chỉ trả ID đoạn;
 * nhãn [mục, trang] / [bộ slide, slide] luôn lấy từ DB. Từ chối 2 tầng (spec US-12 bước 5 và 8).
 */
@Service
public class QaService {
    private static final Logger log = LoggerFactory.getLogger(QaService.class);
    /** Dấu trích dẫn [#12] hoặc dấu gộp [#12, #34] (mô hình thật đôi khi gộp dù prompt cấm — S-12-3). */
    private static final Pattern MARKER = Pattern.compile("\\[#(\\d+(?:\\s*,\\s*#?\\d+)*)]");
    private static final Pattern ID = Pattern.compile("\\d+");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+");
    private static final String MODEL_REFUSAL = "Mình không thấy";
    private static final int CANDIDATES = 20;
    private static final int RRF_K = 60;
    /** R-25-10: số lượt hội thoại trước đưa vào prompt, độ dài tối đa mỗi câu trả lời. */
    static final int HISTORY_TURNS = 3;
    static final int HISTORY_ANSWER_CHARS = 1500;
    /** R-25-11: số đoạn ngữ cảnh khi hỏi theo mục (bù theo ord nếu tìm chưa đủ). */
    static final int SECTION_K = 6;

    /** Một lượt hội thoại trước (R-25-10). */
    public record Turn(String question, String answer) {}

    /** Phạm vi hỏi theo mục (R-25-11): mục + mục con, và dòng nêu mục trong prompt. */
    private record SectionScope(List<Long> sectionIds, String line) {}

    public record Citation(long chunkId, String section, int page, String role, String label) {}
    /** {@code indexNote}: ghi chú khi giáo trình chưa đủ chỉ mục vector (US-25), null khi đủ. */
    public record QaResult(String answer, List<Citation> citations, String indexNote) {
        QaResult withNote(String note) { return new QaResult(answer, citations, note); }
    }

    private final CourseRepository courses;
    private final DocumentRepository documents;
    private final ChunkRepository chunks;
    private final SearchRepository search;
    private final QueryEmbedder queryEmbedder;
    private final vn.ontap.document.CoverageService coverage;
    private final QaConfig.QaAssistants assistants;
    private final QueryRewriter rewriter;
    private final FollowUpRewriter followUpRewriter;
    private final int topK;
    private final int secondaryK;
    private final int maxChars;
    private final double minSimilarity;

    public QaService(CourseRepository courses, DocumentRepository documents, ChunkRepository chunks,
                     SearchRepository search, QueryEmbedder queryEmbedder, vn.ontap.document.CoverageService coverage,
                     QaConfig.QaAssistants assistants, QueryRewriter rewriter, FollowUpRewriter followUpRewriter,
                     @Value("${app.qa.top-k}") int topK,
                     @Value("${app.qa.secondary-k:2}") int secondaryK,
                     @Value("${app.qa.max-question-chars}") int maxChars,
                     @Value("${app.qa.min-similarity:0.60}") double minSimilarity) {
        this.courses = courses;
        this.documents = documents;
        this.chunks = chunks;
        this.search = search;
        this.queryEmbedder = queryEmbedder;
        this.coverage = coverage;
        this.assistants = assistants;
        this.rewriter = rewriter;
        this.followUpRewriter = followUpRewriter;
        this.topK = topK;
        this.secondaryK = secondaryK;
        this.maxChars = maxChars;
        this.minSimilarity = minSimilarity;
    }

    public QaResult ask(long courseId, String rawQuestion) {
        return ask(courseId, rawQuestion, List.of(), null);
    }

    /**
     * R-25-10, R-25-11: câu hỏi trong cuộc trò chuyện. Không có {@code history} và {@code sectionId} → đúng đường US-12.
     * {@code history} chỉ là ngữ cảnh hội thoại, không phải nguồn: hậu kiểm trích dẫn chỉ nhận đoạn tìm được ở lượt này.
     */
    public QaResult ask(long courseId, String rawQuestion, List<Turn> history, Long sectionId) {
        String question = rawQuestion == null ? "" : rawQuestion.strip();
        if (question.isEmpty()) throw ApiException.badRequest("EMPTY_QUESTION", Messages.EMPTY_QUESTION);
        if (question.length() > maxChars) throw ApiException.badRequest("QUESTION_TOO_LONG", Messages.QUESTION_TOO_LONG);
        if (!courses.exists(courseId)) throw CourseController.notFound();
        // R-25-1: giáo trình dùng được khi PARTIAL hoặc READY
        var main = documents.findMain(courseId).filter(d -> vn.ontap.document.FeatureRules.isUsable(d.status()))
                .orElseThrow(() -> ApiException.conflict("NO_DOCUMENT", Messages.NO_DOCUMENT));
        SectionScope section = sectionId == null ? null : sectionScope(main.id(), sectionId);
        String historyText = renderHistory(history);
        boolean chat = historyText != null || section != null;
        if (chunks.countByDocument(main.id()) == 0) return notFound();
        var index = coverage.indexState(main.id());
        String note = index.note();
        List<Long> slideDocs = documents.findSecondarySummaries(courseId).stream()
                .filter(d -> "READY".equals(d.status())).map(DocumentRepository.DocumentSummary::id).toList();
        long started = System.currentTimeMillis();
        try {
            String scopeLine = section == null ? "" : section.line();
            String historyForPrompt = historyText == null ? "(chưa có)" : historyText;
            String query = chat ? rewriteFollowUp(question, historyForPrompt, scopeLine) : rewrite(question);
            if (section != null) {
                List<ChunkMeta> retrieved = chunks.findByIds(sectionContext(main.id(), section, query, index.partial()));
                if (retrieved.isEmpty()) return notFound().withNote(note);
                AnswerWithCitations raw = answerChat(question, historyForPrompt, scopeLine, context(retrieved));
                QaResult result = resolve(raw, retrieved).withNote(note);
                log.info("qa course={} section={} retrieved={} citations={} ms={} query='{}'", courseId, sectionId,
                        retrieved.size(), result.citations().size(), System.currentTimeMillis() - started, query);
                return result;
            }
            // R-25-2: nhánh vector chỉ trên đoạn đã có vector; 0 %, cổng đóng hoặc lỗi khi chưa đủ → chỉ từ khóa.
            // R-25-9: câu hỏi embed bằng từng model có trong phạm vi tìm, mỗi nhánh vector chỉ so với đoạn cùng model.
            List<Long> scope = new ArrayList<>(slideDocs);
            scope.add(0, main.id());
            Map<String, float[]> q = queryEmbedder.embed(query, index.partial(), scope);
            String primaryModel = coverage.primaryModel();

            List<ChunkSim> mainPrimary = vector(List.of(main.id()), primaryModel, q);
            List<Long> mainKw = search.keywordTopK(List.of(main.id()), query, CANDIDATES);
            double maxSim = mainPrimary.isEmpty() ? 0 : mainPrimary.get(0).similarity();
            boolean keywordRescue = index.partial() && !mainKw.isEmpty();
            if (maxSim < minSimilarity && !keywordRescue) {
                log.info("qa course={} từ chối tầng 1 maxSim={} cov={} query='{}'", courseId, round(maxSim), index.percent(), query);
                return notFound().withNote(note);
            }
            // S-25-4 (v3): qua tầng 1 chỉ nhờ từ khóa → vector model chính dưới ngưỡng là nhiễu, không đưa vào ngữ cảnh
            List<List<Long>> mainLists = new ArrayList<>();
            if (maxSim >= minSimilarity) mainLists.add(idsOf(mainPrimary));
            for (String model : q.keySet()) {
                if (!model.equals(primaryModel)) mainLists.add(idsOf(vector(List.of(main.id()), model, q)));
            }
            mainLists.add(mainKw);
            List<Long> ids = new ArrayList<>(Rrf.fuse(mainLists, RRF_K, topK));
            if (!slideDocs.isEmpty() && secondaryK > 0) {
                List<List<Long>> slideLists = new ArrayList<>();
                for (String model : q.keySet()) slideLists.add(idsOf(vector(slideDocs, model, q)));
                slideLists.add(search.keywordTopK(slideDocs, query, CANDIDATES));
                ids.addAll(Rrf.fuse(slideLists, RRF_K, secondaryK));
            }
            List<ChunkMeta> retrieved = chunks.findByIds(ids);
            if (retrieved.isEmpty()) return notFound().withNote(note);
            AnswerWithCitations raw = chat ? answerChat(question, historyForPrompt, scopeLine, context(retrieved))
                    : answer(question, context(retrieved));
            QaResult result = resolve(raw, retrieved).withNote(note);
            log.info("qa course={} maxSim={} retrieved={} citations={} ms={} query='{}' sections={}", courseId, round(maxSim),
                    retrieved.size(), result.citations().size(), System.currentTimeMillis() - started, query,
                    retrieved.stream().map(ChunkMeta::where).toList());
            return result;
        } catch (RuntimeException e) {
            ApiException mapped = AiErrors.toApi(e);
            if ("AI_ERROR".equals(mapped.code())) log.warn("qa lỗi mô hình", e);
            throw mapped;
        }
    }

    private List<ChunkSim> vector(List<Long> docs, String model, Map<String, float[]> queries) {
        float[] q = queries.get(model);
        return q == null ? List.of() : search.vectorTopK(docs, model, q, CANDIDATES);
    }

    /** S-12-1/2: viết lại Việt → Anh; lỗi hoặc rỗng → dùng câu gốc. */
    private String rewrite(String question) {
        return cleanQuery(question, () -> rewriter.rewrite(question));
    }

    /** R-25-10: câu hỏi tiếp + hội thoại trước (+ mục) → truy vấn tiếng Anh độc lập; lỗi hoặc rỗng → câu gốc. */
    private String rewriteFollowUp(String question, String history, String scope) {
        return cleanQuery(question, () -> followUpRewriter.rewrite(question, history, scope));
    }

    private static String cleanQuery(String question, java.util.function.Supplier<String> call) {
        try {
            String q = call.get();
            if (q == null || q.isBlank()) return question;
            q = q.strip().replaceAll("^[\"'`]+|[\"'`]+$", "");
            return q.length() > 400 ? q.substring(0, 400) : q;
        } catch (RuntimeException e) {
            log.info("qa viết lại câu hỏi lỗi ({}), dùng câu gốc", e.toString());
            return question;
        }
    }

    /** R-25-11: mục phải thuộc giáo trình CHÍNH của môn. */
    private SectionScope sectionScope(long mainId, long sectionId) {
        var s = chunks.section(mainId, sectionId)
                .orElseThrow(() -> ApiException.badRequest("SECTION_NOT_IN_COURSE", Messages.SECTION_NOT_IN_COURSE));
        return new SectionScope(chunks.subtree(s.id()), "Câu hỏi về mục " + s.label() + " (tr. " + s.printedPage() + ")");
    }

    /**
     * R-25-11: tìm chỉ trên đoạn của mục và mục con (không slide, không tầng 1), mỗi model 1 nhánh vector + từ khóa, RRF;
     * chưa đủ {@link #SECTION_K} đoạn thì bù bằng các đoạn đầu của mục theo {@code ord}.
     */
    private List<Long> sectionContext(long mainId, SectionScope section, String query, boolean partial) {
        List<List<Long>> lists = new ArrayList<>();
        queryEmbedder.embed(query, partial, List.of(mainId)).forEach((model, q) ->
                lists.add(idsOf(search.vectorTopK(List.of(mainId), section.sectionIds(), model, q, CANDIDATES))));
        lists.add(search.keywordTopK(List.of(mainId), section.sectionIds(), query, CANDIDATES));
        List<Long> ids = new ArrayList<>(Rrf.fuse(lists, RRF_K, SECTION_K));
        for (Long id : chunks.firstInSections(section.sectionIds(), SECTION_K)) {
            if (ids.size() >= SECTION_K) break;
            if (!ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    /** R-25-10: 3 lượt cuối, câu trả lời cắt còn 1.500 ký tự; null khi không có lượt nào. */
    static String renderHistory(List<Turn> history) {
        if (history == null) return null;
        List<Turn> turns = history.stream().filter(t -> t != null && t.question() != null && !t.question().isBlank()).toList();
        if (turns.isEmpty()) return null;
        turns = turns.subList(Math.max(0, turns.size() - HISTORY_TURNS), turns.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < turns.size(); i++) {
            Turn t = turns.get(i);
            String answer = t.answer() == null ? "" : t.answer().strip();
            if (answer.length() > HISTORY_ANSWER_CHARS) answer = answer.substring(0, HISTORY_ANSWER_CHARS);
            sb.append("Lượt ").append(i + 1).append(" — Sinh viên: ").append(t.question().strip()).append('\n')
                    .append("Trợ lý: ").append(answer).append("\n\n");
        }
        return sb.toString().strip();
    }

    /** Như {@link #answer}, cho câu hỏi trong cuộc trò chuyện / theo mục. */
    private AnswerWithCitations answerChat(String question, String history, String scope, String context) {
        try {
            return assistants.primary().answerChat(question, history, scope, context);
        } catch (RuntimeException primaryError) {
            if (assistants.fallback() == null) throw primaryError;
            log.warn("qa mô hình chính lỗi ({}), chuyển sang mô hình dự phòng", primaryError.toString());
            return assistants.fallback().answerChat(question, history, scope, context);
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
                    .append(c.where()).append(") ").append(c.text()).append("\n\n");
        }
        return sb.toString().strip();
    }

    /**
     * Hậu kiểm (S-11-2, S-12-3, S-12-6, S-12-B): ID ngoài các đoạn đã gửi bị loại; câu có dấu trích dẫn mà không dấu
     * nào hợp lệ bị bỏ cả câu; dấu hợp lệ thay bằng nhãn DB; mô hình từ chối hoặc không còn câu nào → câu từ chối chuẩn.
     */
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
        if (citations.isEmpty() && answer.strip().startsWith(MODEL_REFUSAL)) return notFound();

        List<String> keptLines = new ArrayList<>();
        for (String line : answer.split("\n", -1)) {
            List<String> kept = new ArrayList<>();
            for (String sentence : SENTENCE_END.split(line)) {
                String s = keepSentence(sentence, allowed);
                if (s != null && !s.isBlank()) kept.add(s);
            }
            String joined = String.join(" ", kept).strip();
            if (!joined.isEmpty() || line.isBlank()) keptLines.add(joined);
        }
        String cleaned = String.join("\n", keptLines).replaceAll("[ \\t]{2,}", " ")
                .replaceAll("[ \\t]+([.,;:!?])", "$1").replaceAll("\\n{3,}", "\n\n").strip();
        if (cleaned.isEmpty()) return notFound();
        return new QaResult(cleaned, citations, null);
    }

    /** @return câu sau khi thay dấu, hoặc null nếu câu có dấu mà không dấu nào hợp lệ. */
    private static String keepSentence(String sentence, Map<Long, ChunkMeta> allowed) {
        Matcher m = MARKER.matcher(sentence);
        boolean hasMarker = false;
        boolean hasValid = false;
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            hasMarker = true;
            List<String> labels = new ArrayList<>();
            Matcher id = ID.matcher(m.group(1));
            while (id.find()) {
                ChunkMeta c = allowed.get(Long.parseLong(id.group()));
                if (c != null && !labels.contains(c.label())) labels.add(c.label());
            }
            if (!labels.isEmpty()) hasValid = true;
            m.appendReplacement(sb, Matcher.quoteReplacement(String.join(" ", labels)));
        }
        m.appendTail(sb);
        if (hasMarker && !hasValid) return null;
        return sb.toString().strip();
    }

    private static List<Long> idsOf(List<ChunkSim> hits) {
        return hits.stream().map(ChunkSim::chunkId).toList();
    }

    private static QaResult notFound() {
        return new QaResult(Messages.NOT_FOUND_IN_DOCS, List.of(), null);
    }

    private static double round(double x) {
        return Math.round(x * 1000) / 1000.0;
    }
}
