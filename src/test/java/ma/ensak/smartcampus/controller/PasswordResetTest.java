package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.model.PasswordResetToken;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.PasswordResetTokenRepository;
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
import ma.ensak.smartcampus.config.JwtService;
import org.springframework.http.HttpHeaders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-31 : mot de passe oublié, par un lien à usage unique. */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetTest {

    private static final String EMAIL = "etudiant.reset@ensak.ma";
    private static final String OLD_PASSWORD = "Ancien-Mdp-123";
    private static final String NEW_PASSWORD = "Nouveau-Mdp-456";
    private static final String INVALID_LINK = "Ce lien est invalide ou a expiré. Demandez un nouveau lien.";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordResetTokenRepository tokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private LoginRateLimiter loginRateLimiter;   // SC-66

    // remplace l'envoi réel : on récupère le lien comme si on lisait l'e-mail
    @MockitoBean private PasswordResetNotifier notifier;

    private User user;

    @BeforeEach
    void setUp() {
        loginRateLimiter.reset();   // SC-66 : compteur par IP remis à zéro
        cleanDatabase();
        user = userRepository.save(new User(EMAIL, passwordEncoder.encode(OLD_PASSWORD), "Étudiant Reset", Role.STUDENT));
    }

    // les liens référencent les utilisateurs : on les supprime pour ne pas gêner les autres classes de test
    @AfterEach
    void cleanDatabase() {
        tokenRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private ResultActions forgot(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s"}
                        """.formatted(email)));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"token": "%s", "password": "%s"}
                        """.formatted(token, password)));
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(EMAIL, password)));
    }

    private static String tokenFrom(String link) {
        return link.substring(link.indexOf("token=") + "token=".length());
    }

    /** Demande un lien et renvoie le jeton qu'il contient. */
    private String requestToken() throws Exception {
        forgot(EMAIL).andExpect(status().isNoContent());
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(eq(EMAIL), anyString(), link.capture());
        return tokenFrom(link.getValue());
    }

    // ne révèle pas si le compte existe : même réponse, mais aucun lien n'est envoyé
    @Test
    void unknownEmailReturns204WithoutSendingAnything() throws Exception {
        forgot("inconnu@ensak.ma").andExpect(status().isNoContent());

        verifyNoInteractions(notifier);
        assertThat(tokenRepository.count()).isZero();
    }

    @Test
    void knownEmailSendsLinkAndStoresOnlyTheHash() throws Exception {
        forgot(EMAIL).andExpect(status().isNoContent());

        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(notifier).sendResetLink(eq(EMAIL), anyString(), link.capture());
        assertThat(link.getValue()).startsWith("http://localhost:5173/reset-password?token=");

        String token = tokenFrom(link.getValue());
        List<PasswordResetToken> stored = tokenRepository.findAll();
        assertThat(stored).hasSize(1);
        assertThat(stored.get(0).getTokenHash()).isNotEqualTo(token).isEqualTo(PasswordResetService.hash(token));
    }

    @Test
    void validLinkChangesThePassword() throws Exception {
        String token = requestToken();

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        login(NEW_PASSWORD).andExpect(status().isOk());
        login(OLD_PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void linkCanBeUsedOnlyOnce() throws Exception {
        String token = requestToken();
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        reset(token, "Encore-Autre-789")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
    }

    @Test
    void expiredLinkIsRefused() throws Exception {
        tokenRepository.save(new PasswordResetToken(user, PasswordResetService.hash("jeton-expire"),
                Instant.now().minus(1, ChronoUnit.MINUTES)));

        reset("jeton-expire", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
    }

    @Test
    void unknownTokenIsRefused() throws Exception {
        reset("n-importe-quoi", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(INVALID_LINK));
    }

    @Test
    void weakPasswordIsRefusedAndLinkStaysValid() throws Exception {
        String token = requestToken();

        reset(token, "faible").andExpect(status().isBadRequest());
        reset(token, "sanschiffre").andExpect(status().isBadRequest());

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void newRequestInvalidatesThePreviousLink() throws Exception {
        forgot(EMAIL).andExpect(status().isNoContent());
        forgot(EMAIL).andExpect(status().isNoContent());

        ArgumentCaptor<String> links = ArgumentCaptor.forClass(String.class);
        verify(notifier, times(2)).sendResetLink(eq(EMAIL), anyString(), links.capture());
        String firstToken = tokenFrom(links.getAllValues().get(0));
        String secondToken = tokenFrom(links.getAllValues().get(1));

        reset(firstToken, NEW_PASSWORD).andExpect(status().isBadRequest());
        reset(secondToken, NEW_PASSWORD).andExpect(status().isNoContent());
    }

    // SC-13 : un compte verrouillé après 3 échecs est débloqué par la réinitialisation
    @Test
    void resetUnlocksALockedAccount() throws Exception {
        user.setFailedLogins(3);
        user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        userRepository.save(user);

        String token = requestToken();
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        login(NEW_PASSWORD).andExpect(status().isOk());
    }

    // Critère 3 de SC-31 : après réinitialisation, les sessions ouvertes sont invalidées
    @Test
    void resetInvalidatesOpenSessions() throws Exception {
        String oldSession = "Bearer " + jwtService.generateToken(user);
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, oldSession))
                .andExpect(status().isOk());

        String token = requestToken();
        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());

        // l'ancienne session ne marche plus
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, oldSession))
                .andExpect(status().isUnauthorized());

        // une nouvelle connexion fonctionne normalement
        User refreshed = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow();
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(refreshed)))
                .andExpect(status().isOk());
    }
}