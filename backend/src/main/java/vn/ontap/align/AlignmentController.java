package vn.ontap.align;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.course.ReadingList;
import vn.ontap.course.ReadingListRepository;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.job.JobService;

import java.util.List;
import java.util.Map;

/** US-06: chạy và đọc kết quả đối chiếu slide → mục sách (S-06-1..7, E, L, X, B). */
@RestController
public class AlignmentController {

    public record SuggestionView(int rank, long sectionId, String number, String title, int printedPage, double score) {}

    public record SlideView(long slideId, int number, String title, boolean content, String label,
                            List<SuggestionView> suggestions, boolean indexPending) {}

    /** {@code indexCoverage}: độ phủ chỉ mục khi chạy (US-25), null = chạy trước US-25 (coi như 100). */
    public record AlignmentView(long documentId, String filename, String mode, String status, Long jobId, int progress,
                                String error, String readingList, List<SlideView> slides, Integer indexCoverage) {}

    private final DocumentRepository documents;
    private final JobRepository jobs;
    private final JobService jobService;
    private final AlignmentRepository results;
    private final ReadingListRepository readingLists;

    public AlignmentController(DocumentRepository documents, JobRepository jobs, JobService jobService,
                               AlignmentRepository results, ReadingListRepository readingLists) {
        this.documents = documents;
        this.jobs = jobs;
        this.jobService = jobService;
        this.results = results;
        this.readingLists = readingLists;
    }

    @PostMapping("/api/documents/{id}/alignments")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Long> start(@PathVariable long id, @RequestParam(defaultValue = "hybrid") String mode) {
        String jobType = jobType(mode);
        var doc = secondary(id);
        if (!"READY".equals(doc.status())) throw ApiException.conflict("SLIDES_NOT_READY", Messages.SLIDES_NOT_READY);
        boolean mainReady = documents.findMain(doc.courseId())
                .map(d -> vn.ontap.document.FeatureRules.isUsable(d.status())).orElse(false);
        if (!mainReady) throw ApiException.conflict("NO_DOCUMENT", Messages.ALIGN_NO_DOCUMENT);
        jobs.latest(id, jobType).filter(j -> "PENDING".equals(j.status()) || "RUNNING".equals(j.status()))
                .ifPresent(j -> { throw ApiException.conflict("ALIGN_RUNNING", Messages.ALIGN_RUNNING); });
        long jobId = jobs.insert(id, jobType);
        jobService.submit(jobId);
        return Map.of("jobId", jobId);
    }

    @GetMapping("/api/documents/{id}/alignments")
    public AlignmentView get(@PathVariable long id, @RequestParam(defaultValue = "hybrid") String mode,
                             @RequestParam(required = false) String label) {
        String jobType = jobType(mode);
        ScopeLabel filter = parseLabel(label);
        var doc = secondary(id);
        ReadingList list = readingLists.find(doc.courseId());
        var job = jobs.latest(id, jobType).orElse(null);
        String status = job == null ? "NONE" : switch (job.status()) {
            case "DONE" -> "DONE";
            case "FAILED" -> "FAILED";
            default -> "RUNNING";
        };
        List<SlideView> slides = !"DONE".equals(status) ? List.of() : results.load(id, mode).stream()
                .map(r -> toView(r, list))
                .filter(v -> filter == null || filter.name().equals(v.label()))
                .toList();
        return new AlignmentView(doc.id(), doc.filename(), mode, status, job == null ? null : job.id(),
                job == null ? 0 : job.progress(), job == null ? null : job.error(), list.text(), slides,
                "DONE".equals(status) ? results.indexCoverage(id, mode) : null);
    }

    private static SlideView toView(AlignmentRepository.SlideResult r, ReadingList list) {
        String top1 = r.suggestions().isEmpty() ? null : r.suggestions().get(0).number();
        // slide chờ chỉ mục: chưa kết luận được phạm vi
        ScopeLabel label = r.indexPending() ? null
                : ScopeLabel.of(r.content(), r.notInBook(), top1, list::contains, list.isEmpty());
        List<SuggestionView> s = r.suggestions().stream()
                .map(x -> new SuggestionView(x.rank(), x.sectionId(), x.number(), x.title(), x.printedPage(), x.score()))
                .toList();
        return new SlideView(r.slideId(), r.number(), r.title(), r.content(), label == null ? null : label.name(), s,
                r.indexPending());
    }

    private DocumentRepository.DocumentRow secondary(long id) {
        var doc = documents.findById(id)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        if (!"SECONDARY".equals(doc.role())) throw ApiException.conflict("NOT_SECONDARY", Messages.NOT_SECONDARY);
        return doc;
    }

    private static String jobType(String mode) {
        if (AlignmentRepository.HYBRID.equals(mode)) return JobRepository.ALIGN;
        if (AlignmentRepository.KEYWORD.equals(mode)) return JobRepository.ALIGN_KEYWORD;
        throw ApiException.badRequest("INVALID_MODE", Messages.INVALID_MODE);
    }

    private static ScopeLabel parseLabel(String label) {
        if (label == null || label.isBlank()) return null;
        try {
            return ScopeLabel.valueOf(label);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_LABEL", Messages.INVALID_LABEL);
        }
    }
}
