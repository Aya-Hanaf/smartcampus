package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Utilisé quand l'envoi d'e-mails est désactivé (app.mail.enabled=false, par défaut) :
 * le lien est écrit dans les logs du backend. Sert avec mvn spring-boot:run, pour les tests et sur Jenkins.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(LoggingPasswordResetNotifier.class);

    @Override
    public void sendResetLink(String email, String fullName, String link) {
        log.warn("[SC-31 - envoi d'e-mails désactivé] Lien de réinitialisation pour {} : {}", email, link);
    }
}