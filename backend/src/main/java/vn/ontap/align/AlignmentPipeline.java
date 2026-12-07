package vn.ontap.align;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.ontap.align.HybridRanker.Hit;
import vn.ontap.align.HybridRanker.SectionScore;
import vn.ontap.common.Messages;
import vn.ontap.course.ReadingList;
import vn.ontap.course.ReadingListRepository;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.slides.SlideRepository;
import vn.ontap.slides.SlideRepository.SlideRow;

import java.util.List;

/**
 * Job đối chiếu một bộ slide với giáo trình CHÍNH (US-06). Không gọi mô hình chat; vector truy vấn là
 * embedding đã lưu của slide (US-02). Tiến độ theo số slide đã xử lý. Kết quả cũ cùng chế độ bị thay.
 */
@Component
public class AlignmentPipeline {
    private static final Logger log = LoggerFactory.getLogger(AlignmentPipeline.class);

    private final JobRepository jobs;
    private final DocumentRepository documents;
    private final SlideRepository slides;
    private final SearchRepository search;
    private final AlignmentRepository results;
    private final ReadingListRepository readingLists;
    private final vn.ontap.document.CoverageService coverage;
    private final int vectorK;
    private final int keywordK;
    private final int rrfK;
    private final double boost;
    private final double notInBookSimilarity;
    private final int minContentWords;

    public AlignmentPipeline(JobRepository jobs, DocumentRepository documents, SlideRepository slides,
                             SearchRepository search, AlignmentRepository results, ReadingListRepository readingLists,
                             vn.ontap.document.CoverageService coverage,
                             @Value("${app.align.vector-k:20}") int vectorK,
                             @Value("${app.align.keyword-k:20}") int keywordK,
                             @Value("${app.align.rrf-k:60}") int rrfK,
                             @Value("${app.align.reading-list-boost:0.002}") double boost,
                             @Value("${app.align.not-in-book-similarity:0.68}") double notInBookSimilarity,
                             @Value("${app.align.min-content-words:4}") int minContentWords) {
        this.jobs = jobs;
        this.documents = documents;
        this.slides = slides;
        this.search = search;
        this.results = results;
        this.readingLists = readingLists;
        this.coverage = coverage;
        this.vectorK = vectorK;
        this.keywordK = keywordK;
        this.rrfK = rrfK;
        this.boost = boost;
        this.notInBookSimilarity = notInBookSimilarity;
        this.minContentWords = minContentWords;
    }

    public void run(long jobId) {
        var job = jobs.findById(jobId).orElse(null);
        if (job == null) return;
        String mode = JobRepository.ALIGN_KEYWORD.equals(jobs.type(jobId)) ? AlignmentRepository.KEYWORD : AlignmentRepository.HYBRID;
        long started = System.currentTimeMillis();
        jobs.start(jobId);
        jobs.progress(jobId, 1, "Đối chiếu");
        try {
            var deck = documents.findById(job.documentId()).orElseThrow();
            var main = documents.findMain(deck.courseId())
                    .filter(d -> vn.ontap.document.FeatureRules.isUsable(d.status())).orElseThrow(
                    () -> new IllegalStateException("giáo trình CHÍNH chưa dùng được"));
            var cov = coverage.indexState(main.id());
            ReadingList list = readingLists.find(deck.courseId());
            List<SlideRow> rows = slides.list(deck.id());
            results.clear(deck.id(), mode);
            for (int i = 0; i < rows.size(); i++) {
                alignSlide(main.id(), rows.get(i), mode, list, cov);
                jobs.progress(jobId, 100 * (i + 1) / rows.size(), "Đối chiếu");
            }
            jobs.done(jobId);
            log.info("align document={} mode={} slides={} ms={}", deck.id(), mode, rows.size(), System.currentTimeMillis() - started);
        } catch (RuntimeException e) {
            log.warn("align job={} lỗi: {}", jobId, e.toString());
            jobs.fail(jobId, Messages.ALIGN_FAILED);
        }
    }

    /**
     * US-25 R-25-3 (S-25-9): khi độ phủ &lt; 100 %, cosine thấp chưa đủ để kết luận "không có trong sách" — có kết quả từ
     * khóa thì vẫn xếp hạng, không có thì đánh {@code indexPending}.
     */
    private void alignSlide(long mainDocId, SlideRow slide, String mode, ReadingList list,
                            vn.ontap.document.CoverageService.IndexState cov) {
        String text = (slide.title() + "\n" + slide.text()).strip();
        boolean content = isContent(slide.title(), slide.text(), minContentWords);
        if (!content) {
            results.saveSlide(slide.id(), mode, false, null, false, false, cov.percent());
            return;
        }
        List<Hit> keyword = search.keywordTopK(mainDocId, text, keywordK);
        if (AlignmentRepository.KEYWORD.equals(mode)) {
            List<SectionScore> top = HybridRanker.rank(List.of(), keyword, list::contains, boost, rrfK, 3);
            results.saveSlide(slide.id(), mode, true, null, top.isEmpty(), false, cov.percent());
            results.saveSuggestions(slide.id(), mode, top);
            return;
        }
        List<SearchRepository.VectorHit> vector = search.vectorTopKForSlide(mainDocId, slide.id(), vectorK);
        double maxSim = vector.isEmpty() ? 0 : vector.get(0).similarity();
        boolean lowSim = maxSim < notInBookSimilarity;
        // R-25-9: slide dùng vector dự phòng hoặc sách còn đoạn dự phòng → so cosine chưa trên đủ đoạn
        String slideModel = search.slideModel(slide.id());
        boolean partial = cov.partial() || (slideModel != null && !slideModel.equals(coverage.primaryModel()));
        boolean indexPending = partial && lowSim && keyword.isEmpty();
        boolean notInBook = lowSim && !partial;
        results.saveSlide(slide.id(), mode, true, maxSim, notInBook, indexPending, cov.percent());
        if (notInBook || indexPending) return;
        List<SectionScore> top = HybridRanker.rank(vector.stream().map(SearchRepository.VectorHit::hit).toList(),
                keyword, list::contains, boost, rrfK, 3);
        results.saveSuggestions(slide.id(), mode, top);
    }

    /** Slide nội dung: phần thân (không tính tiêu đề) có ít nhất {@code min} từ — slide bìa/chỉ tiêu đề thì không. */
    public static boolean isContent(String title, String body, int min) {
        return words(body == null ? "" : body) >= min;
    }

    static int words(String text) {
        String t = text.strip();
        return t.isEmpty() ? 0 : t.split("\\s+").length;
    }
}
