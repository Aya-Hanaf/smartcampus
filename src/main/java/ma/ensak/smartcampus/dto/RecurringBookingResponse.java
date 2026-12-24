package ma.ensak.smartcampus.dto;

import java.util.List;

/** SC-40 : séances créées et semaines ignorées (en conflit). */
public record RecurringBookingResponse(
        String seriesId,
        List<BookingResponse> created,
        List<RecurringOccurrence> skipped
) {
}
