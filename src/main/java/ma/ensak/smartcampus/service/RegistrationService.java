package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.dto.RegisterRequest;
import ma.ensak.smartcampus.exception.EmailAlreadyUsedException;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.AuditEvent;
import ma.ensak.smartcampus.model.AuditEventType;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** SC-30 : un étudiant crée son compte avec l'e-mail de l'école, puis le confirme par e-mail. */
@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final AuditEventRepository auditEventRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;
    private final List<String> allowedDomains;

    public RegistrationService(UserRepository userRepository,
                               AuditEventRepository auditEventRepository,
                               PasswordEncoder passwordEncoder,
                               EmailVerificationService emailVerificationService,
                               @Value("${app.auth.allowed-email-domains:ensak.ma}") String allowedDomains) {
        this.userRepository = userRepository;
        this.auditEventRepository = auditEventRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationService = emailVerificationService;
        // plusieurs domaines possibles, séparés par des virgules : "ensak.ma,usms.ac.ma"
        this.allowedDomains = Arrays.stream(allowedDomains.split(","))
                .map(domain -> domain.trim().toLowerCase(Locale.ROOT))
                .filter(domain -> !domain.isEmpty())
                .toList();
    }

    @Transactional
    public CurrentUserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        String domain = email.substring(email.lastIndexOf('@') + 1);
        if (!allowedDomains.contains(domain)) {
            String expected = allowedDomains.stream().map(d -> "@" + d).collect(Collectors.joining(" ou "));
            throw new InvalidRequestException("Utilisez votre e-mail de l'école (" + expected + ").");
        }

        PasswordPolicy.check(request.password());

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new EmailAlreadyUsedException();
        }

        // toujours STUDENT : seul l'administrateur attribue les autres rôles (SC-32)
        User user = new User(email, passwordEncoder.encode(request.password()),
                request.fullName().trim(), Role.STUDENT);
        user.setEmailVerified(false);   // critère 4 : inactif tant que l'e-mail n'est pas confirmé
        user = userRepository.save(user);
        auditEventRepository.save(new AuditEvent(user, AuditEventType.ACCOUNT_CREATED, "Inscription en ligne"));

        emailVerificationService.sendConfirmation(user);

        return new CurrentUserResponse(user.getEmail(), user.getFullName(), user.getRole());
    }
}