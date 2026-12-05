package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Corps de POST /api/auth/forgot-password (SC-31). */
public record ForgotPasswordRequest(@NotBlank @Email String email) {
}