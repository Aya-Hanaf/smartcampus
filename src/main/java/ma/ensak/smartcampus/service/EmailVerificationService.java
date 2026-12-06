package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.EmailVerificationToken;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.EmailVerificationTokenRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

/** SC-30, critère 4 : le compte reste inactif tant que le lien de confirmation n'a pas été cliqué. */
@Service
public class EmailVerificationService {

    private static final String INVALID_LINK = "Ce lien de confirmation est invalide ou a expiré.";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AuditEventRepository auditEventRepository;
    private final PasswordResetNotifier notifier;
    private final String frontendUrl;
    private final long validityHours;

    public EmailVerificationService(EmailVerificationTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    AuditEventRepository auditEventRepository,
                                    PasswordResetNotifier notifier,
                                    @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
                                    @Value("${app.auth.confirmation-token-hours:24}") long validityHours) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.auditEventRepository = auditEventRepository;
        this.notifier = notifier;
        this.frontendUrl = frontendUrl;
        this.validityHours = validityHours;
    }

    /** Crée un lien de confirmation (l'ancien ne marche plus) et l'envoie par e-mail. */
    @Transactional
    public void sendConfirmation(User user) {
        Instant now = Instant.now();
        tokenRepository.deleteAllForUser(user);
        tokenRepository.deleteExpired(now);

        String token = newToken();
        tokenRepository.save(new EmailVerificationToken(user, PasswordResetService.hash(token),
                now.plus(validityHours, ChronoUnit.HOURS)));

        notifier.sendAccountConfirmationLink(user.getEmail(), user.getFullName(),
                frontendUrl + "/verify-email?token=" + token);
    }

    /** Confirme l'adresse si le lien est valide, puis rend le lien inutilisable. */
    @Transactional
    public void confirm(String token) {
        Instant now = Instant.now();
        EmailVerificationToken verificationToken = tokenRepository.findByTokenHash(PasswordResetService.hash(token))
                .filter(t -> t.isUsableAt(now))
                .orElseThrow(() -> new InvalidRequestException(INVALID_LINK));

        User user = verificationToken.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);

        verificationToken.markUsed(now);
        tokenRepository.save(verificationToken);

        auditEventRepository.save(new AuditEvent(user, AuditEventType.EMAIL_VERIFIED, "Adresse e-mail confirmée"));
    }

    /**
     * Renvoie un lien si le compte existe et n'est pas encore confirmé. Sinon, ne fait rien :
     * la réponse de l'API est la même dans tous les cas, pour ne pas révéler qui est inscrit.
     */
    @Transactional
    public void resend(String email) {
        userRepository.findByEmailIgnoreCase(email.trim())
                .filter(user -> !user.isEmailVerified())
                .ifPresent(this::sendConfirmation);
    }

    /** 32 octets aléatoires, encodés pour pouvoir figurer dans une URL. */
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}