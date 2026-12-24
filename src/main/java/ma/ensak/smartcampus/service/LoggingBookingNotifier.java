package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * SC-45 / SC-46 / SC-47 : utilisé quand l'envoi d'e-mails est désactivé (app.mail.enabled=false, par défaut) :
 * les e-mails sont écrits dans les logs. Sert pour les tests, sur Jenkins et avec mvn spring-boot:run.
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

    @Override
    public void sendBookingReminder(BookingReminder reminder) {
        log.warn("[envoi d'e-mails désactivé] Rappel de la réservation {} pour {} : {} ({}), le {} de {} à {}. Annulation : {}",
                reminder.bookingId(), reminder.email(), reminder.roomName(), reminder.buildingName(),
                reminder.date(), reminder.start(), reminder.end(), reminder.cancelLink());
    }

    @Override
    public void sendAdminCancellation(AdminCancellationNotice notice) {
        log.warn("[envoi d'e-mails désactivé] Réservation {} {} par l'administration pour {} : {} ({}), le {} de {} à {}. "
                        + "Motif : {}. Salles proposées : {}",
                notice.bookingId(), notice.decision(), notice.email(), notice.roomName(), notice.buildingName(),
                notice.date(), notice.start(), notice.end(), notice.reason(),
                notice.alternatives().stream().map(AlternativeRoom::name).toList());
    }
}