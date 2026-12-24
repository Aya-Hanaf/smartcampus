package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * SC-40 : même créneau chaque semaine, du jour de firstDate jusqu'à untilDate (incluse).
 * Ex. {"roomId": 2, "firstDate": "2027-02-01", "untilDate": "2027-05-31", "startTime": "10:00", "endTime": "12:00"}
 */
public record RecurringBookingRequest(
        @NotNull Long roomId,
        @NotNull LocalDate firstDate,
        @NotNull LocalDate untilDate,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime
) {
}
