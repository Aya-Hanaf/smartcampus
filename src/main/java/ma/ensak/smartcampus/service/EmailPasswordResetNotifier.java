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
 * Envoie les liens d'authentification par e-mail, avec Spring Mail.
 * Actif seulement si app.mail.enabled=true. En développement, le serveur d'e-mails est Mailpit (Docker) ;
 * en production, il suffira de changer les variables SPRING_MAIL_* (Gmail, Brevo…).
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailPasswordResetNotifier implements PasswordResetNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailPasswordResetNotifier.class);

    private final JavaMailSender mailSender;
    private final String from;
    private final long resetValidityMinutes;
    private final long confirmationValidityHours;

    public EmailPasswordResetNotifier(JavaMailSender mailSender,
                                      @Value("${app.mail.from:SmartCampus <no-reply@smartcampus.local>}") String from,
                                      @Value("${app.auth.reset-token-minutes:30}") long resetValidityMinutes,
                                      @Value("${app.auth.confirmation-token-hours:24}") long confirmationValidityHours) {
        this.mailSender = mailSender;
        this.from = from;
        this.resetValidityMinutes = resetValidityMinutes;
        this.confirmationValidityHours = confirmationValidityHours;
    }

    /** SC-31 */
    @Override
    public void sendResetLink(String email, String fullName, String link) {
        send(email, "SmartCampus — Réinitialisation de votre mot de passe", """
                Bonjour %s,

                Vous avez demandé à réinitialiser votre mot de passe SmartCampus.
                Cliquez sur ce lien pour en choisir un nouveau (valable %d minutes, une seule fois) :

                %s

                Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail : votre mot de passe ne change pas.

                L'équipe SmartCampus
                """.formatted(fullName, resetValidityMinutes, link), "réinitialisation");
    }

    /** SC-30 */
    @Override
    public void sendAccountConfirmationLink(String email, String fullName, String link) {
        send(email, "SmartCampus — Confirmez votre adresse e-mail", """
                Bonjour %s,

                Bienvenue sur SmartCampus ! Pour activer votre compte, confirmez votre adresse e-mail
                en cliquant sur ce lien (valable %d heures, une seule fois) :

                %s

                Si vous n'avez pas créé de compte SmartCampus, ignorez cet e-mail.

                L'équipe SmartCampus
                """.formatted(fullName, confirmationValidityHours, link), "confirmation");
    }

    private void send(String to, String subject, String text, String kind) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
            log.info("E-mail de {} envoyé à {}", kind, to);
        } catch (MailException e) {
            // le lien n'est pas écrit dans les logs : on signale seulement l'échec
            log.error("Échec de l'envoi de l'e-mail de {} à {} : {}", kind, to, e.getMessage());
        }
    }
}