package vn.ontap.discrepancy;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.job.JobService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** US-08: ước lượng, chạy, đọc, quyết định rà soát lệch (S-08-1..8, E, L, X, B). */
@RestController
public class DiscrepancyController {

    public record Estimate(int contentSlides, int calls, int cachedCalls, int callsNeeded) {}
    public record View(long documentId, String filename, String status, Long jobId, int progress, String error,
                       Map<String, Integer> counts, List<DiscrepancyRepository.Item> items, Integer indexCoverage) {}
    public record Decision(String status, String follow) {}

    private static final Set<String> LABELS = Set.of("CONFLICT", "NOT_FOUND", "CONSISTENT");

    private final DocumentRepository documents;
    private final JobRepository jobs;
    private final JobService jobService;
    private final DiscrepancyRepository claims;
    private final DiscrepancyPipeline pipeline;
    private final CachedChat chat;

    public DiscrepancyController(DocumentRepository documents, JobRepository jobs, JobService jobService,
                                 DiscrepancyRepository claims, DiscrepancyPipeline pipeline, CachedChat chat) {
        this.documents = documents;
        this.jobs = jobs;
        this.jobService = jobService;
        this.claims = claims;
        this.pipeline = pipeline;
        this.chat = chat;
    }

    @GetMapping("/api/documents/{id}/discrepancies/estimate")
    public Estimate estimate(@PathVariable long id) {
        secondary(id);
        var extract = DiscrepancyPipeline.extractPrompt();
        var judge = DiscrepancyPipeline.judgePrompt();
        var slides = pipeline.contentSlides(id);
        int cached = 0;
        for (var s : slides) {
            var resp = chat.cached(extract, DiscrepancyPipeline.extractInput(s));
            if (resp.isPresent()) {
                cached++;
                // 0 khẳng định → không cần lượt chấm; có khẳng định → đã chấm với đúng phiên bản prompt hiện tại
                if (pipeline.parseClaims(resp.get(), s).isEmpty() || claims.slideJudgedWith(s.id(), judge.version())) cached++;
            }
        }
        int calls = 2 * slides.size();
        return new Estimate(slides.size(), calls, cached, calls - cached);
    }

    @PostMapping("/api/documents/{id}/discrepancies")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Long> start(@PathVariable long id) {
        var doc = secondary(id);
        if (!"READY".equals(doc.status())) throw ApiException.conflict("SLIDES_NOT_READY", Messages.SLIDES_NOT_READY);
        boolean mainReady = documents.findMain(doc.courseId())
                .map(d -> vn.ontap.document.FeatureRules.isUsable(d.status())).orElse(false);
        if (!mainReady) throw ApiException.conflict("NO_DOCUMENT", Messages.DISCREPANCY_NO_DOCUMENT);
        jobs.latest(id, JobRepository.DISCREPANCY).filter(j -> "PENDING".equals(j.status()) || "RUNNING".equals(j.status()))
                .ifPresent(j -> { throw ApiException.conflict("DISCREPANCY_RUNNING", Messages.DISCREPANCY_RUNNING); });
        long jobId = jobs.insert(id, JobRepository.DISCREPANCY);
        jobService.submit(jobId);
        return Map.of("jobId", jobId);
    }

    @GetMapping("/api/documents/{id}/discrepancies")
    public View list(@PathVariable long id, @RequestParam(required = false) String label) {
        if (label != null && !label.isBlank() && !LABELS.contains(label)) {
            throw ApiException.badRequest("INVALID_LABEL", Messages.INVALID_LABEL);
        }
        var doc = secondary(id);
        var job = jobs.latest(id, JobRepository.DISCREPANCY).orElse(null);
        String status = job == null ? "NONE" : switch (job.status()) {
            case "DONE" -> "DONE";
            case "FAILED" -> "FAILED";
            default -> "RUNNING";
        };
        List<DiscrepancyRepository.Item> all = "RUNNING".equals(status) ? List.of() : claims.list(id);
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String l : List.of("CONFLICT", "NOT_FOUND", "CONSISTENT")) counts.put(l, 0);
        int pending = 0;
        for (var i : all) {
            counts.merge(i.label(), 1, Integer::sum);
            if (!"CONSISTENT".equals(i.label()) && "PENDING".equals(i.status())) pending++;
        }
        counts.put("pending", pending);
        List<DiscrepancyRepository.Item> items = label == null || label.isBlank() ? all
                : all.stream().filter(i -> i.label().equals(label)).toList();
        return new View(doc.id(), doc.filename(), status, job == null ? null : job.id(), job == null ? 0 : job.progress(),
                job == null ? null : job.error(), counts, items,
                "RUNNING".equals(status) ? null : claims.indexCoverage(id));
    }

    @PatchMapping("/api/discrepancies/{id}")
    public DiscrepancyRepository.Item decide(@PathVariable long id, @RequestBody Decision d) {
        String status = d == null ? null : d.status();
        String follow = d == null ? null : d.follow();
        boolean ok = "REJECTED".equals(status) || "PENDING".equals(status)
                || ("CONFIRMED".equals(status) && ("BOOK".equals(follow) || "SLIDE".equals(follow)));
        if (!ok) throw ApiException.badRequest("INVALID_STATUS", Messages.INVALID_STATUS);
        if (!claims.update(id, status, "CONFIRMED".equals(status) ? follow : null)) {
            throw ApiException.notFound("CLAIM_NOT_FOUND", Messages.CLAIM_NOT_FOUND);
        }
        return claims.find(id).orElseThrow();
    }

    private DocumentRepository.DocumentRow secondary(long id) {
        var doc = documents.findById(id)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        if (!"SECONDARY".equals(doc.role())) throw ApiException.conflict("NOT_SECONDARY", Messages.NOT_SECONDARY);
        return doc;
    }
}
