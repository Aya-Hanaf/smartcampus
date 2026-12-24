package ma.ensak.smartcampus.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** SC-47 : contenu de l'e-mail envoyé quand l'administration annule ou refuse une réservation. */
public record AdminCancellationNotice(
        Long bookingId,
        String email,
        String fullName,
        String roomName,
        String buildingName,
        LocalDate date,
        LocalTime start,
        LocalTime end,
        Decision decision,
        String reason,
        List<AlternativeRoom> alternatives,
        String searchLink
) {

    /** Annulation d'une réservation confirmée, ou refus d'une demande en attente (SC-43). */
    public enum Decision { CANCELLED, REFUSED }
}