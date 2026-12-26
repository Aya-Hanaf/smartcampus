package ma.ensak.smartcampus.dto;

import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;

public record AdminUserResponse(Long id, String email, String fullName, Role role, boolean active) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getRole(), user.isActive());
    }
}
