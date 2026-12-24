package ma.ensak.smartcampus.service;

/** SC-45 : envoie l'e-mail de confirmation d'une réservation (ou l'écrit dans les logs si l'envoi est désactivé). */
public interface BookingNotifier {

    /** Lève une exception si l'envoi échoue : c'est l'écouteur qui décide de retenter. */
    void sendBookingConfirmation(BookingConfirmedEvent booking);
}