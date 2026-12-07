package vn.ontap.slides;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.ingest.Embedder;
import vn.ontap.ingest.EmbeddingCache;
import vn.ontap.ingest.EmbeddingPausedException;
import vn.ontap.ingest.IngestTexts;
import vn.ontap.ingest.WaitReason;
import vn.ontap.job.JobRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Xử lý một bộ slide PHỤ (US-02): đọc 0–40%, embedding mỗi slide có chữ 40–100%.
 * Lỗi đọc/mật khẩu → job và tài liệu FAILED với lý do dễ hiểu; tài liệu khác không bị đụng (S-02-5).
 * Dùng chung cache embedding và cổng hạn mức với giáo trình (US-24); hết hạn mức ngày → FAILED kèm giờ có thể chạy lại.
 */
@Component
public class SlideIngestPipeline {
    private static final Logger log = LoggerFactory.getLogger(SlideIngestPipeline.class);
    private static final int BATCH = 32;

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final SlideRepository slides;
    private final vn.ontap.ingest.EmbeddingModels models;
    private final EmbeddingCache cache;
    private final IngestTexts texts;
    private final SlideExtractor extractor = new SlideExtractor();

    public SlideIngestPipeline(JobRepository jobs, DocumentRepository documents, SlideRepository slides,
                               vn.ontap.ingest.EmbeddingModels models,
                               EmbeddingCache cache, IngestTexts texts) {
        this.jobs = jobs;
        this.documents = documents;
        this.slides = slides;
        this.models = models;
        this.cache = cache;
        this.texts = texts;
    }

    public void run(long jobId) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        var doc = documents.findById(job.documentId()).orElse(null);
        if (doc == null) return;
        long started = System.currentTimeMillis();
        jobs.start(jobId);
        try {
            jobs.progress(jobId, 5, "Đọc slide");
            List<SlideText> parsed = extractor.extract(Path.of(doc.storagePath()));
            if (parsed.isEmpty()) {
                fail(jobId, doc.id(), Messages.SLIDE_EMPTY, null);
                return;
            }
            slides.clear(doc.id());
            List<Long> ids = slides.insertSlides(doc.id(), parsed);
            jobs.progress(jobId, 40, "Tạo chỉ mục");

            List<Integer> withText = new ArrayList<>();
            for (int i = 0; i < parsed.size(); i++) if (!parsed.get(i).fullText().isBlank()) withText.add(i);
            for (int from = 0; from < withText.size(); from += BATCH) {
                List<Integer> batch = withText.subList(from, Math.min(withText.size(), from + BATCH));
                List<String> batchTexts = batch.stream().map(i -> parsed.get(i).fullText()).toList();
                List<Integer> words = batchTexts.stream().map(SlideIngestPipeline::words).toList();
                Embedded e = embedWithFallback(jobId, batchTexts, words);
                for (int k = 0; k < batch.size(); k++) {
                    int i = batch.get(k);
                    slides.insertChunk(doc.id(), ids.get(i), parsed.get(i), words.get(k), e.vectors().get(k), e.model());
                }
                jobs.progress(jobId, 40 + 60 * (from + batch.size()) / withText.size(), "Tạo chỉ mục");
            }
            documents.markReady(doc.id(), parsed.size(), null);
            jobs.done(jobId);
            log.info("slides document={} slides={} chunks={} ms={}", doc.id(), parsed.size(), withText.size(),
                    System.currentTimeMillis() - started);
        } catch (EmbeddingPausedException e) {
            fail(jobId, doc.id(), e.reason() == WaitReason.DAILY_QUOTA ? texts.slideQuota(e.resumeAt())
                    : Messages.INGEST_FAILED, e);
        } catch (SlideEncryptedException e) {
            fail(jobId, doc.id(), Messages.SLIDE_ENCRYPTED, e);
        } catch (SlideUnreadableException e) {
            fail(jobId, doc.id(), Messages.SLIDE_UNREADABLE, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail(jobId, doc.id(), Messages.INGEST_FAILED, e);
        } catch (RuntimeException e) {
            fail(jobId, doc.id(), AiErrors.ingestMessage(e), e);
        }
    }

    private record Embedded(List<float[]> vectors, String model) {}

    /**
     * US-25 R-25-9: model chính hết hạn mức ngày → cả lô dùng model dự phòng (nếu có và cổng của nó mở); slide được
     * làm lại bằng model chính qua job REEMBED (S-25-22). Không có dự phòng → ném lại như US-24.
     */
    private Embedded embedWithFallback(long jobId, List<String> batchTexts, List<Integer> words) throws InterruptedException {
        var primary = models.primary();
        try {
            return new Embedded(embed(jobId, batchTexts, words, primary), primary.name());
        } catch (EmbeddingPausedException p) {
            var fb = models.fallback().orElse(null);
            if (p.reason() != WaitReason.DAILY_QUOTA || fb == null) throw p;
            try {
                return new Embedded(embed(jobId, batchTexts, words, fb), fb.name());
            } catch (EmbeddingPausedException p2) {
                throw p;
            }
        }
    }

    /** Lấy từ cache trước; chỉ gửi Gemini phần trượt, rồi lưu lại vào cache. */
    private List<float[]> embed(long jobId, List<String> batchTexts, List<Integer> words,
                                vn.ontap.ingest.EmbeddingModels.Model model) throws InterruptedException {
        Map<String, float[]> hits = cache.lookup(batchTexts, model.name());
        List<String> missTexts = new ArrayList<>();
        List<Integer> missWords = new ArrayList<>();
        for (int k = 0; k < batchTexts.size(); k++) {
            if (!hits.containsKey(batchTexts.get(k))) {
                missTexts.add(batchTexts.get(k));
                missWords.add(words.get(k));
            }
        }
        List<float[]> fresh = missTexts.isEmpty() ? List.of() : model.embedder().embedAll(missTexts, missWords, new Embedder.Listener() {
            @Override public void apiCall() { jobs.countApiCall(jobId); }

            @Override public void waiting(WaitReason reason, long seconds) {
                jobs.waiting(jobId, reason.name(), texts.waiting(reason, seconds));
            }
        });
        cache.store(missTexts, fresh, model.name());
        List<float[]> out = new ArrayList<>(batchTexts.size());
        int m = 0;
        for (String t : batchTexts) out.add(hits.containsKey(t) ? hits.get(t) : fresh.get(m++));
        return out;
    }

    static int words(String text) {
        String t = text.strip();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }

    private void fail(long jobId, long documentId, String message, Exception e) {
        log.warn("slides job={} lỗi: {}", jobId, e == null ? message : e.toString());
        try {
            jobs.fail(jobId, message);
            documents.setStatus(documentId, "FAILED");
        } catch (RuntimeException ignored) {
            // tài liệu có thể đã bị xóa trong lúc chạy
        }
    }
}
