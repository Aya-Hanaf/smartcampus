package ma.ensak.smartcampus.exception;

/** Créneau ou demande invalide (horaires, dimanche, passé, quota...) -> 400. */
public class InvalidBookingException extends RuntimeException {

    public InvalidBookingException(String message) {
        super(message);
    }
}
