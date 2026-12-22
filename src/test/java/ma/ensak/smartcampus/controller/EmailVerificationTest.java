package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.model.EmailVerificationToken;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.EmailVerificationTokenRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.LoginRateLimiter;
import ma.ensak.smartcampus.service.PasswordResetNotifier;
import ma.ensak.smartcampus.service.PasswordResetService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-55 : confirmer son e-mail par un lien (GET /api/auth/verify?token=). */
@SpringBootTest
@AutoConfigureMockMvc
class EmailVerificationTest {

    private static final String EMAIL = "verif.etudiant@ensak.ma";
    private static final String PASSWORD = "MotDePasse-2026";
    private static final String INVALID_LINK = "Ce lien de confirmation est invalide ou a expiré.";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private EmailVerificationTokenRepository tokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private LoginRateLimiter loginRateLimiter;

    // remplace l'envoi réel : on récupère le lien comme si on lisait l'e-mail
    @MockitoBean private PasswordResetNotifier notifier;

    @BeforeEach
    void setUp() {
        loginRateLimiter.reset();
        cleanDatabase();
    }

    // les liens référencent les utilisateurs : on les supprime pour ne pas gêner les autres classes de test
    @AfterEach
    void cleanDatabase() {
        tokenRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions verifyLink(String token) throws Exception {
        return mockMvc.perform(get("/api/auth/verify").param("token", token));
    }

    private ResultActions login() throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, PASSWORD)));
    }

    /** Inscrit l'étudiant (SC-30) et renvoie le jeton du lien « reçu par e-mail ». */
    private String registerAndGetToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Étudiant Vérif", "email": "%s", "password": "%s"}
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isCreated());

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendAccountConfirmationLink(eq(EMAIL), anyString(), link.capture());
        String value = link.getValue();
        return value.substring(value.indexOf("token=") + "token=".length());
    }

    // Critère 1 : à l'inscription, un lien valable 24 h est envoyé
    @Test
    void registrationSendsALinkValidFor24Hours() throws Exception {
        Instant before = Instant.now();
        registerAndGetToken();

        List<EmailVerificationToken> stored = tokenRepository.findAll();
        assertThat(stored).hasSize(1);
        Duration validity = Duration.between(before, stored.get(0).getExpiresAt());
        assertThat(validity).isBetween(Duration.ofHours(24).minusMinutes(1), Duration.ofHours(24).plusMinutes(1));
    }

    // Critère 2 : tant que l'e-mail n'est pas confirmé, la connexion est refusée avec un message clair
    @Test
    void loginIsRefusedUntilEmailIsConfirmed() throws Exception {
        String token = registerAndGetToken();

        login().andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.message").isNotEmpty());

        verifyLink(token).andExpect(status().isNoContent());

        login().andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        assertThat(userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().isEmailVerified()).isTrue();
    }

    // Critère 3 : un lien déjà utilisé est refusé
    @Test
    void alreadyUsedLinkIsRefused() throws Exception {
        String token = registerAndGetToken();
        verifyLink(token).andExpect(status().isNoContent());

        verifyLink(token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
    }

    // Critère 3 : un lien expiré est refusé
    @Test
    void expiredLinkIsRefused() throws Exception {
        User user = new User(EMAIL, passwordEncoder.encode(PASSWORD), "Étudiant Vérif", Role.STUDENT);
        user.setEmailVerified(false);
        user = userRepository.save(user);
        tokenRepository.save(new EmailVerificationToken(user, PasswordResetService.hash("jeton-expire-sc55"),
                Instant.now().minus(1, ChronoUnit.MINUTES)));

        verifyLink("jeton-expire-sc55")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));

        assertThat(userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().isEmailVerified()).isFalse();
    }

    @Test
    void unknownTokenIsRefused() throws Exception {
        verifyLink("n-importe-quoi")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
    }

    @Test
    void missingTokenReturns400() throws Exception {
        mockMvc.perform(get("/api/auth/verify")).andExpect(status().isBadRequest());
    }
}