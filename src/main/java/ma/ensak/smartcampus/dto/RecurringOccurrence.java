package ma.ensak.smartcampus.dto;

import java.time.LocalDate;

/** SC-40 : une semaine de la série, libre ou non (avec la raison). */
public record RecurringOccurrence(LocalDate date, boolean available, String reason) {

    public static RecurringOccurrence free(LocalDate date) {
        return new RecurringOccurrence(date, true, null);
    }

    public static RecurringOccurrence blocked(LocalDate date, String reason) {
        return new RecurringOccurrence(date, false, reason);
    }
}
