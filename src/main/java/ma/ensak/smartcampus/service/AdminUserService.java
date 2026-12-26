package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.AdminUserResponse;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminUserService {
    private final UserRepository users;

    public AdminUserService(UserRepository users) {
        this.users = users;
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
}
