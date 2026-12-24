package ma.ensak.smartcampus.service;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * SC-45 : publié quand une réservation est confirmée. Contient déjà tout ce que
 * l'e-mail doit afficher, pour ne pas relire la base après la fin de la transaction.
 */
public record BookingConfirmedEvent(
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