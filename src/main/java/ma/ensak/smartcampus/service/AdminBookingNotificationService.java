package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * SC-47 : prévient l'utilisateur quand l'administration annule ou refuse sa réservation.
 * À appeler depuis la route d'administration (annulation / refus, SC-43), APRÈS avoir changé le statut :
 *   adminBookingNotificationService.notifyCancelledByAdmin(bookingId, motif);
 *   adminBookingNotificationService.notifyRefusedByAdmin(bookingId, motif);
 * L'e-mail part après la validation de la transaction, en arrière-plan, avec 3 tentatives
 * (voir BookingConfirmationListener).
 */
@Service
public class AdminBookingNotificationService {

    public static final int MAX_ALTERNATIVES = 3;
    public static final String REASON_REQUIRED = "Le motif de l'annulation ou du refus est obligatoire.";

    private final BookingRepository bookingRepository;
    private final AlternativeRoomFinder alternativeRoomFinder;
    private final ApplicationEventPublisher eventPublisher;
    private final String frontendUrl;

    public AdminBookingNotificationService(BookingRepository bookingRepository,
                                           AlternativeRoomFinder alternativeRoomFinder,
                                           ApplicationEventPublisher eventPublisher,
                                           @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.bookingRepository = bookingRepository;
        this.alternativeRoomFinder = alternativeRoomFinder;
        this.eventPublisher = eventPublisher;
        this.frontendUrl = frontendUrl;
    }

    @Transactional
    public void notifyCancelledByAdmin(Long bookingId, String reason) {
        notifyUser(bookingId, reason, AdminCancellationNotice.Decision.CANCELLED);
    }

    @Transactional
    public void notifyRefusedByAdmin(Long bookingId, String reason) {
        notifyUser(bookingId, reason, AdminCancellationNotice.Decision.REFUSED);
    }

    private void notifyUser(Long bookingId, String reason, AdminCancellationNotice.Decision decision) {
        // Critère 1 : l'e-mail indique le motif, il est donc obligatoire
        if (reason == null || reason.isBlank()) {
            throw new InvalidRequestException(REASON_REQUIRED);
        }
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));
        Room room = booking.getRoom();

        // Critère 2 : jusqu'à trois salles libres équivalentes sur le même créneau
        List<AlternativeRoom> alternatives = alternativeRoomFinder.findAlternatives(
                room, booking.getStartTime(), booking.getEndTime(), MAX_ALTERNATIVES);

        eventPublisher.publishEvent(new AdminCancellationNotice(
                booking.getId(),
                booking.getUser().getEmail(),
                booking.getUser().getFullName(),
                room.getName(),
                room.getBuilding().getName(),
                booking.getStartTime().toLocalDate(),
                booking.getStartTime().toLocalTime(),
                booking.getEndTime().toLocalTime(),
                decision,
                reason.trim(),
                alternatives,
                frontendUrl + "/rooms"));
    }
}