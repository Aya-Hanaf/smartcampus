package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** SC-39 : corps de PUT /api/bookings/{id}, ex. {"start": "2026-12-08T14:00", "end": "2026-12-08T16:00"} */
public record RescheduleRequest(
        @NotNull LocalDateTime start,
        @NotNull LocalDateTime end
) {
}
