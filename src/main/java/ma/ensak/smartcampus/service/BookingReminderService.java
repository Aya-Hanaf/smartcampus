package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.NotificationType;
import ma.ensak.smartcampus.repository.BookingReminderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * SC-46 : envoie un rappel une heure avant le début de chaque réservation confirmée.
 * - une seule fois : reminderSentAt est rempli après l'envoi ;
 * - jamais pour une réservation annulée (seul le statut CONFIRMED est recherché) ;
 * - jamais si l'utilisateur a désactivé les rappels ;
 * - si l'envoi échoue, reminderSentAt reste vide : le rappel est retenté au passage suivant.
 * SC-64 : chaque rappel envoyé crée aussi une notification dans l'application.
 */
@Service
public class BookingReminderService {

    public static final Duration REMINDER_BEFORE = Duration.ofHours(1);

    private static final Logger log = LoggerFactory.getLogger(BookingReminderService.class);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingReminderRepository bookingReminderRepository;
    private final BookingNotifier notifier;
    private final NotificationService notificationService;   // SC-64
    private final String frontendUrl;

    public BookingReminderService(BookingReminderRepository bookingReminderRepository,
                                  BookingNotifier notifier,
                                  NotificationService notificationService,
                                  @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.bookingReminderRepository = bookingReminderRepository;
        this.notifier = notifier;
        this.notificationService = notificationService;
        this.frontendUrl = frontendUrl;
    }

    /** Renvoie le nombre de rappels envoyés pendant ce passage. */
    @Transactional
    public int sendDueReminders() {
        LocalDateTime now = LocalDateTime.now();
        List<Booking> due = bookingReminderRepository.findDueForReminder(
                BookingStatus.CONFIRMED, now, now.plus(REMINDER_BEFORE));

        int sent = 0;
        for (Booking booking : due) {
            try {
                BookingReminder reminder = toReminder(booking);
                notifier.sendBookingReminder(reminder);
                booking.setReminderSentAt(now);   // enregistré à la fin de la transaction
                // SC-64 : créée seulement quand le rappel est parti, donc une seule fois
                notificationService.notify(reminder.email(), NotificationType.BOOKING_REMINDER,
                        "Rappel : votre réservation commence bientôt",
                        "%s (%s), de %s à %s.".formatted(reminder.roomName(), reminder.buildingName(),
                                reminder.start().format(TIME), reminder.end().format(TIME)),
                        reminder.bookingId());
                sent++;
            } catch (RuntimeException e) {
                log.warn("Échec du rappel de la réservation {} : {} (nouvel essai au prochain passage)",
                        booking.getId(), e.getMessage());
            }
        }
        if (sent > 0) {
            log.info("{} rappel(s) de réservation envoyé(s)", sent);
        }
        return sent;
    }

    private BookingReminder toReminder(Booking booking) {
        return new BookingReminder(
                booking.getId(),
                booking.getUser().getEmail(),
                booking.getUser().getFullName(),
                booking.getRoom().getName(),
                booking.getRoom().getBuilding().getName(),
                booking.getStartTime().toLocalDate(),
                booking.getStartTime().toLocalTime(),
                booking.getEndTime().toLocalTime(),
                frontendUrl + "/my-bookings?cancel=" + booking.getId());
    }
}