package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.NotificationType;
import ma.ensak.smartcampus.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * SC-62 (règle de gestion 6) : une réservation confirmée dont la présence n'a pas été confirmée
 * 15 minutes après le début passe en RELEASED. La salle redevient libre (RELEASED ne bloque plus le créneau)
 * et l'auteur reçoit une notification dans l'application.
 */
@Service
public class BookingReleaseService {

    public static final Duration GRACE_PERIOD = Duration.ofMinutes(15);

    private static final Logger log = LoggerFactory.getLogger(BookingReleaseService.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;

    public BookingReleaseService(BookingRepository bookingRepository, NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.notificationService = notificationService;
    }

    /** Renvoie le nombre de réservations libérées pendant ce passage. */
    @Transactional
    public int releaseNoShows() {
        LocalDateTime now = LocalDateTime.now();
        List<Booking> noShows = bookingRepository.findNoShows(now.minus(GRACE_PERIOD), now);
        for (Booking booking : noShows) {
            booking.setStatus(BookingStatus.RELEASED);
            notificationService.notify(booking.getUser().getEmail(), NotificationType.BOOKING_RELEASED,
                    "Salle libérée",
                    "Présence non confirmée : votre réservation de %s (%s) à %s a été libérée pour les autres.".formatted(
                            booking.getRoom().getName(), booking.getRoom().getBuilding().getName(),
                            booking.getStartTime().format(TIME)),
                    booking.getId());
        }
        if (!noShows.isEmpty()) {
            log.info("{} réservation(s) libérée(s) faute de confirmation de présence", noShows.size());
        }
        return noShows.size();
    }
}
