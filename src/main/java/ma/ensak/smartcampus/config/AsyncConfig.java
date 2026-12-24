package ma.ensak.smartcampus.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * SC-45 : envoi des e-mails en arrière-plan (@Async), sans faire attendre la requête HTTP.
 * SC-46 : tâches planifiées (@Scheduled), pour les rappels avant les réservations.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}