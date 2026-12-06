package vn.ontap.studypath;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.align.AlignmentRepository;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.course.CourseRepository;
import vn.ontap.course.ReadingList;
import vn.ontap.course.ReadingListRepository;
import vn.ontap.document.DocumentRepository;
import vn.ontap.job.JobRepository;
import vn.ontap.studypath.StudyPathService.Item;
import vn.ontap.studypath.StudyPathService.Path;
import vn.ontap.studypath.StudyPathService.SlideTop;

import java.util.List;

/** US-14: lộ trình ôn của một bộ slide (S-14-1..3, E, L, X, B) — chỉ đọc kết quả đã lưu, không gọi mô hình. */
@RestController
public class StudyPathController {

    public record StudyPathView(long courseId, long documentId, String filename, String status, String readingList,
                                List<Item> items, List<Item> outside, List<Integer> notInBook) {}

    public record DoneRequest(Boolean done) {}

    public record DoneView(long sectionId, boolean done) {}

    private final CourseRepository courses;
    private final DocumentRepository documents;
    private final JobRepository jobs;
    private final AlignmentRepository alignments;
    private final ReadingListRepository readingLists;
    private final StudyPathRepository repo;

    public StudyPathController(CourseRepository courses, DocumentRepository documents, JobRepository jobs,
                               AlignmentRepository alignments, ReadingListRepository readingLists, StudyPathRepository repo) {
        this.courses = courses;
        this.documents = documents;
        this.jobs = jobs;
        this.alignments = alignments;
        this.readingLists = readingLists;
        this.repo = repo;
    }

    @GetMapping("/api/courses/{courseId}/study-path")
    public StudyPathView get(@PathVariable long courseId, @RequestParam(required = false) Long deck) {
        requireCourse(courseId);
        if (deck == null) throw ApiException.badRequest("DECK_REQUIRED", Messages.DECK_REQUIRED);
        var doc = documents.findById(deck).filter(d -> d.courseId() == courseId)
                .orElseThrow(() -> ApiException.notFound("DOCUMENT_NOT_FOUND", Messages.DOCUMENT_NOT_FOUND));
        if (!"SECONDARY".equals(doc.role())) throw ApiException.conflict("NOT_SECONDARY", Messages.NOT_SECONDARY);
        ReadingList list = readingLists.find(courseId);
        var job = jobs.latest(deck, JobRepository.ALIGN).orElse(null);
        String status = job == null ? "NONE" : switch (job.status()) {
            case "DONE" -> "DONE";
            case "FAILED" -> "FAILED";
            default -> "RUNNING";
        };
        var main = documents.findMain(courseId).orElse(null);
        if (!"DONE".equals(status) || main == null) {
            return new StudyPathView(courseId, deck, doc.filename(), status, list.text(), List.of(), List.of(), List.of());
        }
        List<SlideTop> tops = alignments.load(deck, AlignmentRepository.HYBRID).stream()
                .map(r -> new SlideTop(r.number(), r.content(), r.notInBook(),
                        r.suggestions().isEmpty() ? null : r.suggestions().get(0).sectionId()))
                .toList();
        Path p = StudyPathService.build(repo.toc(main.id()), tops, repo.conflicts(deck), repo.done(courseId),
                list::contains, list.isEmpty());
        return new StudyPathView(courseId, deck, doc.filename(), status, list.text(), p.items(), p.outside(), p.notInBook());
    }

    @PatchMapping("/api/courses/{courseId}/study-path/{sectionId}")
    public DoneView setDone(@PathVariable long courseId, @PathVariable long sectionId, @RequestBody DoneRequest body) {
        requireCourse(courseId);
        if (!repo.sectionInCourse(courseId, sectionId)) {
            throw ApiException.notFound("SECTION_NOT_FOUND", Messages.SECTION_NOT_FOUND);
        }
        if (body == null || body.done() == null) throw ApiException.badRequest("INVALID_DONE", Messages.INVALID_DONE);
        repo.setDone(courseId, sectionId, body.done());
        return new DoneView(sectionId, body.done());
    }

    private void requireCourse(long courseId) {
        if (courses.findById(courseId).isEmpty()) throw ApiException.notFound("COURSE_NOT_FOUND", Messages.COURSE_NOT_FOUND);
    }
}
