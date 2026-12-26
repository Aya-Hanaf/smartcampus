package ma.ensak.smartcampus.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import ma.ensak.smartcampus.model.ClosureGate;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class ClosureLock {
    private final EntityManager entities;

    public ClosureLock(EntityManager entities) {
        this.entities = entities;
    }

    public void forBooking() {
        acquire(LockModeType.PESSIMISTIC_READ);
    }

    public void forClosure() {
        acquire(LockModeType.PESSIMISTIC_WRITE);
    }

    private void acquire(LockModeType mode) {
        if (entities.find(ClosureGate.class, ClosureGate.ID, mode) == null) {
            throw new IllegalStateException("Le verrou des fermetures n'a pas été initialisé.");
        }
    }
}

/** Crée la ligne du verrou au démarrage, dans tous les profils : sans elle, aucune réservation n'est possible. */
@Configuration
class ClosureGateConfig {
    @Bean
    ApplicationRunner seedClosureGate(EntityManager entities, TransactionTemplate transactions) {
        return args -> {
            try {
                transactions.executeWithoutResult(status -> {
                    if (entities.find(ClosureGate.class, ClosureGate.ID) == null) {
                        entities.persist(new ClosureGate(ClosureGate.ID));
                    }
                });
            } catch (DataIntegrityViolationException alreadyCreated) {
                // plusieurs instances démarrent en même temps (Kubernetes) : une autre vient de créer la ligne
            }
        };
    }
}
