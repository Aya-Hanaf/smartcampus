package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.AdminUserResponse;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminUserService {
    private final UserRepository users;
    private final AuditEventRepository auditEvents;

    public AdminUserService(UserRepository users, AuditEventRepository auditEvents) {
        this.users = users;
        this.auditEvents = auditEvents;
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> list() {
        return users.findAllByOrderByFullNameAscIdAsc().stream()
                .map(AdminUserResponse::from)
                .toList();
    }

    @Transactional
    public AdminUserResponse changeStatus(Long id, boolean active, String adminEmail) {
        User user = users.findByIdForUpdate(id).orElseThrow(UserNotFoundException::new);
        if (!active && user.getEmail().equalsIgnoreCase(adminEmail)) {
            throw new InvalidRequestException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        if (user.isActive() != active) {
            user.setActive(active);
            if (!active) {
                user.invalidateTokens();
            }
        }
        return AdminUserResponse.from(user);
    }

    @Transactional
    public void unlock(Long id, String adminEmail) {
        User user = users.findByIdForUpdate(id).orElseThrow(UserNotFoundException::new);
        if (user.getFailedLogins() == 0 && user.getLockedUntil() == null) {
            return;
        }

        user.setFailedLogins(0);
        user.setLockedUntil(null);
        auditEvents.save(new AuditEvent(user, AuditEventType.ACCOUNT_UNLOCKED,
                "Compte " + user.getEmail() + " déverrouillé par " + adminEmail));
    }
}
