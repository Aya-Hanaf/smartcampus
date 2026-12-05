package ma.ensak.smartcampus.exception;

/** SC-37 : la salle est déjà réservée sur ce créneau -> 409. */
public class BookingConflictException extends RuntimeException {

    public BookingConflictException() {
        super("Cette salle est déjà réservée sur ce créneau. Choisissez un autre horaire ou une autre salle.");
    }
}
