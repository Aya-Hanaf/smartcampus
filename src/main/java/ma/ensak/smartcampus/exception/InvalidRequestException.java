package ma.ensak.smartcampus.exception;

/** Demande refusée par une règle métier (e-mail hors de l'école, mot de passe trop faible, lien expiré…) : 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}