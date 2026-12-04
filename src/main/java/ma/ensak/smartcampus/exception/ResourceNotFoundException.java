package ma.ensak.smartcampus.exception;

/** Salle ou réservation introuvable -> 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
