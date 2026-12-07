package vn.ontap.job;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService service;

    public JobController(JobService service) { this.service = service; }

    @GetMapping("/{id}")
    public JobRepository.JobView get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobRepository.JobView retry(@PathVariable long id) {
        return service.retry(id);
    }

    /** "Chạy tiếp ngay" (S-24-18). */
    @PostMapping("/{id}/resume")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public JobRepository.JobView resume(@PathVariable long id) {
        return service.resume(id);
    }
}
