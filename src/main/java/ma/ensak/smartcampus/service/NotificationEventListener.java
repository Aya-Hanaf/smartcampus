package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.model.NotificationType;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

/**
 * SC-64 : crée une notification pour chaque événement qui envoie un e-mail.
 * @EventListener (synchrone) : la notification est enregistrée dans la MÊME transaction que l'événement,
 * même si l'e-mail échoue ensuite. Si la réservation est annulée (rollback), la notification l'est aussi.
 */
@Component
public class NotificationEventListener {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final NotificationService notificationService;

    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** SC-45 */
    @EventListener
    public void onBookingConfirmed(BookingConfirmedEvent booking) {
        notificationService.notify(booking.email(), NotificationType.BOOKING_CONFIRMED,
                "Réservation confirmée",
                "%s (%s), le %s de %s à %s.".formatted(booking.roomName(), booking.buildingName(),
                        booking.date().format(DATE), booking.start().format(TIME), booking.end().format(TIME)),
                booking.bookingId());
    }

    /** SC-47 */
    @EventListener
    public void onAdminCancellation(AdminCancellationNotice notice) {
        boolean refused = notice.decision() == AdminCancellationNotice.Decision.REFUSED;
        notificationService.notify(notice.email(),
                refused ? NotificationType.BOOKING_REFUSED_BY_ADMIN : NotificationType.BOOKING_CANCELLED_BY_ADMIN,
                refused ? "Demande de réservation refusée" : "Réservation annulée par l'administration",
                "%s (%s), le %s de %s à %s. Motif : %s".formatted(notice.roomName(), notice.buildingName(),
                        notice.date().format(DATE), notice.start().format(TIME), notice.end().format(TIME),
                        notice.reason()),
                notice.bookingId());
    }
}