package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Utilisé quand l'envoi d'e-mails est désactivé (app.mail.enabled=false, par défaut) :
 * les liens sont écrits dans les logs du backend. Sert pour les tests, sur Jenkins et avec mvn spring-boot:run.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetNotifier.class);

    @Override
    public void sendResetLink(String email, String fullName, String link) {
        log.warn("[envoi d'e-mails désactivé] Lien de réinitialisation pour {} : {}", email, link);
    }

    @Override
    public void sendAccountConfirmationLink(String email, String fullName, String link) {
        log.warn("[envoi d'e-mails désactivé] Lien de confirmation pour {} : {}", email, link);
    }
}