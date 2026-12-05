package ma.ensak.smartcampus.exception;

/** Action interdite sur une réservation (pas la sienne, type de salle non autorisé) -> 403. */
public class BookingForbiddenException extends RuntimeException {

    public BookingForbiddenException(String message) {
        super(message);
    }
}
