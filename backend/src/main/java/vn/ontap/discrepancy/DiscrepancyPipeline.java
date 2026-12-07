package vn.ontap.discrepancy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.align.AlignmentPipeline;
import vn.ontap.align.SearchRepository;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.qa.ChunkRepository;
import vn.ontap.qa.ChunkRepository.ChunkMeta;
import vn.ontap.qa.Rrf;
import vn.ontap.slides.SlideRepository;
import vn.ontap.slides.SlideRepository.SlideRow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Job rà soát một bộ slide với giáo trình CHÍNH (US-08): mỗi slide nội dung = 1 lượt tách khẳng định + 1 lượt chấm,
 * cả hai qua {@link CachedChat}. Kiểm câu trích bằng {@link QuoteCheck}. Giữ quyết định người dùng khi rà lại.
 */
@Component
public class DiscrepancyPipeline {
    private static final Logger log = LoggerFactory.getLogger(DiscrepancyPipeline.class);
    public static final int MAX_CLAIMS = 3;
    public static final int CHUNKS_PER_CLAIM = 3;

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final SlideRepository slides;
    private final SearchRepository search;
    private final ChunkRepository chunks;
    private final DiscrepancyRepository claims;
    private final CachedChat chat;
    private final vn.ontap.qa.QueryEmbedder queryEmbedder;
    private final vn.ontap.document.CoverageService coverage;
    private final ObjectMapper json;
    private final int minContentWords;

    public DiscrepancyPipeline(JobRepository jobs, DocumentRepository documents, SlideRepository slides, SearchRepository search,
                               ChunkRepository chunks, DiscrepancyRepository claims, CachedChat chat,
                               vn.ontap.qa.QueryEmbedder queryEmbedder, vn.ontap.document.CoverageService coverage,
                               ObjectMapper json, @Value("${app.align.min-content-words:4}") int minContentWords) {
        this.jobs = jobs;
        this.documents = documents;
        this.slides = slides;
        this.search = search;
        this.chunks = chunks;
        this.claims = claims;
        this.chat = chat;
        this.queryEmbedder = queryEmbedder;
        this.coverage = coverage;
        this.json = json;
        this.minContentWords = minContentWords;
    }

    public static CachedChat.Prompt extractPrompt() { return CachedChat.load("discrepancy-extract"); }

    public static CachedChat.Prompt judgePrompt() { return CachedChat.load("discrepancy-judge"); }

    public static String extractInput(SlideRow s) {
        return "Slide " + s.number() + "\nTiêu đề: " + s.title() + "\nNội dung:\n" + s.text();
    }

    public List<SlideRow> contentSlides(long deckId) {
        return slides.list(deckId).stream()
                .filter(s -> AlignmentPipeline.isContent(s.title(), s.text(), minContentWords)).toList();
    }

    record Claim(String textVi, String textEn, String slideQuote) {}

