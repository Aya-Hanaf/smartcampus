package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-events")
public class AdminAuditController {
    private final AuditEventRepository auditEvents;

    public AdminAuditController(AuditEventRepository auditEvents) {
        this.auditEvents = auditEvents;
    }

    @GetMapping
    public AuditPage list(@RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "25") int size,
                          @RequestParam(required = false) String type) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new InvalidRequestException("Page ou taille de page invalide (1 à 100 événements).");
        }
        if (type != null && !type.matches("[A-Z][A-Z0-9_]{0,63}")) {
            throw new InvalidRequestException("Type d’événement invalide.");
        }
        var result = auditEvents.findSecurityEvents(type, PageRequest.of(page, size));
        LocalDateTime now = LocalDateTime.now();
        return new AuditPage(result.getContent().stream().map(event -> AuditEntry.from(event, now)).toList(),
                result.hasNext());
    }

    public record AuditPage(List<AuditEntry> events, boolean hasNext) {}

    public record AuditEntry(Long id, String type, LocalDateTime at, String details,
                             Long userId, String userFullName, String userEmail, boolean userLocked) {
        static AuditEntry from(AuditEvent event, LocalDateTime now) {
            var user = event.getUser();
            return new AuditEntry(event.getId(), event.getType(), event.getAt(), event.getDetails(),
                    user == null ? null : user.getId(),
                    user == null ? null : user.getFullName(),
                    user == null ? null : user.getEmail(),
                    user != null && user.isLockedAt(now));
        }
    }
}
