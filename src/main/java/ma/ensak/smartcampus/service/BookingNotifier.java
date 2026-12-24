package ma.ensak.smartcampus.service;

/** Envoie les e-mails liés aux réservations (ou les écrit dans les logs si l'envoi est désactivé). */
public interface BookingNotifier {

    /** SC-45 : réservation confirmée. Lève une exception si l'envoi échoue : l'écouteur retente. */
    void sendBookingConfirmation(BookingConfirmedEvent booking);

    /** SC-46 : rappel une heure avant le début. Lève une exception si l'envoi échoue : retenté au passage suivant. */
    void sendBookingReminder(BookingReminder reminder);

    /** SC-47 : réservation annulée ou refusée par l'administration. Lève une exception si l'envoi échoue. */
    void sendAdminCancellation(AdminCancellationNotice notice);
}