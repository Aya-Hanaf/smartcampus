package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.RoomIssue;
import ma.ensak.smartcampus.model.RoomIssue.Status;
import ma.ensak.smartcampus.repository.RoomIssueRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class RoomIssueService {
    private static final int PAGE_SIZE = 25;
    private final RoomIssueRepository issues;
    private final RoomRepository rooms;
    private final UserRepository users;

    public RoomIssueService(RoomIssueRepository issues, RoomRepository rooms, UserRepository users) {
        this.issues = issues;
        this.rooms = rooms;
        this.users = users;
    }

    @Transactional
    public IssueSummary report(Long roomId, String email, String description) {
        var room = rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
        var author = users.findByEmailIgnoreCase(email).orElseThrow(UserNotFoundException::new);
        return IssueSummary.from(issues.save(new RoomIssue(room, author, description.strip(), LocalDateTime.now())));
    }

    @Transactional(readOnly = true)
    public List<IssueSummary> unresolved(Long roomId) {
        if (!rooms.existsById(roomId)) {
            throw new ResourceNotFoundException("Salle introuvable.");
        }
        return issues.findByRoomIdAndStatusNotOrderByCreatedAtDescIdDesc(roomId, Status.RESOLVED)
                .stream().map(IssueSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public IssuePage list(int page) {
        if (page < 0 || page > Integer.MAX_VALUE / PAGE_SIZE) {
            throw new InvalidRequestException("Numéro de page invalide.");
        }
        var result = issues.findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(page, PAGE_SIZE));
        return new IssuePage(result.getContent().stream().map(AdminIssue::from).toList(), result.hasNext());
    }

    @Transactional
    public AdminIssue updateStatus(Long issueId, Status status) {
        var issue = issues.findById(issueId)
                .orElseThrow(() -> new ResourceNotFoundException("Signalement introuvable."));
        issue.setStatus(status);
        return AdminIssue.from(issue);
    }

    public record IssueSummary(Long id, String description, LocalDateTime createdAt, Status status) {
        static IssueSummary from(RoomIssue issue) {
            return new IssueSummary(issue.getId(), issue.getDescription(), issue.getCreatedAt(), issue.getStatus());
        }
    }

    public record AdminIssue(IssueSummary issue, Long roomId, String roomName, String buildingName,
                             String authorName, String authorEmail) {
        static AdminIssue from(RoomIssue issue) {
            var room = issue.getRoom();
            var author = issue.getAuthor();
            return new AdminIssue(IssueSummary.from(issue), room.getId(), room.getName(),
                    room.getBuilding().getName(), author.getFullName(), author.getEmail());
        }
    }

    public record IssuePage(List<AdminIssue> issues, boolean hasNext) {}
}
