package ma.ensak.smartcampus.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * SC-46 : vérifie chaque minute (par défaut) s'il y a des rappels à envoyer.
 * Désactivable avec app.reminders.enabled=false (utilisé dans les tests).
 */
@Component
@ConditionalOnProperty(name = "app.reminders.enabled", havingValue = "true", matchIfMissing = true)
public class BookingReminderScheduler {

    private final BookingReminderService bookingReminderService;

    public BookingReminderScheduler(BookingReminderService bookingReminderService) {
        this.bookingReminderService = bookingReminderService;
    }

    @Scheduled(fixedDelayString = "${app.reminders.check-interval-ms:60000}")
    public void sendDueReminders() {
        bookingReminderService.sendDueReminders();
    }
}