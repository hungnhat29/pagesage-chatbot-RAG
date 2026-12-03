package vn.ontap.course;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.ontap.common.ApiException;
import vn.ontap.common.Messages;


/** US-02: danh sách đọc của môn (S-02-6, S-02-E, S-02-X, S-02-B). */
@RestController
public class ReadingListController {

    public record ReadingListRequest(String text) {}

    private final CourseRepository courses;
    private final ReadingListRepository lists;

    public ReadingListController(CourseRepository courses, ReadingListRepository lists) {
        this.courses = courses;
        this.lists = lists;
    }

    @GetMapping("/api/courses/{id}/reading-list")
    public ReadingList get(@PathVariable long id) {
        if (!courses.exists(id)) throw CourseController.notFound();
        return lists.find(id);
    }

    @PutMapping("/api/courses/{id}/reading-list")
    public ReadingList put(@PathVariable long id, @RequestBody ReadingListRequest req) {
        if (!courses.exists(id)) throw CourseController.notFound();
        ReadingList parsed;
        try {
            parsed = ReadingList.parse(req == null ? "" : req.text());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("READING_LIST_INVALID", Messages.READING_LIST_INVALID);
        }
        lists.save(id, parsed);
        return parsed;
    }
}
