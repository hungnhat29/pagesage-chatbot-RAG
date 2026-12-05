package vn.ontap.course;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;
import vn.ontap.document.DocumentRepository;
import vn.ontap.document.DocumentRepository.DocumentSummary;

import java.util.List;

/** US-01: tạo, liệt kê, xem môn học (S-01-1, S-01-E, S-01-B, S-01-X). */
@RestController
@RequestMapping("/api/courses")
public class CourseController {

    public static final int MAX_NAME = 200;

    public record CreateCourse(String name) {}

    public record CourseView(long id, String name, String createdAt, DocumentSummary mainDocument,
                             List<DocumentSummary> secondaryDocuments) {}

    private final CourseRepository courses;
    private final DocumentRepository documents;

    public CourseController(CourseRepository courses, DocumentRepository documents) {
        this.courses = courses;
        this.documents = documents;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CourseView create(@RequestBody CreateCourse req) {
        String name = req == null || req.name() == null ? "" : req.name().trim();
        if (name.isEmpty()) throw ApiException.badRequest("COURSE_NAME_REQUIRED", Messages.COURSE_NAME_REQUIRED);
        if (name.length() > MAX_NAME) throw ApiException.badRequest("COURSE_NAME_TOO_LONG", Messages.COURSE_NAME_TOO_LONG);
        return view(courses.insert(name));
    }

    @GetMapping
    public List<CourseView> list() {
        return courses.findAll().stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public CourseView get(@PathVariable long id) {
        return courses.findById(id).map(this::view).orElseThrow(CourseController::notFound);
    }

    public static ApiException notFound() {
        return ApiException.notFound("COURSE_NOT_FOUND", Messages.COURSE_NOT_FOUND);
    }

    private CourseView view(CourseRepository.CourseRow c) {
        return new CourseView(c.id(), c.name(), c.createdAt().toString(), documents.findMainSummary(c.id()).orElse(null),
                documents.findSecondarySummaries(c.id()));
    }
}
