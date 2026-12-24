package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corps de PUT /api/users/me (SC-54). Seul le nom complet est modifiable :
 * il n'y a volontairement ni "email" ni "role", ils sont ignorés s'ils sont envoyés.
 */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String fullName
) {
}