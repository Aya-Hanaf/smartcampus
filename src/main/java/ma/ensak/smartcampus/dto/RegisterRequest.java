package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/auth/register (SC-30). Aucun champ "role" : un compte créé ici est toujours STUDENT. */
public record RegisterRequest(
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        // BCrypt ne prend en compte que les 72 premiers octets d'un mot de passe
        @NotBlank @Size(min = 8, max = 72) String password
) {
}