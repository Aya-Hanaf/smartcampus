package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * SC-45 / SC-47 : envoie les e-mails de réservation APRÈS la validation de la transaction.
 * - AFTER_COMMIT : la modification est déjà en base, un échec d'envoi ne peut pas l'annuler ;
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

    /** SC-45 */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBookingConfirmed(BookingConfirmedEvent booking) {
        sendWithRetries("de confirmation", booking.bookingId(), booking.email(),
                () -> notifier.sendBookingConfirmation(booking));
    }

    /** SC-47 */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAdminCancellation(AdminCancellationNotice notice) {
        sendWithRetries("d'annulation par l'administration", notice.bookingId(), notice.email(),
                () -> notifier.sendAdminCancellation(notice));
    }

    private void sendWithRetries(String kind, Long bookingId, String email, Runnable send) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                send.run();
                log.info("E-mail {} de la réservation {} envoyé à {}", kind, bookingId, email);
                return;
            } catch (RuntimeException e) {
                log.warn("Échec de l'envoi de l'e-mail {} de la réservation {} (tentative {}/{}) : {}",
                        kind, bookingId, attempt, MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    pause(retryDelayMs * attempt);
                }
            }
        }
        log.error("E-mail {} de la réservation {} non envoyé après {} tentatives", kind, bookingId, MAX_ATTEMPTS);
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}