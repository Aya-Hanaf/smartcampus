package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/auth/verify-email (SC-30) : le jeton du lien de confirmation. */
public record VerifyEmailRequest(@NotBlank @Size(max = 200) String token) {
}