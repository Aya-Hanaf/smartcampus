package ma.ensak.smartcampus.dto;

import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;

import java.time.LocalDateTime;

/** Réservation renvoyée au frontend (jamais l'entité JPA directement). */
public record BookingResponse(
        Long id,
        Long roomId,
        String roomName,
        String buildingName,
        LocalDateTime start,
        LocalDateTime end,
        BookingStatus status
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getRoom().getId(),
                booking.getRoom().getName(),
                booking.getRoom().getBuilding().getName(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getStatus());
    }
}
