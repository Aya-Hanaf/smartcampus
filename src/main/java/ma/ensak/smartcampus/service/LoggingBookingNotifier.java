package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * SC-45 : utilisé quand l'envoi d'e-mails est désactivé (app.mail.enabled=false, par défaut) :
 * la confirmation est écrite dans les logs. Sert pour les tests, sur Jenkins et avec mvn spring-boot:run.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingBookingNotifier implements BookingNotifier {

    private static final Logger log = LoggerFactory.getLogger(LoggingBookingNotifier.class);

    @Override
    public void sendBookingConfirmation(BookingConfirmedEvent booking) {
        log.warn("[envoi d'e-mails désactivé] Réservation {} confirmée pour {} : {} ({}), le {} de {} à {}. Annulation : {}",
                booking.bookingId(), booking.email(), booking.roomName(), booking.buildingName(),
                booking.date(), booking.start(), booking.end(), booking.cancelLink());
    }
}