package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SC-53 : un utilisateur connecté change son mot de passe. */
@Service
public class PasswordChangeService {

    public static final String WRONG_CURRENT_PASSWORD = "L'ancien mot de passe est incorrect.";
    public static final String SAME_PASSWORD = "Le nouveau mot de passe doit être différent de l'ancien.";

    private final UserRepository userRepository;
    private final AuditEventRepository auditEventRepository;
    private final PasswordEncoder passwordEncoder;

    public PasswordChangeService(UserRepository userRepository,
                                 AuditEventRepository auditEventRepository,
                                 PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.auditEventRepository = auditEventRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new InvalidRequestException(WRONG_CURRENT_PASSWORD));

        // Critère 1 : l'ancien mot de passe est exigé
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new InvalidRequestException(WRONG_CURRENT_PASSWORD);
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new InvalidRequestException(SAME_PASSWORD);
        }

        // Critère 2 : mêmes règles qu'à l'inscription (SC-30) et à la réinitialisation (SC-31)
        PasswordPolicy.check(newPassword);

        user.setPasswordHash(passwordEncoder.encode(newPassword));   // haché avec BCrypt
        user.invalidateTokens();   // Critère 3 : tous les jetons existants sont révoqués
        userRepository.save(user);

        // Critère 4 : événement dans le journal de sécurité
        auditEventRepository.save(new AuditEvent(user, AuditEventType.PASSWORD_CHANGED,
                "Mot de passe changé par l'utilisateur connecté"));
    }
}