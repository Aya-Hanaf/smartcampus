package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * SC-45 : envoie l'e-mail de confirmation APRÈS l'enregistrement de la réservation.
 * - AFTER_COMMIT : la réservation est déjà en base, un échec d'envoi ne peut pas l'annuler ;
 * - @Async : l'envoi se fait en arrière-plan, la requête HTTP n'attend pas ;
 * - en cas d'échec : journalisé, puis retenté (3 tentatives au total, délai croissant).
 */
@Component
public class BookingConfirmationListener {

    public static final int MAX_ATTEMPTS = 3;

    private static final Logger log = LoggerFactory.getLogger(BookingConfirmationListener.class);

    private final BookingNotifier notifier;
    private final long retryDelayMs;

    public BookingConfirmationListener(BookingNotifier notifier,
                                       @Value("${app.mail.retry-delay-ms:2000}") long retryDelayMs) {
        this.notifier = notifier;
        this.retryDelayMs = retryDelayMs;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingConfirmed(BookingConfirmedEvent booking) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                notifier.sendBookingConfirmation(booking);
                log.info("E-mail de confirmation de la réservation {} envoyé à {}", booking.bookingId(), booking.email());
                return;
            } catch (RuntimeException e) {
                log.warn("Échec de l'envoi de l'e-mail de la réservation {} (tentative {}/{}) : {}",
                        booking.bookingId(), attempt, MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    pause(retryDelayMs * attempt);
                }
            }
        }
        log.error("E-mail de confirmation de la réservation {} non envoyé après {} tentatives (la réservation reste valide)",
                booking.bookingId(), MAX_ATTEMPTS);
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}