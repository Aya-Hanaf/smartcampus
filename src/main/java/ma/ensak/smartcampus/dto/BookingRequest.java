package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Corps de POST /api/bookings, ex. {"roomId": 3, "start": "2026-12-08T10:00", "end": "2026-12-08T12:00"} */
public record BookingRequest(
        @NotNull Long roomId,
        @NotNull LocalDateTime start,
        @NotNull LocalDateTime end
) {
}
