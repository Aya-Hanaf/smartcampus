package ma.ensak.smartcampus.exception;

/** SC-66 : trop de tentatives de connexion depuis la même adresse IP -> 429. */
public class TooManyLoginAttemptsException extends RuntimeException {

    public static final String MESSAGE =
            "Trop de tentatives de connexion depuis cette adresse. Réessayez dans une minute.";

    private final long retryAfterSeconds;

    public TooManyLoginAttemptsException(long retryAfterSeconds) {
        super(MESSAGE);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}