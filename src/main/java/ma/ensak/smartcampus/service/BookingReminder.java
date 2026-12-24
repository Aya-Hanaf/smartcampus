package ma.ensak.smartcampus.service;

import java.time.LocalDate;
import java.time.LocalTime;

/** SC-46 : contenu du rappel envoyé une heure avant le début d'une réservation. */
public record BookingReminder(
        Long bookingId,
        String email,
        String fullName,
        String roomName,
        String buildingName,
        LocalDate date,
        LocalTime start,
        LocalTime end,
        String cancelLink
) {
}