package ma.ensak.smartcampus.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThatCode;

/** SC-58 : le verrou des réservations existe aussi hors du profil dev (Docker, Kubernetes). */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:closure-gate;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=update",
        "app.jwt.secret=test-secret-test-secret-test-secret-test-secret"
})
@ActiveProfiles("autre")
class ClosureLockTest {

    @Autowired
    private ClosureLock closureLock;
    @Autowired
    private TransactionTemplate transactions;
    @Autowired
    @Qualifier("seedClosureGate")
    private ApplicationRunner seedClosureGate;

    @Test
    void bookingLockIsAvailableOutsideDevProfile() {
        assertThatCode(() -> transactions.executeWithoutResult(status -> closureLock.forBooking()))
                .doesNotThrowAnyException();
    }

    @Test
    void restartingDoesNotFailWhenTheRowAlreadyExists() {
        assertThatCode(() -> seedClosureGate.run(null)).doesNotThrowAnyException();
    }
}