    public void run(long jobId) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        jobs.start(jobId);
        jobs.progress(jobId, 1, "Rà soát");
        long started = System.currentTimeMillis();
        try {
            var deck = documents.findById(job.documentId()).orElseThrow();
            var main = documents.findMain(deck.courseId()).filter(d -> vn.ontap.document.FeatureRules.isUsable(d.status()))
                    .orElseThrow(() -> new IllegalStateException("giáo trình CHÍNH chưa dùng được"));
            var cov = coverage.indexState(main.id());
            var extract = extractPrompt();
            var judge = judgePrompt();
            Map<String, String[]> decisions = claims.decisions(deck.id());
            claims.clear(deck.id());
            List<SlideRow> rows = contentSlides(deck.id());
            for (int i = 0; i < rows.size(); i++) {
                reviewSlide(main.id(), rows.get(i), extract, judge, decisions, cov);
                jobs.progress(jobId, 100 * (i + 1) / rows.size(), "Rà soát");
            }
            jobs.done(jobId);
            log.info("discrepancy document={} slides={} ms={}", deck.id(), rows.size(), System.currentTimeMillis() - started);
        } catch (RuntimeException e) {
            log.warn("discrepancy job={} lỗi: {}", jobId, e.toString());
            jobs.fail(jobId, AiErrors.isRateLimit(e) ? Messages.DISCREPANCY_QUOTA : Messages.DISCREPANCY_FAILED);
        }
    }

    private void reviewSlide(long mainId, SlideRow slide, CachedChat.Prompt extract, CachedChat.Prompt judge,
                             Map<String, String[]> decisions, vn.ontap.document.CoverageService.IndexState cov) {
        List<Claim> found = parseClaims(chat.call(extract, extractInput(slide)), slide);
        if (found.isEmpty()) return;

        StringBuilder user = new StringBuilder("Slide ").append(slide.number()).append(": ").append(slide.title()).append("\n\n");
        List<Map<Long, String>> sent = new ArrayList<>();
        for (int k = 0; k < found.size(); k++) {
            Claim c = found.get(k);
            // US-25 R-25-3: cùng quy tắc với hỏi đáp — chưa đủ chỉ mục thì cổng đóng/lỗi → chỉ từ khóa
            // R-25-9: mỗi model 1 nhánh vector, chỉ so với đoạn cùng model
            List<List<Long>> lists = new ArrayList<>();
            queryEmbedder.embed(c.textEn(), cov.partial(), List.of(mainId)).forEach((model, q) -> lists.add(
                    search.vectorTopK(List.of(mainId), model, q, 20).stream().map(SearchRepository.ChunkSim::chunkId).toList()));
            lists.add(search.keywordTopK(List.of(mainId), c.textEn(), 20));
            List<Long> ids = Rrf.fuse(lists, 60, CHUNKS_PER_CLAIM);
            Map<Long, String> map = new LinkedHashMap<>();
            user.append("Khẳng định ").append(k + 1).append(": ").append(c.textEn()).append('\n');
            user.append("Trên slide: ").append(c.slideQuote() != null ? c.slideQuote() : c.textVi()).append('\n');
            user.append("Đoạn sách:\n");
            for (ChunkMeta m : chunks.findByIds(ids)) {
                String oneLine = m.text().replaceAll("\\s+", " ").strip();
                map.put(m.id(), oneLine);
                user.append("[#").append(m.id()).append("] (").append(m.where()).append(") ").append(oneLine).append('\n');
            }
            user.append('\n');
            sent.add(map);
        }
        Map<Integer, QuoteCheck.Verdict> verdicts = parseVerdicts(chat.call(judge, user.toString().strip()));
        for (int k = 0; k < found.size(); k++) {
            Claim c = found.get(k);
            QuoteCheck.Verdict raw = verdicts.getOrDefault(k + 1, new QuoteCheck.Verdict("NOT_FOUND", null, null, null));
            QuoteCheck.Verdict v = QuoteCheck.apply(raw, sent.get(k));
            String[] d = decisions.get(slide.id() + "\n" + c.textEn());
            boolean indexPartial = cov.partial() && "NOT_FOUND".equals(v.label());
            claims.insert(slide.id(), k + 1, c, v, judge.version(), d == null ? "PENDING" : d[0], d == null ? null : d[1],
                    indexPartial, cov.percent());
        }
    }

    List<Claim> parseClaims(String raw, SlideRow slide) {
        JsonNode root = readJson(raw);
        List<Claim> out = new ArrayList<>();
        if (root == null || !root.path("claims").isArray()) return out;
        for (JsonNode n : root.get("claims")) {
            String en = text(n, "textEn");
            if (en == null || en.isBlank()) continue;
            String vi = text(n, "textVi");
            String quote = text(n, "slideQuote");
            boolean verbatim = quote != null && QuoteCheck.contains(slide.title() + "\n" + slide.text(), quote);
            out.add(new Claim(vi == null || vi.isBlank() ? en : vi.strip(), en.strip(), verbatim ? quote.strip() : null));
            if (out.size() == MAX_CLAIMS) break;
        }
        return out;
    }

    Map<Integer, QuoteCheck.Verdict> parseVerdicts(String raw) {
        Map<Integer, QuoteCheck.Verdict> out = new LinkedHashMap<>();
        JsonNode root = readJson(raw);
        if (root == null || !root.path("verdicts").isArray()) return out;
        for (JsonNode n : root.get("verdicts")) {
            JsonNode id = n.get("chunkId");
            out.putIfAbsent(n.path("claim").asInt(-1), new QuoteCheck.Verdict(text(n, "label"),
                    id == null || id.isNull() || !id.canConvertToLong() ? null : id.asLong(), text(n, "bookQuote"), text(n, "explanationVi")));
        }
        return out;
    }

    private JsonNode readJson(String raw) {
        if (raw == null) return null;
        String s = raw.strip().replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "");
        try {
            return json.readTree(s);
        } catch (Exception e) {
            log.info("rà soát: JSON hỏng, bỏ slide ({})", e.getMessage());
            return null;
        }
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }
}
