package vn.ontap.slides;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.ontap.ai.AiErrors;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.ingest.Embedder;
import vn.ontap.job.JobRepository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Xử lý một bộ slide PHỤ (US-02): đọc 0–40%, embedding mỗi slide có chữ 40–100%.
 * Lỗi đọc/mật khẩu → job và tài liệu FAILED với lý do dễ hiểu; tài liệu khác không bị đụng (S-02-5).
 */
@Component
public class SlideIngestPipeline {
    private static final Logger log = LoggerFactory.getLogger(SlideIngestPipeline.class);
    private static final int BATCH = 32;

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final SlideRepository slides;
    private final Embedder embedder;
    private final SlideExtractor extractor = new SlideExtractor();

    public SlideIngestPipeline(JobRepository jobs, DocumentRepository documents, SlideRepository slides, Embedder embedder) {
        this.jobs = jobs;
        this.documents = documents;
        this.slides = slides;
        this.embedder = embedder;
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
                List<String> texts = batch.stream().map(i -> parsed.get(i).fullText()).toList();
                List<Integer> words = texts.stream().map(SlideIngestPipeline::words).toList();
                List<float[]> vectors = embedder.embedAll(texts, words, new Embedder.Listener() {
                    @Override public void waiting(vn.ontap.ingest.WaitReason reason, long seconds) {
                        jobs.progress(jobId, 0, "Chờ hạn mức Gemini…");
                    }
                });
                for (int k = 0; k < batch.size(); k++) {
                    int i = batch.get(k);
                    slides.insertChunk(doc.id(), ids.get(i), parsed.get(i), words.get(k), vectors.get(k));
                }
                jobs.progress(jobId, 40 + 60 * (from + batch.size()) / withText.size(), "Tạo chỉ mục");
            }
            documents.markReady(doc.id(), parsed.size(), null);
            jobs.done(jobId);
            log.info("slides document={} slides={} chunks={} ms={}", doc.id(), parsed.size(), withText.size(),
                    System.currentTimeMillis() - started);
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
