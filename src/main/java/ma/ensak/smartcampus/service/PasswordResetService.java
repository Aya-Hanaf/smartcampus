package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.PasswordResetToken;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.PasswordResetTokenRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/** SC-31 : mot de passe oublié, par un lien à usage unique valable 30 minutes. */
@Service
public class PasswordResetService {

    private static final String INVALID_LINK = "Ce lien est invalide ou a expiré. Demandez un nouveau lien.";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final AuditEventRepository auditEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetNotifier notifier;
    private final String frontendUrl;
    private final long validityMinutes;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                AuditEventRepository auditEventRepository,
                                PasswordEncoder passwordEncoder,
                                PasswordResetNotifier notifier,
                                @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
                                @Value("${app.auth.reset-token-minutes:30}") long validityMinutes) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.auditEventRepository = auditEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.notifier = notifier;
        this.frontendUrl = frontendUrl;
        this.validityMinutes = validityMinutes;
    }

    /**
     * Envoie un lien si le compte existe et est actif. Sinon, ne fait rien :
     * la réponse de l'API est la même dans les deux cas, pour ne pas révéler qui est inscrit.
     */
    @Transactional
    public void requestReset(String email) {
        userRepository.findByEmailIgnoreCase(email.trim())
                .filter(User::isActive)
                .ifPresent(user -> {
                    Instant now = Instant.now();
                    tokenRepository.deleteAllForUser(user);   // l'ancien lien ne marche plus
                    tokenRepository.deleteExpired(now);

                    String token = newToken();
                    tokenRepository.save(new PasswordResetToken(user, hash(token),
                            now.plus(validityMinutes, ChronoUnit.MINUTES)));

                    notifier.sendResetLink(user.getEmail(), user.getFullName(),
                            frontendUrl + "/reset-password?token=" + token);
                });
    }

    /** Change le mot de passe si le lien est valide, puis rend le lien inutilisable. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        Instant now = Instant.now();
        PasswordResetToken resetToken = tokenRepository.findByTokenHash(hash(token))
                .filter(t -> t.isUsableAt(now))
                .orElseThrow(() -> new InvalidRequestException(INVALID_LINK));

        // vérifié avant de consommer le lien : un mot de passe refusé laisse le lien valable
        PasswordPolicy.check(newPassword);

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLogins(0);       // SC-13 : le compte est aussi déverrouillé
        user.setLockedUntil(null);
        user.invalidateTokens();       // SC-31 : toutes les sessions ouvertes sont coupées
        
        userRepository.save(user);

        resetToken.markUsed(now);
        tokenRepository.save(resetToken);

        auditEventRepository.save(new AuditEvent(user, AuditEventType.PASSWORD_RESET,
                "Mot de passe réinitialisé par lien e-mail"));
    }

    /** 32 octets aléatoires, encodés pour pouvoir figurer dans une URL. */
    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Empreinte SHA-256 du jeton : c'est elle qui est stockée en base, jamais le jeton. */
    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}