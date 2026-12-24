package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.TooManyLoginAttemptsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires de SC-66 : fenêtre d'une minute, avec une horloge contrôlée. */
class LoginRateLimiterTest {

    private static final String IP = "203.0.113.10";

    private MutableClock clock;
    private LoginRateLimiter limiter;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-22T10:00:00Z"));
        limiter = new LoginRateLimiter(clock);
    }

    private void attempt(int times) {
        for (int i = 0; i < times; i++) {
            limiter.checkAndRecord(IP);
        }
    }

    @Test
    void tenAttemptsWithinOneMinuteAreAllowed() {
        assertThatCode(() -> attempt(LoginRateLimiter.MAX_ATTEMPTS)).doesNotThrowAnyException();
    }

    @Test
    void eleventhAttemptIsRejectedWithRetryAfter() {
        attempt(LoginRateLimiter.MAX_ATTEMPTS);
        clock.advance(Duration.ofSeconds(20));

        assertThatThrownBy(() -> limiter.checkAndRecord(IP))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .hasMessage(TooManyLoginAttemptsException.MESSAGE)
                .satisfies(ex -> assertThat(((TooManyLoginAttemptsException) ex).getRetryAfterSeconds())
                        .isEqualTo(40));
    }

    // Critère 2 : le compteur repart à zéro après une minute
    @Test
    void counterResetsAfterOneMinute() {
        attempt(LoginRateLimiter.MAX_ATTEMPTS);
        assertThatThrownBy(() -> limiter.checkAndRecord(IP))
                .isInstanceOf(TooManyLoginAttemptsException.class);

        clock.advance(LoginRateLimiter.WINDOW);

        assertThatCode(() -> attempt(LoginRateLimiter.MAX_ATTEMPTS)).doesNotThrowAnyException();
    }

    @Test
    void differentIpsHaveSeparateCounters() {
        attempt(LoginRateLimiter.MAX_ATTEMPTS);

        assertThatCode(() -> limiter.checkAndRecord("203.0.113.20")).doesNotThrowAnyException();
    }

    /** Horloge dont on peut avancer l'heure à la main. */
    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}