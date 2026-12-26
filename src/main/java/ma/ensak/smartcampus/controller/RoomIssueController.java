package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.ensak.smartcampus.model.RoomIssue.Status;
import ma.ensak.smartcampus.service.RoomIssueService;
import ma.ensak.smartcampus.service.RoomIssueService.AdminIssue;
import ma.ensak.smartcampus.service.RoomIssueService.IssuePage;
import ma.ensak.smartcampus.service.RoomIssueService.IssueSummary;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RoomIssueController {
    private final RoomIssueService issues;

    public RoomIssueController(RoomIssueService issues) {
        this.issues = issues;
    }

    @PostMapping("/rooms/{roomId}/issues")
    @ResponseStatus(HttpStatus.CREATED)
    public IssueSummary report(@PathVariable Long roomId, @Valid @RequestBody ReportRequest request,
                               @AuthenticationPrincipal UserDetails author) {
        return issues.report(roomId, author.getUsername(), request.description());
    }

    @GetMapping("/rooms/{roomId}/issues")
    public List<IssueSummary> unresolved(@PathVariable Long roomId) {
        return issues.unresolved(roomId);
    }

    @GetMapping("/admin/issues")
    public IssuePage list(@RequestParam(defaultValue = "0") int page) {
        return issues.list(page);
    }

    @PatchMapping("/admin/issues/{issueId}")
    public AdminIssue updateStatus(@PathVariable Long issueId, @Valid @RequestBody StatusRequest request) {
        return issues.updateStatus(issueId, request.status());
    }

    public record ReportRequest(@NotBlank @Size(max = 500) String description) {}
    public record StatusRequest(@NotNull Status status) {}
}
