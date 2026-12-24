package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;

/** SC-46 : préférences de notification de l'utilisateur (GET/PUT /api/users/me/preferences). */
public record NotificationPreferences(
        @NotNull Boolean bookingReminders
) {
}