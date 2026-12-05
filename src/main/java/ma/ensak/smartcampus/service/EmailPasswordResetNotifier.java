package ma.ensak.smartcampus.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * SC-31 : envoie le lien de réinitialisation par e-mail, avec Spring Mail.
 * Actif seulement si app.mail.enabled=true. En développement, le serveur d'e-mails est Mailpit (Docker) ;
 * en production, il suffira de changer les variables SPRING_MAIL_* (Gmail, Brevo…).
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailPasswordResetNotifier.class);

    private final JavaMailSender mailSender;
    private final String from;
    private final long validityMinutes;

    public EmailPasswordResetNotifier(JavaMailSender mailSender,
                                      @Value("${app.mail.from:SmartCampus <no-reply@smartcampus.local>}") String from,
                                      @Value("${app.auth.reset-token-minutes:30}") long validityMinutes) {
        this.mailSender = mailSender;
        this.from = from;
        this.validityMinutes = validityMinutes;
    }

    @Override
    public void sendResetLink(String email, String fullName, String link) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("SmartCampus — Réinitialisation de votre mot de passe");
        message.setText("""
                Bonjour %s,

                Vous avez demandé à réinitialiser votre mot de passe SmartCampus.
                Cliquez sur ce lien pour en choisir un nouveau (valable %d minutes, une seule fois) :

                %s

                Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail : votre mot de passe ne change pas.

                L'équipe SmartCampus
                """.formatted(fullName, validityMinutes, link));
        try {
            mailSender.send(message);
            log.info("E-mail de réinitialisation envoyé à {}", email);
        } catch (MailException e) {
            // le lien n'est pas écrit dans les logs : on signale seulement l'échec
            log.error("Échec de l'envoi de l'e-mail de réinitialisation à {} : {}", email, e.getMessage());
        }
    }
}