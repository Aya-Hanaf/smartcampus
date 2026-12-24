package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.TooManyLoginAttemptsException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SC-66 : limite les tentatives de connexion par adresse IP (10 par minute).
 * Complète le verrouillage par compte (SC-13) : une même adresse ne peut pas
 * essayer des mots de passe en masse, même sur des comptes différents.
 * Fenêtre fixe d'une minute, gardée en mémoire (une seule instance de l'API).
 */
@Component
public class LoginRateLimiter {

    public static final int MAX_ATTEMPTS = 10;
    public static final Duration WINDOW = Duration.ofMinutes(1);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public LoginRateLimiter() {
        this(Clock.systemUTC());
    }

    /** Utilisé par les tests pour contrôler l'heure. */
    LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Compte une tentative pour cette adresse ; lève une exception au-delà de la limite. */
    public void checkAndRecord(String ip) {
        Instant now = clock.instant();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> window.isExpired(now));
        }

        Window window = windows.compute(ip, (key, current) ->
                current == null || current.isExpired(now) ? new Window(now, 1) : current.increment());

        if (window.count() > MAX_ATTEMPTS) {
            long millisLeft = Duration.between(now, window.start().plus(WINDOW)).toMillis();
            long retryAfterSeconds = Math.max(1, (millisLeft + 999) / 1000);
            throw new TooManyLoginAttemptsException(retryAfterSeconds);
        }
    }

    /** Remet tous les compteurs à zéro (utilisé par les tests). */
    public void reset() {
        windows.clear();
    }

    private record Window(Instant start, int count) {

        boolean isExpired(Instant now) {
            return !now.isBefore(start.plus(WINDOW));
        }

        Window increment() {
            return new Window(start, count + 1);
        }
    }
}