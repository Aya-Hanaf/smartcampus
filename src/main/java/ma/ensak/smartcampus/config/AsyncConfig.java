package ma.ensak.smartcampus.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** SC-45 : permet d'envoyer les e-mails en arrière-plan (@Async), sans faire attendre la requête HTTP. */
@Configuration
@EnableAsync
public class AsyncConfig {
}