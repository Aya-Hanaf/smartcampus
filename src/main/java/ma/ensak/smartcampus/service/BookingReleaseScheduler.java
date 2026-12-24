package ma.ensak.smartcampus.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * SC-62 : vérifie chaque minute (par défaut) les réservations à libérer.
 * Désactivable avec app.bookings.auto-release.enabled=false (utilisé dans les tests).
 */
@Component
@ConditionalOnProperty(name = "app.bookings.auto-release.enabled", havingValue = "true", matchIfMissing = true)
public class BookingReleaseScheduler {

    private final BookingReleaseService bookingReleaseService;

    public BookingReleaseScheduler(BookingReleaseService bookingReleaseService) {
        this.bookingReleaseService = bookingReleaseService;
    }

    @Scheduled(fixedDelayString = "${app.bookings.auto-release.check-interval-ms:60000}")
    public void releaseNoShows() {
        bookingReleaseService.releaseNoShows();
    }
}
